# Slice 4 — Agenda día y bloqueos: diseño

Estado: implementado (rama `slice-4`).
Fecha: 2026-10-28. Implementación cerrada: 2026-12-14.

Este slice convierte la grilla de horas del Slice 3 en una **agenda del día** con bloqueos:
el profesional ve turnos y franjas bloqueadas juntos, puede bloquear un rango de horas o días
completos sin salir de la agenda, y el sistema impide que un turno y un bloqueo ocupen la
misma hora.

La agenda sigue apoyada en la **ventana fija de atención 08:00–22:00** (las 22:00 son la última
hora de inicio). La grilla cubre `[08:00, 23:00)` para que la fila de las 22:00 tenga su hora
completa. Los horarios de atención por día de semana son del Slice 6.

---

## 1. Decisiones de este slice

| Tema | Decisión |
|---|---|
| Alcance | Agenda día sobre ventana fija; `HorarioAtencion` y huecos reales quedan para el Slice 6 |
| Gestión de bloqueos | Inline desde la agenda, sin pantalla nueva |
| Forma del bloqueo | Multi-día: fecha + hora de inicio y fecha + hora de fin, más `motivo` |
| Versionado de Room | Reset a v4, sin `Migration` |
| FAB | Alta rápida de turno en la próxima hora libre |
| Granularidad | Bloqueos anclados a la hora, igual que los turnos |
| Solapamientos | Un bloqueo ocupa la hora como un turno bloqueante; validación bidireccional |
| Pantalla | Se evoluciona `TurnosScreen` en su lugar |
| Lectura | Use case separado de bloqueos + `combine` en el ViewModel |

### Contradicción resuelta con el Slice 3

El spec del Slice 3 (§8) lista `HorarioAtencion` a la vez en el Slice 4 y en el Slice 6.
`README.md` → *Roadmap hacia el MVP* lo ubica en el Slice 6. Gana el README: **este slice no
implementa `HorarioAtencion`**.

Por lo tanto, "hueco" en este slice significa **celda libre dentro de la ventana fija**, no un
hueco calculado contra el horario de atención. `ObtenerHuecosDisponiblesUseCase` también queda
para el Slice 6.

---

## 2. Dominio

### `Bloqueo`

```
id: UUID
inicio: Instant
fin: Instant
motivo: String?
createdAt, updatedAt: Instant
deletedAt: Instant?
```

- `id` se genera en Kotlin, nunca autoincremental.
- `inicio` y `fin` son `Instant`; la conversión a hora local la hace la capa que pinta.
- `motivo` es texto libre y opcional. Un bloqueo sin motivo se muestra como "Bloqueado".
- Soft delete obligatorio, igual que el resto de las entidades.

### Intervalo semiabierto

El intervalo de un bloqueo es `[inicio, fin)`, igual que el de un turno. Un bloqueo que
termina 12:00 y un turno que arranca 12:00 **no** se solapan.

Se reusa `seSolapan` de `domain/model/SolapamientoTurno.kt`; no se duplica la lógica.

### Anclaje a la hora

`inicio` y `fin` caen siempre en punto. La hora es la unidad de reserva del producto y la
grilla fusiona celdas enteras.

Consecuencia práctica: un bloqueo de un día completo es `08:00 → 23:00`. El fin es exclusivo
y las 23:00 no son una fila de la grilla, pero cubren la fila de las 22:00. Sin ese cierre, un
bloqueo "de todo el día" dejaría agendable el último horario.

La UI ofrece horas de inicio `08:00–22:00` y horas de fin `09:00–23:00`, más el atajo
"todo el día", que fija `08:00 → 23:00`. El rango se valida con `fin > inicio`.

### `ErrorBloqueo`

Misma forma que `ErrorTurno`: `sealed class : Exception()`, sin texto propio.

| Error | Cuándo |
|---|---|
| `FinAntesDeInicio` | `fin <= inicio` |
| `SolapaConTurno` | Hay un turno bloqueante en el rango |
| `SolapaConBloqueo` | Hay otro bloqueo vivo en el rango |
| `NoExiste` | Se edita o elimina un bloqueo inexistente o ya liberado |

### `ErrorTurno.HorarioBloqueado`

Se agrega un caso nuevo a `ErrorTurno`. No se reusa `Solapamiento` porque la UI necesita decir
"ese horario está bloqueado" y no "hay otro turno en ese horario". La traducción a string sigue
viviendo en `ui`.

