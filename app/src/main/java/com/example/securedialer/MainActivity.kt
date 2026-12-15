package com.example.securedialer

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.securedialer.contacts.ContactNumber
import com.example.securedialer.settings.RecordingSettings
import com.example.securedialer.settings.SettingsRepository
import com.example.securedialer.settings.ThemeMode
import com.example.securedialer.ui.DialerApp
import com.example.securedialer.ui.theme.SecureDialerTheme

class MainActivity : ComponentActivity() {

    private var initialDialNumber by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        initialDialNumber = extractValidatedTelNumber(intent)
        setContent {
            val repo = remember { SettingsRepository(applicationContext) }
            val prefs by repo.settings.collectAsState(initial = RecordingSettings())
            val systemDark = isSystemInDarkTheme()
            val dark = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            SecureDialerTheme(darkTheme = dark) {
                DialerApp(initialDialNumber = initialDialNumber)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        initialDialNumber = extractValidatedTelNumber(intent)
    }

    private fun extractValidatedTelNumber(intent: Intent?): String? {
        val data = intent?.data ?: return null
        if (data.scheme != "tel") return null
        return ContactNumber.dialable(data.schemeSpecificPart)
    }
}
