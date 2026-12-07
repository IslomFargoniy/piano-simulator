<?php

use App\Models\Song;
use App\Models\SongProgress;
use App\Models\User;
use Inertia\Testing\AssertableInertia as Assert;

test('guests are redirected to the login page', function () {
    $response = $this->get(route('dashboard'));
    $response->assertRedirect(route('login'));
});

test('authenticated users can visit the dashboard', function () {
    $user = User::factory()->create();
    $this->actingAs($user);

    $response = $this->get(route('dashboard'));
    $response->assertOk();
});

test('the dashboard lists the player\'s own results, best score first', function () {
    $player = User::factory()->create();
    $weaker = Song::factory()->create(['title' => 'Weaker']);
    $stronger = Song::factory()->create(['title' => 'Stronger']);
    Song::factory()->create(['title' => 'Never played']);
    SongProgress::factory()->for($player)->for($weaker)->create(['best_score' => 60, 'plays' => 2]);
    SongProgress::factory()->for($player)->for($stronger)->create(['best_score' => 95, 'plays' => 5]);
    SongProgress::factory()->for($stronger)->create(['best_score' => 100]);

    $response = $this->actingAs($player)->get(route('dashboard'));

    $response->assertOk()->assertInertia(fn (Assert $page) => $page
        ->component('dashboard')
        ->where('songCount', 3)
        ->has('results', 2)
        ->where('results.0.title', 'Stronger')
        ->where('results.0.best_score', 95)
        ->where('results.0.plays', 5)
        ->where('results.1.title', 'Weaker'));
});

test('players who have not verified their email can still open the dashboard', function () {
    $this->actingAs(User::factory()->unverified()->create());

    $this->get(route('dashboard'))->assertOk();
});
