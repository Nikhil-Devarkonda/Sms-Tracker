package com.nikhidev.smstacker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nikhidev.smstacker.ui.navigation.SmsTrackerNavHost
import com.nikhidev.smstacker.ui.theme.SmsTrackerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmsTrackerTheme {
                SmsTrackerNavHost()
            }
        }
    }
}
