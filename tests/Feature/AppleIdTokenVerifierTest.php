<?php

use App\Exceptions\InvalidAppleToken;
use App\Support\Auth\AppleIdTokenVerifier;
use Firebase\JWT\JWT;
use Illuminate\Support\Facades\Http;

const APPLE_CLIENT_ID = 'uz.simulator.piano';

/**
 * Create a signing key and publish its public half as Apple's key set.
 */
function fakeAppleSigningKey(): OpenSSLAsymmetricKey
{
    $key = openssl_pkey_new(['private_key_bits' => 2048, 'private_key_type' => OPENSSL_KEYTYPE_RSA]);
    $rsa = openssl_pkey_get_details($key)['rsa'];

    Http::fake([
        'appleid.apple.com/auth/keys' => Http::response(['keys' => [[
            'kty' => 'RSA',
            'kid' => 'apple-test-key',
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
function appleIdentityToken(OpenSSLAsymmetricKey $key, array $overrides = []): string
{
    return JWT::encode([
        'iss' => 'https://appleid.apple.com',
        'aud' => APPLE_CLIENT_ID,
        'sub' => '001234.abcdef.0987',
        'email' => 'Aziza@PrivateRelay.AppleID.com',
        'email_verified' => 'true',
        'iat' => time() - 10,
        'exp' => time() + 3600,
        ...$overrides,
    ], $key, 'RS256', 'apple-test-key');
}

beforeEach(function () {
    config(['services.apple.client_id' => APPLE_CLIENT_ID]);
});

test('a token signed by Apple for this app yields the account', function () {
    $key = fakeAppleSigningKey();

    $account = app(AppleIdTokenVerifier::class)->verify(appleIdentityToken($key));

    expect($account)
        ->id->toBe('001234.abcdef.0987')
        ->email->toBe('aziza@privaterelay.appleid.com');
});

test('the email is accepted whether Apple marks it verified with a boolean or a string', function (mixed $verified, ?string $email) {
    $key = fakeAppleSigningKey();

    $account = app(AppleIdTokenVerifier::class)->verify(appleIdentityToken($key, ['email_verified' => $verified]));

    expect($account->email)->toBe($email);
})->with([
    'boolean true' => [true, 'aziza@privaterelay.appleid.com'],
    'string true' => ['true', 'aziza@privaterelay.appleid.com'],
    'string false' => ['false', null],
]);

test('a token without an email still yields the account id', function () {
    $key = fakeAppleSigningKey();

    $account = app(AppleIdTokenVerifier::class)->verify(appleIdentityToken($key, ['email' => null, 'email_verified' => null]));

    expect($account)
        ->id->toBe('001234.abcdef.0987')
        ->email->toBeNull();
});

test('a token with a wrong claim is rejected', function (array $overrides) {
    $key = fakeAppleSigningKey();

    app(AppleIdTokenVerifier::class)->verify(appleIdentityToken($key, $overrides));
})->throws(InvalidAppleToken::class)->with([
    'issued for another app' => [['aud' => 'com.example.other']],
    'expired' => [['exp' => time() - 60]],
    'not issued by Apple' => [['iss' => 'https://evil.example.com']],
    'no subject' => [['sub' => '']],
]);

test('a token signed with a key Apple did not publish is rejected', function () {
    fakeAppleSigningKey();
    $attackerKey = openssl_pkey_new(['private_key_bits' => 2048, 'private_key_type' => OPENSSL_KEYTYPE_RSA]);

    app(AppleIdTokenVerifier::class)->verify(appleIdentityToken($attackerKey));
})->throws(InvalidAppleToken::class, 'The Apple token could not be verified.');

test('every token is rejected while Apple sign-in is not configured', function () {
    config(['services.apple.client_id' => null]);
    $key = fakeAppleSigningKey();

    app(AppleIdTokenVerifier::class)->verify(appleIdentityToken($key));
})->throws(InvalidAppleToken::class, 'Apple sign-in is not configured.');
