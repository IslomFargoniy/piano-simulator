export const MIDI_MIN = 21; // A0
export const MIDI_MAX = 108; // C8
export const MIDDLE_C = 60;

const NOTE_NAMES = [
    'C',
    'C#',
    'D',
    'D#',
    'E',
    'F',
    'F#',
    'G',
    'G#',
    'A',
    'A#',
    'B',
];

const BLACK_PITCH_CLASSES = new Set([1, 3, 6, 8, 10]);

export function isBlackKey(midi: number): boolean {
    return BLACK_PITCH_CLASSES.has(midi % 12);
}

export function noteName(midi: number): string {
    return `${NOTE_NAMES[midi % 12]}${Math.floor(midi / 12) - 1}`;
}

export function isPlayable(midi: number): boolean {
    return Number.isInteger(midi) && midi >= MIDI_MIN && midi <= MIDI_MAX;
}

/** Every white key of an 88-key piano, lowest first (52 keys). */
export const WHITE_KEYS: readonly number[] = Array.from(
    { length: MIDI_MAX - MIDI_MIN + 1 },
    (_, index) => MIDI_MIN + index,
).filter((midi) => !isBlackKey(midi));

export const MIDDLE_C_WHITE_INDEX = WHITE_KEYS.indexOf(MIDDLE_C);
