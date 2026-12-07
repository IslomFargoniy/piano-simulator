<?php

use App\Http\Controllers\SongController;
use App\Http\Controllers\SongProgressController;
use Illuminate\Support\Facades\Route;

Route::inertia('/', 'piano')->name('home');

Route::get('songs', [SongController::class, 'index'])->name('songs.index');
Route::get('songs/{song:slug}', [SongController::class, 'show'])->name('songs.show');
Route::post('songs/{song:slug}/progress', [SongProgressController::class, 'store'])
    ->middleware('auth')
    ->name('songs.progress.store');

Route::middleware(['auth', 'verified'])->group(function () {
    Route::inertia('dashboard', 'dashboard')->name('dashboard');
});

require __DIR__.'/settings.php';
