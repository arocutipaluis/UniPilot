package com.unipilot.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.unipilot.app.ui.UniPilotViewModel
import com.unipilot.app.ui.navigation.UniPilotRootApp
import com.unipilot.app.ui.theme.UniPilotTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as UniPilotApp
        val factory = UniPilotViewModel.Factory(app.container)

        setContent {
            val viewModel: UniPilotViewModel = viewModel(factory = factory)
            UniPilotTheme {
                UniPilotRootApp(viewModel = viewModel)
            }
        }
    }
}
