<?php

use App\Support\Songs\MelodyNotation;

test('notes are timed from their beats at the given tempo', function () {
    $notes = MelodyNotation::parse('C4 | D4:2 r:0.5 A#3:0.5', bpm: 120, hand: 'right');

    expect($notes)->toBe([
        ['midi' => 60, 'start' => 0, 'duration' => 460, 'hand' => 'right'],
        ['midi' => 62, 'start' => 500, 'duration' => 920, 'hand' => 'right'],
        ['midi' => 58, 'start' => 1750, 'duration' => 230, 'hand' => 'right'],
    ]);
});

test('a chord starts all of its notes together', function () {
    $notes = MelodyNotation::parse('C3+E3+G3:4', bpm: 60, hand: 'left');

    expect(array_column($notes, 'midi'))->toBe([48, 52, 55])
        ->and(array_unique(array_column($notes, 'start')))->toBe([0]);
});

test('flats lower a pitch by a semitone', function () {
    $notes = MelodyNotation::parse('Bb4', bpm: 100, hand: 'right');

    expect($notes[0]['midi'])->toBe(70);
});

test('hands are merged in order of time, then pitch', function () {
    $merged = MelodyNotation::merge(
        MelodyNotation::parse('E4 G4', bpm: 60, hand: 'right'),
        MelodyNotation::parse('C3:2', bpm: 60, hand: 'left'),
    );

    expect(array_column($merged, 'midi'))->toBe([48, 64, 67])
        ->and(MelodyNotation::duration($merged))->toBe(1920);
});

test('an unknown pitch is rejected', function () {
    MelodyNotation::parse('H4', bpm: 100, hand: 'right');
})->throws(InvalidArgumentException::class, 'Invalid pitch [H4] in melody.');

test('a note without a positive length is rejected', function () {
    MelodyNotation::parse('C4:0', bpm: 100, hand: 'right');
})->throws(InvalidArgumentException::class, 'Invalid length in melody token [C4:0].');
