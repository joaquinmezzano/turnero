package com.turnero.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.turnero.app.R
import com.turnero.app.core.intent.ContactIntents
import com.turnero.app.core.intent.abrirContacto
import com.turnero.app.domain.contacto.DestinosContacto

/**
 * Botones de contacto con el cliente: llamar, WhatsApp, SMS y email. Solo pinta los que
 * tienen destino. Lanzar el `Intent` es de Android y por eso vive acá y no en un ViewModel.
 *
 * @param mensaje texto precargado en WhatsApp, SMS y email (`null` = sin texto).
 * @param onSinApp se llama cuando ninguna app atiende el intent, para avisar en un snackbar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccionesContacto(
    destinos: DestinosContacto,
    mensaje: String?,
    asunto: String?,
    onSinApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val abrir: (android.content.Intent) -> Unit = { if (!context.abrirContacto(it)) onSinApp() }
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        destinos.telefono?.let { numero ->
            BotonContacto(Icons.Filled.Call, R.string.contacto_llamar) { abrir(ContactIntents.llamar(numero)) }
        }
        destinos.whatsapp?.let { numero ->
            BotonContacto(Icons.AutoMirrored.Filled.Chat, R.string.contacto_whatsapp) {
                abrir(ContactIntents.whatsapp(numero, mensaje))
            }
        }
        destinos.telefono?.let { numero ->
            BotonContacto(Icons.Filled.Sms, R.string.contacto_sms) { abrir(ContactIntents.sms(numero, mensaje)) }
        }
        destinos.email?.let { direccion ->
            BotonContacto(Icons.Filled.Email, R.string.contacto_email) {
                abrir(ContactIntents.email(direccion, asunto, mensaje))
            }
        }
    }
}

@Composable
private fun BotonContacto(icono: ImageVector, etiqueta: Int, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
        // El texto del botón ya nombra la acción: el ícono es decorativo y TalkBack no lo
        // tiene que leer dos veces.
        Icon(imageVector = icono, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(etiqueta))
    }
}
