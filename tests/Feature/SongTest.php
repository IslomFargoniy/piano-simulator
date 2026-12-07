<?php

use App\Enums\SongDifficulty;
use App\Models\Song;
use App\Models\SongProgress;
use App\Models\User;
use Inertia\Testing\AssertableInertia as Assert;

test('the song list shows songs from easiest to hardest without their notes', function () {
    Song::factory()->create(['title' => 'Hard piece', 'difficulty' => SongDifficulty::Hard]);
    Song::factory()->create(['title' => 'Easy piece', 'difficulty' => SongDifficulty::Easy]);

    $response = $this->get(route('songs.index'));

    $response->assertOk()->assertInertia(fn (Assert $page) => $page
        ->component('songs/index')
        ->has('songs', 2)
        ->where('songs.0.title', 'Easy piece')
        ->where('songs.0.difficulty_label', 'Oson')
        ->where('songs.1.title', 'Hard piece')
        ->missing('songs.0.notes')
        ->missing('songs.0.best_score'));
});

test('the song list shows a signed-in player only their own best scores', function () {
    $player = User::factory()->create();
    $played = Song::factory()->create(['title' => 'A played']);
    Song::factory()->create(['title' => 'B unplayed']);
    SongProgress::factory()->for($player)->for($played)->create(['best_score' => 87]);
    SongProgress::factory()->for($played)->create(['best_score' => 100]);

    $response = $this->actingAs($player)->get(route('songs.index'));

    $response->assertOk()->assertInertia(fn (Assert $page) => $page
        ->where('songs.0.best_score', 87)
        ->where('songs.1.best_score', null));
});

test('the practice page receives the song with its notes', function () {
    $song = Song::factory()->create();

    $response = $this->get(route('songs.show', $song));

    $response->assertOk()->assertInertia(fn (Assert $page) => $page
        ->component('songs/show')
        ->where('song.slug', $song->slug)
        ->where('song.notes.0.midi', 60)
        ->where('song.notes.1.start', 600)
        ->where('bestScore', null));
});

test('the practice page returns 404 for an unknown song', function () {
    $response = $this->get('/songs/no-such-song');

    $response->assertNotFound();
});
