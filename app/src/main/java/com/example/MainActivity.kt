package com.example

import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.MatematikakScreen
import com.example.ui.theme.MatematikakTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    // Allows inspecting the embedded site with chrome://inspect in debug builds only.
    WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
    setContent {
      MatematikakTheme {
        MatematikakScreen()
      }
    }
  }
}