### Reglas de solapamiento

Un bloqueo ocupa la hora **igual que un turno bloqueante**:

- Se solapa con `PENDIENTE`, `CONFIRMADO` y `ATENDIDO` → rechazado.
- Se solapa con `AUSENTE` o `CANCELADO` → permitido. Esos turnos liberan el horario y su
  tarjeta sigue visible.
- Se solapa con otro bloqueo vivo → rechazado.

En el sentido inverso, crear o editar un turno sobre un bloqueo falla con
`ErrorTurno.HorarioBloqueado`, y el re-bloqueo de un turno (`CANCELADO → PENDIENTE` o
`CANCELADO → CONFIRMADO`) vuelve a chequear bloqueos.

La validación es **bidireccional y transaccional**: no alcanza con esconder el botón en la UI.

### Use cases

| Use case | Qué hace |
|---|---|
| `CrearBloqueoUseCase` | Valida `fin > inicio`, genera UUID y timestamps con `ClockProvider`, delega en el repo |
| `ActualizarBloqueoUseCase` | Valida `fin > inicio`, refresca `updatedAt`, delega en el repo |
| `EliminarBloqueoUseCase` | Soft delete con el `momento` del clock |
| `ObtenerBloqueosDelDiaUseCase` | Convierte `LocalDate` a rango `Instant` con la zona inyectada |

`CrearTurnoUseCase` y `ActualizarTurnoUseCase` no cambian de firma: el chequeo contra bloqueos
ocurre dentro de la transacción del repositorio, donde también vive el chequeo de turnos.

No se prohíben bloqueos en el pasado. Registrar un feriado o una ausencia pasada es un hecho
válido y no rompe ninguna regla de agenda.

---

## 3. Datos

### Schema v4, sin migración

La v3 nunca salió de desarrollo. Se borra `3.json`, se sube `version = 4` y se exporta `4.json`.
Mismo criterio que los Slices 2 y 3.

### Tabla `bloqueos`

```kotlin
@Entity(
    tableName = "bloqueos",
    indices = [Index(value = ["inicio"], name = "idx_bloqueos_vivos_inicio")],
)
data class BloqueoEntity(
    @PrimaryKey val id: UUID,
    val inicio: Instant,
    val fin: Instant,
    val motivo: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant?,
)
```

`Instant` ya tiene converter; `UUID` se persiste nativo. No se agregan converters.

El `@Index` de Room 2.8.5 no puede expresar `WHERE deletedAt IS NULL`, así que el índice queda
completo. Es la misma limitación ya documentada para `idx_turnos_vivos_inicio`. El volumen de
bloqueos es bajo, pero la consulta filtra por rango y el índice es barato.

### `BloqueoDao`

Todas las lecturas filtran `deletedAt IS NULL`.

| Método | Query |
|---|---|
| `observarDelDia(desde, hasta)` | `deletedAt IS NULL AND inicio < :hasta AND fin > :desde ORDER BY inicio` |
| `obtenerQueSolapan(desde, hasta, excluirId)` | mismo rango, con `id != :excluirId` cuando corresponde |
| `obtenerPorId(id)` | por PK y `deletedAt IS NULL` |
| `insertar`, `actualizar`, `marcarEliminado` | escrituras habituales |

El rango es semiabierto: `inicio < hasta` y `fin > desde`.

### Repositorio, mapper y DI

- `domain/repository/BloqueoRepository.kt`: contrato con `observarDelDia`, `obtenerPorId`,
  `crear`, `actualizar` y `eliminar`. No expone el chequeo de solapamiento como método público:
  chequeo y escritura son atómicos y van juntos.
- `data/mapper/BloqueoMapper.kt`: `toDomain()` / `toEntity()`.
- `di/RepositoryModule.kt`: binding `BloqueoRepository` → `BloqueoRepositoryImpl`.
- `TurneroDatabase`: `version = 4`, `BloqueoEntity` en `entities`.

### `BloqueoRepositoryImpl`

Recibe `BloqueoDao`, `TurnoDao` y `TurneroDatabase`.

- `crear` y `actualizar` van en `db.withTransaction`.
- Dentro de la transacción: primero se chequea solapamiento con turnos bloqueantes, después
  con otros bloqueos (excluyendo el propio id al editar).
- `capturandoErrores` envuelve todo, igual que en turnos.

### Cambio en `TurnoRepositoryImpl`

