package uz.simulator.piano

import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import uz.simulator.piano.audio.Piano
import uz.simulator.piano.data.AuthRepository
import uz.simulator.piano.data.PianoApi
import uz.simulator.piano.data.SessionStore
import uz.simulator.piano.data.SongRepository

class PianoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.scope.launch { container.piano.load() }
    }
}

/** The app's long-lived objects, built once by hand. */
class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val json = Json { ignoreUnknownKeys = true }

    val sessions = SessionStore(context, scope)

    private val http = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder().header("Accept", "application/json")
            sessions.session.value?.let { request.header("Authorization", "Bearer ${it.token}") }

            chain.proceed(request.build())
        }
        .build()

    private val api: PianoApi = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(http)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(PianoApi::class.java)

    val songs = SongRepository(api, json, context.filesDir)
    val auth = AuthRepository(api, sessions)
    val piano = Piano(context)
}
