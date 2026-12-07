import { useEffect, useRef, useState } from 'react';

export type RecordedEvent =
    | { time: number; kind: 'on'; midi: number; velocity: number }
    | { time: number; kind: 'off'; midi: number }
    | { time: number; kind: 'pedal'; down: boolean };

type Capture =
    | { kind: 'on'; midi: number; velocity: number }
    | { kind: 'off'; midi: number }
    | { kind: 'pedal'; down: boolean };

export type RecorderState = 'idle' | 'recording' | 'playing';

type Target = {
    noteOn: (midi: number, velocity: number) => void;
    noteOff: (midi: number) => void;
    setSustain: (enabled: boolean) => void;
    allNotesOff: () => void;
};

/** Notes still held when recording stops get a note-off at the stop time. */
function closeOpenNotes(
    events: readonly RecordedEvent[],
    stopTime: number,
): RecordedEvent[] {
    const open = new Set<number>();

    for (const event of events) {
        if (event.kind === 'on') {
            open.add(event.midi);
        } else if (event.kind === 'off') {
            open.delete(event.midi);
        }
    }

    return [
        ...events,
        ...[...open].map((midi): RecordedEvent => ({
            time: stopTime,
            kind: 'off',
            midi,
        })),
    ];
}

/**
 * Records what is played (notes and pedal, timed from the first event) and
 * plays the take back through the same piano.
 */
export function useRecorder(target: Target) {
    const [state, setState] = useState<RecorderState>('idle');
    const [take, setTake] = useState<readonly RecordedEvent[]>([]);
    const [elapsed, setElapsed] = useState(0);
    const buffer = useRef<RecordedEvent[]>([]);
    const clockStart = useRef<number | null>(null);
    const timers = useRef<number[]>([]);

    useEffect(() => {
        if (state === 'idle') {
            return;
        }

        const interval = window.setInterval(() => {
            setElapsed(
                clockStart.current === null
                    ? 0
                    : performance.now() - clockStart.current,
            );
        }, 200);

        return () => window.clearInterval(interval);
    }, [state]);

    useEffect(() => {
        const pending = timers.current;

        return () => pending.forEach((timer) => window.clearTimeout(timer));
    }, []);

    function clearTimers(): void {
        timers.current.forEach((timer) => window.clearTimeout(timer));
        timers.current.length = 0;
    }

    function startRecording(): void {
        stopPlayback();
        buffer.current = [];
        clockStart.current = null;
        setElapsed(0);
        setState('recording');
    }

    function stopRecording(): void {
        const stopTime =
            clockStart.current === null
                ? 0
                : performance.now() - clockStart.current;

        setTake(closeOpenNotes(buffer.current, stopTime));
        setElapsed(stopTime);
        setState('idle');
    }

    /** Call for everything the player does; ignored unless recording. */
    function capture(event: Capture): void {
        if (state !== 'recording') {
            return;
        }

        clockStart.current ??= performance.now();
        buffer.current.push({
            ...event,
            time: performance.now() - clockStart.current,
        });
    }

    function apply(event: RecordedEvent): void {
        switch (event.kind) {
            case 'on':
                target.noteOn(event.midi, event.velocity);
                break;
            case 'off':
                target.noteOff(event.midi);
                break;
            case 'pedal':
                target.setSustain(event.down);
                break;
        }
    }

    function play(): void {
        if (take.length === 0 || state === 'recording') {
            return;
        }

        stopPlayback();
        clockStart.current = performance.now();
        setElapsed(0);
        setState('playing');

        const duration = take[take.length - 1].time;
        timers.current.push(
            ...take.map((event) =>
                window.setTimeout(() => apply(event), event.time),
            ),
            window.setTimeout(stopPlayback, duration + 600),
        );
    }

    function stopPlayback(): void {
        if (timers.current.length === 0) {
            return;
        }

        clearTimers();
        target.setSustain(false);
        target.allNotesOff();
        setElapsed(take.length === 0 ? 0 : take[take.length - 1].time);
        setState('idle');
    }

    function clear(): void {
        stopPlayback();
        setTake([]);
        setElapsed(0);
    }

    return {
        state,
        take,
        elapsed,
        capture,
        startRecording,
        stopRecording,
        play,
        stopPlayback,
        clear,
    };
}
