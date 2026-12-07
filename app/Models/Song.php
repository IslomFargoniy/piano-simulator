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
    public const array SUMMARY_COLUMNS = ['id', 'slug', 'title', 'composer', 'difficulty', 'bpm', 'duration_ms'];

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
        ];
    }
}
