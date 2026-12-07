<?php

namespace App\Exceptions;

use Exception;

/**
 * Thrown when a Google ID token cannot be trusted: bad signature, expired,
 * issued for another app, or carrying an unverified email.
 */
class InvalidGoogleToken extends Exception {}
