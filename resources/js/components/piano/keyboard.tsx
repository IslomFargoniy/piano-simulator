import { useRef } from 'react';
import type { PointerEvent } from 'react';
import { WHITE_KEYS, isBlackKey, noteName } from '@/lib/piano/notes';
import { cn } from '@/lib/utils';

const BLACK_KEY_WIDTH_RATIO = 0.62;
const MIN_VELOCITY = 0.45;

type KeyboardProps = {
    firstWhite: number;
    whiteCount: number;
    activeNotes: ReadonlySet<number>;
    /** Notes the player should press next (song mode). */
    targetNotes?: ReadonlySet<number>;
    /** Computer-keyboard letter printed on a key, by MIDI note. */
    hints?: ReadonlyMap<number, string>;
    showNoteNames: boolean;
    onNoteOn: (midi: number, velocity: number) => void;
    onNoteOff: (midi: number) => void;
    className?: string;
};

type Hit = { midi: number; velocity: number };

export default function Keyboard({
    firstWhite,
    whiteCount,
    activeNotes,
    targetNotes,
    hints,
    showNoteNames,
    onNoteOn,
    onNoteOff,
    className,
}: KeyboardProps) {
    /** Which note each finger (pointer) is holding right now. */
    const pointers = useRef(new Map<number, number>());

    const whites = WHITE_KEYS.slice(firstWhite, firstWhite + whiteCount);
    const blacks = whites.flatMap((midi, index) =>
        index < whites.length - 1 && isBlackKey(midi + 1)
            ? [{ midi: midi + 1, index }]
            : [],
    );
    const whiteWidth = 100 / whites.length;

    function hitTest(event: PointerEvent<HTMLDivElement>): Hit | null {
        const key = document
            .elementFromPoint(event.clientX, event.clientY)
            ?.closest<HTMLElement>('[data-midi]');

        if (!key || !event.currentTarget.contains(key)) {
            return null;
        }

        const rect = key.getBoundingClientRect();
        const depth = (event.clientY - rect.top) / rect.height;

        return {
            midi: Number(key.dataset.midi),
            // Pressing nearer the front edge of a key plays louder.
            velocity:
                MIN_VELOCITY +
                (1 - MIN_VELOCITY) * Math.min(1, Math.max(0, depth)),
        };
    }

    function release(pointerId: number): void {
        const midi = pointers.current.get(pointerId);

        if (midi === undefined) {
            return;
        }

        pointers.current.delete(pointerId);

        const heldByAnotherFinger = [...pointers.current.values()].includes(
            midi,
        );

        if (!heldByAnotherFinger) {
            onNoteOff(midi);
        }
    }

    function handlePointerDown(event: PointerEvent<HTMLDivElement>): void {
        if (event.pointerType === 'mouse' && event.button !== 0) {
            return;
        }

        const hit = hitTest(event);

        if (!hit) {
            return;
        }

        event.preventDefault();

        try {
            // Keeps move/up events coming when the finger leaves the keys.
            event.currentTarget.setPointerCapture(event.pointerId);
        } catch {
            // The pointer is already gone; the note must still sound.
        }

        pointers.current.set(event.pointerId, hit.midi);
        onNoteOn(hit.midi, hit.velocity);
    }

    function handlePointerMove(event: PointerEvent<HTMLDivElement>): void {
        const current = pointers.current.get(event.pointerId);

        if (current === undefined) {
            return;
        }

        const hit = hitTest(event);

        if (!hit || hit.midi === current) {
            return;
        }

        // Sliding onto a neighbouring key: glissando.
        release(event.pointerId);
        pointers.current.set(event.pointerId, hit.midi);
        onNoteOn(hit.midi, hit.velocity);
    }

    function handlePointerEnd(event: PointerEvent<HTMLDivElement>): void {
        release(event.pointerId);
    }

    return (
        <div
            role="group"
            aria-label="Pianino klaviaturasi"
            className={cn(
                'relative flex touch-none overflow-hidden rounded-b-lg bg-neutral-950 select-none [-webkit-touch-callout:none]',
                className,
            )}
            onPointerDown={handlePointerDown}
            onPointerMove={handlePointerMove}
            onPointerUp={handlePointerEnd}
            onPointerCancel={handlePointerEnd}
            onLostPointerCapture={handlePointerEnd}
            onContextMenu={(event) => event.preventDefault()}
        >
            {whites.map((midi) => {
                const isC = midi % 12 === 0;
                const hint = hints?.get(midi);

                return (
                    <div
                        key={midi}
                        data-midi={midi}
                        className={cn(
                            'relative flex flex-1 flex-col items-center justify-end gap-1 rounded-b-md border-x border-b border-neutral-400 bg-linear-to-b from-neutral-50 to-white pb-2 shadow-[inset_0_-6px_0_rgba(0,0,0,0.08)] transition-[background-color,box-shadow] duration-75',
                            targetNotes?.has(midi) &&
                                'from-emerald-200 to-emerald-300',
                            activeNotes.has(midi) &&
                                'from-sky-200 to-sky-300 shadow-[inset_0_-2px_0_rgba(0,0,0,0.12)]',
                        )}
                    >
                        {hint && (
                            <span className="hidden rounded border border-neutral-300 px-1 text-[10px] leading-4 font-medium text-neutral-500 pointer-fine:block">
                                {hint}
                            </span>
                        )}
                        {(showNoteNames || isC) && (
                            <span
                                className={cn(
                                    'text-[10px] leading-none text-neutral-400',
                                    isC && 'font-semibold text-neutral-600',
                                )}
                            >
                                {isC
                                    ? noteName(midi)
                                    : noteName(midi).slice(0, -1)}
                            </span>
                        )}
                    </div>
                );
            })}
            {blacks.map(({ midi, index }) => {
                const hint = hints?.get(midi);

                return (
                    <div
                        key={midi}
                        data-midi={midi}
                        style={{
                            left: `${(index + 1) * whiteWidth}%`,
                            width: `${whiteWidth * BLACK_KEY_WIDTH_RATIO}%`,
                        }}
                        className={cn(
                            'absolute top-0 z-10 flex h-[62%] -translate-x-1/2 flex-col items-center justify-end gap-1 rounded-b-md border border-t-0 border-black bg-linear-to-b from-neutral-700 to-neutral-900 pb-1.5 shadow-[inset_0_-5px_0_rgba(255,255,255,0.12),0_3px_4px_rgba(0,0,0,0.5)] transition-[background-color,box-shadow] duration-75',
                            targetNotes?.has(midi) &&
                                'from-emerald-500 to-emerald-700',
                            activeNotes.has(midi) &&
                                'from-sky-500 to-sky-700 shadow-[inset_0_-2px_0_rgba(255,255,255,0.12)]',
                        )}
                    >
                        {hint && (
                            <span className="hidden text-[10px] leading-none font-medium text-neutral-300 pointer-fine:block">
                                {hint}
                            </span>
                        )}
                        {showNoteNames && (
                            <span className="text-[8px] leading-none text-neutral-400">
                                {noteName(midi).slice(0, -1)}
                            </span>
                        )}
                    </div>
                );
            })}
        </div>
    );
}
