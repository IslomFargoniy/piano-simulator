import type { RecordedEvent } from '@/hooks/use-recorder';

const TICKS_PER_QUARTER = 480;
const MICROSECONDS_PER_QUARTER = 500_000; // 120 BPM
const TICKS_PER_MILLISECOND =
    (TICKS_PER_QUARTER * 1000) / MICROSECONDS_PER_QUARTER;

function variableLength(value: number): number[] {
    const bytes = [value & 0x7f];
    let rest = value >> 7;

    while (rest > 0) {
        bytes.unshift((rest & 0x7f) | 0x80);
        rest >>= 7;
    }

    return bytes;
}

function uint32(value: number): number[] {
    return [
        (value >>> 24) & 0xff,
        (value >>> 16) & 0xff,
        (value >>> 8) & 0xff,
        value & 0xff,
    ];
}

function channelMessage(event: RecordedEvent): number[] {
    switch (event.kind) {
        case 'on':
            return [
                0x90,
                event.midi,
                Math.max(1, Math.round(event.velocity * 127)),
            ];
        case 'off':
            return [0x80, event.midi, 0];
        case 'pedal':
            return [0xb0, 64, event.down ? 127 : 0];
    }
}

/** Encodes a recording as a single-track Standard MIDI File. */
export function encodeMidiFile(events: readonly RecordedEvent[]): Uint8Array {
    const track: number[] = [
        0x00,
        0xff,
        0x51,
        0x03,
        ...uint32(MICROSECONDS_PER_QUARTER).slice(1),
    ];
    let previousTick = 0;

    for (const event of events) {
        const tick = Math.round(event.time * TICKS_PER_MILLISECOND);
        track.push(
            ...variableLength(tick - previousTick),
            ...channelMessage(event),
        );
        previousTick = tick;
    }

    track.push(0x00, 0xff, 0x2f, 0x00);

    return new Uint8Array([
        0x4d,
        0x54,
        0x68,
        0x64, // "MThd"
        ...uint32(6),
        0x00,
        0x00, // format 0
        0x00,
        0x01, // one track
        (TICKS_PER_QUARTER >> 8) & 0xff,
        TICKS_PER_QUARTER & 0xff,
        0x4d,
        0x54,
        0x72,
        0x6b, // "MTrk"
        ...uint32(track.length),
        ...track,
    ]);
}

export function downloadMidiFile(
    events: readonly RecordedEvent[],
    fileName: string,
): void {
    const url = URL.createObjectURL(
        new Blob([encodeMidiFile(events) as BlobPart], { type: 'audio/midi' }),
    );
    const link = document.createElement('a');
    link.href = url;
    link.download = fileName;
    link.click();
    URL.revokeObjectURL(url);
}
