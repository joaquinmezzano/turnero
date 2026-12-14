# Slice 6 — Horarios de atención y huecos: diseño

Estado: implementado (rama `slice-6`).
Fecha: 2026-12-14.

Reemplaza la ventana fija 08:00–22:00 (`VENTANA_POR_DEFECTO`) por un **horario de atención
por día de semana**. A partir de acá, "hueco" significa una hora de inicio dentro del
horario de ese día, que no está ocupada y no está en el pasado.

---

## 1. Decisiones

| Tema | Decisión |
|---|---|
| Franjas por día | **Una** franja por día, con inicio y fin. Los turnos cortados (9–13 y 15–19) se resuelven con un bloqueo y quedan como deuda |
| Día cerrado | Fila con `abierto = false`. Es explícito; nunca se infiere de que falte la fila |
| Día sin fila | Ventana por defecto `[08:00, 23:00)`. Así una instalación nueva se comporta igual que antes del slice, sin semilla de datos |
| Granularidad | Horas en punto, como turnos y bloqueos |
| Rango editable | Inicio entre 06:00 y 22:00; fin entre inicio + 1 h y 23:00. El fin es exclusivo |
| Turnos que quedan fuera al cambiar el horario | No se mueven ni se invalidan. La grilla los sigue mostrando |
| Room | v4 → v5 sin `Migration`, con el mismo criterio que el Slice 4: no hubo releases. Se borra `4.json` y se versiona `5.json` |
| Dónde se edita | Pantalla nueva "Horarios de atención", desde el overflow del top bar de Turnos, junto a Servicios |

---

## 2. Datos

### Tabla `horarios_atencion`

| Columna | Tipo | Nota |
|---|---|---|
| `id` | `UUID` (BLOB) | PK generada en Kotlin |
| `diaSemana` | `DayOfWeek` (TEXT, enum nativo de Room) | `@Index(unique = true)` |
| `abierto` | `Boolean` | |
| `horaInicio` | `LocalTime` | converter nuevo, minutos del día como `Int` |
| `horaFin` | `LocalTime` | ídem, exclusiva |
| `createdAt`, `updatedAt`, `deletedAt` | `Instant` | `deletedAt` existe por contrato pero esta tabla nunca se borra |

- Se agrega el converter `LocalTime ↔ Int` (minutos desde 00:00) en `Converters.kt`. **No**
  se agrega uno de `UUID` (AGENTS.md).
- El índice único sobre `diaSemana` hace que la escritura sea un upsert por día: se busca la
  fila viva del día, se actualiza si existe y se inserta si no. Todo dentro de
  `withTransaction`.

### `HorarioAtencionDao`

| Método | Query |
|---|---|
| `observarTodos()` | `SELECT * WHERE deletedAt IS NULL ORDER BY diaSemana` |
| `obtenerPorDia(dia)` | `WHERE deletedAt IS NULL AND diaSemana = :dia` |
| `insertar`, `actualizar(...)` | El update condicional con `AND deletedAt IS NULL`, como `BloqueoDao` |

`HorarioAtencionRepository` en `domain`, con `observarSemana(): Flow<HorarioSemanal>`,
`obtenerVentana(dia): Result<VentanaAtencion?>` y `guardar(horario): Result<Unit>`. La
implementación va en `data` y el binding en `RepositoryModule`.

---

## 3. Dominio

```kotlin
data class HorarioAtencion(id, diaSemana: DayOfWeek, abierto: Boolean, horaInicio: LocalTime, horaFin: LocalTime, createdAt, updatedAt, deletedAt)

/** Horario efectivo de los 7 días. `null` = cerrado. */
data class HorarioSemanal(private val ventanas: Map<DayOfWeek, VentanaAtencion?>) {
    fun ventana(dia: DayOfWeek): VentanaAtencion?
}
```

- `VentanaAtencion(desde, hasta)` conserva su semántica: `hasta` es la **última hora de
  inicio** (inclusiva). Desde un horario se convierte así:
  `VentanaAtencion(desde = horaInicio, hasta = horaFin.minusHours(1))`.
- Un día sin fila se convierte en `VENTANA_POR_DEFECTO`. Un día con `abierto = false`, en
  `null`.
- `ErrorHorario`: `FinAntesDeInicio`, `FueraDeRango` (fuera de 06:00–23:00 o con minutos
  distintos de cero).
- `ErrorTurno.DiaCerrado`: es nuevo. `FueraDeVentana` se mantiene para horas fuera de un día
  abierto.

### Use cases

