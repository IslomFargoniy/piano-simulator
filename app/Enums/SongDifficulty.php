<?php

namespace App\Enums;

enum SongDifficulty: int
{
    case Easy = 1;
    case Medium = 2;
    case Hard = 3;

    public function label(): string
    {
        return match ($this) {
            self::Easy => 'Oson',
            self::Medium => 'O‘rta',
            self::Hard => 'Qiyin',
        };
    }
}
