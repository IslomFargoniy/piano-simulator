import { useEffect, useEffectEvent, useRef, useState } from 'react';
import type { Hand, SongNote } from '@/types';

/**
 * listen — the app plays the song.
 * wait   — the song stops at every note until the player presses it.
 * rhythm — the song keeps going; notes must be hit on time.
 */
export type PracticeMode = 'listen' | 'wait' | 'rhythm';
export type PracticeHand = 'both' | Hand;
export type SessionStatus = 'idle' | 'running' | 'finished';

export const NOTE_PENDING = 0;
export const NOTE_HIT = 1;
export const NOTE_MISSED = 2;
export const NOTE_AUTO = 3;

export type SessionResult = {
    score: number;
    hits: number;
    wrong: number;
    missed: number;
    total: number;
};

export type SessionFrame = {
    /** Song time in milliseconds; negative during the lead-in. */
    time: number;
    /** One NOTE_* state per song note, or null before the first run. */
    states: Uint8Array | null;
};

export const LEAD_IN_MS = 2000;
const TAIL_MS = 600;
const CHORD_TOLERANCE_MS = 40;
const HIT_WINDOW_MS = 260;
const TARGET_LEAD_MS = 60;
const AUTO_VELOCITY = 0.7;
const MAX_FRAME_MS = 100;
const NO_TARGETS: ReadonlySet<number> = new Set();

type Run = {
    time: number;
    lastFrame: number | null;
    endTime: number;
    /** Index of the first note the song has not reached yet. */
    next: number;
    /** Rhythm mode: index of the first note that can still be hit. */
    missCursor: number;
    /** 1 for notes the player must press, 0 for notes the app plays. */
    player: Uint8Array;
    states: Uint8Array;
    /** Wait mode: notes the song is stopped on. */
    waiting: Set<number>;
    /** Notes the app is holding down, with the song time to release them. */
    sounding: { midi: number; end: number }[];
    targetsKey: string;
    hits: number;
    wrong: number;
    missed: number;
};

type Options = {
    notes: readonly SongNote[];
    mode: PracticeMode;
    hand: PracticeHand;
    /** Playback rate: 1 is the song's own tempo. */
    speed: number;
    piano: {
        noteOn: (midi: number, velocity: number) => void;
        noteOff: (midi: number) => void;
    };
    onFinish?: (result: SessionResult | null) => void;
};

