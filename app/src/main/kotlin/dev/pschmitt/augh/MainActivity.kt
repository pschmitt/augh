package dev.pschmitt.augh

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

class MainActivity : ComponentActivity() {
    private var incomingIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val reportPreferences =
            getSharedPreferences(LibraryStore.OLD_PREFERENCES, Context.MODE_PRIVATE)
        SentryReporting.apply(
            this,
            reportPreferences.getBoolean(SentryReporting.PREFERENCE_KEY, true),
        )
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        // Coming back from the list of recent apps is not another request to show something
        val fromRecents = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        incomingIntent = if (savedInstanceState == null && !fromRecents) intent else null
        setContent {
            AughTheme { AughApp(this, incomingIntent, onIntentHandled = { incomingIntent = null }) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        incomingIntent = intent
    }
}
