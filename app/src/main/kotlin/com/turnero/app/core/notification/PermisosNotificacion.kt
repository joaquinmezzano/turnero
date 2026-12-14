package com.turnero.app.core.notification

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** `POST_NOTIFICATIONS` existe y se pide en runtime desde API 33. */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
fun requierePermisoNotificaciones(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** El permiso de alarmas exactas existe (y puede faltar) desde API 31. */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
fun gestionaAlarmasExactas(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** `true` si una notificación publicada ahora se mostraría. */
fun Context.notificacionesPermitidas(): Boolean {
    val permiso = !requierePermisoNotificaciones() ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    return permiso && NotificationManagerCompat.from(this).areNotificationsEnabled()
}

/**
 * `true` si se puede llamar a `setExactAndAllowWhileIdle` sin `SecurityException`.
 *
 * Antes de API 31 no hace falta permiso. Desde 33, `USE_EXACT_ALARM` lo concede al instalar;
 * en 31 y 32 depende de `SCHEDULE_EXACT_ALARM`, que el usuario puede revocar.
 */
fun Context.puedeProgramarAlarmasExactas(): Boolean {
    if (!gestionaAlarmasExactas()) return true
    val alarmManager = getSystemService(AlarmManager::class.java) ?: return false
    return alarmManager.canScheduleExactAlarms()
}

/** Pantalla del sistema con las notificaciones de esta app. */
fun Context.intentAjustesNotificaciones(): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)

/** Pantalla del sistema para conceder las alarmas exactas a esta app. */
@RequiresApi(Build.VERSION_CODES.S)
fun Context.intentPermisoAlarmasExactas(): Intent =
    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:$packageName".toUri())
