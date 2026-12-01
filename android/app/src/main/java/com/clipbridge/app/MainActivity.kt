package com.clipbridge.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.clipbridge.app.ui.ClipBridgeTheme
import com.clipbridge.app.ui.MainScreen
import com.clipbridge.app.ui.MainViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ClipBridgeTheme {
                MainScreen(viewModel)
            }
        }
    }
}
