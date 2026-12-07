#!/usr/bin/env bash
# Serverda sayt foydalanuvchisi nomidan ishga tushiriladi: ~/piano-app/scripts/deploy.sh
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH="${PHP_BIN_DIR:-/opt/php83/bin}:$PATH"

php artisan down --retry=15 || true
trap 'php artisan up' EXIT

git pull --ff-only
composer install --no-dev --optimize-autoloader --no-interaction --no-progress
# Wayfinder build paytida route'larni o'qiydi — eski route keshi yangi route'larni yashirmasin
php artisan optimize:clear
npm ci --no-audit --no-fund
npm run build
php artisan migrate --force
# Qo'shiqlar kutubxonasi: slug bo'yicha yangilanadi, qayta ishga tushirish xavfsiz
php artisan db:seed --class=SongSeeder --force
php artisan optimize
