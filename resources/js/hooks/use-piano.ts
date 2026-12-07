import { useEffect, useEffectEvent, useState } from 'react';
import { PianoEngine } from '@/lib/piano/audio-engine';
import { isPlayable } from '@/lib/piano/notes';

const SAMPLES_URL = '/samples/piano';
const NO_NOTES: ReadonlySet<number> = new Set();

export type PianoStatus = 'loading' | 'ready' | 'started' | 'failed';

export type Piano = ReturnType<typeof usePiano>;

/**
 * Loads the piano engine and exposes it to React. Sound is triggered straight
 * from the caller's event handler; React state only drives the key visuals.
 */
export function usePiano() {
    const [engine, setEngine] = useState<PianoEngine | null>(null);
    const [progress, setProgress] = useState(0);
    const [failed, setFailed] = useState(false);
    const [started, setStarted] = useState(false);
    const [activeNotes, setActiveNotes] = useState(NO_NOTES);
    const [sustain, setSustainState] = useState(false);
    const [volume, setVolumeState] = useState(0.8);

    useEffect(() => {
        let cancelled = false;
        let created: PianoEngine | null = null;

        PianoEngine.create(SAMPLES_URL, (fraction) => {
            if (!cancelled) {
                setProgress(fraction);
            }
        })
            .then((loaded) => {
                if (cancelled) {
                    loaded.dispose();

                    return;
                }

                created = loaded;
                setEngine(loaded);
            })
            .catch(() => {
                if (!cancelled) {
                    setFailed(true);
                }
            });

        return () => {
            cancelled = true;
            created?.dispose();
        };
    }, []);

    const onVisibilityChange = useEffectEvent(() => {
        if (!engine) {
            return;
        }

        if (document.visibilityState === 'visible') {
            if (started) {
                void engine.resume();
            }

            return;
        }

        engine.allNotesOff();
        setActiveNotes(NO_NOTES);
    });

    useEffect(() => {
        const listener = () => onVisibilityChange();
        document.addEventListener('visibilitychange', listener);

        return () => {
            document.removeEventListener('visibilitychange', listener);
        };
    }, []);

    let status: PianoStatus = 'loading';

    if (failed) {
        status = 'failed';
    } else if (engine) {
        status = started ? 'started' : 'ready';
    }

    /** Unlocks audio; call it from a click or key press. */
    function start(): void {
        if (!engine) {
            return;
        }

        void engine.resume();
        setStarted(true);
    }

    function noteOn(midi: number, velocity = 0.8): void {
        if (!engine || !isPlayable(midi)) {
            return;
        }

        if (!engine.isRunning) {
            void engine.resume();
        }

        engine.noteOn(midi, velocity);
        setActiveNotes((current) =>
            current.has(midi) ? current : new Set(current).add(midi),
        );
    }

    function noteOff(midi: number): void {
        engine?.noteOff(midi);
        setActiveNotes((current) => {
            if (!current.has(midi)) {
                return current;
            }

            const next = new Set(current);
            next.delete(midi);

            return next;
        });
    }

    function allNotesOff(): void {
        engine?.allNotesOff();
        setActiveNotes(NO_NOTES);
    }

    function setSustain(enabled: boolean): void {
        engine?.setSustain(enabled);
        setSustainState(enabled);
    }

    function setVolume(next: number): void {
        engine?.setVolume(next);
        setVolumeState(next);
    }

    return {
        engine,
        status,
        progress,
        start,
        activeNotes,
        noteOn,
        noteOff,
        allNotesOff,
        sustain,
        setSustain,
        volume,
        setVolume,
    };
}
