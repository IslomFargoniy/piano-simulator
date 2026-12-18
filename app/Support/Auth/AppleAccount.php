<?php

namespace App\Support\Auth;

/**
 * The parts of a verified "Sign in with Apple" identity token the application uses.
 */
final readonly class AppleAccount
{
    public function __construct(
        public string $id,
        /** Null when Apple left the email out of the token. */
        public ?string $email,
    ) {}
}
