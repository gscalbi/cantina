package ar.com.cfbc.cantina

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme

/** Solo en debug: pantalla de muestra del tema, los íconos, los componentes y los platos. */
class DesignSampleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            CantinaTheme {
                DesignSampleScreen()
            }
        }
    }
}