| Use case | Qué hace |
|---|---|
| `ObtenerHorarioSemanalUseCase` | `Flow<HorarioSemanal>` |
| `GuardarHorarioAtencionUseCase` | Valida y hace upsert de un día; usa `ClockProvider` para los timestamps |
| `ObtenerHuecosDisponiblesUseCase(fecha)` | `Flow<List<LocalTime>>`: horas de inicio de la ventana del día, menos las de `filasOcupadas`, menos las que ya pasaron (`ClockProvider`). Si el día está cerrado, lista vacía |
| `CrearTurnoUseCase` / `ActualizarTurnoUseCase` | Dejan de recibir una `VentanaAtencion` fija: leen la ventana del día del turno desde el repo. `null` → `DiaCerrado` |

- Se borra `provideVentanaAtencion()` de `ClockModule`.
- `ObtenerOcupacionUseCase` (Slice 5) pasa a usar la ventana de cada fecha:
  - `OcupacionDia` gana `horasDisponibles: Int` (0 si está cerrado) y `cerrado: Boolean`.
  - Las barras y niveles se calculan sobre `horasDisponibles`, ya no sobre 15 fijo.
- `filasOcupadas` recibe la ventana del día. Si la ventana es `null`, devuelve un conjunto
  vacío.

---

## 4. UI

### Agenda del día

- Las filas de la grilla salen de la ventana del día, más **cualquier hora con turnos o
  bloqueos fuera de ella**, para que un turno agendado antes de achicar el horario siga
  visible. Las filas fuera de horario se pintan atenuadas y no ofrecen el menú de
  crear/bloquear.
- Si el día está cerrado y no tiene turnos, se muestra un cartel "Cerrado" con un botón
  "Editar horarios".
- `proximaHoraLibre` pasa a ser el primer elemento de `ObtenerHuecosDisponiblesUseCase`.
- El editor de turno ofrece solo las horas de inicio de la ventana del día elegido. La
  validación autoritativa sigue en el use case.

### Resúmenes

- En la semana, un día cerrado muestra "Cerrado" en lugar de la barra.
- En el mes, un día cerrado lleva un fondo `surfaceVariant` rayado o atenuado, sin nivel de
  ocupación, y su descripción de accesibilidad dice "cerrado".

### Pantalla `HorariosScreen`

- Ruta nueva `Horarios` en `Screen.kt` y en `NavGraph`, con un ítem en el overflow de
  Turnos.
- Muestra 7 filas, de lunes a domingo, con `key = diaSemana`. Cada fila tiene el nombre del
  día (desde el `Locale`), un `Switch` "Abierto" y dos selectores de hora (inicio y fin),
  que se deshabilitan si el día está cerrado.
- Los cambios se guardan **por fila** al confirmar cada selector o `Switch`; no hay un botón
  "Guardar" global. Un error se muestra inline en la fila.
- `HorariosViewModel` solo invoca use cases. Su estado es la lista de 7 `HorarioDiaUi` y el
  error por día.

Las reglas de siempre: cero strings hardcodeados, `MaterialTheme.colorScheme`, plurales
donde corresponda y `contentDescription`/`onClickLabel` en los controles.

---

## 5. Testing

| Ubicación | Qué |
|---|---|
| `src/test` | `GuardarHorarioAtencionUseCaseTest`: fin ≤ inicio, fuera de rango, minutos ≠ 0, upsert y timestamps |
| `src/test` | `HorarioSemanalTest`: día sin fila → defecto; cerrado → `null`; conversión `horaFin` exclusiva → `hasta` inclusiva |
| `src/test` | `ObtenerHuecosDisponiblesUseCaseTest`: excluye ocupadas, bloqueadas y pasadas; día cerrado → vacío |
| `src/test` | `CrearTurnoUseCaseTest` / `ActualizarTurnoUseCaseTest`: `DiaCerrado`; `FueraDeVentana` con un horario custom |
| `src/test` | `OcupacionDiaTest`: `horasDisponibles` según la ventana; cerrado |
| `src/test` | `TurnosViewModelTest`: filas = ventana ∪ horas con turnos fuera; cartel de cerrado |
| `src/test` | `HorariosViewModelTest`: carga los 7 días; guardar una fila; error inline |
| `androidTest` | `HorarioAtencionDaoTest`: soft delete filtrado, índice único por día, converter de `LocalTime` |

---

## 6. Fuera de alcance y deudas

