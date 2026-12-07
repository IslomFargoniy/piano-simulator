<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Resources\SongResource;
use App\Models\Song;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;

class SongController extends Controller
{
    /**
     * List the songs without their notes. A valid token adds best scores.
     */
    public function index(Request $request): AnonymousResourceCollection
    {
        return SongResource::collection(
            Song::query()
                ->select(Song::SUMMARY_COLUMNS)
                ->withBestScoreFor($request->user('sanctum'))
                ->orderBy('difficulty')
                ->orderBy('title')
                ->get(),
        );
    }

    /**
     * Show one song with its notes.
     */
    public function show(Request $request, Song $song): SongResource
    {
        return new SongResource(
            Song::query()
                ->select('*')
                ->withBestScoreFor($request->user('sanctum'))
                ->findOrFail($song->id),
        );
    }
}
