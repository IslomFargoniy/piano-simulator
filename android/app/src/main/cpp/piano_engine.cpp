// Sample-based piano mixed on Oboe's real-time audio thread.
//
// Kotlin decodes thirty recorded notes and hands them over before the stream
// starts. Every key plays the nearest sample, re-pitched by up to a semitone.
// Key presses reach the audio thread through a queue, so that thread never
// waits on a lock.

#include <jni.h>
#include <oboe/Oboe.h>

#include <array>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <memory>
#include <mutex>
#include <vector>

namespace {

constexpr int kMidiMin = 21;
constexpr int kMidiMax = 108;
constexpr int kSampleStep = 3;
constexpr int kSampleCount = (kMidiMax - kMidiMin) / kSampleStep + 1;
constexpr int kMaxVoices = 48;
constexpr int kQueueSize = 256;
constexpr int kChunkFrames = 512;

constexpr float kReleaseSeconds = 0.09f;
constexpr float kRetriggerSeconds = 0.015f;
constexpr float kSilence = 0.0004f;
constexpr float kHeadroom = 0.6f;
constexpr float kPi = 3.14159265358979f;

struct Sample {
    std::vector<int16_t> data;
    int sampleRate = 44100;
};

enum class CommandType : uint8_t { NoteOn, NoteOff, Sustain, AllNotesOff };

struct Command {
    CommandType type;
    int midi;
    float value;
};

/** Many writers (guarded by a mutex), one lock-free reader: the audio thread. */
class CommandQueue {
public:
    void push(const Command &command) {
        std::lock_guard<std::mutex> lock(writeMutex_);
        const uint32_t head = head_.load(std::memory_order_relaxed);
        const uint32_t next = (head + 1) % kQueueSize;

        if (next == tail_.load(std::memory_order_acquire)) {
            return; // Full: dropping a key press beats blocking the caller.
        }

        buffer_[head] = command;
        head_.store(next, std::memory_order_release);
    }

    bool pop(Command &command) {
        const uint32_t tail = tail_.load(std::memory_order_relaxed);

        if (tail == head_.load(std::memory_order_acquire)) {
            return false;
        }

        command = buffer_[tail];
        tail_.store((tail + 1) % kQueueSize, std::memory_order_release);

        return true;
    }

private:
    std::array<Command, kQueueSize> buffer_{};
    std::atomic<uint32_t> head_{0};
    std::atomic<uint32_t> tail_{0};
    std::mutex writeMutex_;
};

struct Voice {
    bool active = false;
    bool held = false;
    /** -1 once the key was struck again, so a later note-off skips this voice. */
    int midi = -1;
    const Sample *sample = nullptr;
    double position = 0.0;
    double step = 1.0;
    float gain = 0.0f;
    float envelope = 1.0f;
    /** Per-frame multiplier of the envelope: 1 while the note rings. */
    float releaseFactor = 1.0f;
    float lowpass = 0.0f;
    float lowpassAlpha = 1.0f;
    uint64_t startedAt = 0;
};

class PianoEngine : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    /** Call only while the stream is stopped. */
    void loadSample(int index, const int16_t *data, int length, int sampleRate) {
        if (index < 0 || index >= kSampleCount) {
            return;
        }

        samples_[index].data.assign(data, data + length);
        samples_[index].sampleRate = sampleRate;
    }

    bool start() {
        std::lock_guard<std::mutex> lock(streamMutex_);
        shouldRun_ = true;

        return openStream();
    }

    void stop() {
        std::lock_guard<std::mutex> lock(streamMutex_);
        shouldRun_ = false;
        closeStream();
    }

    void noteOn(int midi, float velocity) { queue_.push({CommandType::NoteOn, midi, velocity}); }
    void noteOff(int midi) { queue_.push({CommandType::NoteOff, midi, 0.0f}); }
    void setSustain(bool enabled) { queue_.push({CommandType::Sustain, 0, enabled ? 1.0f : 0.0f}); }
    void allNotesOff() { queue_.push({CommandType::AllNotesOff, 0, 0.0f}); }
    void setVolume(float volume) { volume_.store(std::fmin(1.0f, std::fmax(0.0f, volume))); }

    void setMetronome(bool enabled, float bpm) {
        metronomeBpm_.store(std::fmin(300.0f, std::fmax(20.0f, bpm)));
        metronomeOn_.store(enabled);
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream *stream, void *audioData, int32_t numFrames) override {
        auto *output = static_cast<float *>(audioData);
        const int channels = stream->getChannelCount();
        const auto sampleRate = static_cast<float>(stream->getSampleRate());

        Command command{};
        while (queue_.pop(command)) {
            handle(command, sampleRate);
        }

        int done = 0;
        while (done < numFrames) {
            const int frames = std::min(kChunkFrames, numFrames - done);
            mix_.fill(0.0f);

            for (auto &voice : voices_) {
                if (voice.active) {
                    render(voice, frames);
                }
            }

            renderMetronome(frames, sampleRate);

            const float targetVolume = volume_.load(std::memory_order_relaxed);
            for (int frame = 0; frame < frames; frame++) {
                currentVolume_ += (targetVolume - currentVolume_) * 0.002f;
                // tanh keeps loud chords from clipping harshly.
                const float value = std::tanh(mix_[frame] * currentVolume_);

                for (int channel = 0; channel < channels; channel++) {
                    output[(done + frame) * channels + channel] = value;
                }
            }

            done += frames;
        }

        return oboe::DataCallbackResult::Continue;
    }

