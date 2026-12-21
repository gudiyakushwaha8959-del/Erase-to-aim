package com.example

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.game.GameViewModel
import com.example.ui.GameScreen
import com.example.ui.theme.EraseToAimTheme

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            EraseToAimTheme {
                GameScreen(viewModel = gameViewModel)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        gameViewModel.unlockAudio()
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        gameViewModel.onForegroundChanged(true)
    }

    override fun onPause() {
        gameViewModel.onForegroundChanged(false)
        super.onPause()
    }
}
