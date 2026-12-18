<?php

use App\Exceptions\InvalidGoogleToken;
use App\Support\Auth\GoogleIdTokenVerifier;
use Firebase\JWT\JWT;
use Illuminate\Support\Facades\Http;

const GOOGLE_CLIENT_ID = 'piano-app.apps.googleusercontent.com';

/**
 * Create a signing key and publish its public half as Google's key set.
 */
function fakeGoogleSigningKey(): OpenSSLAsymmetricKey
{
    $key = openssl_pkey_new(['private_key_bits' => 2048, 'private_key_type' => OPENSSL_KEYTYPE_RSA]);
    $rsa = openssl_pkey_get_details($key)['rsa'];

    Http::fake([
        'www.googleapis.com/oauth2/v3/certs' => Http::response(['keys' => [[
            'kty' => 'RSA',
            'kid' => 'test-key',
            'use' => 'sig',
            'alg' => 'RS256',
            'n' => JWT::urlsafeB64Encode($rsa['n']),
            'e' => JWT::urlsafeB64Encode($rsa['e']),
        ]]]),
    ]);

    return $key;
}

/**
 * @param  array<string, mixed>  $overrides
 */
function googleIdToken(OpenSSLAsymmetricKey $key, array $overrides = []): string
{
    return JWT::encode([
        'iss' => 'https://accounts.google.com',
        'aud' => GOOGLE_CLIENT_ID,
        'sub' => '1234567890',
        'email' => 'Aziza@Example.com',
        'email_verified' => true,
        'name' => 'Aziza',
        'iat' => time() - 10,
        'exp' => time() + 3600,
        ...$overrides,
    ], $key, 'RS256', 'test-key');
}

beforeEach(function () {
    config(['services.google.client_id' => GOOGLE_CLIENT_ID]);
});

test('a token signed by Google for this app yields the account', function () {
    $key = fakeGoogleSigningKey();

    $account = app(GoogleIdTokenVerifier::class)->verify(googleIdToken($key));

    expect($account)
        ->id->toBe('1234567890')
        ->email->toBe('aziza@example.com')
        ->name->toBe('Aziza');
});

test('a token issued for the iOS client is accepted too', function () {
    config(['services.google.ios_client_id' => 'piano-ios.apps.googleusercontent.com']);
    $key = fakeGoogleSigningKey();

    $account = app(GoogleIdTokenVerifier::class)->verify(googleIdToken($key, ['aud' => 'piano-ios.apps.googleusercontent.com']));

    expect($account->id)->toBe('1234567890');
});

test('a token with a wrong claim is rejected', function (array $overrides) {
    $key = fakeGoogleSigningKey();

    app(GoogleIdTokenVerifier::class)->verify(googleIdToken($key, $overrides));
})->throws(InvalidGoogleToken::class)->with([
    'issued for another app' => [['aud' => 'someone-else.apps.googleusercontent.com']],
    'expired' => [['exp' => time() - 60]],
    'not issued by Google' => [['iss' => 'https://evil.example.com']],
    'unverified email' => [['email_verified' => false]],
]);

test('a token signed with a key Google did not publish is rejected', function () {
    fakeGoogleSigningKey();
    $attackerKey = openssl_pkey_new(['private_key_bits' => 2048, 'private_key_type' => OPENSSL_KEYTYPE_RSA]);

    app(GoogleIdTokenVerifier::class)->verify(googleIdToken($attackerKey));
})->throws(InvalidGoogleToken::class, 'The Google token could not be verified.');

test('every token is rejected while Google sign-in is not configured', function () {
    config(['services.google.client_id' => null, 'services.google.ios_client_id' => null]);
    $key = fakeGoogleSigningKey();

    app(GoogleIdTokenVerifier::class)->verify(googleIdToken($key));
})->throws(InvalidGoogleToken::class, 'Google sign-in is not configured.');

test('Google\'s keys are fetched once and then served from the cache', function () {
    $key = fakeGoogleSigningKey();
    $verifier = app(GoogleIdTokenVerifier::class);

    $verifier->verify(googleIdToken($key));
    $verifier->verify(googleIdToken($key));

    Http::assertSentCount(1);
});
