package ru.rashody.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ru.rashody.app.ui.navigation.FinansNavHost
import ru.rashody.app.ui.theme.FinansTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FinansTheme {
                FinansNavHost()
            }
        }
    }
}
