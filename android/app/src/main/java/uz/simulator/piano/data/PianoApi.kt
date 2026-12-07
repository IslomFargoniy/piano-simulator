package uz.simulator.piano.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** The server's mobile API (https://piano.simulator.uz/api/v1). */
interface PianoApi {
    @GET("songs")
    suspend fun songs(): DataEnvelope<List<Song>>

    @GET("songs/{slug}")
    suspend fun song(@Path("slug") slug: String): DataEnvelope<Song>

    @POST("auth/google")
    suspend fun googleLogin(@Body body: GoogleLoginRequest): AuthResponse

    @POST("logout")
    suspend fun logout(): Response<Unit>

    @DELETE("user")
    suspend fun deleteAccount(): Response<Unit>

    @POST("songs/{slug}/progress")
    suspend fun saveScore(@Path("slug") slug: String, @Body body: ScoreRequest): DataEnvelope<ProgressRecord>
}
