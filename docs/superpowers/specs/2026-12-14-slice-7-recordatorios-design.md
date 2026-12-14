# Slice 7 — Recordatorios: diseño

Estado: implementado (rama `slice-7`).
Fecha: 2026-12-14.

Notificación local al profesional antes de cada turno. Usa `AlarmManager`, con un fallback
cuando no hay permiso de alarma exacta, y se reprograma tras un reinicio o un cambio de hora
o de zona. Es la parte más frágil del proyecto: antes de tocar nada, leé la sección
*Notificaciones y alarmas* de `AGENTS.md`.

---

## 1. Decisiones

| Tema | Decisión |
|---|---|
| A quién | Al profesional (la app es mono-usuario). Nada se envía al cliente |
| Qué turnos | Futuros, en estado que bloquea (`PENDIENTE`, `CONFIRMADO`), sin `deletedAt` |
| Anticipación | Configurable en una pantalla nueva **Ajustes**: sin recordatorio, 15 min, 30 min, 1 h (default) o 2 h. Se guarda en DataStore Preferences, que ya es dependencia |
| Modelo de sincronización | **Reconciliar, no reaccionar a eventos.** Un use case calcula las alarmas deseadas y el programador reconcilia contra las vigentes. Se dispara ante cada cambio de turnos, al iniciar la app, en el boot, por cambio de hora o zona y por un "tick" diario |
| Horizonte | 30 días. AlarmManager limita la cantidad de alarmas por app; el tick diario corre la ventana |
| Tick diario | Alarma **inexacta** repetitiva (`setInexactRepeating`, sin permiso). No se agrega WorkManager |
| Exacta vs. fallback | `canScheduleExactAlarms()` → `setExactAndAllowWhileIdle`; si no, `setAndAllowWhileIdle` (inexacta). Nunca se llama al exacto sin el chequeo |
| Contenido | "Turno a las 10:00 · Ana Pérez · Corte". Al tocarla abre el detalle del turno |
| Datos frescos | El receptor **relee** el turno al disparar: si cambió o se canceló, no notifica (o notifica la versión nueva) |
| `POST_NOTIFICATIONS` | Se pide en runtime al entrar a la agenda la primera vez (API 33+) y desde Ajustes. Si fue denegado, Ajustes lo muestra con un botón a la configuración del sistema |

---

## 2. Arquitectura

```
domain/recordatorio/
  Recordatorio(turnoId, momento: Instant, titulo/datos para el texto)
  ProgramadorRecordatorios         ← interfaz: reconciliar(deseados: List<Recordatorio>)
  PreferenciasRecordatorio         ← interfaz: anticipación (Flow + set)
  CalcularRecordatoriosUseCase     ← puro: turnos + anticipación + ahora → deseados
  SincronizarRecordatoriosUseCase  ← lee turnos futuros + preferencias y llama a reconciliar
core/notification/
  CanalesNotificacion              ← crea "recordatorios_turnos" (IMPORTANCE_HIGH) y "sistema"
  AlarmProgramadorRecordatorios    ← impl con AlarmManager + registro de ids programados
  RecordatorioReceiver             ← dispara la notificación (relee el turno)
  ReprogramarReceiver              ← BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, MY_PACKAGE_REPLACED, tick diario
  CoordinadorRecordatorios         ← en TurneroApp: colecciona turnos futuros y sincroniza
data/preferencias/
  PreferenciasDataStore            ← impl de PreferenciasRecordatorio (y base para Slice 8)
```

- `domain` define las interfaces y no importa nada de `core/notification`. Hilt hace el
  binding en `di/`.
- **`core/notification` es la única parte de `core` que importa Android.** Todo `core` sigue
  siendo usable desde `ui` y `data`, pero `domain` solo puede usar `core/datetime`,
  `core/result` y `core/text`. Esto se documenta en AGENTS.md.

### Reconciliación

- `AlarmProgramadorRecordatorios` guarda en un `SharedPreferences` privado el conjunto de
  `turnoId` con alarma vigente.
- `reconciliar(deseados)` cancela los que ya no están deseados y (re)programa los deseados.
- Reprogramar es idempotente: el `PendingIntent` se identifica por un `Intent.data =
  turnero://recordatorio/<uuid>`, con `FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE`.

