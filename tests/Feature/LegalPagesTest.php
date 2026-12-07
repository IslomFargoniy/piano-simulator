<?php

use Inertia\Testing\AssertableInertia as Assert;

test('the privacy policy is public and shows the contact email', function () {
    config(['app.contact_email' => 'hello@example.com']);

    $response = $this->get(route('privacy'));

    $response->assertOk()->assertInertia(fn (Assert $page) => $page
        ->component('legal/privacy')
        ->where('contactEmail', 'hello@example.com'));
});

test('the account deletion instructions are public and show the contact email', function () {
    config(['app.contact_email' => 'hello@example.com']);

    $response = $this->get(route('delete-account'));

    $response->assertOk()->assertInertia(fn (Assert $page) => $page
        ->component('legal/delete-account')
        ->where('contactEmail', 'hello@example.com'));
});
