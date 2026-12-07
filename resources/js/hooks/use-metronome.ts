import { useEffect, useState } from 'react';
import type { PianoEngine } from '@/lib/piano/audio-engine';

export const MIN_BPM = 40;
export const MAX_BPM = 240;

const SCHEDULER_INTERVAL_MS = 25;
const LOOKAHEAD_SECONDS = 0.12;
const BEATS_PER_BAR = 4;

/**
 * Ticks on the audio clock: a timer wakes up every 25 ms and schedules the
 * clicks due in the next 120 ms, so the beat stays steady when the UI stutters.
 */
export function useMetronome(engine: PianoEngine | null) {
    const [enabled, setEnabled] = useState(false);
    const [bpm, setBpmState] = useState(100);

    useEffect(() => {
        if (!enabled || !engine) {
            return;
        }

        let beat = 0;
        let nextClick = engine.currentTime + 0.05;

        const interval = window.setInterval(() => {
            if (nextClick < engine.currentTime) {
                // The tab was throttled; skip the missed beats.
                nextClick = engine.currentTime + 0.02;
            }

            while (nextClick < engine.currentTime + LOOKAHEAD_SECONDS) {
                engine.click(nextClick, beat % BEATS_PER_BAR === 0);
                nextClick += 60 / bpm;
                beat += 1;
            }
        }, SCHEDULER_INTERVAL_MS);

        return () => window.clearInterval(interval);
    }, [enabled, engine, bpm]);

    function setBpm(next: number): void {
        if (Number.isFinite(next)) {
            setBpmState(Math.min(MAX_BPM, Math.max(MIN_BPM, Math.round(next))));
        }
    }

    return { enabled, setEnabled, bpm, setBpm };
}
