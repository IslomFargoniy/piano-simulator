<?php

namespace Database\Factories;

use App\Models\Song;
use App\Models\SongProgress;
use App\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<SongProgress>
 */
class SongProgressFactory extends Factory
{
    /**
     * Define the model's default state.
     *
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'user_id' => User::factory(),
            'song_id' => Song::factory(),
            'best_score' => 80,
            'plays' => 1,
        ];
    }
}
