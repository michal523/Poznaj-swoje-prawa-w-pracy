package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.example.ai.configureAppCheck
import com.example.ui.AtlasApp
import com.example.ui.theme.AtlasPrawaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check before any UI, ViewModels, or AI operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            AtlasPrawaTheme {
                val container = remember(applicationContext) {
                    AtlasAppContainer(applicationContext)
                }
                AtlasApp(container = container)
            }
        }
    }
}
