package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ai.configureAppCheck
import com.example.notifications.NotificationHelper
import com.example.ui.NoStudaApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        // Safe notification channel initialization wrapped in try/catch
        NotificationHelper.ensureChannelSafely(this)

        enableEdgeToEdge()
        setContent {
            NoStudaApp()
        }
    }
}
