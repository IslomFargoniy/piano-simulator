<?php

namespace App\Support\Songs;

use InvalidArgumentException;

/**
 * A compact way to write melodies by hand.
 *
 * Tokens are separated by spaces: `C4` is a one-beat note, `G4:2` lasts two
 * beats, `C3+E3+G3:4` is a chord, `r:0.5` is a rest. Bar lines (`|`) are
 * ignored and exist only for the reader.
 */
final class MelodyNotation
{
    /**
     * The share of a note's length it actually sounds, so repeated notes
     * are heard as separate strikes.
     */
    private const float ARTICULATION = 0.92;

    private const array SEMITONES = ['C' => 0, 'D' => 2, 'E' => 4, 'F' => 5, 'G' => 7, 'A' => 9, 'B' => 11];

    /**
     * @return list<array{midi: int, start: int, duration: int, hand: string}>
     */
    public static function parse(string $notation, int $bpm, string $hand): array
    {
        $beatMilliseconds = 60_000 / $bpm;
        $beat = 0.0;
        $notes = [];

        foreach (preg_split('/\s+/', trim($notation), flags: PREG_SPLIT_NO_EMPTY) ?: [] as $token) {
            if ($token === '|') {
                continue;
            }

            [$pitches, $beats] = array_pad(explode(':', $token, 2), 2, '1');

            if (! is_numeric($beats) || (float) $beats <= 0) {
                throw new InvalidArgumentException("Invalid length in melody token [{$token}].");
            }

            if ($pitches !== 'r') {
                foreach (explode('+', $pitches) as $pitch) {
                    $notes[] = [
                        'midi' => self::midiNumber($pitch),
                        'start' => (int) round($beat * $beatMilliseconds),
                        'duration' => (int) round((float) $beats * $beatMilliseconds * self::ARTICULATION),
                        'hand' => $hand,
                    ];
                }
            }

            $beat += (float) $beats;
        }

        return $notes;
    }

    /**
     * Merge the hands into one list ordered by time, then pitch.
     *
     * @param  list<array{midi: int, start: int, duration: int, hand: string}>  ...$parts
     * @return list<array{midi: int, start: int, duration: int, hand: string}>
     */
    public static function merge(array ...$parts): array
    {
        $notes = array_merge(...$parts);

        usort($notes, fn (array $a, array $b): int => [$a['start'], $a['midi']] <=> [$b['start'], $b['midi']]);

        return $notes;
    }

    /**
     * The moment the last note ends.
     *
     * @param  list<array{midi: int, start: int, duration: int, hand: string}>  $notes
     */
    public static function duration(array $notes): int
    {
        return (int) max([0, ...array_map(fn (array $note): int => $note['start'] + $note['duration'], $notes)]);
    }

    private static function midiNumber(string $pitch): int
    {
        if (! preg_match('/^([A-G])([#b]?)(-?\d)$/', $pitch, $matches)) {
            throw new InvalidArgumentException("Invalid pitch [{$pitch}] in melody.");
        }

        $accidental = match ($matches[2]) {
            '#' => 1,
            'b' => -1,
            default => 0,
        };

        return 12 * ((int) $matches[3] + 1) + self::SEMITONES[$matches[1]] + $accidental;
    }
}
