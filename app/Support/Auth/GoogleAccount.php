<?php

namespace App\Support\Auth;

/**
 * The parts of a verified Google ID token the application uses.
 */
final readonly class GoogleAccount
{
    public function __construct(
        public string $id,
        public string $email,
        public string $name,
    ) {}
}
