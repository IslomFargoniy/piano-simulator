import { MIDI_MAX, MIDI_MIN, isPlayable } from '@/lib/piano/notes';

const SAMPLE_STEP = 3;
const SAMPLE_NAMES: Record<number, string> = {
    0: 'C',
    3: 'Ds',
    6: 'Fs',
    9: 'A',
};
const SAMPLE_COUNT = (MIDI_MAX - MIDI_MIN) / SAMPLE_STEP + 1;

const RELEASE_TIME_CONSTANT = 0.09;
const RETRIGGER_TIME_CONSTANT = 0.015;
const ATTACK_THRESHOLD = 0.004;
const TAIL_THRESHOLD = 0.0005;
const ATTACK_PREROLL_SECONDS = 0.002;
const MAX_SAMPLE_SECONDS = 12;
const FADE_OUT_SECONDS = 0.4;

type Voice = {
    midi: number;
    source: AudioBufferSourceNode;
    gain: GainNode;
    held: boolean;
};

function sampleFileName(midi: number): string {
    return `${SAMPLE_NAMES[midi % 12]}${Math.floor(midi / 12) - 1}.mp3`;
}

function nearestSampleMidi(midi: number): number {
    return MIDI_MIN + Math.round((midi - MIDI_MIN) / SAMPLE_STEP) * SAMPLE_STEP;
}

/**
 * Turns a decoded file into what the engine keeps in memory: mono, with the
 * silence before the attack and after the decay cut off, at most twelve
 * seconds long. Decoded as-is the thirty samples take about 170 MB, which
 * phones cannot spare; prepared they take a quarter of that.
 */
function prepareSample(decoded: AudioBuffer): AudioBuffer {
    const { sampleRate, numberOfChannels } = decoded;
    const first = decoded.getChannelData(0);
    const searchLimit = Math.min(first.length, Math.floor(sampleRate * 0.2));
    let start = 0;

    for (let index = 0; index < searchLimit; index++) {
        if (Math.abs(first[index]) > ATTACK_THRESHOLD) {
            start = Math.max(
                0,
                index - Math.floor(ATTACK_PREROLL_SECONDS * sampleRate),
            );

            break;
        }
    }

    let length = Math.min(
        decoded.length - start,
        Math.floor(MAX_SAMPLE_SECONDS * sampleRate),
    );
    const mono = new Float32Array(length);

    for (let channel = 0; channel < numberOfChannels; channel++) {
        const data = decoded.getChannelData(channel);

        for (let index = 0; index < length; index++) {
            mono[index] += data[start + index] / numberOfChannels;
        }
    }

    while (length > 1 && Math.abs(mono[length - 1]) < TAIL_THRESHOLD) {
        length -= 1;
    }

    const fadeLength = Math.min(
        length,
        Math.floor(FADE_OUT_SECONDS * sampleRate),
    );

    for (let index = 0; index < fadeLength; index++) {
        mono[length - 1 - index] *= index / fadeLength;
    }

    const prepared = new AudioBuffer({
        length,
        numberOfChannels: 1,
        sampleRate,
    });
    prepared.copyToChannel(mono.subarray(0, length), 0);

    return prepared;
}

function velocityToGain(velocity: number): number {
    const clamped = Math.min(1, Math.max(0, velocity));

    return 0.1 + 0.9 * clamped * clamped;
}

/**
 * Sample-based piano on the Web Audio API. Thirty recorded notes cover the
 * 88 keys: each key plays the nearest sample, re-pitched by up to a semitone.
 */
export class PianoEngine {
    private readonly voices = new Map<number, Voice>();
    private sustain = false;

    private constructor(
        private readonly context: AudioContext,
        private readonly master: GainNode,
        private readonly samples: Map<number, AudioBuffer>,
    ) {}

