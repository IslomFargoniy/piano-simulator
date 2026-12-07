<?php

namespace App\Http\Resources;

use App\Models\SongProgress;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * @mixin SongProgress
 */
class SongProgressResource extends JsonResource
{
    /**
     * Transform the resource into an array.
     *
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'song_id' => $this->song_id,
            'best_score' => $this->best_score,
            'plays' => $this->plays,
        ];
    }
}
