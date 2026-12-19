package com.nikhidev.smstacker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nikhidev.smstacker.data.AppSettings
import com.nikhidev.smstacker.data.DataStoreSettingsRepository
import com.nikhidev.smstacker.ui.navigation.SmsTrackerNavHost
import com.nikhidev.smstacker.ui.theme.SmsTrackerTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val repository = remember { DataStoreSettingsRepository(applicationContext) }
            val settings by repository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            val isDarkTheme = settings.darkMode ?: isSystemInDarkTheme()
            val scope = rememberCoroutineScope()

            SmsTrackerTheme(darkTheme = isDarkTheme) {
                SmsTrackerNavHost(
                    repository = repository,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = {
                        scope.launch { repository.setDarkMode(!isDarkTheme) }
                    }
                )
            }
        }
    }
}
