<?php

namespace App\Support\Auth;

use App\Exceptions\InvalidGoogleToken;
use Firebase\JWT\JWK;
use Firebase\JWT\JWT;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;
use Throwable;

/**
 * Checks the ID token the mobile apps receive from "Sign in with Google".
 *
 * The token is a JWT signed by Google. It is trusted only when the signature
 * matches one of Google's published keys, it has not expired, it was issued
 * for one of this application's client IDs (Android uses the web client,
 * iOS its own), and the email in it is verified.
 */
class GoogleIdTokenVerifier
{
    private const string KEYS_URL = 'https://www.googleapis.com/oauth2/v3/certs';

    private const string KEYS_CACHE_KEY = 'google-oauth-keys';

    private const array ISSUERS = ['accounts.google.com', 'https://accounts.google.com'];

    /**
     * @throws InvalidGoogleToken
     */
    public function verify(string $idToken): GoogleAccount
    {
        $clientIds = $this->clientIds();

        if ($clientIds === []) {
            throw new InvalidGoogleToken('Google sign-in is not configured.');
        }

        try {
            $claims = (array) JWT::decode($idToken, JWK::parseKeySet($this->keys(), 'RS256'));
        } catch (Throwable $exception) {
            throw new InvalidGoogleToken('The Google token could not be verified.', previous: $exception);
        }

        if (! in_array($claims['iss'] ?? null, self::ISSUERS, true)) {
            throw new InvalidGoogleToken('The token was not issued by Google.');
        }

        if (! in_array($claims['aud'] ?? null, $clientIds, true)) {
            throw new InvalidGoogleToken('The token was issued for another application.');
        }

        if (($claims['email_verified'] ?? false) !== true || ! is_string($claims['email'] ?? null)) {
            throw new InvalidGoogleToken('The Google account has no verified email.');
        }

        return new GoogleAccount(
            id: (string) $claims['sub'],
            email: mb_strtolower($claims['email']),
            name: is_string($claims['name'] ?? null) ? $claims['name'] : $claims['email'],
        );
    }

    /**
     * The OAuth client IDs a token may be issued for.
     *
     * @return list<string>
     */
    private function clientIds(): array
    {
        return array_values(array_filter(
            [config('services.google.client_id'), config('services.google.ios_client_id')],
            fn (mixed $id): bool => is_string($id) && $id !== '',
        ));
    }

    /**
     * Google's current signing keys, cached for an hour.
     *
     * @return array<string, mixed>
     */
    private function keys(): array
    {
        return Cache::remember(
            self::KEYS_CACHE_KEY,
            now()->addHour(),
            fn (): array => Http::timeout(5)->get(self::KEYS_URL)->throw()->json(),
        );
    }
}
