package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.studio.OwnThingsRepository
import com.example.ui.MirrorChessScreen
import com.example.ui.theme.MirrorChessTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    OwnThingsRepository.attachContext(this)
    enableEdgeToEdge()
    setContent {
      MirrorChessTheme {
        MirrorChessScreen()
      }
    }
  }
}
