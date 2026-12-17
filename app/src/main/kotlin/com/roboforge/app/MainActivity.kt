package com.roboforge.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.roboforge.app.ui.RoboForgeApp
import com.roboforge.app.ui.RoboForgeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent { RoboForgeTheme { RoboForgeApp(viewModel) } }
    }

    override fun onStop() {
        // The system may kill a stopped app without further notice.
        viewModel.autosaveNow()
        super.onStop()
    }
}
