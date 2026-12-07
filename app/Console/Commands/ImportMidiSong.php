<?php

namespace App\Console\Commands;

use App\Enums\SongDifficulty;
use App\Models\Song;
use App\Support\Songs\MelodyNotation;
use App\Support\Songs\MidiFileReader;
use Illuminate\Console\Attributes\Description;
use Illuminate\Console\Attributes\Signature;
use Illuminate\Console\Command;
use Illuminate\Support\Str;
use InvalidArgumentException;

#[Signature('songs:import-midi
    {file : Path to a .mid file}
    {--title= : Song title (defaults to the file name)}
    {--composer= : Composer or author}
    {--difficulty=2 : 1 (easy), 2 (medium) or 3 (hard)}')]
#[Description('Add a song to the library from a MIDI file, or replace the one with the same title')]
class ImportMidiSong extends Command
{
    /**
     * Execute the console command.
     */
    public function handle(): int
    {
        $path = (string) $this->argument('file');
        $difficulty = SongDifficulty::tryFrom((int) $this->option('difficulty'));

        if (! is_file($path)) {
            $this->error("File [{$path}] was not found.");

            return self::FAILURE;
        }

        if ($difficulty === null) {
            $this->error('The difficulty must be 1, 2 or 3.');

            return self::FAILURE;
        }

        try {
            $midi = MidiFileReader::read((string) file_get_contents($path));
        } catch (InvalidArgumentException $exception) {
            $this->error($exception->getMessage());

            return self::FAILURE;
        }

        if ($midi['notes'] === []) {
            $this->error('The file has no piano notes.');

            return self::FAILURE;
        }

        $title = (string) ($this->option('title') ?: Str::headline(pathinfo($path, PATHINFO_FILENAME)));

        $song = Song::query()->updateOrCreate(
            ['slug' => Str::slug($title)],
            [
                'title' => $title,
                'composer' => $this->option('composer'),
                'difficulty' => $difficulty,
                'bpm' => $midi['bpm'],
                'duration_ms' => MelodyNotation::duration($midi['notes']),
                'notes' => $midi['notes'],
            ],
        );

        $this->info(sprintf('Imported "%s" with %d notes (/songs/%s).', $song->title, count($midi['notes']), $song->slug));

        return self::SUCCESS;
    }
}