Recibe además `BloqueoDao`. El actual `hayHueco` booleano se reemplaza por un chequeo que
distingue el motivo:

```
chequearHueco(turno, excluirId)
  ├── turnos bloqueantes en el rango → ErrorTurno.Solapamiento
  └── bloqueos en el rango          → ErrorTurno.HorarioBloqueado
```

Se usa en `crear`, `actualizar` y en el re-bloqueo de `cambiarEstado`. El orden de los chequeos
es turnos y después bloqueos: si hubiera ambos, gana el mensaje de turno ocupado.

### Atomicidad

Chequeo y escritura van en la misma transacción. Sin eso, dos toques rápidos podrían guardar un
turno y un bloqueo en la misma hora, que es exactamente el estado que este slice prohíbe.

---

## 4. Lectura y grilla

### Flujos

`TurnosViewModel` pasa a combinar tres fuentes:

1. `ObtenerAgendaDiaUseCase(fecha)` → turnos con servicio.
2. `ObtenerBloqueosDelDiaUseCase(fecha)` → bloqueos del día.
3. `ObtenerClientesUseCase()` → nombres de cliente.

No se crea un agregado `AgendaDia`. Si en el Slice 5 conviene, se introduce ahí.

`TurnosUiState` suma `bloqueos: List<BloqueoConFila>` y `proximaHoraLibre: LocalTime?`. El
`remember` que construye la grilla depende de `turnos` **y** `bloqueos`; si no, un alta o una
baja de bloqueo no refresca las celdas.

### `BloqueoConFila`

```
bloqueo: Bloqueo
filaInicio: Int
filasOcupadas: Int
```

Cada bloqueo se recorta a la ventana visible del día, `[08:00, 23:00)` local:

- Un bloqueo que empezó ayer entra desde la fila 0.
- Un bloqueo que termina mañana llega hasta la última fila.
- Uno que termina 12:00 ocupa hasta la fila de las 11:00.

La UI no muestra las horas del bloqueo en la tarjeta: la posición ya las indica. El rango
completo va en la descripción accesible.

### `construirGrilla`

Se generaliza la función pura existente:

```kotlin
fun construirGrilla(
    turnos: List<TurnoConFila>,
    bloqueos: List<BloqueoConFila> = emptyList(),
    totalFilas: Int = 15,
    horaInicio: LocalTime = LocalTime.of(8, 0),
): List<CeldaGrilla>
```

- `CeldaGrilla` suma `bloqueos: List<BloqueoConFila>`.
- `libre` pasa a ser `turnos.isEmpty() && bloqueos.isEmpty()`.
- La altura de una celda es el máximo de filas ocupadas por cualquiera de sus ocupantes.
- El corte por "próximo inicio" considera turnos **y** bloqueos.

### Segmentación de bloqueos

Un bloqueo puede convivir con un turno `AUSENTE` o `CANCELADO`. Si un turno arranca dentro de
un bloqueo, el bloqueo se **segmenta** en ese punto: la primera tarjeta cubre hasta la fila
anterior y la segunda continúa desde el inicio del turno. Sin la segmentación, el bloqueo
desaparecería visualmente en las filas siguientes aunque siguiera vigente.

El chip del turno se pinta sobre el fondo del bloqueo. La segmentación se resuelve dentro de
`construirGrilla`; los segmentos comparten el mismo `Bloqueo` de dominio, así que tocar
cualquiera abre la edición del bloqueo completo, no de una parte.

---

## 5. UI

### `TurnosScreen`

- Se mantiene la top bar con fecha y flechas ‹ ›.
- La grilla pinta tres tipos de celda: libre, con turnos y/o bloqueos.
- Celda libre → `DropdownMenu` con dos acciones: **Crear turno** y **Bloquear horario**.
- Celda con bloqueo (sin turno) → abre el diálogo de edición del bloqueo.
- Celda con turno → comportamiento actual (`TurnoDetalle`).
- Celda con bloqueo y turno a la vez (solo posible con `AUSENTE`/`CANCELADO`): el chip del
  turno y el fondo del bloqueo son dos targets distintos.

### FAB

- Alta rápida de turno en la próxima hora libre del día visible.
- Si el día es hoy, arranca en la próxima hora ≥ ahora; si es futuro, en 08:00.
- "Libre" descuenta turnos bloqueantes y bloqueos.
- Si el día es pasado o no queda ninguna hora libre, el FAB se deshabilita.
- El bloqueo no se crea desde el FAB: se crea desde el menú de la celda.