### Cuándo se sincroniza

1. **`CoordinadorRecordatorios`** (`@Singleton`, arrancado en `TurneroApp.onCreate`)
   colecciona `combine(turnos futuros, anticipación)` en un `CoroutineScope` de aplicación.
   Cualquier alta, edición, cambio de estado o baja vuelve a reconciliar. No hace falta
   tocar cada use case de escritura.
2. **`ReprogramarReceiver`** llama a `SincronizarRecordatoriosUseCase` con `goAsync()` para
   los broadcasts de boot, hora y zona, y para el tick diario. En boot también reprograma el
   tick.

### Datos

- Query nueva en `TurnoDao`: `observarDesde(desde: Instant, hasta: Instant, estados)` con
  `deletedAt IS NULL`, sobre turnos que bloquean. Lleva el `JOIN` con servicio y cliente
  para armar el texto.
- **No cambia el schema.**

---

## 3. Manifest

```xml
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<uses-permission android:name="android.permission.USE_EXACT_ALARM" />
<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" android:maxSdkVersion="32" />
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
```

- `RecordatorioReceiver`: `exported="false"`.
- `ReprogramarReceiver`: `exported="true"` con los `intent-filter` de sistema
  (`BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`). El tick diario
  lo invoca con un intent explícito.
- `MainActivity` recibe el extra `turnoId` desde la notificación y navega a `TurnoDetalle`.

`USE_EXACT_ALARM` hay que justificarlo en Play Console: la app es una agenda de turnos con
recordatorios (está en `README.md`).

---

## 4. UI

- **`AjustesScreen`**, con ruta nueva `Ajustes` desde el overflow de Turnos. Por ahora tiene
  una sola sección, "Recordatorios":
  - selector de anticipación;
  - estado del permiso de notificaciones, con botón "Abrir configuración" si fue denegado;
  - estado de las alarmas exactas (API 31+), con botón a
    `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` si no hay permiso, y una explicación de que sin él
    el aviso puede llegar con unos minutos de demora.
- `AjustesViewModel` solo usa use cases. El estado del permiso lo detecta la pantalla (es de
  Android) y lo pasa al ViewModel.
- El pedido de `POST_NOTIFICATIONS` se hace con `rememberLauncherForActivityResult` en
  `TurnosRoute`, una sola vez. El flag "ya se pidió" va a DataStore.

---

## 5. Testing

| Ubicación | Qué |
|---|---|
| `src/test` | `CalcularRecordatoriosUseCaseTest`: momento = inicio − anticipación; excluye los momentos ya pasados y los turnos fuera del horizonte; "sin recordatorio" → lista vacía; estados que no bloquean excluidos |
| `src/test` | `SincronizarRecordatoriosUseCaseTest` con `FakeProgramadorRecordatorios`: reconcilia lo deseado; un cambio de anticipación reprograma todo |
| `src/test` | `AjustesViewModelTest`: carga y cambia la anticipación |
| `androidTest` | `TurnoDaoTest.observarDesde`: filtra `deletedAt`, estados y rango |
| `androidTest` | `AlarmProgramadorRecordatoriosTest`: programa y cancela (verificado con `PendingIntent.getBroadcast(..., FLAG_NO_CREATE)`) |

---

## 6. Fuera de alcance y deudas

| Deuda | Disparador |
|---|---|
| Recordatorio al cliente (SMS o WhatsApp automático) | Fuera del MVP: requiere backend o el permiso `SEND_SMS` |
| Anticipación por turno (no global) | Pedido de usuarios |
| Si la app nunca se abre y no hay reboot, el horizonte de 30 días depende del tick inexacto | El tick falla en algún OEM agresivo con el ahorro de batería |
| Sin test end-to-end de la notificación disparada | Infraestructura de UI Automator en CI |

---

## 7. Decisiones de implementación

Lo que la spec dejaba abierto y cómo se resolvió, eligiendo lo más simple que respeta
`AGENTS.md`.

