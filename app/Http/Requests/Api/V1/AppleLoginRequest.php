<?php

namespace App\Http\Requests\Api\V1;

use Illuminate\Contracts\Validation\ValidationRule;
use Illuminate\Foundation\Http\FormRequest;

class AppleLoginRequest extends FormRequest
{
    /**
     * Get the validation rules that apply to the request.
     *
     * @return array<string, ValidationRule|array<mixed>|string>
     */
    public function rules(): array
    {
        return [
            'identity_token' => ['required', 'string'],
            // Apple shares the name only on the very first sign-in, and the user may leave it out.
            'name' => ['nullable', 'string', 'max:255'],
            'device_name' => ['required', 'string', 'max:255'],
        ];
    }
}