La sugerencia se recalcula cuando cambia la agenda o el día, no con un reloj que avance solo.
Queda anotado como deuda menor.

### `BloqueoEditorDialog`

- Título "Bloquear horario" o "Editar bloqueo".
- Fecha de inicio + hora de inicio (`08:00–22:00`).
- Fecha de fin + hora de fin (`09:00–23:00`, exclusiva).
- Atajo "Todo el día": `08:00 → 23:00`.
- `motivo` opcional; se recorta y se guarda `null` si queda vacío.
- Al crear desde una celda, arranca con la hora de esa celda y termina una hora después.
- Editar incluye **Eliminar**, con diálogo de confirmación.
- Los errores se muestran inline. El diálogo **no se cierra** si la escritura falla, para que
  el usuario corrija sin perder lo cargado.

### Presentación

- Sin strings hardcodeados: todo por `stringResource()`.
- Sin colores literales: fondo `surfaceVariant`, borde `outline`, texto `onSurfaceVariant`.
- `key` estable en la grilla.
- Bloqueo: `clickable(onClickLabel = ...)` y `semantics(mergeDescendants = true)`, sin
  `contentDescription` que duplique el texto visible. El rango va en la descripción accesible
  solo cuando el texto visible no lo cubre.

### Deuda del snackbar

**Corrección durante la implementación.** El plan original era pagar la deuda moviendo el
`SnackbarHost` a un `Box` raíz. No alcanza: un `AlertDialog` se dibuja en una ventana propia,
así que cualquier snackbar de la pantalla queda debajo de su scrim.

Lo que se hizo: los errores de escritura de bloqueos se muestran **inline en el diálogo**, que
no se cierra ante un error, y `TurnosScreen` no tiene snackbar (no tenía ningún error
transitorio que mostrar). El estado del diálogo vive en `TurnosViewModel`
(`TurnosUiState.dialogo`), con una guarda `guardando` contra el doble toque. La deuda de
`ServiciosRoute` sigue abierta en `config/TECH_DEBT.md`.

---

## 6. Testing

| Ubicación | Qué |
|---|---|
| `src/test` | `CrearBloqueoUseCase`: `fin > inicio`, generación de id/timestamps, delegación |
| `src/test` | `ActualizarBloqueoUseCase` y `EliminarBloqueoUseCase`: validación y soft delete |
| `src/test` | `ObtenerBloqueosDelDiaUseCase`: conversión de fecha local a rango con zona |
| `src/test` | `GrillaTurnosTest`: bloqueo no libre, recorte a ventana, bloqueo multi-día, segmentación por turno `CANCELADO` |
| `src/test` | `TurnosViewModelTest`: combine de tres flujos, `proximaHoraLibre`, FAB deshabilitado en día pasado |
| `androidTest` | `BloqueoDaoTest`: soft delete, rango semiabierto, bloqueo que cruza el día |
| `androidTest` | `BloqueoRepositoryImplTest`: rechazo transaccional contra turnos y contra otro bloqueo |
| `androidTest` | `TurnoRepositoryImplTest`: turno sobre bloqueo, re-bloqueo sobre bloqueo, edición que se excluye a sí misma |

Los tests instrumentados se compilan localmente y corren en el CI de `main`. Este host no puede
bootear el emulador, así que no se ejecutan acá.

---

## 7. Fuera de alcance

| Slice | Qué |
|---|---|
| 5 | Agenda semana y mes |
| 6 | `HorarioAtencion` por día, `ObtenerHuecosDisponiblesUseCase`, huecos reales |
| 7 | Recordatorios con `AlarmManager` |
| 8 | Intentos de contacto |
| 9 | Búsqueda y filtros |

No se implementan bloqueos recurrentes (vacaciones semanales) ni precisión de minutos.

---

## 8. Deudas que este slice crea

| Deuda | Disparador |
|---|---|
| Bloqueos anclados a la hora; no admiten minutos | Un caso de uso real con franjas parciales |
| Bloqueos no recurrentes | Cuando el usuario tenga vacaciones semanales repetitivas |
| El FAB no recalcula la hora sugerida con el reloj en vivo | Si la pantalla queda abierta cruzando una hora |
| El índice de bloqueos no es parcial | Igual que turnos: cuando la base llegue a dispositivos reales |
| "Hueco" sigue siendo celda libre de la ventana fija | Slice 6 |