    /** The output device went away (headphones unplugged): open the new default. */
    void onErrorAfterClose(oboe::AudioStream *, oboe::Result error) override {
        if (error != oboe::Result::ErrorDisconnected) {
            return;
        }

        std::lock_guard<std::mutex> lock(streamMutex_);
        stream_.reset();

        if (shouldRun_) {
            openStream();
        }
    }

private:
    bool openStream() {
        if (stream_) {
            return true;
        }

        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output)
                ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
                ->setSharingMode(oboe::SharingMode::Exclusive)
                ->setFormat(oboe::AudioFormat::Float)
                ->setChannelCount(oboe::ChannelCount::Stereo)
                ->setUsage(oboe::Usage::Game)
                ->setContentType(oboe::ContentType::Music)
                ->setDataCallback(this)
                ->setErrorCallback(this);

        if (builder.openStream(stream_) != oboe::Result::OK) {
            stream_.reset();

            return false;
        }

        // Two bursts: the smallest buffer that survives ordinary scheduling jitter.
        stream_->setBufferSizeInFrames(stream_->getFramesPerBurst() * 2);

        if (stream_->requestStart() != oboe::Result::OK) {
            closeStream();

            return false;
        }

        return true;
    }

    void closeStream() {
        if (stream_) {
            stream_->stop();
            stream_->close();
            stream_.reset();
        }
    }

    static float releaseFactorFor(float seconds, float sampleRate) {
        return std::exp(-1.0f / (seconds * sampleRate));
    }

    void handle(const Command &command, float sampleRate) {
        switch (command.type) {
            case CommandType::NoteOn:
                strike(command.midi, command.value, sampleRate);
                break;
            case CommandType::NoteOff:
                for (auto &voice : voices_) {
                    if (voice.active && voice.held && voice.midi == command.midi) {
                        voice.held = false;

                        if (!sustain_) {
                            voice.releaseFactor = releaseFactorFor(kReleaseSeconds, sampleRate);
                        }
                    }
                }
                break;
            case CommandType::Sustain:
                sustain_ = command.value > 0.5f;

                if (!sustain_) {
                    for (auto &voice : voices_) {
                        if (voice.active && !voice.held && voice.releaseFactor == 1.0f) {
                            voice.releaseFactor = releaseFactorFor(kReleaseSeconds, sampleRate);
                        }
                    }
                }
                break;
            case CommandType::AllNotesOff:
                for (auto &voice : voices_) {
                    if (voice.active) {
                        voice.held = false;
                        voice.releaseFactor = releaseFactorFor(kReleaseSeconds, sampleRate);
                    }
                }
                break;
        }
    }

    void strike(int midi, float velocity, float sampleRate) {
        if (midi < kMidiMin || midi > kMidiMax) {
            return;
        }

        const int sampleIndex = static_cast<int>(std::lround((midi - kMidiMin) / static_cast<float>(kSampleStep)));
        const Sample &sample = samples_[sampleIndex];

        if (sample.data.size() < 2) {
            return;
        }

        // The same string struck again: fade the old sound out quickly.
        for (auto &voice : voices_) {
            if (voice.active && voice.midi == midi) {
                voice.midi = -1;
                voice.held = false;
                voice.releaseFactor = releaseFactorFor(kRetriggerSeconds, sampleRate);
            }
        }

        Voice &voice = freeVoice();
        const float clamped = std::fmin(1.0f, std::fmax(0.0f, velocity));
        const int sampleMidi = kMidiMin + sampleIndex * kSampleStep;
        const float cutoff = std::fmin(1400.0f + 18000.0f * clamped * clamped, 0.45f * sampleRate);

        voice.active = true;
        voice.held = true;
        voice.midi = midi;
        voice.sample = &sample;
        voice.position = 0.0;
        voice.step = std::pow(2.0, (midi - sampleMidi) / 12.0) * sample.sampleRate / sampleRate;
        voice.gain = (0.1f + 0.9f * clamped * clamped) * kHeadroom;
        voice.envelope = 1.0f;
        voice.releaseFactor = 1.0f;
        voice.lowpass = 0.0f;
        voice.lowpassAlpha = 1.0f - std::exp(-2.0f * kPi * cutoff / sampleRate);
        voice.startedAt = ++clock_;
    }

    /** A silent voice, or else the one whose loss is least audible. */
    Voice &freeVoice() {
        Voice *victim = &voices_[0];

        for (auto &voice : voices_) {
            if (!voice.active) {
                return voice;
            }

            const bool voiceFading = voice.releaseFactor < 1.0f;
            const bool victimFading = victim->releaseFactor < 1.0f;

            if (voiceFading != victimFading) {
                if (voiceFading) {
                    victim = &voice;
                }
            } else if (voiceFading ? voice.envelope < victim->envelope : voice.startedAt < victim->startedAt) {
                victim = &voice;
            }
        }

        return *victim;
    }

    void render(Voice &voice, int frames) {
        const auto &data = voice.sample->data;
        const int last = static_cast<int>(data.size()) - 1;

        for (int frame = 0; frame < frames; frame++) {
            const int index = static_cast<int>(voice.position);

            if (index >= last) {
                voice.active = false;

                return;
            }

            const auto fraction = static_cast<float>(voice.position - index);
            const float raw = (data[index] + (data[index + 1] - data[index]) * fraction) / 32768.0f;

            voice.lowpass += voice.lowpassAlpha * (raw - voice.lowpass);
            mix_[frame] += voice.lowpass * voice.gain * voice.envelope;
            voice.envelope *= voice.releaseFactor;
            voice.position += voice.step;
        }

        if (voice.envelope < kSilence) {
            voice.active = false;
        }
    }

    /** Ticks counted in audio frames, so the beat cannot drift or stutter. */
    void renderMetronome(int frames, float sampleRate) {
        if (!metronomeOn_.load(std::memory_order_relaxed)) {
            framesUntilClick_ = 0.0;
            beat_ = 0;

            if (clickEnvelope_ < kSilence) {
                return;
            }
        }

        const double framesPerBeat = 60.0 / metronomeBpm_.load(std::memory_order_relaxed) * sampleRate;
        const float decay = releaseFactorFor(0.012f, sampleRate);

        for (int frame = 0; frame < frames; frame++) {
            if (metronomeOn_.load(std::memory_order_relaxed)) {
                if (framesUntilClick_ <= 0.0) {
                    const bool accented = beat_ % 4 == 0;
                    clickEnvelope_ = accented ? 0.4f : 0.25f;
                    clickStep_ = 2.0f * kPi * (accented ? 1600.0f : 1000.0f) / sampleRate;
                    clickPhase_ = 0.0f;
                    framesUntilClick_ += framesPerBeat;
                    beat_++;
                }

                framesUntilClick_ -= 1.0;
            }

            mix_[frame] += std::sin(clickPhase_) * clickEnvelope_;
            clickPhase_ += clickStep_;
            clickEnvelope_ *= decay;
        }
    }

    std::array<Sample, kSampleCount> samples_;
    std::array<Voice, kMaxVoices> voices_{};
    std::array<float, kChunkFrames> mix_{};
    CommandQueue queue_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::mutex streamMutex_;
    bool shouldRun_ = false;

    // Audio-thread state.
    bool sustain_ = false;
    uint64_t clock_ = 0;
    float currentVolume_ = 0.8f;
    double framesUntilClick_ = 0.0;
    int beat_ = 0;
    float clickEnvelope_ = 0.0f;
    float clickPhase_ = 0.0f;
    float clickStep_ = 0.0f;

    std::atomic<float> volume_{0.8f};
    std::atomic<bool> metronomeOn_{false};
    std::atomic<float> metronomeBpm_{100.0f};
};

