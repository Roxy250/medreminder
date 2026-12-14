package com.yourname.medreminder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.yourname.medreminder.ui.navigation.AppNavHost
import com.yourname.medreminder.ui.theme.MedReminderTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MedReminderTheme {
                AppNavHost()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Restores the alarm if the system dropped it, and picks up permission changes.
        val app = application as MedReminderApp
        app.scope.launch { app.scheduler.sync() }
    }
}
