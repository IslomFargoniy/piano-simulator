<?php

namespace App\Models;

use Database\Factories\SongProgressFactory;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Support\Carbon;

/**
 * One player's record on one song.
 *
 * @property int $id
 * @property int $user_id
 * @property int $song_id
 * @property int $best_score
 * @property int $plays
 * @property Carbon|null $created_at
 * @property Carbon|null $updated_at
 */
#[Fillable(['user_id', 'song_id', 'best_score', 'plays'])]
class SongProgress extends Model
{
    /** @use HasFactory<SongProgressFactory> */
    use HasFactory;

    protected $table = 'song_progress';

    /**
     * Record a finished run: keep the higher score and count the play.
     */
    public static function record(User $user, Song $song, int $score): self
    {
        $progress = self::query()->firstOrNew([
            'user_id' => $user->id,
            'song_id' => $song->id,
        ]);

        $progress->best_score = max($progress->best_score ?? 0, $score);
        $progress->plays = ($progress->plays ?? 0) + 1;
        $progress->save();

        return $progress;
    }

    /**
     * @return BelongsTo<User, $this>
     */
    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    /**
     * @return BelongsTo<Song, $this>
     */
    public function song(): BelongsTo
    {
        return $this->belongsTo(Song::class);
    }
}
