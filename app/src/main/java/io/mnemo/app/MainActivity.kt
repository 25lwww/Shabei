package io.mnemo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import io.mnemo.app.ui.nav.MnemoRoot

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer 未注入") }

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MnemoApp).container
        setContent {
            CompositionLocalProvider(LocalContainer provides container) {
                MnemoRoot()
            }
        }
    }
}
