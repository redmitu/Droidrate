package com.droidrate.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.droidrate.app.ui.navigation.DroidrateNav
import com.droidrate.app.ui.theme.DroidrateTheme
import com.droidrate.app.viewmodel.DroidrateViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: DroidrateViewModel = viewModel()
            val state by viewModel.state.collectAsState()
            DroidrateTheme(theme = state.settings?.darkTheme ?: com.droidrate.app.data.local.DarkTheme.SYSTEM) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    DroidrateNav(state = state, viewModel = viewModel)
                }
            }
        }
    }
}
