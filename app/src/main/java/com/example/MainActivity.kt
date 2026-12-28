package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.AstraAiScreen
import com.example.ui.theme.AstraAiTheme
import com.example.viewmodel.AstraAiViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory App Check configuration with launch intent BEFORE UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val viewModel: AstraAiViewModel by viewModels()

        setContent {
            AstraAiTheme {
                AstraAiScreen(viewModel = viewModel)
            }
        }
    }
}
