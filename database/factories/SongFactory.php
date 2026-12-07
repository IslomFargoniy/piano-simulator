<?php

namespace Database\Factories;

use App\Enums\SongDifficulty;
use App\Models\Song;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<Song>
 */
class SongFactory extends Factory
{
    /**
     * Define the model's default state.
     *
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $title = fake()->unique()->sentence(3);

        return [
            'slug' => Str::slug($title),
            'title' => $title,
            'composer' => fake()->name(),
            'difficulty' => SongDifficulty::Easy,
            'bpm' => 100,
            'duration_ms' => 1200,
            'notes' => [
                ['midi' => 60, 'start' => 0, 'duration' => 550, 'hand' => 'right'],
                ['midi' => 62, 'start' => 600, 'duration' => 550, 'hand' => 'right'],
            ],
        ];
    }
}
