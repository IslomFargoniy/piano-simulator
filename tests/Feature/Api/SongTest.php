<?php

use App\Models\Song;
use App\Models\SongProgress;
use App\Models\User;
use Laravel\Sanctum\Sanctum;

test('the song list is public and leaves out notes and scores', function () {
    Song::factory()->create(['title' => 'Only song']);

    $response = $this->getJson(route('api.v1.songs.index'));

    $response->assertOk()
        ->assertJsonCount(1, 'data')
        ->assertJsonPath('data.0.title', 'Only song')
        ->assertJsonMissingPath('data.0.notes')
        ->assertJsonMissingPath('data.0.best_score');
});

test('the song list includes the best scores of the token owner', function () {
    $player = User::factory()->create();
    $song = Song::factory()->create();
    SongProgress::factory()->for($player)->for($song)->create(['best_score' => 64]);
    SongProgress::factory()->for($song)->create(['best_score' => 99]);
    Sanctum::actingAs($player);

    $response = $this->getJson(route('api.v1.songs.index'));

    $response->assertOk()->assertJsonPath('data.0.best_score', 64);
});

test('a single song comes with its notes', function () {
    $song = Song::factory()->create();

    $response = $this->getJson(route('api.v1.songs.show', $song));

    $response->assertOk()
        ->assertJsonPath('data.slug', $song->slug)
        ->assertJsonPath('data.notes.0', ['midi' => 60, 'start' => 0, 'duration' => 550, 'hand' => 'right']);
});

test('an unknown song returns 404', function () {
    $this->getJson('/api/v1/songs/no-such-song')->assertNotFound();
});

test('the song list carries the opening of each melody as a preview', function () {
    Song::factory()->create(['notes' => [
        ['midi' => 48, 'start' => 0, 'duration' => 900, 'hand' => 'left'],
        ['midi' => 64, 'start' => 0, 'duration' => 400, 'hand' => 'right'],
        ['midi' => 67, 'start' => 0, 'duration' => 400, 'hand' => 'right'],
        ['midi' => 62, 'start' => 500, 'duration' => 400, 'hand' => 'right'],
    ]]);

    $response = $this->getJson(route('api.v1.songs.index'));

    $response->assertOk()->assertJsonPath('data.0.preview', [67, 62]);
});

test('the preview of a left-hand-only song uses its left-hand notes', function () {
    Song::factory()->create(['notes' => [
        ['midi' => 48, 'start' => 0, 'duration' => 400, 'hand' => 'left'],
        ['midi' => 50, 'start' => 500, 'duration' => 400, 'hand' => 'left'],
    ]]);

    $response = $this->getJson(route('api.v1.songs.index'));

    $response->assertOk()->assertJsonPath('data.0.preview', [48, 50]);
});
