<?php

namespace App\Support\Auth;

use App\Exceptions\InvalidAppleToken;
use Firebase\JWT\JWK;
use Firebase\JWT\JWT;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;
use Throwable;

/**
 * Checks the identity token the iOS app receives from "Sign in with Apple".
 *
 * The token is a JWT signed by Apple. It is trusted only when the signature
 * matches one of Apple's published keys, it has not expired, and it was
 * issued for this app's bundle ID.
 */
class AppleIdTokenVerifier
{
    private const string KEYS_URL = 'https://appleid.apple.com/auth/keys';

    private const string KEYS_CACHE_KEY = 'apple-auth-keys';

    private const string ISSUER = 'https://appleid.apple.com';

    /**
     * @throws InvalidAppleToken
     */
    public function verify(string $identityToken): AppleAccount
    {
        $clientId = config('services.apple.client_id');

        if (! is_string($clientId) || $clientId === '') {
            throw new InvalidAppleToken('Apple sign-in is not configured.');
        }

        try {
            $claims = (array) JWT::decode($identityToken, JWK::parseKeySet($this->keys(), 'RS256'));
        } catch (Throwable $exception) {
            throw new InvalidAppleToken('The Apple token could not be verified.', previous: $exception);
        }

        if (($claims['iss'] ?? null) !== self::ISSUER) {
            throw new InvalidAppleToken('The token was not issued by Apple.');
        }

        if (($claims['aud'] ?? null) !== $clientId) {
            throw new InvalidAppleToken('The token was issued for another application.');
        }

        if (! is_string($claims['sub'] ?? null) || $claims['sub'] === '') {
            throw new InvalidAppleToken('The token names no Apple account.');
        }

        // Apple sends email_verified as a boolean or as the string "true".
        $verified = in_array($claims['email_verified'] ?? null, [true, 'true'], true);
        $email = is_string($claims['email'] ?? null) && $verified ? mb_strtolower($claims['email']) : null;

        return new AppleAccount(id: $claims['sub'], email: $email);
    }

    /**
     * Apple's current signing keys, cached for an hour.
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
