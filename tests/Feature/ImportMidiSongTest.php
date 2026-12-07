<?php

use App\Enums\SongDifficulty;
use App\Models\Song;

/**
 * A one-track file at 120 BPM (480 ticks per quarter note): C4 for one beat,
 * then E3 for one beat.
 */
function writeTwoNoteMidiFile(): string
{
    $track = "\x00\xFF\x51\x03\x07\xA1\x20"
        ."\x00\x90\x3C\x64"."\x83\x60\x80\x3C\x00"
        ."\x00\x90\x34\x64"."\x83\x60\x80\x34\x00"
        ."\x00\xFF\x2F\x00";

    $path = tempnam(sys_get_temp_dir(), 'midi');
    file_put_contents($path, "MThd\x00\x00\x00\x06\x00\x00\x00\x01\x01\xE0MTrk".pack('N', strlen($track)).$track);

    return $path;
}

test('a MIDI file is imported as a song', function () {
    $path = writeTwoNoteMidiFile();

    $this->artisan('songs:import-midi', [
        'file' => $path,
        '--title' => 'Two Notes',
        '--composer' => 'Tester',
        '--difficulty' => 3,
    ])->assertSuccessful();

    $song = Song::query()->where('slug', 'two-notes')->sole();

    expect($song)
        ->title->toBe('Two Notes')
        ->composer->toBe('Tester')
        ->difficulty->toBe(SongDifficulty::Hard)
        ->bpm->toBe(120)
        ->duration_ms->toBe(1000)
        ->notes->toBe([
            ['midi' => 60, 'start' => 0, 'duration' => 500, 'hand' => 'right'],
            ['midi' => 52, 'start' => 500, 'duration' => 500, 'hand' => 'left'],
        ]);
});

test('importing the same title again replaces the song', function () {
    $path = writeTwoNoteMidiFile();
    Song::factory()->create(['slug' => 'two-notes', 'title' => 'Two Notes', 'bpm' => 90]);

    $this->artisan('songs:import-midi', ['file' => $path, '--title' => 'Two Notes'])->assertSuccessful();

    expect(Song::query()->sole()->bpm)->toBe(120);
});

test('a file that is not MIDI is refused', function () {
    $path = tempnam(sys_get_temp_dir(), 'midi');
    file_put_contents($path, 'not a midi file');

    $this->artisan('songs:import-midi', ['file' => $path])
        ->expectsOutput('Not a MIDI file.')
        ->assertFailed();

    $this->assertDatabaseCount('songs', 0);
});

test('a missing file is refused', function () {
    $this->artisan('songs:import-midi', ['file' => '/no/such/file.mid'])->assertFailed();
});

test('an unknown difficulty is refused', function () {
    $this->artisan('songs:import-midi', ['file' => writeTwoNoteMidiFile(), '--difficulty' => 9])
        ->expectsOutput('The difficulty must be 1, 2 or 3.')
        ->assertFailed();
});