| Deuda | Disparador |
|---|---|
| Una sola franja por día (sin turno cortado) | Un profesional que corta al mediodía todos los días |
| Excepciones de horario por fecha (un sábado puntual abierto) | Se resuelven hoy con un bloqueo o abriendo y cerrando el día |
| Cambiar el horario no avisa de los turnos que quedan fuera | Primer reporte de un turno "perdido" fuera de horario |

---

## 7. Decisiones de implementación

Ambigüedades de la spec resueltas al implementar, con el criterio "lo más simple que respete
AGENTS.md".

| Tema | Decisión |
|---|---|
| Forma de `HorarioSemanal` | Guarda las **filas** (`Map<DayOfWeek, HorarioAtencion>`) y no solo las ventanas: la pantalla de horarios necesita las horas de un día cerrado para mostrarlas al reabrirlo. Expone `ventana(dia)` (la regla de §3) y `horario(dia)` (la fila, o `null`). Se arma con `HorarioSemanal.desde(filas)`, que ignora las filas con `deletedAt` |
| Validación con el día cerrado | `GuardarHorarioAtencionUseCase` valida las horas **siempre**, también con `abierto = false`: se conservan para cuando se reabra el día |
| Orden de los errores de horario | Minutos ≠ 0 → `FueraDeRango`; después `fin ≤ inicio` → `FinAntesDeInicio`; después fuera de 06:00–23:00 → `FueraDeRango` |
| Upsert | `HorarioAtencionRepositoryImpl.guardar` busca la fila viva del día y la actualiza (conservando `id` y `createdAt`) o inserta, dentro de `withTransaction` |
| Converter `LocalTime` | Minutos desde 00:00 como `Int`; los segundos se descartan (el horario es siempre en punto) |
| `proximaHoraLibre` | El ViewModel no suscribe `ObtenerHuecosDisponiblesUseCase`: llama a la función pura de `domain` `huecosDisponibles(...)`, que es la que usa el use case, sobre los turnos y bloqueos que ya trae la agenda del día. Suscribir el use case abriría una segunda consulta de turnos y bloqueos para la misma pantalla. La regla es una sola |
| Filas de la grilla | Rango **contiguo** `[min(ventana, horas de turnos), max(ventana, horas de turnos)]` (`rangoDeGrilla`, puro y testeado en JVM). Las filas intermedias fuera de la ventana también aparecen, marcadas fuera de horario. Solo los **turnos** extienden el rango; los bloqueos se recortan a él (unas vacaciones de varios días no vuelven el día de 24 filas) |
| Día cerrado | Sin turnos: cartel "Cerrado" con "Editar horarios" y FAB deshabilitado. Con turnos: la grilla muestra sólo sus horas, todas fuera de horario |
| Bloqueos en un día cerrado | Un día cerrado marca `tieneBloqueo` si algún bloqueo toca el día entero `[00:00, 24:00)`; uno abierto, si toca su ventana (como en el Slice 5) |
| Umbrales del mes | `nivelOcupacion(horasOcupadas, horasDisponibles)`: baja ≤ 1/3, media ≤ 2/3, llena > 2/3. Con 15 horas reproduce exactamente los cortes 5/10 del Slice 5 |
| Límite de parámetros de `TurnosViewModel` | Las tres escrituras de bloqueo se agrupan en `AccionesBloqueo` (`ui/screens/turnos`), inyectable con Hilt. No se suprime la regla de detekt |
| `horasVentana` | Se eliminó de `TurnosUiState`: el denominador ahora es `OcupacionDia.horasDisponibles`, por día |
| Editor de turno | `TurnoEditorUiState.horasDisponibles` se deriva del `HorarioSemanal` y la fecha. Con el día cerrado la lista queda vacía y el campo de hora lo dice como error de soporte; el guardado sigue rechazándose con `DiaCerrado` en el use case |
| Diálogo de bloqueo | Sigue ofreciendo las horas fijas 08:00–23:00. Un bloqueo es independiente del horario (se puede bloquear un día cerrado) y el diálogo no se tocó en este slice |
| Pantalla de horarios | Cada selector ofrece sólo horas válidas (inicio 06–22, cierre de inicio + 1 h a 23) y guarda al elegir. Si un guardado falla, la fila sigue mostrando lo que hay en la base y el error queda inline (`HorariosUiState.errores`), hasta el próximo guardado correcto de ese día. Tiene flecha de volver, además del back del sistema |
| `FakeHorarioAtencionRepository` | `MutableStateFlow` y no `Channel` como los otros falsos: el horario es configuración y varios use cases lo observan a la vez en la misma pantalla. Sin filas se comporta como el horario por defecto, así que los tests previos al slice no cambiaron de expectativa |
