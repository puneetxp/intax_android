package `in`.intax.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import `in`.intax.app.ui.navigation.IntaxAppRoot
import `in`.intax.app.ui.theme.IntaxTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as IntaxApplication).container.repository
        setContent {
            IntaxTheme {
                IntaxAppRoot(repository = repository)
            }
        }
    }
}
