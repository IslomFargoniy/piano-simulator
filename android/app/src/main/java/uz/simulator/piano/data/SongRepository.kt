package uz.simulator.piano.data

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Songs come from the server and are copied to disk, so everything that was
 * opened once keeps working offline. Scores are only saved for signed-in players.
 */
class SongRepository(
    private val api: PianoApi,
    private val json: Json,
    private val cacheDir: File,
) {
    suspend fun songs(): Result<List<Song>> = cached(
        file = File(cacheDir, "songs.json"),
        fetch = { api.songs().data },
        encode = { json.encodeToString(ListSerializer(Song.serializer()), it) },
        decode = { json.decodeFromString(ListSerializer(Song.serializer()), it) },
    )

    suspend fun song(slug: String): Result<Song> = cached(
        file = File(cacheDir, "song-$slug.json"),
        fetch = { api.song(slug).data },
        encode = { json.encodeToString(Song.serializer(), it) },
        decode = { json.decodeFromString(Song.serializer(), it) },
    )

    /** @return the player's best score for the song after this run. */
    suspend fun saveScore(slug: String, score: Int): Result<Int> =
        runCatching { api.saveScore(slug, ScoreRequest(score)).data.bestScore }

    /** Network first; the last saved copy only when the network fails. */
    private suspend fun <T> cached(
        file: File,
        fetch: suspend () -> T,
        encode: (T) -> String,
        decode: (String) -> T,
    ): Result<T> = withContext(Dispatchers.IO) {
        runCatching { fetch() }
            .onSuccess { value -> runCatching { file.writeText(encode(value)) } }
            .recoverCatching { networkError ->
                if (!file.exists()) {
                    throw networkError
                }

                decode(file.readText())
            }
    }
}
