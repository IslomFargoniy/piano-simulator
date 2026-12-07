package uz.simulator.piano.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Times are milliseconds at the song's own tempo. */
@Serializable
data class SongNote(
    val midi: Int,
    val start: Int,
    val duration: Int,
    val hand: String,
) {
    val isLeftHand: Boolean get() = hand == "left"
}

@Serializable
data class Song(
    val id: Int,
    val slug: String,
    val title: String,
    val composer: String? = null,
    /** 1 easy, 2 medium, 3 hard. */
    val difficulty: Int,
    @SerialName("difficulty_label") val difficultyLabel: String,
    val bpm: Int,
    @SerialName("duration_ms") val durationMs: Int,
    /** MIDI pitches of the melody's opening, for the picture on the song card. */
    val preview: List<Int> = emptyList(),
    /** Present only for a signed-in player; null until the song is played. */
    @SerialName("best_score") val bestScore: Int? = null,
    /** Present only when one song is fetched. */
    val notes: List<SongNote>? = null,
)

@Serializable
data class DataEnvelope<T>(val data: T)

@Serializable
data class User(val id: Int, val name: String, val email: String)

@Serializable
data class AuthResponse(val token: String, val user: User)

@Serializable
data class GoogleLoginRequest(
    @SerialName("id_token") val idToken: String,
    @SerialName("device_name") val deviceName: String,
)

@Serializable
data class ScoreRequest(val score: Int)

@Serializable
data class ProgressRecord(
    @SerialName("song_id") val songId: Int,
    @SerialName("best_score") val bestScore: Int,
    val plays: Int,
)
