package com.carlostamayo.clasealvolante

import androidx.activity.enableEdgeToEdge
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import com.carlostamayo.clasealvolante.data.notifications.ResumenDiarioReceiver
import com.carlostamayo.clasealvolante.ui.AppNavigation
import com.carlostamayo.clasealvolante.ui.theme.ClaseAlVolanteTheme

class MainActivity : ComponentActivity() {

    /**
     * Pantalla a la que hay que saltar apenas abre la app, pedida desde una
     * notificación. Es un `mutableStateOf` para que también funcione cuando la
     * app ya estaba abierta y llega un `onNewIntent`.
     */
    private var destinoInicial = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Desde Android 15 la app dibuja detrás de las barras del sistema; esto
        // además ajusta el color de los íconos de la barra de estado al tema.
        enableEdgeToEdge()
        val container = (application as ClaseAlVolanteApp).container
        destinoInicial.value = destinoDe(intent)
        setContent {
            ClaseAlVolanteTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(
                        container = container,
                        destinoInicial = destinoInicial.value,
                        onDestinoConsumido = { destinoInicial.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        destinoInicial.value = destinoDe(intent)
    }

    /** Traduce los extras de la notificación a una ruta de navegación. */
    private fun destinoDe(intent: Intent?): String? = when {
        intent?.getBooleanExtra(
            ResumenDiarioReceiver.EXTRA_ABRIR_AVISOS, false
        ) == true -> Destinos.AVISOS_DEL_DIA
        else -> null
    }

    /** Rutas a las que puede apuntar una notificación. */
    object Destinos {
        const val AVISOS_DEL_DIA = "avisos_del_dia"
    }
}
