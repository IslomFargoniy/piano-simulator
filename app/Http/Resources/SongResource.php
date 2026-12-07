<?php

namespace App\Http\Resources;

use App\Models\Song;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * @mixin Song
 */
class SongResource extends JsonResource
{
    /**
     * Transform the resource into an array.
     *
     * Notes are included only when the query loaded them, and `best_score`
     * only when it was selected for a signed-in user.
     *
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'slug' => $this->slug,
            'title' => $this->title,
            'composer' => $this->composer,
            'difficulty' => $this->difficulty->value,
            'difficulty_label' => $this->difficulty->label(),
            'bpm' => $this->bpm,
            'duration_ms' => $this->duration_ms,
            'preview' => $this->preview ?? [],
            'best_score' => $this->whenHas('best_score'),
            'notes' => $this->whenHas('notes'),
        ];
    }
}
