<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Requests\StoreSongProgressRequest;
use App\Http\Resources\SongProgressResource;
use App\Models\Song;
use App\Models\SongProgress;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;

class SongProgressController extends Controller
{
    /**
     * List the signed-in player's records.
     */
    public function index(Request $request): AnonymousResourceCollection
    {
        return SongProgressResource::collection($request->user()->songProgress()->get());
    }

    /**
     * Save the score of a finished run.
     */
    public function store(StoreSongProgressRequest $request, Song $song): SongProgressResource
    {
        return new SongProgressResource(
            SongProgress::record($request->user(), $song, $request->integer('score')),
        );
    }
}
