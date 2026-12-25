// Sample-based piano mixed on the real-time audio thread (port of the Android
// engine, without Oboe: AVAudioEngine pulls frames through piano_engine_render).
//
// Swift decodes thirty recorded notes and hands them over before audio starts.
// Every key plays the nearest sample, re-pitched by up to a semitone. Key
// presses reach the audio thread through a queue, so that thread never waits
// on a lock.

#include "PianoEngine.h"

#include <algorithm>
#include <array>
#include <atomic>
#include <cmath>
#include <cstdint>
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
    std::atomic<bool> ready{false};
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

class PianoEngine {
public:
    void loadSample(int index, const int16_t *data, int length, int sampleRate) {
        if (index < 0 || index >= kSampleCount) {
            return;
        }

        Sample &sample = samples_[index];
        sample.ready.store(false, std::memory_order_release);
        sample.data.assign(data, data + length);
        sample.sampleRate = sampleRate;
        sample.ready.store(true, std::memory_order_release);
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

    void render(float *output, int numFrames, float sampleRate) {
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
                    renderVoice(voice, frames);
                }
            }

            renderMetronome(frames, sampleRate);

            const float targetVolume = volume_.load(std::memory_order_relaxed);
            for (int frame = 0; frame < frames; frame++) {
                currentVolume_ += (targetVolume - currentVolume_) * 0.002f;
                // tanh keeps loud chords from clipping harshly.
                output[done + frame] = std::tanh(mix_[frame] * currentVolume_);
            }

            done += frames;
        }
    }

private:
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

        if (!sample.ready.load(std::memory_order_acquire) || sample.data.size() < 2) {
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

    void renderVoice(Voice &voice, int frames) {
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

int piano_engine_sample_count(void) { return kSampleCount; }

void piano_engine_load_sample(int index, const int16_t *data, int length, int sample_rate) {
    engine().loadSample(index, data, length, sample_rate);
}

void piano_engine_note_on(int midi, float velocity) { engine().noteOn(midi, velocity); }
void piano_engine_note_off(int midi) { engine().noteOff(midi); }
void piano_engine_set_sustain(bool enabled) { engine().setSustain(enabled); }
void piano_engine_all_notes_off(void) { engine().allNotesOff(); }
void piano_engine_set_volume(float volume) { engine().setVolume(volume); }
void piano_engine_set_metronome(bool enabled, float bpm) { engine().setMetronome(enabled, bpm); }

void piano_engine_render(float *output, int frames, float sample_rate) {
    engine().render(output, frames, sample_rate);
}

} // extern "C"
