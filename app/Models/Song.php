<?php

namespace App\Models;

use App\Enums\SongDifficulty;
use Database\Factories\SongFactory;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Attributes\Scope;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Support\Carbon;

/**
 * A piece to learn. Notes are timed in milliseconds at the song's own tempo.
 *
 * @property int $id
 * @property string $slug
 * @property string $title
 * @property string|null $composer
 * @property SongDifficulty $difficulty
 * @property int $bpm
 * @property int $duration_ms
 * @property list<int>|null $preview
 * @property list<array{midi: int, start: int, duration: int, hand: string}> $notes
 * @property int|null $best_score
 * @property Carbon|null $created_at
 * @property Carbon|null $updated_at
 */
#[Fillable(['slug', 'title', 'composer', 'difficulty', 'bpm', 'duration_ms', 'notes'])]
class Song extends Model
{
    /** @use HasFactory<SongFactory> */
    use HasFactory;

    /**
     * Every column except the notes, which are too heavy for lists.
     *
     * @var list<string>
     */
    public const array SUMMARY_COLUMNS = ['id', 'slug', 'title', 'composer', 'difficulty', 'bpm', 'duration_ms', 'preview'];

    private const int PREVIEW_LENGTH = 14;

    /**
     * The opening of the melody as MIDI pitches: the top right-hand note at
     * each of the first moments of the song. Song lists draw it as a small
     * picture of the tune without loading every note.
     *
     * @param  list<array{midi: int, start: int, duration: int, hand: string}>  $notes
     * @return list<int>
     */
    public static function previewOf(array $notes): array
    {
        $melody = array_filter($notes, fn (array $note): bool => $note['hand'] === 'right') ?: $notes;
        $topNoteAt = [];

        foreach ($melody as $note) {
            $topNoteAt[$note['start']] = max($topNoteAt[$note['start']] ?? 0, $note['midi']);
        }

        ksort($topNoteAt);

        return array_slice(array_values($topNoteAt), 0, self::PREVIEW_LENGTH);
    }

    /**
     * Keep the preview in step with the notes.
     */
    protected static function booted(): void
    {
        static::saving(function (Song $song): void {
            if ($song->isDirty('notes') || $song->preview === null) {
                $song->preview = self::previewOf($song->notes);
            }
        });
    }

    /**
     * @return HasMany<SongProgress, $this>
     */
    public function progress(): HasMany
    {
        return $this->hasMany(SongProgress::class);
    }

    /**
     * Add the given user's best score as `best_score` (null if never played).
     *
     * @param  Builder<Song>  $query
     */
    #[Scope]
    protected function withBestScoreFor(Builder $query, ?User $user): void
    {
        if ($user === null) {
            return;
        }

        $query->addSelect([
            'best_score' => SongProgress::query()
                ->select('best_score')
                ->whereColumn('song_id', 'songs.id')
                ->where('user_id', $user->id)
                ->limit(1),
        ]);
    }

    /**
     * Get the attributes that should be cast.
     *
     * @return array<string, string>
     */
    protected function casts(): array
    {
        return [
            'difficulty' => SongDifficulty::class,
            'notes' => 'array',
            'preview' => 'array',
        ];
    }
}
