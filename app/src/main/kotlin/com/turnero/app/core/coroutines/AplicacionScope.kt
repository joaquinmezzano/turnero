package com.turnero.app.core.coroutines

import javax.inject.Qualifier

/**
 * `CoroutineScope` que vive lo mismo que el proceso (`SupervisorJob + Dispatchers.Default`).
 *
 * Lo usan `CoordinadorRecordatorios` y los `BroadcastReceiver` con `goAsync()`: trabajo que
 * no pertenece a ninguna pantalla. Se provee en `di/CoroutinesModule.kt`.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AplicacionScope
