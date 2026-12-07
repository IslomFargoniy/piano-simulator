<?php

namespace App\Http\Controllers;

use App\Http\Resources\SongResource;
use App\Models\Song;
use Illuminate\Http\Request;
use Inertia\Inertia;
use Inertia\Response;

class SongController extends Controller
{
    /**
     * List the songs, with the signed-in player's best scores.
     */
    public function index(Request $request): Response
    {
        $songs = Song::query()
            ->select(Song::SUMMARY_COLUMNS)
            ->withBestScoreFor($request->user())
            ->orderBy('difficulty')
            ->orderBy('title')
            ->get();

        return Inertia::render('songs/index', [
            'songs' => SongResource::collection($songs)->resolve($request),
        ]);
    }

    /**
     * Show the practice screen for one song.
     */
    public function show(Request $request, Song $song): Response
    {
        return Inertia::render('songs/show', [
            'song' => (new SongResource($song))->resolve($request),
            'bestScore' => $request->user()
                ?->songProgress()
                ->where('song_id', $song->id)
                ->value('best_score'),
        ]);
    }
}
