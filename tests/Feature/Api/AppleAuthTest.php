<?php

use App\Exceptions\InvalidAppleToken;
use App\Models\User;
use App\Support\Auth\AppleAccount;
use App\Support\Auth\AppleIdTokenVerifier;
use Mockery\MockInterface;

/**
 * Make Apple accept the token "valid-token" as the given account.
 */
function appleAccepts(AppleAccount $account): void
{
    test()->mock(AppleIdTokenVerifier::class, fn (MockInterface $mock) => $mock
        ->shouldReceive('verify')
        ->with('valid-token')
        ->andReturn($account));
}

test('a first Apple sign-in creates a verified account named as the app says and returns a working token', function () {
    appleAccepts(new AppleAccount(id: 'a-100', email: 'aziza@privaterelay.appleid.com'));

    $response = $this->postJson(route('api.v1.auth.apple'), [
        'identity_token' => 'valid-token',
        'name' => 'Aziza Karimova',
        'device_name' => 'iPhone 17',
    ]);

    $response->assertCreated()->assertJsonPath('user.email', 'aziza@privaterelay.appleid.com');
    $user = User::query()->where('apple_id', 'a-100')->sole();
    expect($user)
        ->name->toBe('Aziza Karimova')
        ->email_verified_at->not->toBeNull()
        ->and($user->tokens()->sole()->name)->toBe('iPhone 17');

    $this->withToken($response->json('token'))
        ->getJson(route('api.v1.user'))
        ->assertOk()
        ->assertJsonPath('data.id', $user->id);
});

test('a first Apple sign-in without a name is named after the email', function () {
    appleAccepts(new AppleAccount(id: 'a-100', email: 'aziza@privaterelay.appleid.com'));

    $this->postJson(route('api.v1.auth.apple'), [
        'identity_token' => 'valid-token',
        'name' => '  ',
        'device_name' => 'iPhone 17',
    ])->assertCreated();

    expect(User::query()->where('apple_id', 'a-100')->sole()->name)->toBe('aziza');
});

test('a returning Apple user is signed in to the same account even when Apple leaves the email out', function () {
    $user = User::factory()->create(['apple_id' => 'a-100', 'name' => 'Aziza']);
    appleAccepts(new AppleAccount(id: 'a-100', email: null));

    $response = $this->postJson(route('api.v1.auth.apple'), [
        'identity_token' => 'valid-token',
        'device_name' => 'iPhone 17',
    ]);

    $response->assertOk()->assertJsonPath('user.id', $user->id);
    $this->assertDatabaseCount('users', 1);
    expect($user->refresh()->name)->toBe('Aziza');
});

test('an account registered with the same email is linked instead of duplicated', function () {
    $user = User::factory()->unverified()->create(['email' => 'aziza@example.com', 'google_id' => 'g-100']);
    appleAccepts(new AppleAccount(id: 'a-100', email: 'aziza@example.com'));

    $response = $this->postJson(route('api.v1.auth.apple'), [
        'identity_token' => 'valid-token',
        'name' => 'Someone Else',
        'device_name' => 'iPhone 17',
    ]);

    $response->assertOk()->assertJsonPath('user.id', $user->id);
    $this->assertDatabaseCount('users', 1);
    expect($user->refresh())
        ->apple_id->toBe('a-100')
        ->google_id->toBe('g-100')
        ->name->not->toBe('Someone Else')
        ->email_verified_at->not->toBeNull();
});

test('a new Apple account without an email returns 422 and creates nothing', function () {
    appleAccepts(new AppleAccount(id: 'a-100', email: null));

    $response = $this->postJson(route('api.v1.auth.apple'), [
        'identity_token' => 'valid-token',
        'device_name' => 'iPhone 17',
    ]);

    $response->assertUnprocessable()->assertJsonValidationErrors('identity_token');
    $this->assertDatabaseCount('users', 0);
});

test('a token Apple does not vouch for returns 422 and creates nothing', function () {
    $this->mock(AppleIdTokenVerifier::class, fn (MockInterface $mock) => $mock
        ->shouldReceive('verify')
        ->andThrow(new InvalidAppleToken('The Apple token could not be verified.')));

    $response = $this->postJson(route('api.v1.auth.apple'), [
        'identity_token' => 'forged-token',
        'device_name' => 'iPhone 17',
    ]);

    $response->assertUnprocessable()
        ->assertJsonValidationErrors(['identity_token' => 'Apple orqali kirib bo‘lmadi. Qaytadan urinib ko‘ring.']);
    $this->assertDatabaseCount('users', 0);
});

test('Apple sign-in returns 422 for an account protected by two-factor authentication', function () {
    $user = User::factory()->withTwoFactor()->create(['email' => 'aziza@example.com']);
    appleAccepts(new AppleAccount(id: 'a-100', email: 'aziza@example.com'));

    $response = $this->postJson(route('api.v1.auth.apple'), [
        'identity_token' => 'valid-token',
        'device_name' => 'iPhone 17',
    ]);

    $response->assertUnprocessable()->assertJsonValidationErrors('identity_token');
    expect($user->refresh()->apple_id)->toBeNull()
        ->and($user->tokens()->count())->toBe(0);
});

test('Apple sign-in returns 422 without a token or device name', function () {
    $response = $this->postJson(route('api.v1.auth.apple'), []);

    $response->assertUnprocessable()->assertJsonValidationErrors(['identity_token', 'device_name']);
});