| Tema | Decisión |
|---|---|
| Estados a recordar | `ESTADOS_A_RECORDAR = {PENDIENTE, CONFIRMADO}` en `domain/recordatorio`. **No** se reusa `ESTADOS_QUE_BLOQUEAN`, que incluye `ATENDIDO`. El DAO recibe los nombres por parámetro, como `obtenerQueSolapan` |
| Query | `TurnoDao.observarDesde(desde, hasta, estados)` y `obtenerParaRecordatorio(id)`, con `INNER JOIN` a servicios y clientes. Filtran `turnos.deletedAt IS NULL`; **no** filtran el `deletedAt` del cliente ni del servicio (misma excepción documentada que `observarDelDiaConServicio`: la baja de un cliente no toca sus turnos). Proyección `TurnoRecordatorioFila` → modelo de dominio `TurnoParaRecordatorio`. Sin cambio de schema |
| Ventana del coordinador | La query del flujo continuo trae `[ahora, ahora + 60 días)` fijado al suscribirse, y `CalcularRecordatoriosUseCase` recorta a 30 días con el `ahora` de cada emisión. Así un proceso de larga vida no pierde turnos que entran a la ventana |
| Receivers y Hilt | `EntryPoint` (`RecordatoriosEntryPoint`) en vez de `@AndroidEntryPoint`: no depende de que la transformación de bytecode inyecte el `super.onReceive` abstracto |
| Scope de aplicación | `@AplicacionScope` (`core/coroutines`), provisto en `di/CoroutinesModule` con `SupervisorJob + Dispatchers.Default` y un `CoroutineExceptionHandler` que loguea con Timber |
| Fallos de sincronización | El coordinador reintenta 3 veces con espera creciente (`retryWhen`) y después loguea y se detiene; el próximo arranque o el tick vuelven a sincronizar. Nunca tumba la app |
| Concurrencia | `AlarmProgramadorRecordatorios` es `@Singleton` y serializa `reconciliar` con un `Mutex` (coordinador y broadcasts pueden coincidir) |
| Tick diario | `setInexactRepeating(ELAPSED_REALTIME, 1 día)`. Solo se programa si no existe (chequeo con `FLAG_NO_CREATE`), para que abrir la app no lo corra hacia adelante. Se reprograma en `BOOT_COMPLETED` y `MY_PACKAGE_REPLACED` |
| Exacta vs. fallback | Además del chequeo `canScheduleExactAlarms()`, un `SecurityException` en `setExactAndAllowWhileIdle` (revocado entre el chequeo y la llamada) cae al inexacto |
| Notificación | `NotificadorRecordatorio` usa el intent de lanzamiento del paquete (no `MainActivity::class`) para que `core` no dependa de la actividad. Id de notificación = `turnoId.hashCode()`. Ícono vectorial `ic_notificacion` |
| Navegación desde la notificación | `MainActivity` lee el extra en `onCreate` (solo si `savedInstanceState == null`, para no duplicar tras una rotación) y en `onNewIntent`; `TurneroNavGraph` navega a `TurnoDetalle` con un `LaunchedEffect` ubicado después del `NavHost` |
| Pedido de `POST_NOTIFICATIONS` en la agenda | `PermisoNotificacionesViewModel` aparte de `TurnosViewModel` (no se agranda su constructor). Se marca como pedido **antes** de lanzar el diálogo; en API < 33 no se pide ni se marca |
| Ajustes y permisos | La pantalla relee los permisos en cada `ON_RESUME` y los informa al ViewModel. "Abrir configuración": en API 33+ lanza el pedido runtime y, si sigue sin permiso (denegado definitivo o notificaciones apagadas), abre la configuración de notificaciones de la app. La sección de alarmas exactas solo se muestra en API 31+ |
| Use cases extra | `ObtenerAnticipacionRecordatorioUseCase`, `GuardarAnticipacionRecordatorioUseCase`, `DebePedirPermisoNotificacionesUseCase`, `MarcarPermisoNotificacionesPedidoUseCase` y `ObtenerTurnoARecordarUseCase` (la relectura al disparar), todos en `domain/recordatorio` |
| Persistencia de la anticipación | DataStore, clave `recordatorio_anticipacion_min` en minutos; `-1` = sin recordatorio (DataStore no guarda `null`) |
| Dependencias | Ninguna nueva. Sin WorkManager |

