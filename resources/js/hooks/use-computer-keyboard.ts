import { useEffect, useEffectEvent, useRef } from 'react';

/** Physical key → semitones above the lowest C on screen. */
const KEY_OFFSETS: Record<string, number> = {
    KeyA: 0,
    KeyW: 1,
    KeyS: 2,
    KeyE: 3,
    KeyD: 4,
    KeyF: 5,
    KeyT: 6,
    KeyG: 7,
    KeyY: 8,
    KeyH: 9,
    KeyU: 10,
    KeyJ: 11,
    KeyK: 12,
    KeyO: 13,
    KeyL: 14,
    KeyP: 15,
    Semicolon: 16,
    Quote: 17,
};

const KEY_LABELS: Record<string, string> = {
    Semicolon: ';',
    Quote: "'",
};

const KEYBOARD_VELOCITY = 0.75;

/** Which letter plays which note, for the hints printed on the keys. */
export function computerKeyHints(baseMidi: number): Map<number, string> {
    return new Map(
        Object.entries(KEY_OFFSETS).map(([code, offset]) => [
            baseMidi + offset,
            KEY_LABELS[code] ?? code.replace('Key', ''),
        ]),
    );
}

function isTypingTarget(target: EventTarget | null): boolean {
    return (
        target instanceof HTMLElement &&
        (target.isContentEditable ||
            ['INPUT', 'TEXTAREA', 'SELECT'].includes(target.tagName))
    );
}

type Options = {
    enabled: boolean;
    baseMidi: number;
    onNoteOn: (midi: number, velocity: number) => void;
    onNoteOff: (midi: number) => void;
    onShiftOctave: (direction: 1 | -1) => void;
    onSustain: (enabled: boolean) => void;
};

/** Plays the piano from the computer keyboard: two rows of letters, Z/X, Space. */
export function useComputerKeyboard(options: Options): void {
    const pressed = useRef(new Map<string, number>());

    const onKeyDown = useEffectEvent((event: KeyboardEvent) => {
        if (
            !options.enabled ||
            event.repeat ||
            event.ctrlKey ||
            event.metaKey ||
            event.altKey ||
            isTypingTarget(event.target)
        ) {
            return;
        }

        if (event.code === 'Space') {
            event.preventDefault();
            options.onSustain(true);

            return;
        }

        if (event.code === 'KeyZ' || event.code === 'KeyX') {
            options.onShiftOctave(event.code === 'KeyZ' ? -1 : 1);

            return;
        }

        const offset = KEY_OFFSETS[event.code];

        if (offset === undefined || pressed.current.has(event.code)) {
            return;
        }

        const midi = options.baseMidi + offset;
        pressed.current.set(event.code, midi);
        options.onNoteOn(midi, KEYBOARD_VELOCITY);
    });

    const onKeyUp = useEffectEvent((event: KeyboardEvent) => {
        if (event.code === 'Space' && options.enabled) {
            options.onSustain(false);

            return;
        }

        const midi = pressed.current.get(event.code);

        if (midi !== undefined) {
            pressed.current.delete(event.code);
            options.onNoteOff(midi);
        }
    });

    const releaseAll = useEffectEvent(() => {
        for (const midi of pressed.current.values()) {
            options.onNoteOff(midi);
        }

        pressed.current.clear();
    });

    useEffect(() => {
        const down = (event: KeyboardEvent) => onKeyDown(event);
        const up = (event: KeyboardEvent) => onKeyUp(event);
        const blur = () => releaseAll();

        window.addEventListener('keydown', down);
        window.addEventListener('keyup', up);
        window.addEventListener('blur', blur);

        return () => {
            window.removeEventListener('keydown', down);
            window.removeEventListener('keyup', up);
            window.removeEventListener('blur', blur);
        };
    }, []);
}
