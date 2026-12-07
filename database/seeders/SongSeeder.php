<?php

namespace Database\Seeders;

use App\Enums\SongDifficulty;
use App\Models\Song;
use App\Support\Songs\MelodyNotation;
use Illuminate\Database\Seeder;

class SongSeeder extends Seeder
{
    /**
     * Seed the built-in song library. Safe to run again: songs are matched
     * by slug and updated in place.
     */
    public function run(): void
    {
        foreach ($this->songs() as $song) {
            $notes = MelodyNotation::merge(
                MelodyNotation::parse($song['right'], $song['bpm'], 'right'),
                MelodyNotation::parse($song['left'] ?? '', $song['bpm'], 'left'),
            );

            Song::query()->updateOrCreate(
                ['slug' => $song['slug']],
                [
                    'title' => $song['title'],
                    'composer' => $song['composer'],
                    'difficulty' => $song['difficulty'],
                    'bpm' => $song['bpm'],
                    'duration_ms' => MelodyNotation::duration($notes),
                    'notes' => $notes,
                ],
            );
        }
    }

    /**
     * Public-domain melodies, written in MelodyNotation (one beat = a quarter note).
     *
     * @return list<array{slug: string, title: string, composer: string, difficulty: SongDifficulty, bpm: int, right: string, left?: string}>
     */
    private function songs(): array
    {
        return [
            [
                'slug' => 'charaqla-yulduzcha',
                'title' => 'Charaqla, yulduzcha (Twinkle, Twinkle)',
                'composer' => 'Xalq kuyi',
                'difficulty' => SongDifficulty::Easy,
                'bpm' => 100,
                'right' => 'C4 C4 G4 G4 | A4 A4 G4:2 | F4 F4 E4 E4 | D4 D4 C4:2 |
                    G4 G4 F4 F4 | E4 E4 D4:2 | G4 G4 F4 F4 | E4 E4 D4:2 |
                    C4 C4 G4 G4 | A4 A4 G4:2 | F4 F4 E4 E4 | D4 D4 C4:2',
            ],
            [
                'slug' => 'mary-had-a-little-lamb',
                'title' => 'Merining qo‘zichog‘i (Mary Had a Little Lamb)',
                'composer' => 'Xalq kuyi',
                'difficulty' => SongDifficulty::Easy,
                'bpm' => 110,
                'right' => 'E4 D4 C4 D4 | E4 E4 E4:2 | D4 D4 D4:2 | E4 G4 G4:2 |
                    E4 D4 C4 D4 | E4 E4 E4 E4 | D4 D4 E4 D4 | C4:4',
            ],
            [
                'slug' => 'frere-jacques',
                'title' => 'Aka Jak (Frère Jacques)',
                'composer' => 'Fransuz xalq kuyi',
                'difficulty' => SongDifficulty::Easy,
                'bpm' => 110,
                'right' => 'C4 D4 E4 C4 | C4 D4 E4 C4 | E4 F4 G4:2 | E4 F4 G4:2 |
                    G4:0.5 A4:0.5 G4:0.5 F4:0.5 E4 C4 | G4:0.5 A4:0.5 G4:0.5 F4:0.5 E4 C4 |
                    C4 G3 C4:2 | C4 G3 C4:2',
            ],
            [
                'slug' => 'ode-to-joy',
                'title' => 'Shodlik qasidasi (Ode to Joy)',
                'composer' => 'Lyudvig van Betxoven',
                'difficulty' => SongDifficulty::Medium,
                'bpm' => 110,
                'right' => 'E4 E4 F4 G4 | G4 F4 E4 D4 | C4 C4 D4 E4 | E4:1.5 D4:0.5 D4:2 |
                    E4 E4 F4 G4 | G4 F4 E4 D4 | C4 C4 D4 E4 | D4:1.5 C4:0.5 C4:2 |
                    D4 D4 E4 C4 | D4 E4:0.5 F4:0.5 E4 C4 | D4 E4:0.5 F4:0.5 E4 D4 | C4 D4 G3:2 |
                    E4 E4 F4 G4 | G4 F4 E4 D4 | C4 C4 D4 E4 | D4:1.5 C4:0.5 C4:2',
                'left' => 'C3:4 | G2:4 | C3:4 | G2:4 | C3:4 | G2:4 | C3:4 | G2:2 C3:2 |
                    G2:4 | G2:2 C3:2 | G2:4 | C3:2 G2:2 | C3:4 | G2:4 | C3:4 | G2:2 C3:2',
            ],
            [
                'slug' => 'jingle-bells',
                'title' => 'Jingle Bells',
                'composer' => 'Jeyms Pyerpont',
                'difficulty' => SongDifficulty::Medium,
                'bpm' => 120,
                'right' => 'E4 E4 E4:2 | E4 E4 E4:2 | E4 G4 C4:1.5 D4:0.5 | E4:4 |
                    F4 F4 F4:1.5 F4:0.5 | F4 E4 E4 E4:0.5 E4:0.5 | E4 D4 D4 E4 | D4:2 G4:2 |
                    E4 E4 E4:2 | E4 E4 E4:2 | E4 G4 C4:1.5 D4:0.5 | E4:4 |
                    F4 F4 F4:1.5 F4:0.5 | F4 E4 E4 E4:0.5 E4:0.5 | G4 G4 F4 D4 | C4:4',
                'left' => 'C3:4 | C3:4 | C3:4 | C3:4 | F3:4 | C3:4 | G2:4 | G2:4 |
                    C3:4 | C3:4 | C3:4 | C3:4 | F3:4 | C3:4 | G2:4 | C3:4',
            ],
            [
                'slug' => 'happy-birthday',
                'title' => 'Tug‘ilgan kun (Happy Birthday)',
                'composer' => 'Patti va Mildred Hill',
                'difficulty' => SongDifficulty::Medium,
                'bpm' => 100,
                'right' => 'G4:0.75 G4:0.25 | A4 G4 C5 | B4:2 G4:0.75 G4:0.25 | A4 G4 D5 | C5:2 G4:0.75 G4:0.25 |
                    G5 E5 C5 | B4 A4 F5:0.75 F5:0.25 | E5 C5 D5 | C5:3',
            ],
            [
                'slug' => 'fur-elise',
                'title' => 'Elizaga (Für Elise) — boshlanishi',
                'composer' => 'Lyudvig van Betxoven',
                'difficulty' => SongDifficulty::Hard,
                'bpm' => 60,
                'right' => 'E5:0.25 D#5:0.25 |
                    E5:0.25 D#5:0.25 E5:0.25 B4:0.25 D5:0.25 C5:0.25 |
                    A4:0.5 r:0.25 C4:0.25 E4:0.25 A4:0.25 |
                    B4:0.5 r:0.25 E4:0.25 G#4:0.25 B4:0.25 |
                    C5:0.5 r:0.25 E4:0.25 E5:0.25 D#5:0.25 |
                    E5:0.25 D#5:0.25 E5:0.25 B4:0.25 D5:0.25 C5:0.25 |
                    A4:0.5 r:0.25 C4:0.25 E4:0.25 A4:0.25 |
                    B4:0.5 r:0.25 E4:0.25 C5:0.25 B4:0.25 |
                    A4:1',
                'left' => 'r:0.5 | r:1.5 |
                    A2:0.25 E3:0.25 A3:0.25 r:0.75 |
                    E2:0.25 E3:0.25 G#3:0.25 r:0.75 |
                    A2:0.25 E3:0.25 A3:0.25 r:0.75 |
                    r:1.5 |
                    A2:0.25 E3:0.25 A3:0.25 r:0.75 |
                    E2:0.25 E3:0.25 G#3:0.25 r:0.75 |
                    A2:0.25 E3:0.25 A3:0.5',
            ],
        ];
    }
}
