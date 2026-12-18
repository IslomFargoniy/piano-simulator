<?php

use App\Http\Controllers\Api\V1\AuthController;
use App\Http\Controllers\Api\V1\SongController;
use App\Http\Controllers\Api\V1\SongProgressController;
use Illuminate\Support\Facades\Route;

Route::prefix('v1')->name('api.v1.')->group(function () {
    Route::middleware('throttle:10,1')->group(function () {
        Route::post('register', [AuthController::class, 'register'])->name('register');
        Route::post('login', [AuthController::class, 'login'])->name('login');
        Route::post('auth/google', [AuthController::class, 'google'])->name('auth.google');
        Route::post('auth/apple', [AuthController::class, 'apple'])->name('auth.apple');
    });

    Route::get('songs', [SongController::class, 'index'])->name('songs.index');
    Route::get('songs/{song:slug}', [SongController::class, 'show'])->name('songs.show');

    Route::middleware('auth:sanctum')->group(function () {
        Route::get('user', [AuthController::class, 'user'])->name('user');
        Route::delete('user', [AuthController::class, 'destroy'])->name('user.destroy');
        Route::post('logout', [AuthController::class, 'logout'])->name('logout');
        Route::get('progress', [SongProgressController::class, 'index'])->name('progress.index');
        Route::post('songs/{song:slug}/progress', [SongProgressController::class, 'store'])->name('songs.progress.store');
    });
});
