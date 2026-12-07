<?php

namespace App\Http\Controllers;

use App\Models\Song;
use App\Models\SongProgress;
use Illuminate\Http\Request;
use Inertia\Inertia;
use Inertia\Response;

class DashboardController extends Controller
{
    /**
     * Show the player's results: every song they have played, best first.
     */
    public function __invoke(Request $request): Response
    {
        $results = $request->user()
            ->songProgress()
            ->with('song:id,slug,title,composer,difficulty')
            ->orderByDesc('best_score')
            ->orderByDesc('updated_at')
            ->get();

        return Inertia::render('dashboard', [
            'results' => $results->map(fn (SongProgress $progress): array => [
                'slug' => $progress->song->slug,
                'title' => $progress->song->title,
                'composer' => $progress->song->composer,
                'difficulty_label' => $progress->song->difficulty->label(),
                'best_score' => $progress->best_score,
                'plays' => $progress->plays,
            ]),
            'songCount' => Song::query()->count(),
        ]);
    }
}
