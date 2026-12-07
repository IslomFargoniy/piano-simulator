<?php

namespace App\Http\Controllers;

use App\Http\Requests\StoreSongProgressRequest;
use App\Models\Song;
use App\Models\SongProgress;
use Illuminate\Http\RedirectResponse;

class SongProgressController extends Controller
{
    /**
     * Save the score of a finished run.
     */
    public function store(StoreSongProgressRequest $request, Song $song): RedirectResponse
    {
        SongProgress::record($request->user(), $song, $request->integer('score'));

        return back();
    }
}
