<?php

use App\Models\SongProgress;
use App\Models\User;
use Laravel\Sanctum\PersonalAccessToken;
use Laravel\Sanctum\Sanctum;

test('registering creates the account and returns a working token', function () {
    $response = $this->postJson(route('api.v1.register'), [
        'name' => 'Aziza',
        'email' => 'aziza@example.com',
        'password' => 'a-long-secret-phrase',
        'password_confirmation' => 'a-long-secret-phrase',
        'device_name' => 'Pixel 9',
    ]);

    $response->assertCreated()->assertJsonPath('user.email', 'aziza@example.com');
    $this->assertDatabaseHas('users', ['email' => 'aziza@example.com', 'name' => 'Aziza']);

    $this->withToken($response->json('token'))
        ->getJson(route('api.v1.user'))
        ->assertOk()
        ->assertJsonPath('data.name', 'Aziza');
});

test('registering returns 422 when the email is already taken', function () {
    User::factory()->create(['email' => 'taken@example.com']);

    $response = $this->postJson(route('api.v1.register'), [
        'name' => 'Someone',
        'email' => 'taken@example.com',
        'password' => 'a-long-secret-phrase',
        'password_confirmation' => 'a-long-secret-phrase',
        'device_name' => 'Pixel 9',
    ]);

    $response->assertUnprocessable()->assertJsonValidationErrors('email');
    $this->assertDatabaseCount('users', 1);
});

test('logging in with the right password returns a token named after the device', function () {
    $user = User::factory()->create();

    $response = $this->postJson(route('api.v1.login'), [
        'email' => $user->email,
        'password' => 'password',
        'device_name' => 'Pixel 9',
    ]);

    $response->assertOk()->assertJsonPath('user.id', $user->id);
    expect($response->json('token'))->toBeString()->not->toBeEmpty()
        ->and($user->tokens()->sole()->name)->toBe('Pixel 9');
});

test('logging in returns 422 for a wrong password', function () {
    $user = User::factory()->create();

    $response = $this->postJson(route('api.v1.login'), [
        'email' => $user->email,
        'password' => 'wrong-password',
        'device_name' => 'Pixel 9',
    ]);

    $response->assertUnprocessable()
        ->assertJsonValidationErrors(['email' => 'Email yoki parol noto‘g‘ri.']);
    expect($user->tokens()->count())->toBe(0);
});

test('logging in returns 422 for an account protected by two-factor authentication', function () {
    $user = User::factory()->withTwoFactor()->create();

    $response = $this->postJson(route('api.v1.login'), [
        'email' => $user->email,
        'password' => 'password',
        'device_name' => 'Pixel 9',
    ]);

    $response->assertUnprocessable()->assertJsonValidationErrors('email');
    expect($user->tokens()->count())->toBe(0);
});

test('the user endpoint returns 401 without a token', function () {
    $this->getJson(route('api.v1.user'))->assertUnauthorized();
});

test('logging out revokes the token that was used', function () {
    $user = User::factory()->create();
    $token = $user->createToken('Pixel 9')->plainTextToken;

    $this->withToken($token)->postJson(route('api.v1.logout'))->assertNoContent();

    expect($user->tokens()->count())->toBe(0);
});

test('the user endpoint does not expose private account fields', function () {
    Sanctum::actingAs(User::factory()->create());

    $response = $this->getJson(route('api.v1.user'));

    $response->assertOk()->assertJsonMissingPath('data.password')
        ->assertJsonMissingPath('data.two_factor_secret')
        ->assertJsonMissingPath('data.remember_token');
});

test('deleting the account removes the user, their results and every token', function () {
    $user = User::factory()->create();
    $token = $user->createToken('Pixel 9')->plainTextToken;
    $user->createToken('Tablet');
    SongProgress::factory()->for($user)->create();
    $other = SongProgress::factory()->create();

    $this->withToken($token)->deleteJson(route('api.v1.user.destroy'))->assertNoContent();

    expect($user->fresh())->toBeNull()
        ->and(PersonalAccessToken::query()->count())->toBe(0)
        ->and(SongProgress::query()->pluck('id')->all())->toBe([$other->id]);
});

test('deleting the account returns 401 without a token', function () {
    $user = User::factory()->create();

    $this->deleteJson(route('api.v1.user.destroy'))->assertUnauthorized();

    expect($user->fresh())->not->toBeNull();
});
