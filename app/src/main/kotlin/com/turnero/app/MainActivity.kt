package com.turnero.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.turnero.app.core.notification.turnoIdDeNotificacion
import com.turnero.app.ui.navigation.TurneroNavGraph
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.turnero.app.ui.theme.AparienciaViewModel
import com.turnero.app.ui.theme.TurneroTheme
import com.turnero.app.ui.theme.esOscura
import dagger.hilt.android.AndroidEntryPoint
import java.util.UUID

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /**
     * Turno que pidió abrir una notificación de recordatorio y que el grafo todavía no
     * navegó. Se consume una vez: después de navegar vuelve a `null`.
     */
    private var turnoDesdeNotificacion by mutableStateOf<UUID?>(null)

    private val aparienciaViewModel: AparienciaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Tras una recreación (rotación) el intent es el mismo de antes y la navegación ya
        // está en el back stack restaurado: volver a leerlo apilaría el detalle dos veces.
        if (savedInstanceState == null) {
            turnoDesdeNotificacion = turnoIdDeNotificacion(intent)
        }
        setContent {
            // Hasta leer la preferencia (milisegundos) se ve el fondo de la ventana: mejor
            // eso que un frame con el tema equivocado.
            val apariencia = aparienciaViewModel.apariencia.collectAsStateWithLifecycle().value
                ?: return@setContent
            val oscura = apariencia.esOscura()
            // `enableEdgeToEdge()` elige el color de los íconos de las barras del sistema por el
            // modo del teléfono; con un tema forzado hay que decírselo, o quedan ilegibles.
            DisposableEffect(oscura) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { oscura },
                    navigationBarStyle = SystemBarStyle.auto(SCRIM_CLARO, SCRIM_OSCURO) { oscura },
                )
                onDispose {}
            }
            TurneroTheme(darkTheme = oscura, dynamicColor = apariencia.colorDinamico) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    TurneroNavGraph(
                        turnoDesdeNotificacion = turnoDesdeNotificacion,
                        onTurnoDesdeNotificacionAbierto = { turnoDesdeNotificacion = null },
                    )
                }
            }
        }
    }

    /** La notificación llega acá si la app ya estaba abierta (`SINGLE_TOP`). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        turnoIdDeNotificacion(intent)?.let { turnoDesdeNotificacion = it }
    }
}

/** Scrims de la barra de navegación con 3 botones: los mismos defaults de `enableEdgeToEdge()`. */
private val SCRIM_CLARO = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val SCRIM_OSCURO = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