/** Runs one practice session over a song, frame by frame. */
export function useSongSession({
    notes,
    mode,
    hand,
    speed,
    piano,
    onFinish,
}: Options) {
    const [status, setStatus] = useState<SessionStatus>('idle');
    const [targets, setTargets] = useState(NO_TARGETS);
    const [result, setResult] = useState<SessionResult | null>(null);
    const run = useRef<Run | null>(null);

    function releaseSounding(current: Run): void {
        for (const { midi } of current.sounding) {
            piano.noteOff(midi);
        }

        current.sounding = [];
    }

    function autoPlay(current: Run, index: number): void {
        const note = notes[index];

        piano.noteOn(note.midi, AUTO_VELOCITY);
        current.sounding.push({
            midi: note.midi,
            end: note.start + note.duration,
        });
        current.states[index] = NOTE_AUTO;
    }

    function currentTargets(current: Run): number[] {
        if (mode === 'wait') {
            return [...current.waiting].map((index) => notes[index].midi);
        }

        const due: number[] = [];

        for (
            let index = current.missCursor;
            index < notes.length &&
            notes[index].start <= current.time + TARGET_LEAD_MS;
            index++
        ) {
            if (
                current.player[index] === 1 &&
                current.states[index] === NOTE_PENDING
            ) {
                due.push(notes[index].midi);
            }
        }

        return due;
    }

    function finish(current: Run): void {
        releaseSounding(current);

        const total = current.player.reduce((sum, flag) => sum + flag, 0);
        let finalResult: SessionResult | null = null;

        if (total > 0) {
            const earned = mode === 'wait' ? total : current.hits;

            finalResult = {
                score: Math.round((100 * earned) / (total + current.wrong)),
                hits: current.hits,
                wrong: current.wrong,
                missed: current.missed,
                total,
            };
        }

        setResult(finalResult);
        setTargets(NO_TARGETS);
        setStatus('finished');
        onFinish?.(finalResult);
    }

    const tick = useEffectEvent((now: number) => {
        const current = run.current;

        if (!current) {
            return;
        }

        const delta =
            current.lastFrame === null
                ? 0
                : Math.min(now - current.lastFrame, MAX_FRAME_MS);
        current.lastFrame = now;

        if (current.waiting.size === 0) {
            current.time += delta * speed;
        }

        current.sounding = current.sounding.filter(({ midi, end }) => {
            if (end > current.time) {
                return true;
            }

            piano.noteOff(midi);

            return false;
        });

        while (
            current.waiting.size === 0 &&
            current.next < notes.length &&
            notes[current.next].start <= current.time
        ) {
            const index = current.next;
            current.next += 1;

            if (current.player[index] === 0) {
                autoPlay(current, index);

                continue;
            }

            if (mode !== 'wait') {
                continue;
            }

            // Stop the song on this note and on the rest of its chord.
            const chordEnd = notes[index].start + CHORD_TOLERANCE_MS;
            current.waiting.add(index);

            while (
                current.next < notes.length &&
                notes[current.next].start <= chordEnd
            ) {
                if (current.player[current.next] === 1) {
                    current.waiting.add(current.next);
                } else {
                    autoPlay(current, current.next);
                }

                current.next += 1;
            }

            current.time = notes[index].start;
        }

        if (mode === 'rhythm') {
            while (
                current.missCursor < notes.length &&
                notes[current.missCursor].start < current.time - HIT_WINDOW_MS
            ) {
                if (
                    current.player[current.missCursor] === 1 &&
                    current.states[current.missCursor] === NOTE_PENDING
                ) {
                    current.states[current.missCursor] = NOTE_MISSED;
                    current.missed += 1;
                }

                current.missCursor += 1;
            }
        }

        const due = mode === 'listen' ? [] : currentTargets(current);
        const targetsKey = due.join(',');

        if (targetsKey !== current.targetsKey) {
            current.targetsKey = targetsKey;
            setTargets(due.length === 0 ? NO_TARGETS : new Set(due));
        }

        if (
            current.next >= notes.length &&
            current.waiting.size === 0 &&
            current.time > current.endTime + TAIL_MS
        ) {
            finish(current);
        }
    });

    useEffect(() => {
        if (status !== 'running') {
            return;
        }

        let frame = requestAnimationFrame(function loop(now) {
            tick(now);
            frame = requestAnimationFrame(loop);
        });

        return () => cancelAnimationFrame(frame);
    }, [status]);

    function start(): void {
        if (run.current) {
            releaseSounding(run.current);
        }

        run.current = {
            time: -LEAD_IN_MS,
            lastFrame: null,
            endTime: notes.reduce(
                (end, note) => Math.max(end, note.start + note.duration),
                0,
            ),
            next: 0,
            missCursor: 0,
            player: Uint8Array.from(notes, (note) =>
                mode !== 'listen' && (hand === 'both' || note.hand === hand)
                    ? 1
                    : 0,
            ),
            states: new Uint8Array(notes.length),
            waiting: new Set(),
            sounding: [],
            targetsKey: '',
            hits: 0,
            wrong: 0,
            missed: 0,
        };
        setResult(null);
        setTargets(NO_TARGETS);
        setStatus('running');
    }

    function stop(): void {
        if (run.current) {
            releaseSounding(run.current);
        }

        run.current = null;
        setResult(null);
        setTargets(NO_TARGETS);
        setStatus('idle');
    }

    /** Tell the session the player pressed a key. */
    function notePlayed(midi: number): void {
        const current = run.current;

        if (!current || status !== 'running' || mode === 'listen') {
            return;
        }

        if (mode === 'wait') {
            if (current.waiting.size === 0) {
                return;
            }

            const match = [...current.waiting].find(
                (index) => notes[index].midi === midi,
            );

            if (match === undefined) {
                current.wrong += 1;

                return;
            }

            current.states[match] = NOTE_HIT;
            current.hits += 1;
            current.waiting.delete(match);

            return;
        }

        for (
            let index = current.missCursor;
            index < notes.length &&
            notes[index].start <= current.time + HIT_WINDOW_MS;
            index++
        ) {
            if (
                current.player[index] === 1 &&
                current.states[index] === NOTE_PENDING &&
                notes[index].midi === midi
            ) {
                current.states[index] = NOTE_HIT;
                current.hits += 1;

                return;
            }
        }

        current.wrong += 1;
    }

    /** What to draw right now; safe to call every animation frame. */
    function getFrame(): SessionFrame {
        return {
            time: run.current?.time ?? -LEAD_IN_MS,
            states: run.current?.states ?? null,
        };
    }

    return { status, targets, result, start, stop, notePlayed, getFrame };
}
