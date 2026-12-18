<?php

namespace App\Http\Controllers\Api\V1;

use App\Actions\Fortify\CreateNewUser;
use App\Exceptions\InvalidAppleToken;
use App\Exceptions\InvalidGoogleToken;
use App\Http\Controllers\Controller;
use App\Http\Requests\Api\V1\AppleLoginRequest;
use App\Http\Requests\Api\V1\GoogleLoginRequest;
use App\Http\Requests\Api\V1\LoginRequest;
use App\Http\Resources\UserResource;
use App\Models\User;
use App\Support\Auth\AppleIdTokenVerifier;
use App\Support\Auth\GoogleIdTokenVerifier;
use Illuminate\Auth\Events\Registered;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;
use Illuminate\Validation\ValidationException;

class AuthController extends Controller
{
    /**
     * Create an account and sign the device in.
     */
    public function register(Request $request, CreateNewUser $creator): JsonResponse
    {
        $request->validate(['device_name' => ['required', 'string', 'max:255']]);

        $user = $creator->create($request->only(['name', 'email', 'password', 'password_confirmation']));

        event(new Registered($user));

        return $this->tokenResponse($user, $request->string('device_name')->value())->setStatusCode(201);
    }

    /**
     * Exchange an email and password for an API token.
     */
    public function login(LoginRequest $request): JsonResponse
    {
        $user = User::query()->where('email', $request->string('email')->lower()->value())->first();

        if ($user === null || ! Hash::check($request->string('password')->value(), $user->password)) {
            throw ValidationException::withMessages([
                'email' => 'Email yoki parol noto‘g‘ri.',
            ]);
        }

        $this->refuseTwoFactorAccount($user, 'email');

        return $this->tokenResponse($user, $request->string('device_name')->value());
    }

    /**
     * Sign in with a Google ID token, creating the account on first use.
     *
     * An existing account with the same (Google-verified) email is linked
     * rather than duplicated.
     */
    public function google(GoogleLoginRequest $request, GoogleIdTokenVerifier $verifier): JsonResponse
    {
        try {
            $google = $verifier->verify($request->string('id_token')->value());
        } catch (InvalidGoogleToken) {
            throw ValidationException::withMessages([
                'id_token' => 'Google orqali kirib bo‘lmadi. Qaytadan urinib ko‘ring.',
            ]);
        }

        $user = User::query()->where('google_id', $google->id)->first()
            ?? User::query()->where('email', $google->email)->first();

        if ($user === null) {
            $user = User::query()->forceCreate([
                'name' => $google->name,
                'email' => $google->email,
                'google_id' => $google->id,
                'email_verified_at' => now(),
                'password' => Str::random(40),
            ]);
        } else {
            $this->refuseTwoFactorAccount($user, 'id_token');

            $user->forceFill([
                'google_id' => $google->id,
                'email_verified_at' => $user->email_verified_at ?? now(),
            ])->save();
        }

        return $this->tokenResponse($user, $request->string('device_name')->value())
            ->setStatusCode($user->wasRecentlyCreated ? 201 : 200);
    }

    /**
     * Sign in with an Apple identity token, creating the account on first use.
     *
     * An existing account with the same (Apple-verified) email is linked
     * rather than duplicated. Apple shares the person's name only on their
     * first sign-in, so the app forwards it in that request.
     */
    public function apple(AppleLoginRequest $request, AppleIdTokenVerifier $verifier): JsonResponse
    {
        try {
            $apple = $verifier->verify($request->string('identity_token')->value());
        } catch (InvalidAppleToken) {
            throw ValidationException::withMessages([
                'identity_token' => 'Apple orqali kirib bo‘lmadi. Qaytadan urinib ko‘ring.',
            ]);
        }

        $user = User::query()->where('apple_id', $apple->id)->first()
            ?? ($apple->email === null ? null : User::query()->where('email', $apple->email)->first());

        if ($user === null) {
            if ($apple->email === null) {
                throw ValidationException::withMessages([
                    'identity_token' => 'Apple email manzilni bermadi. Iltimos, email bilan kirishga ruxsat bering.',
                ]);
            }

            $name = trim($request->string('name')->value());

            $user = User::query()->forceCreate([
                'name' => $name !== '' ? $name : Str::before($apple->email, '@'),
                'email' => $apple->email,
                'apple_id' => $apple->id,
                'email_verified_at' => now(),
                'password' => Str::random(40),
            ]);
        } else {
            $this->refuseTwoFactorAccount($user, 'identity_token');

            $user->forceFill([
                'apple_id' => $apple->id,
                'email_verified_at' => $user->email_verified_at ?? now(),
            ])->save();
        }

        return $this->tokenResponse($user, $request->string('device_name')->value())
            ->setStatusCode($user->wasRecentlyCreated ? 201 : 200);
    }

    /**
     * Show the signed-in user.
     */
    public function user(Request $request): UserResource
    {
        return new UserResource($request->user());
    }

    /**
     * Revoke the token this request was made with.
     */
    public function logout(Request $request): Response
    {
        $request->user()->currentAccessToken()->delete();

        return response()->noContent();
    }

    /**
     * Delete the signed-in account with its results and every token.
     */
    public function destroy(Request $request): Response
    {
        $request->user()->delete();

        return response()->noContent();
    }

    /**
     * A token would skip the second factor, so such accounts stay web-only.
     */
    private function refuseTwoFactorAccount(User $user, string $field): void
    {
        if ($user->two_factor_confirmed_at !== null) {
            throw ValidationException::withMessages([
                $field => 'Bu akkauntda ikki bosqichli himoya yoqilgan. Ilovaga kirish uchun uni saytda o‘chiring.',
            ]);
        }
    }

    private function tokenResponse(User $user, string $deviceName): JsonResponse
    {
        return response()->json([
            'token' => $user->createToken($deviceName)->plainTextToken,
            'user' => new UserResource($user),
        ]);
    }
}
