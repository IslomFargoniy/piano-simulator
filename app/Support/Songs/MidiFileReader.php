<?php

namespace App\Support\Songs;

use InvalidArgumentException;

/**
 * Reads the notes out of a Standard MIDI File.
 *
 * Timing follows the file's tempo changes. With several tracks the first one
 * that has notes becomes the right hand and the rest the left; a single track
 * is split at middle C. Percussion and notes outside the piano are dropped.
 */
final class MidiFileReader
{
    private const int DEFAULT_TEMPO = 500_000;

    private const int PERCUSSION_CHANNEL = 9;

    private const int MIDDLE_C = 60;

    private const int LOWEST_KEY = 21;

    private const int HIGHEST_KEY = 108;

    private int $offset = 0;

    private function __construct(private readonly string $bytes) {}

    /**
     * @return array{bpm: int, notes: list<array{midi: int, start: int, duration: int, hand: string}>}
     */
    public static function read(string $bytes): array
    {
        return (new self($bytes))->parse();
    }

    /**
     * @return array{bpm: int, notes: list<array{midi: int, start: int, duration: int, hand: string}>}
     */
    private function parse(): array
    {
        if ($this->take(4) !== 'MThd') {
            throw new InvalidArgumentException('Not a MIDI file.');
        }

        $headerLength = $this->uint(4);
        $this->uint(2);
        $trackCount = $this->uint(2);
        $division = $this->uint(2);
        $this->offset += $headerLength - 6;

        if ($division & 0x8000) {
            throw new InvalidArgumentException('SMPTE-timed MIDI files are not supported.');
        }

        /** @var list<array{tick: int, tempo: int}> $tempos */
        $tempos = [];
        /** @var list<list<array{midi: int, on: int, off: int}>> $tracks */
        $tracks = [];

        for ($track = 0; $track < $trackCount && $this->offset < strlen($this->bytes); $track++) {
            $chunk = $this->take(4);
            $length = $this->uint(4);

            if ($chunk !== 'MTrk') {
                $this->offset += $length;

                continue;
            }

            $notes = $this->readTrack($this->offset + $length, $tempos);

            if ($notes !== []) {
                $tracks[] = $notes;
            }
        }

        usort($tempos, fn (array $a, array $b): int => $a['tick'] <=> $b['tick']);

        $notes = [];

        foreach ($tracks as $index => $trackNotes) {
            foreach ($trackNotes as $note) {
                $start = $this->milliseconds($note['on'], $tempos, $division);

                $notes[] = [
                    'midi' => $note['midi'],
                    'start' => $start,
                    'duration' => max(1, $this->milliseconds($note['off'], $tempos, $division) - $start),
                    'hand' => match (true) {
                        count($tracks) === 1 => $note['midi'] < self::MIDDLE_C ? 'left' : 'right',
                        default => $index === 0 ? 'right' : 'left',
                    },
                ];
            }
        }

        return [
            'bpm' => (int) round(60_000_000 / ($tempos[0]['tempo'] ?? self::DEFAULT_TEMPO)),
            'notes' => MelodyNotation::merge($notes),
        ];
    }

    /**
     * @param  list<array{tick: int, tempo: int}>  $tempos
     * @return list<array{midi: int, on: int, off: int}>
     */
    private function readTrack(int $end, array &$tempos): array
    {
        $tick = 0;
        $status = 0;
        $open = [];
        $notes = [];

        while ($this->offset < $end) {
            $tick += $this->variableLength();
            $byte = ord($this->bytes[$this->offset]);

            if ($byte === 0xFF) {
                $this->offset++;
                $type = $this->uint(1);
                $data = $this->take($this->variableLength());

                if ($type === 0x51 && strlen($data) === 3) {
                    $tempos[] = ['tick' => $tick, 'tempo' => (ord($data[0]) << 16) | (ord($data[1]) << 8) | ord($data[2])];
                }

                continue;
            }

            if ($byte === 0xF0 || $byte === 0xF7) {
                $this->offset++;
                $this->offset += $this->variableLength();

                continue;
            }

            if ($byte & 0x80) {
                $status = $byte;
                $this->offset++;
            }

            $command = $status & 0xF0;
            $channel = $status & 0x0F;
            $first = $this->uint(1);
            $second = in_array($command, [0xC0, 0xD0], true) ? 0 : $this->uint(1);
            $key = "{$channel}:{$first}";

            $isNoteOn = $command === 0x90 && $second > 0;
            $isNoteOff = $command === 0x80 || ($command === 0x90 && $second === 0);

            if (($isNoteOn || $isNoteOff) && isset($open[$key])) {
                $notes[] = ['midi' => $first, 'on' => $open[$key], 'off' => $tick];
                unset($open[$key]);
            }

            $isPianoKey = $first >= self::LOWEST_KEY && $first <= self::HIGHEST_KEY;

            if ($isNoteOn && $isPianoKey && $channel !== self::PERCUSSION_CHANNEL) {
                $open[$key] = $tick;
            }
        }

        $this->offset = $end;

        return $notes;
    }

    /**
     * @param  list<array{tick: int, tempo: int}>  $tempos
     */
    private function milliseconds(int $tick, array $tempos, int $division): int
    {
        $microseconds = 0;
        $lastTick = 0;
        $tempo = self::DEFAULT_TEMPO;

        foreach ($tempos as $change) {
            if ($change['tick'] >= $tick) {
                break;
            }

            $microseconds += ($change['tick'] - $lastTick) * $tempo / $division;
            $lastTick = $change['tick'];
            $tempo = $change['tempo'];
        }

        return (int) round(($microseconds + ($tick - $lastTick) * $tempo / $division) / 1000);
    }

    private function take(int $length): string
    {
        if ($this->offset + $length > strlen($this->bytes)) {
            throw new InvalidArgumentException('The MIDI file is truncated.');
        }

        $data = substr($this->bytes, $this->offset, $length);
        $this->offset += $length;

        return $data;
    }

    private function uint(int $length): int
    {
        $value = 0;

        foreach (str_split($this->take($length)) as $byte) {
            $value = ($value << 8) | ord($byte);
        }

        return $value;
    }

    private function variableLength(): int
    {
        $value = 0;

        do {
            $byte = $this->uint(1);
            $value = ($value << 7) | ($byte & 0x7F);
        } while ($byte & 0x80);

        return $value;
    }
}
