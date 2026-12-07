<?php

namespace App\Http\Controllers;

use Inertia\Inertia;
use Inertia\Response;

class LegalController extends Controller
{
    /**
     * Show the privacy policy (linked from the site, the app and Google Play).
     */
    public function privacy(): Response
    {
        return Inertia::render('legal/privacy', [
            'contactEmail' => config('app.contact_email'),
            'updatedAt' => '2026-12-07',
        ]);
    }

    /**
     * Explain how to delete an account and its data (required by Google Play).
     */
    public function deleteAccount(): Response
    {
        return Inertia::render('legal/delete-account', [
            'contactEmail' => config('app.contact_email'),
        ]);
    }
}
