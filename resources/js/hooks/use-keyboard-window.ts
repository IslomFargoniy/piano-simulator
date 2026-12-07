import { useCallback, useState } from 'react';
import {
    MIDDLE_C_WHITE_INDEX,
    WHITE_KEYS,
    isBlackKey,
} from '@/lib/piano/notes';

const TARGET_KEY_WIDTH = 48;
const MIN_WHITE_KEYS = 8;
const WHITE_KEYS_PER_OCTAVE = 7;

function clamp(value: number, min: number, max: number): number {
    return Math.min(max, Math.max(min, value));
}

function whiteIndexAtOrBelow(midi: number): number {
    const white = isBlackKey(midi) ? midi - 1 : midi;

    return clamp(WHITE_KEYS.indexOf(white), 0, WHITE_KEYS.length - 1);
}

type Options = {
    /** Keep this MIDI range on screen when it fits (used by song mode). */
    fit?: { low: number; high: number };
};

/**
 * Decides which slice of the 88 keys is on screen: as many white keys as fit
 * the container at a playable width, movable one octave at a time.
 */
export function useKeyboardWindow({ fit }: Options = {}) {
    const [width, setWidth] = useState(0);
    const [chosenFirst, setChosenFirst] = useState<number | null>(null);

    const containerRef = useCallback((node: HTMLElement | null) => {
        if (!node) {
            return;
        }

        const observer = new ResizeObserver(([entry]) => {
            setWidth(entry.contentRect.width);
        });
        observer.observe(node);

        return () => observer.disconnect();
    }, []);

    let whiteCount =
        width === 0
            ? 15
            : clamp(
                  Math.round(width / TARGET_KEY_WIDTH),
                  MIN_WHITE_KEYS,
                  WHITE_KEYS.length,
              );
    let defaultFirst =
        MIDDLE_C_WHITE_INDEX -
        WHITE_KEYS_PER_OCTAVE *
            Math.floor(Math.floor(whiteCount / WHITE_KEYS_PER_OCTAVE) / 2);

    if (fit) {
        const low = whiteIndexAtOrBelow(fit.low);
        const high = whiteIndexAtOrBelow(fit.high + 1);
        const needed = high - low + 1;

        if (needed <= whiteCount) {
            // The song fits: centre it, and on wide screens trim spare keys.
            whiteCount = Math.max(
                needed + 2,
                Math.min(whiteCount, needed + WHITE_KEYS_PER_OCTAVE),
                MIN_WHITE_KEYS,
            );
            whiteCount = Math.min(whiteCount, WHITE_KEYS.length);
            defaultFirst = low - Math.floor((whiteCount - needed) / 2);
        } else {
            defaultFirst = low;
        }
    }

    const maxFirst = WHITE_KEYS.length - whiteCount;
    const firstWhite = clamp(chosenFirst ?? defaultFirst, 0, maxFirst);

    function shiftOctave(direction: 1 | -1): void {
        setChosenFirst(
            clamp(firstWhite + direction * WHITE_KEYS_PER_OCTAVE, 0, maxFirst),
        );
    }

    function showNote(midi: number): void {
        const index = whiteIndexAtOrBelow(midi);

        if (index < firstWhite || index >= firstWhite + whiteCount) {
            setChosenFirst(
                clamp(index - Math.floor(whiteCount / 2), 0, maxFirst),
            );
        }
    }

    const lowestMidi = WHITE_KEYS[firstWhite];
    const highestMidi = WHITE_KEYS[firstWhite + whiteCount - 1];
    const firstC =
        WHITE_KEYS.slice(firstWhite, firstWhite + whiteCount).find(
            (midi) => midi % 12 === 0,
        ) ?? lowestMidi;

    return {
        containerRef,
        firstWhite,
        whiteCount,
        lowestMidi,
        highestMidi,
        /** The lowest C on screen: where the computer keyboard starts. */
        firstC,
        canShiftDown: firstWhite > 0,
        canShiftUp: firstWhite < maxFirst,
        shiftOctave,
        showNote,
    };
}
