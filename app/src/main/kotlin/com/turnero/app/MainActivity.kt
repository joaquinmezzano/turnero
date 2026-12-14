package com.turnero.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.turnero.app.core.notification.turnoIdDeNotificacion
import com.turnero.app.ui.navigation.TurneroNavGraph
import com.turnero.app.ui.theme.TurneroTheme
import dagger.hilt.android.AndroidEntryPoint
import java.util.UUID

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /**
     * Turno que pidió abrir una notificación de recordatorio y que el grafo todavía no
     * navegó. Se consume una vez: después de navegar vuelve a `null`.
     */
    private var turnoDesdeNotificacion by mutableStateOf<UUID?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Tras una recreación (rotación) el intent es el mismo de antes y la navegación ya
        // está en el back stack restaurado: volver a leerlo apilaría el detalle dos veces.
        if (savedInstanceState == null) {
            turnoDesdeNotificacion = turnoIdDeNotificacion(intent)
        }
        setContent {
            TurneroTheme {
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