    static async create(
        baseUrl: string,
        onProgress?: (loadedFraction: number) => void,
    ): Promise<PianoEngine> {
        const context = new AudioContext({ latencyHint: 'interactive' });
        const master = new GainNode(context, { gain: 0.8 });
        const limiter = new DynamicsCompressorNode(context, {
            threshold: -8,
            knee: 6,
            ratio: 12,
            attack: 0.003,
            release: 0.25,
        });
        master.connect(limiter).connect(context.destination);

        const samples = new Map<number, AudioBuffer>();
        let loaded = 0;

        try {
            await Promise.all(
                Array.from({ length: SAMPLE_COUNT }, async (_, index) => {
                    const midi = MIDI_MIN + index * SAMPLE_STEP;
                    const response = await fetch(
                        `${baseUrl}/${sampleFileName(midi)}`,
                    );

                    if (!response.ok) {
                        throw new Error(
                            `Sample ${sampleFileName(midi)} failed to load`,
                        );
                    }

                    const decoded = await context.decodeAudioData(
                        await response.arrayBuffer(),
                    );
                    samples.set(midi, prepareSample(decoded));
                    loaded += 1;
                    onProgress?.(loaded / SAMPLE_COUNT);
                }),
            );
        } catch (error) {
            void context.close();

            throw error;
        }

        return new PianoEngine(context, master, samples);
    }

    get isRunning(): boolean {
        return this.context.state === 'running';
    }

    get currentTime(): number {
        return this.context.currentTime;
    }

    /** Must be called from a user gesture the first time (browser policy). */
    async resume(): Promise<void> {
        if (this.context.state !== 'running') {
            await this.context.resume();
        }
    }

    noteOn(midi: number, velocity = 0.8): void {
        if (!isPlayable(midi)) {
            return;
        }

        const sampleMidi = nearestSampleMidi(midi);
        const sample = this.samples.get(sampleMidi);

        if (!sample) {
            return;
        }

        const previous = this.voices.get(midi);

        if (previous) {
            this.release(previous, RETRIGGER_TIME_CONSTANT);
        }

        const source = new AudioBufferSourceNode(this.context, {
            buffer: sample,
            playbackRate: 2 ** ((midi - sampleMidi) / 12),
        });
        const tone = new BiquadFilterNode(this.context, {
            type: 'lowpass',
            frequency: 1400 + 18000 * velocity * velocity,
            Q: 0.5,
        });
        const gain = new GainNode(this.context, {
            gain: velocityToGain(velocity),
        });
        source.connect(tone).connect(gain).connect(this.master);

        const voice: Voice = { midi, source, gain, held: true };

        source.addEventListener('ended', () => {
            source.disconnect();
            tone.disconnect();
            gain.disconnect();

            if (this.voices.get(midi) === voice) {
                this.voices.delete(midi);
            }
        });

        source.start();
        this.voices.set(midi, voice);
    }

    noteOff(midi: number): void {
        const voice = this.voices.get(midi);

        if (!voice) {
            return;
        }

        voice.held = false;

        if (!this.sustain) {
            this.release(voice, RELEASE_TIME_CONSTANT);
        }
    }

    setSustain(enabled: boolean): void {
        this.sustain = enabled;

        if (enabled) {
            return;
        }

        for (const voice of this.voices.values()) {
            if (!voice.held) {
                this.release(voice, RELEASE_TIME_CONSTANT);
            }
        }
    }

    allNotesOff(): void {
        for (const voice of this.voices.values()) {
            this.release(voice, RELEASE_TIME_CONSTANT);
        }
    }

    setVolume(volume: number): void {
        this.master.gain.setTargetAtTime(
            Math.min(1, Math.max(0, volume)),
            this.context.currentTime,
            0.02,
        );
    }

    /** A short metronome tick, scheduled on the audio clock. */
    click(when: number, accented: boolean): void {
        const oscillator = new OscillatorNode(this.context, {
            type: 'square',
            frequency: accented ? 1600 : 1000,
        });
        const gain = new GainNode(this.context, { gain: 0 });
        gain.gain.setValueAtTime(accented ? 0.35 : 0.22, when);
        gain.gain.exponentialRampToValueAtTime(0.0001, when + 0.05);
        oscillator.connect(gain).connect(this.master);
        oscillator.start(when);
        oscillator.stop(when + 0.06);
        oscillator.addEventListener('ended', () => {
            oscillator.disconnect();
            gain.disconnect();
        });
    }

    dispose(): void {
        this.voices.clear();
        void this.context.close();
    }

    private release(voice: Voice, timeConstant: number): void {
        const now = this.context.currentTime;

        voice.gain.gain.cancelScheduledValues(now);
        voice.gain.gain.setTargetAtTime(0, now, timeConstant);
        voice.source.stop(now + timeConstant * 8);

        if (this.voices.get(voice.midi) === voice) {
            this.voices.delete(voice.midi);
        }
    }
}