PianoEngine &engine() {
    static PianoEngine instance;

    return instance;
}

} // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_uz_simulator_piano_audio_NativeEngine_loadSample(JNIEnv *env, jobject, jint index, jshortArray data, jint sampleRate) {
    const jsize length = env->GetArrayLength(data);
    jshort *elements = env->GetShortArrayElements(data, nullptr);
    engine().loadSample(index, elements, length, sampleRate);
    env->ReleaseShortArrayElements(data, elements, JNI_ABORT);
}

JNIEXPORT jboolean JNICALL
Java_uz_simulator_piano_audio_NativeEngine_start(JNIEnv *, jobject) {
    return engine().start() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_uz_simulator_piano_audio_NativeEngine_stop(JNIEnv *, jobject) {
    engine().stop();
}

JNIEXPORT void JNICALL
Java_uz_simulator_piano_audio_NativeEngine_noteOn(JNIEnv *, jobject, jint midi, jfloat velocity) {
    engine().noteOn(midi, velocity);
}

JNIEXPORT void JNICALL
Java_uz_simulator_piano_audio_NativeEngine_noteOff(JNIEnv *, jobject, jint midi) {
    engine().noteOff(midi);
}

JNIEXPORT void JNICALL
Java_uz_simulator_piano_audio_NativeEngine_setSustain(JNIEnv *, jobject, jboolean enabled) {
    engine().setSustain(enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_uz_simulator_piano_audio_NativeEngine_allNotesOff(JNIEnv *, jobject) {
    engine().allNotesOff();
}

JNIEXPORT void JNICALL
Java_uz_simulator_piano_audio_NativeEngine_setVolume(JNIEnv *, jobject, jfloat volume) {
    engine().setVolume(volume);
}

JNIEXPORT void JNICALL
Java_uz_simulator_piano_audio_NativeEngine_setMetronome(JNIEnv *, jobject, jboolean enabled, jfloat bpm) {
    engine().setMetronome(enabled == JNI_TRUE, bpm);
}

} // extern "C"
