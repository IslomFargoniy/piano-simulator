<?php

use App\Http\Controllers\DashboardController;
use App\Http\Controllers\LegalController;
use App\Http\Controllers\SongController;
use App\Http\Controllers\SongProgressController;
use Illuminate\Support\Facades\Route;

Route::inertia('/', 'piano')->name('home');

Route::get('songs', [SongController::class, 'index'])->name('songs.index');
Route::get('songs/{song:slug}', [SongController::class, 'show'])->name('songs.show');
Route::post('songs/{song:slug}/progress', [SongProgressController::class, 'store'])
    ->middleware('auth')
    ->name('songs.progress.store');

Route::get('dashboard', DashboardController::class)
    ->middleware('auth')
    ->name('dashboard');

Route::get('privacy', [LegalController::class, 'privacy'])->name('privacy');
Route::get('delete-account', [LegalController::class, 'deleteAccount'])->name('delete-account');

require __DIR__.'/settings.php';
