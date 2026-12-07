<?php

use App\Exceptions\InvalidGoogleToken;
use App\Models\User;
use App\Support\Auth\GoogleAccount;
use App\Support\Auth\GoogleIdTokenVerifier;
use Mockery\MockInterface;

/**
 * Make Google accept the token "valid-token" as the given account.
 */
function googleAccepts(GoogleAccount $account): void
{
    test()->mock(GoogleIdTokenVerifier::class, fn (MockInterface $mock) => $mock
        ->shouldReceive('verify')
        ->with('valid-token')
        ->andReturn($account));
}

test('a first Google sign-in creates a verified account and returns a working token', function () {
    googleAccepts(new GoogleAccount(id: 'g-100', email: 'aziza@example.com', name: 'Aziza'));

    $response = $this->postJson(route('api.v1.auth.google'), [
        'id_token' => 'valid-token',
        'device_name' => 'Pixel 9',
    ]);

    $response->assertCreated()->assertJsonPath('user.email', 'aziza@example.com');
    $user = User::query()->where('email', 'aziza@example.com')->sole();
    expect($user)
        ->name->toBe('Aziza')
        ->google_id->toBe('g-100')
        ->email_verified_at->not->toBeNull();

    $this->withToken($response->json('token'))
        ->getJson(route('api.v1.user'))
        ->assertOk()
        ->assertJsonPath('data.id', $user->id);
});

test('a returning Google user is signed in to the same account even if their email changed', function () {
    $user = User::factory()->create(['google_id' => 'g-100', 'email' => 'old@example.com']);
    googleAccepts(new GoogleAccount(id: 'g-100', email: 'new@example.com', name: 'Aziza'));

    $response = $this->postJson(route('api.v1.auth.google'), [
        'id_token' => 'valid-token',
        'device_name' => 'Pixel 9',
    ]);

    $response->assertOk()->assertJsonPath('user.id', $user->id);
    $this->assertDatabaseCount('users', 1);
});

test('an account registered with the same email is linked instead of duplicated', function () {
    $user = User::factory()->unverified()->create(['email' => 'aziza@example.com']);
    googleAccepts(new GoogleAccount(id: 'g-100', email: 'aziza@example.com', name: 'Aziza'));

    $response = $this->postJson(route('api.v1.auth.google'), [
        'id_token' => 'valid-token',
        'device_name' => 'Pixel 9',
    ]);

    $response->assertOk()->assertJsonPath('user.id', $user->id);
    $this->assertDatabaseCount('users', 1);
    expect($user->refresh())
        ->google_id->toBe('g-100')
        ->email_verified_at->not->toBeNull();
});

test('a token Google does not vouch for returns 422 and creates nothing', function () {
    $this->mock(GoogleIdTokenVerifier::class, fn (MockInterface $mock) => $mock
        ->shouldReceive('verify')
        ->andThrow(new InvalidGoogleToken('The Google token could not be verified.')));

    $response = $this->postJson(route('api.v1.auth.google'), [
        'id_token' => 'forged-token',
        'device_name' => 'Pixel 9',
    ]);

    $response->assertUnprocessable()
        ->assertJsonValidationErrors(['id_token' => 'Google orqali kirib bo‘lmadi. Qaytadan urinib ko‘ring.']);
    $this->assertDatabaseCount('users', 0);
});

test('Google sign-in returns 422 for an account protected by two-factor authentication', function () {
    $user = User::factory()->withTwoFactor()->create(['email' => 'aziza@example.com']);
    googleAccepts(new GoogleAccount(id: 'g-100', email: 'aziza@example.com', name: 'Aziza'));

    $response = $this->postJson(route('api.v1.auth.google'), [
        'id_token' => 'valid-token',
        'device_name' => 'Pixel 9',
    ]);

    $response->assertUnprocessable()->assertJsonValidationErrors('id_token');
    expect($user->refresh()->google_id)->toBeNull()
        ->and($user->tokens()->count())->toBe(0);
});

test('Google sign-in returns 422 without a token', function () {
    $response = $this->postJson(route('api.v1.auth.google'), ['device_name' => 'Pixel 9']);

    $response->assertUnprocessable()->assertJsonValidationErrors('id_token');
});
