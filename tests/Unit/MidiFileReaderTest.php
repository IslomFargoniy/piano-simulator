<?php

use App\Support\Songs\MidiFileReader;

function midiFile(int $format, string ...$tracks): string
{
    $bytes = "MThd\x00\x00\x00\x06".pack('n3', $format, count($tracks), 480);

    foreach ($tracks as $track) {
        $bytes .= 'MTrk'.pack('N', strlen($track)).$track;
    }

    return $bytes;
}

const END_OF_TRACK = "\x00\xFF\x2F\x00";

test('note times follow a tempo change in the middle of the file', function () {
    // 120 BPM for the first beat, then 60 BPM: the second beat lasts twice as long.
    $track = "\x00\xFF\x51\x03\x07\xA1\x20"
        ."\x00\x90\x3C\x64"."\x83\x60\x80\x3C\x00"
        ."\x00\xFF\x51\x03\x0F\x42\x40"
        ."\x00\x90\x3E\x64"."\x83\x60\x80\x3E\x00"
        .END_OF_TRACK;

    $midi = MidiFileReader::read(midiFile(0, $track));

    expect($midi['bpm'])->toBe(120)
        ->and($midi['notes'])->toBe([
            ['midi' => 60, 'start' => 0, 'duration' => 500, 'hand' => 'right'],
            ['midi' => 62, 'start' => 500, 'duration' => 1000, 'hand' => 'right'],
        ]);
});

test('with two tracks the first is the right hand and the second the left', function () {
    $right = "\x00\x90\x30\x64"."\x83\x60\x80\x30\x00".END_OF_TRACK;
    $left = "\x00\x90\x48\x64"."\x83\x60\x80\x48\x00".END_OF_TRACK;

    $midi = MidiFileReader::read(midiFile(1, $right, $left));

    expect(array_column($midi['notes'], 'hand', 'midi'))->toBe([48 => 'right', 72 => 'left']);
});

test('running status and note-on with zero velocity are understood', function () {
    // The second and third messages reuse the 0x90 status byte.
    $track = "\x00\x90\x3C\x64"."\x83\x60\x3C\x00"."\x00\x40\x64"."\x83\x60\x40\x00".END_OF_TRACK;

    $midi = MidiFileReader::read(midiFile(0, $track));

    expect($midi['notes'])->toBe([
        ['midi' => 60, 'start' => 0, 'duration' => 500, 'hand' => 'right'],
        ['midi' => 64, 'start' => 500, 'duration' => 500, 'hand' => 'right'],
    ]);
});

test('percussion and notes outside the piano are dropped', function () {
    $track = "\x00\x99\x3C\x64"."\x00\x90\x0A\x64"."\x83\x60\x89\x3C\x00"."\x00\x80\x0A\x00".END_OF_TRACK;

    $midi = MidiFileReader::read(midiFile(0, $track));

    expect($midi['notes'])->toBe([]);
});

test('a file without a MIDI header is rejected', function () {
    MidiFileReader::read('RIFF....');
})->throws(InvalidArgumentException::class, 'Not a MIDI file.');

test('a truncated file is rejected', function () {
    MidiFileReader::read(substr(midiFile(0, "\x00\x90\x3C\x64".END_OF_TRACK), 0, 20));
})->throws(InvalidArgumentException::class, 'The MIDI file is truncated.');
