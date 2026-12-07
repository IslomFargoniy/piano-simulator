<?php

use App\Models\Song;
use App\Models\SongProgress;
use App\Models\User;
use Laravel\Sanctum\Sanctum;

test('saving a score returns 401 without a token', function () {
    $song = Song::factory()->create();

    $response = $this->postJson(route('api.v1.songs.progress.store', $song), ['score' => 90]);

    $response->assertUnauthorized();
    $this->assertDatabaseCount('song_progress', 0);
});

test('saving a score stores it and returns the record', function () {
    $player = User::factory()->create();
    $song = Song::factory()->create();
    Sanctum::actingAs($player);

    $response = $this->postJson(route('api.v1.songs.progress.store', $song), ['score' => 77]);

    $response->assertCreated()->assertJsonPath('data', ['song_id' => $song->id, 'best_score' => 77, 'plays' => 1]);
    $this->assertDatabaseHas('song_progress', ['user_id' => $player->id, 'song_id' => $song->id, 'best_score' => 77]);
});

test('saving a score returns 422 when it is above 100', function () {
    Sanctum::actingAs(User::factory()->create());
    $song = Song::factory()->create();

    $response = $this->postJson(route('api.v1.songs.progress.store', $song), ['score' => 150]);

    $response->assertUnprocessable()->assertJsonValidationErrors('score');
    $this->assertDatabaseCount('song_progress', 0);
});

test('the progress list contains only the records of the token owner', function () {
    $player = User::factory()->create();
    $mine = SongProgress::factory()->for($player)->create(['best_score' => 70, 'plays' => 2]);
    SongProgress::factory()->create();
    Sanctum::actingAs($player);

    $response = $this->getJson(route('api.v1.progress.index'));

    $response->assertOk()->assertExactJson([
        'data' => [['song_id' => $mine->song_id, 'best_score' => 70, 'plays' => 2]],
    ]);
});

test('the progress list returns 401 without a token', function () {
    $this->getJson(route('api.v1.progress.index'))->assertUnauthorized();
});
