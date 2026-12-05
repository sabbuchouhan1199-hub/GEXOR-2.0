package com.gexor.runtime

import android.os.Bundle
import android.content.res.Configuration
import androidx.core.graphics.drawable.toDrawable
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.gexor.runtime.data.preferences.*
import com.gexor.runtime.ui.components.revealWordmark
import com.gexor.runtime.ui.navigation.GexorShell
import com.gexor.runtime.ui.screens.CredentialSettings
import com.gexor.runtime.ui.screens.ChatState
import com.gexor.runtime.ui.theme.GexorTheme

class MainActivity : ComponentActivity() {
    private val updates by viewModels<com.gexor.runtime.channel.ChannelTools>()
    private val chat by viewModels<ChatState>()

    private val credentials by viewModels<CredentialSettings>()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        Diagnostics.initialize(this)
        Diagnostics.event("activity_create_orientation_" + resources.configuration.orientation)
        if (savedInstanceState == null) splash.revealWordmark()
        val providerPrefs = getSharedPreferences("provider", MODE_PRIVATE)
        chat.configure(com.gexor.runtime.provider.GeminiProvider(com.gexor.runtime.data.credentials.CredentialStore(applicationContext)), providerPrefs.getBoolean("gemini", false), providerPrefs.getString("epoch", "initial") ?: "initial")
        chat.attach(com.gexor.runtime.data.history.HistoryStore(applicationContext))
        val preferences = AppearancePreferences(this)
        val initialAppearance = preferences.read()
        val initialDark = when (initialAppearance) {
            Appearance.SYSTEM -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            Appearance.LIGHT -> false
            Appearance.DARK -> true
        }
        window.setBackgroundDrawable((if (initialDark) 0xFF101010.toInt() else 0xFFFAFAFA.toInt()).toDrawable())
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    updates.checkAutomatically()
                    delay(60_000L)
                }
            }
        }
        setContent {
            var appearance by remember { mutableStateOf(initialAppearance) }
            val dark = when (appearance) {
                Appearance.SYSTEM -> isSystemInDarkTheme()
                Appearance.LIGHT -> false
                Appearance.DARK -> true
            }
            DisposableEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                onDispose { }
            }
            GexorTheme(dark) {
                GexorShell(chat, credentials, appearance, updates) {
                    Diagnostics.event("appearance_" + it.name)
                    preferences.write(it)
                    appearance = it
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Diagnostics.event("activity_start")
    }
    override fun onStop() {
        Diagnostics.event("activity_stop")
        chat.checkpoint()
        super.onStop()
    }
    override fun onDestroy() {
        Diagnostics.event(if (isChangingConfigurations) "activity_recreate" else "activity_destroy")
        super.onDestroy()
    }
}
