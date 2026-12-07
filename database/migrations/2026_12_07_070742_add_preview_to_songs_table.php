<?php

use App\Models\Song;
use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    /**
     * Run the migrations.
     */
    public function up(): void
    {
        Schema::table('songs', function (Blueprint $table) {
            $table->json('preview')->nullable()->after('duration_ms');
        });

        foreach (DB::table('songs')->get(['id', 'notes']) as $song) {
            DB::table('songs')->where('id', $song->id)->update([
                'preview' => json_encode(Song::previewOf(json_decode($song->notes, true))),
            ]);
        }
    }

    /**
     * Reverse the migrations.
     */
    public function down(): void
    {
        Schema::table('songs', function (Blueprint $table) {
            $table->dropColumn('preview');
        });
    }
};
