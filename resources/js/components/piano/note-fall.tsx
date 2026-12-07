import { useEffect, useEffectEvent, useRef } from 'react';
import { NOTE_AUTO, NOTE_HIT, NOTE_MISSED } from '@/hooks/use-song-session';
import type { SessionFrame } from '@/hooks/use-song-session';
import { WHITE_KEYS, isBlackKey } from '@/lib/piano/notes';
import { cn } from '@/lib/utils';
import type { SongNote } from '@/types';

/** How much of the song is visible above the keyboard, in song time. */
const VISIBLE_MS = 2600;
const BLACK_KEY_WIDTH_RATIO = 0.62;
const MIN_NOTE_HEIGHT = 8;

const COLORS = {
    right: '#38bdf8',
    left: '#c084fc',
    hit: '#34d399',
    missed: '#f87171',
};

type NoteFallProps = {
    notes: readonly SongNote[];
    duration: number;
    /** Must match the keyboard below so notes land on their keys. */
    firstWhite: number;
    whiteCount: number;
    getFrame: () => SessionFrame;
    className?: string;
};

/** Horizontal position of a key, as fractions of the keyboard width. */
function lane(
    midi: number,
    firstWhite: number,
    whiteCount: number,
): { x: number; width: number } | null {
    const black = isBlackKey(midi);
    const whiteIndex = WHITE_KEYS.indexOf(black ? midi - 1 : midi) - firstWhite;
    const width = (black ? BLACK_KEY_WIDTH_RATIO : 1) / whiteCount;
    const x = black
        ? (whiteIndex + 1) / whiteCount - width / 2
        : whiteIndex / whiteCount;

    return x + width <= 0 || x >= 1 ? null : { x, width };
}

/** The falling-notes view: each note is a bar that reaches its key on time. */
export default function NoteFall({
    notes,
    duration,
    firstWhite,
    whiteCount,
    getFrame,
    className,
}: NoteFallProps) {
    const canvasRef = useRef<HTMLCanvasElement>(null);

    const draw = useEffectEvent(() => {
        const canvas = canvasRef.current;
        const context = canvas?.getContext('2d');

        if (!canvas || !context) {
            return;
        }

        const ratio = window.devicePixelRatio || 1;
        const width = canvas.clientWidth;
        const height = canvas.clientHeight;

        if (
            canvas.width !== Math.round(width * ratio) ||
            canvas.height !== Math.round(height * ratio)
        ) {
            canvas.width = Math.round(width * ratio);
            canvas.height = Math.round(height * ratio);
        }

        const { time, states } = getFrame();
        const pixelsPerMs = height / VISIBLE_MS;

        context.setTransform(ratio, 0, 0, ratio, 0, 0);
        context.clearRect(0, 0, width, height);

        for (let index = 0; index <= whiteCount; index++) {
            const isOctaveStart = WHITE_KEYS[firstWhite + index] % 12 === 0;

            context.fillStyle = isOctaveStart
                ? 'rgba(255, 255, 255, 0.12)'
                : 'rgba(255, 255, 255, 0.04)';
            context.fillRect((index / whiteCount) * width, 0, 1, height);
        }

        // White-key notes first, so the narrower black-key notes stay on top.
        for (const drawBlack of [false, true]) {
            notes.forEach((note, index) => {
                if (isBlackKey(note.midi) !== drawBlack) {
                    return;
                }

                const bottom = height - (note.start - time) * pixelsPerMs;
                const top = bottom - note.duration * pixelsPerMs;
                const position = lane(note.midi, firstWhite, whiteCount);

                if (!position || bottom < 0 || top > height) {
                    return;
                }

                const state = states?.[index];

                context.globalAlpha = state === NOTE_AUTO ? 0.45 : 1;
                context.fillStyle =
                    state === NOTE_HIT
                        ? COLORS.hit
                        : state === NOTE_MISSED
                          ? COLORS.missed
                          : COLORS[note.hand];
                context.beginPath();
                context.roundRect(
                    position.x * width + 1,
                    Math.min(top, bottom - MIN_NOTE_HEIGHT),
                    position.width * width - 2,
                    Math.max(bottom - top, MIN_NOTE_HEIGHT),
                    4,
                );
                context.fill();
            });
        }

        context.globalAlpha = 1;
        context.fillStyle = 'rgba(255, 255, 255, 0.1)';
        context.fillRect(0, 0, width, 3);
        context.fillStyle = COLORS.right;
        context.fillRect(
            0,
            0,
            width * Math.min(1, Math.max(0, time / duration)),
            3,
        );
    });

    useEffect(() => {
        let frame = requestAnimationFrame(function loop() {
            draw();
            frame = requestAnimationFrame(loop);
        });

        return () => cancelAnimationFrame(frame);
    }, []);

    return (
        <canvas
            ref={canvasRef}
            aria-hidden
            className={cn('block size-full', className)}
        />
    );
}
