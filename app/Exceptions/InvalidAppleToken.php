<?php

namespace App\Exceptions;

use Exception;

/**
 * Thrown when an Apple identity token cannot be trusted: bad signature,
 * expired, or issued for another app.
 */
class InvalidAppleToken extends Exception {}
