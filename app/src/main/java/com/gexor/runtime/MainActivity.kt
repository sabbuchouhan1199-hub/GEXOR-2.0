package com.gexor.runtime

import android.os.Bundle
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
    private val chat by viewModels<ChatState>()

    private val credentials by viewModels<CredentialSettings>()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) splash.revealWordmark()
        val preferences = AppearancePreferences(this)
        setContent {
            var appearance by remember { mutableStateOf(preferences.read()) }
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
                GexorShell(chat, credentials, appearance) {
                    preferences.write(it)
                    appearance = it
                }
            }
        }
    }
}
