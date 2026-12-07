package uz.simulator.piano

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import uz.simulator.piano.ui.PianoNavHost
import uz.simulator.piano.ui.theme.PianoTheme

class MainActivity : ComponentActivity() {
    private val container get() = (application as PianoApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // A piano needs the whole screen: hide the system bars (a swipe shows them briefly).
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            PianoTheme {
                PianoNavHost(container)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        container.piano.resume()
    }

    override fun onStop() {
        container.piano.pause()
        super.onStop()
    }
}
