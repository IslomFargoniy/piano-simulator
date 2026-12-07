<?php

use App\Models\Song;
use App\Models\SongProgress;
use App\Models\User;

test('guests are redirected to the login page when saving a score', function () {
    $song = Song::factory()->create();

    $response = $this->post(route('songs.progress.store', $song), ['score' => 90]);

    $response->assertRedirect(route('login'));
    $this->assertDatabaseCount('song_progress', 0);
});

test('a first score is saved as the best score', function () {
    $player = User::factory()->create();
    $song = Song::factory()->create();

    $response = $this->actingAs($player)
        ->from(route('songs.show', $song))
        ->post(route('songs.progress.store', $song), ['score' => 72]);

    $response->assertRedirect(route('songs.show', $song));
    $this->assertDatabaseHas('song_progress', [
        'user_id' => $player->id,
        'song_id' => $song->id,
        'best_score' => 72,
        'plays' => 1,
    ]);
});

test('a lower score counts the play but keeps the best score', function () {
    $progress = SongProgress::factory()->create(['best_score' => 80, 'plays' => 3]);

    $this->actingAs($progress->user)
        ->post(route('songs.progress.store', $progress->song), ['score' => 55]);

    expect($progress->refresh())
        ->best_score->toBe(80)
        ->plays->toBe(4);
});

test('a higher score replaces the best score', function () {
    $progress = SongProgress::factory()->create(['best_score' => 80]);

    $this->actingAs($progress->user)
        ->post(route('songs.progress.store', $progress->song), ['score' => 95]);

    expect($progress->refresh()->best_score)->toBe(95);
});

test('a score outside 0 to 100 is rejected', function (mixed $score) {
    $player = User::factory()->create();
    $song = Song::factory()->create();

    $response = $this->actingAs($player)
        ->post(route('songs.progress.store', $song), ['score' => $score]);

    $response->assertSessionHasErrors('score');
    $this->assertDatabaseCount('song_progress', 0);
})->with([101, -1, 'abc', null]);
