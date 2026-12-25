package uz.simulator.piano

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import uz.simulator.piano.ui.PianoNavHost
import uz.simulator.piano.ui.theme.PianoTheme

class MainActivity : ComponentActivity() {
    private val container get() = (application as PianoApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        drawEdgeToEdge()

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

    /**
     * Draw behind the system bars and the display cutout on every Android version.
     * Android 15+ does this itself (targetSdk 35+); this keeps older versions the same.
     * It avoids the bar-colour and SHORT_EDGES APIs that Android 15 deprecated:
     * the bars stay hidden, and PianoNavHost pads the content by the cutout insets.
     */
    private fun drawEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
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
