# Slice 5 — Agenda semana y mes: diseño

Estado: implementado (rama `slice-5`).
Fecha: 2026-12-14.

Este slice suma a la agenda del día dos vistas **de resumen**: semana y mes. No son agendas
operables. Responden a una sola pregunta, "¿qué tan ocupado estoy?", y tocar un día abre
la agenda de ese día, que ya existe desde el Slice 4.

La ventana sigue siendo la fija del Slice 4: filas de 08:00 a 22:00 (15 horas), cubriendo
`[08:00, 23:00)`. Los horarios por día de semana son del Slice 6.

---

## 1. Decisiones de este slice

| Tema | Decisión |
|---|---|
| Propósito de semana y mes | Resumen de ocupación; tocar un día abre la vista Día |
| Vista de mes | Calendario de 7 columnas con un indicador de ocupación por día |
| Cambio de vista | `SingleChoiceSegmentedButtonRow` "Día · Semana · Mes" dentro de `Turnos`; sin rutas nuevas |
| Métrica | Horas ocupadas sobre las 15 de la ventana, con la misma regla que la grilla del día |
| Origen de los datos | Una consulta por rango por tabla; el cálculo en `domain`, sin SQL nuevo |
| Inicio de la semana | Lunes (es-AR) |
| Días de relleno del mes | Se pintan atenuados, sin indicador y sin target |
| Back desde un día abierto desde el resumen | Vuelve a la vista de origen |
| Room | Sin cambios de schema: la base sigue en v4 |

---

## 2. Datos

**No se toca Room.** `TurnoRepository.observarDelDia(desde, hasta)` y
`BloqueoRepository.observarDelDia(desde, hasta)` ya reciben un rango de `Instant`
arbitrario: "del día" era solo el nombre. Se renombran a **`observarEnRango`** en la
interfaz de `domain`, en la implementación, en los fakes de `src/test` y en las llamadas de
los tests instrumentados. Los DAO no cambian: sus métodos `observarDelDia...` siguen con la
misma query, filtrando `deletedAt IS NULL`, con rango semiabierto.

El flujo de turnos trae el `JOIN` con servicios, que el resumen no usa. Se acepta: es una
sola suscripción, y así el resumen ve **exactamente** los mismos turnos que la grilla del
día. Esto incluye la limitación registrada en `TECH_DEBT.md` ("El nombre histórico del
servicio se resuelve con `INNER JOIN`"): si ese bug apareciera, la grilla y el resumen
quedarían igual de mal, y no se contradirían entre sí.

---

## 3. Dominio

### Regla de ocupación compartida

Hoy la regla de qué filas están ocupadas está repartida en `TurnosViewModel`: el recorte de
bloqueos a la ventana en `Bloqueo.toConFila` y el conjunto de filas ocupadas en
`proximaHoraLibre`. Sale de la UI a `domain/model/OcupacionDia.kt`, en Kotlin puro:

```kotlin
data class OcupacionDia(
    val fecha: LocalDate,
    /** Turnos que bloquean (`bloqueaHorario`) y arrancan ese día local. */
    val turnos: Int,
    /** Filas de la ventana tapadas por un turno que bloquea o por un bloqueo. 0..15. */
    val horasOcupadas: Int,
    val tieneBloqueo: Boolean,
)

/** Índices de fila (0 = 08:00) ocupados en [fecha]. */
fun filasOcupadas(
    fecha: LocalDate,
    turnos: List<Turno>,
    bloqueos: List<Bloqueo>,
    zona: ZoneId,
    ventana: VentanaAtencion,
): Set<Int>

fun calcularOcupacion(
    fechas: List<LocalDate>,
    turnos: List<Turno>,
    bloqueos: List<Bloqueo>,
    zona: ZoneId,
    ventana: VentanaAtencion,
): List<OcupacionDia>
```

Reglas:

- Una fila `h` está ocupada si el intervalo `[h, h+1)` local se solapa (`seSolapan`) con un
  turno que bloquea o con un bloqueo. Esto es lo mismo que hace hoy la grilla, expresado
  sobre intervalos en lugar de "fila de inicio + cantidad de filas".
- Un turno y un bloqueo sobre la misma hora cuentan **una** hora.
- Un turno `CANCELADO` o `AUSENTE` no suma a `turnos` ni a `horasOcupadas`.
- Un bloqueo que cruza la medianoche ocupa filas en cada día que toca, recortado a la
  ventana de cada uno.
- La ventana es `[ventana.desde, ventana.hasta + 1h)`. Con `VENTANA_POR_DEFECTO` son 15
  filas. En el Slice 6 la ventana pasa a depender del día y esta firma recibe un proveedor
  en lugar de un valor.
- `tieneBloqueo` es `true` si algún bloqueo ocupa al menos una fila **visible** de ese día.

`TurnosViewModel.proximaHoraLibre` pasa a usar `filasOcupadas`. El recorte de bloqueos para
pintar (`BloqueoConFila`) sigue en el ViewModel, porque es presentación, pero se verifica
con un test de no regresión que la primera hora libre no cambia.

### `ObtenerOcupacionUseCase`

```kotlin
operator fun invoke(desde: LocalDate, hasta: LocalDate): Flow<List<OcupacionDia>>
```

- `[desde, hasta]` es inclusivo y se convierte a
  `[desde.atStartOfDay(zona), hasta.plusDays(1).atStartOfDay(zona))`.
- Hace `combine` de `turnos.observarEnRango` y `bloqueos.observarEnRango`, y llama a
  `calcularOcupacion` con todas las fechas del rango.
- Devuelve **una entrada por fecha**, también para los días vacíos.
- Recibe `VentanaAtencion` por constructor, como `CrearTurnoUseCase`.

---

## 4. ViewModel

Se mantiene un solo `TurnosViewModel`. Ya es dueño de la fecha y del `cargaJob` que cancela
la carga anterior. Un segundo ViewModel tendría que sincronizarse con él.

```kotlin
enum class VistaAgenda { DIA, SEMANA, MES }
```

`TurnosUiState` gana:

| Campo | Qué es |
|---|---|
| `vista: VistaAgenda` | Vista activa; arranca en `DIA` |
| `vistaOrigen: VistaAgenda?` | Desde qué resumen se abrió el día actual; `null` si no hay vuelta |
| `resumen: List<OcupacionDia>` | Días del período en Semana/Mes; vacío en Día |

`fecha` pasa a ser la **fecha ancla**:

- Día: la fecha visible.
- Semana: cualquier día de la semana; el período va de `fecha.with(MONDAY)` a `+6`.
- Mes: cualquier día del mes; el período va de `withDayOfMonth(1)` a `lengthOfMonth()`.

Operaciones:

| Función | Efecto |
|---|---|
| `cambiarVista(v)` | Cambia la vista, conserva la fecha ancla, limpia `vistaOrigen`, recarga |
| `irPeriodoAnterior()` / `irPeriodoSiguiente()` | ±1 día / semana / mes según `vista`. El mes usa `plusMonths`, así el 31/01 + 1 mes da 28/02 o 29/02 |
| `abrirDia(fecha)` | `vista = DIA`, `fecha = fecha`, `vistaOrigen` = la vista anterior; recarga |
| `volverAlResumen()` | Si hay `vistaOrigen`, vuelve a ella **conservando la fecha** (la semana o el mes que contiene el día) |

`irDiaAnterior` e `irDiaSiguiente` se reemplazan por las funciones de período.

`cargar()` cancela el job anterior y colecciona según la vista: la agenda del día, como hoy,
o `ObtenerOcupacionUseCase` sobre el período. **Nunca hay dos colecciones vivas.** Un error
de carga en cualquier vista va a `errorCargaRes` y limpia `turnos`, `bloqueos` y `resumen`:
un resumen vacío por error afirmaría "semana libre". `reintentar()` sirve para las tres
vistas.

El estado del diálogo de bloqueo (`dialogo`) se descarta al salir de la vista Día.

---

## 5. UI

### `TurnosScreen`

- Debajo del top bar va un `SingleChoiceSegmentedButtonRow` "Día · Semana · Mes".
- Las flechas del top bar llaman a `irPeriodoAnterior` y `irPeriodoSiguiente`, con su
  descripción según la vista ("Día anterior", "Semana anterior", "Mes anterior").
- Título del top bar:

  | Vista | Ejemplo |
  |---|---|
  | Día | `14/12/2026` (formato actual) |
  | Semana | `14 – 20 dic 2026`; si cruza mes, `29 dic – 4 ene 2027` |
  | Mes | `diciembre 2026` |

  Los nombres de mes salen de `DateTimeFormatter` con el `Locale` del dispositivo, no de
  `strings.xml`. Los separadores del rango van en un string con placeholders.
- El FAB solo aparece en la vista Día.
- Un `BackHandler(enabled = vista == DIA && vistaOrigen != null)` llama a
  `volverAlResumen()`.
- Con `cargando`, `errorCargaRes` y su cartel de "Reintentar" funciona igual en las tres
  vistas.

### `SemanaResumen.kt`

- Un `LazyColumn` de 7 filas con `key = { it.fecha }`.
- Cada fila muestra el día abreviado y el número ("lun 14") y la cantidad de turnos con
  plural (`pluralStringResource`: "Sin turnos", "1 turno", "3 turnos").
- Debajo lleva una `LinearProgressIndicator` de `horasOcupadas / 15` y un ícono de bloqueo
  si `tieneBloqueo`.
- Hoy se resalta con `colorScheme.primaryContainer`.
- La fila entera es un solo target (alto mínimo de 48dp) que llama a `abrirDia(fecha)`.

### `MesCalendario.kt`

- Encabezado con las iniciales de los días, de lunes a domingo, desde el `Locale`.
- La grilla tiene 7 columnas por 4 a 6 filas y **no es lazy** (son 42 celdas como máximo).
  La arma una función pura `semanasDelMes(mes): List<List<LocalDate>>`, testeable.
- Cada celda del mes muestra el número del día y un fondo en 4 niveles según
  `horasOcupadas`:

  | Nivel | Rango | Color |
  |---|---|---|
  | Libre | 0 | `surface` |
  | Baja | 1–5 | `primary` al 20 % |
  | Media | 6–10 | `primary` al 45 % |
  | Llena | 11–15 | `primary` al 75 % |

- El texto de la celda usa el `on…` correspondiente al nivel. Un punto marca si hay bloqueo.
- Los días de relleno de los meses vecinos van con `onSurface` atenuado, sin fondo, sin
  punto y sin target.
- Hoy se marca con un borde `primary`.

### Accesibilidad

- Cada día del resumen es un único nodo con `mergeDescendants`. Su texto completo sale de un
  string con placeholders: "lunes 14 de diciembre, 3 turnos, 5 de 15 horas ocupadas, con
  bloqueo".
- `onClickLabel` = "Abrir la agenda del día".
- **La ocupación nunca se comunica solo con color:** en el mes, la descripción la dice en
  palabras.
- Los días de relleno quedan fuera del árbol de accesibilidad (`clearAndSetSemantics {}`).

Cero strings hardcodeados y sin colores literales: todo sale de `MaterialTheme.colorScheme`
y `strings.xml`.

---

## 6. Testing

| Ubicación | Qué |
|---|---|
| `src/test` | `OcupacionDiaTest`: turno de 2 h = 2 horas; `CANCELADO`/`AUSENTE` no cuentan; turno + bloqueo en la misma hora = 1; bloqueo que cruza medianoche se reparte; día bloqueado entero = 15; turno que termina pasadas las 23:00 se recorta; `tieneBloqueo` solo con filas visibles |
| `src/test` | `ObtenerOcupacionUseCaseTest`: conversión del rango inclusivo a `Instant` con la zona; una entrada por fecha incluso vacía; reacciona a una nueva emisión |
| `src/test` | `TurnosViewModelTest`: cambiar a Semana pide lunes–domingo; Mes pide 1–último; flechas ±1 día/semana/mes, incluido el 31/01 → febrero; `abrirDia` guarda origen y `volverAlResumen` lo restaura con la misma fecha; cambiar de vista cancela la colección anterior; error en el resumen → cartel, `resumen` vacío; `proximaHoraLibre` no cambia (no regresión) |
| `src/test` | `SemanasDelMesTest`: mes que empieza en lunes (5 filas, sin relleno inicial), mes que empieza en domingo (6 filas), febrero de 28 días que empieza en lunes (4 filas) |
| `androidTest` | Solo el rename `observarDelDia` → `observarEnRango` en los tests de repositorios. Los DAO no cambian |

---

## 7. Fuera de alcance

| Qué | Dónde |
|---|---|
| Ocupación sobre el horario de atención real de cada día | Slice 6 |
| Botón "Hoy" | Se agrega si el uso lo pide |
| Deslizar para cambiar de período | Ídem; las flechas alcanzan |
| Crear turnos o bloqueos desde semana o mes | Se entra al día y se crea ahí |
| Persistir la vista elegida entre sesiones (DataStore) | Fase 3 / pulido |

---

## 8. Deudas que este slice crea

| Deuda | Disparador |
|---|---|
| El resumen recalcula el período entero ante cualquier cambio de un turno o bloqueo del rango | El mes pasa de unos cientos de turnos |
| El flujo de turnos del resumen trae el `JOIN` con servicios sin usarlo | Ídem; ahí conviene una query sin `JOIN` |
| La vista elegida no sobrevive a la muerte del proceso (no va al `SavedStateHandle`) | Reportes de usuarios |

---

## 9. Decisiones de implementación

Ambigüedades de la spec resueltas al implementar, siempre por la opción más simple que
respeta `AGENTS.md`.

| Tema | Decisión |
|---|---|
| Qué turnos cuentan en un día | Solo los que **arrancan** ese día local, para `turnos` y para `horasOcupadas`. Es el mismo conjunto que consulta la grilla del día (por `inicio`), así un turno de 22:00 largo no tapa filas del día siguiente en el resumen sin taparlas en la grilla |
| `VentanaAtencion` en `TurnosViewModel` | No se inyecta: el ViewModel usa `VENTANA_POR_DEFECTO` (de ahí salen `HORA_INICIO`, `HORA_FIN` y `TOTAL_FILAS`). La grilla es de 15 filas fijas hasta el Slice 6, y un décimo parámetro de constructor rompe el umbral de detekt. `ObtenerOcupacionUseCase` sí la recibe por constructor |
| Cantidad de filas | `VentanaAtencion.totalFilas()` en `domain` (`hasta - desde + 1`) |
| "Hoy" en la UI | `TurnosUiState.hoy`, calculado en el ViewModel con `ClockProvider` y la zona inyectada en cada carga. La UI no llama a `LocalDate.now()` |
| Denominador "de 15 horas" | `TurnosUiState.horasVentana`, que llena el ViewModel desde la ventana; la UI no hardcodea el 15 |
| Período y desplazamiento | Funciones puras `periodoDe(vista, fecha)` y `desplazar(vista, fecha, pasos)` en `ui/screens/turnos/VistaAgenda.kt` |
| Flechas en un día abierto desde un resumen | Conservan `vistaOrigen`: "atrás" vuelve al resumen que contiene el día visible, aunque se haya movido con las flechas |
| `cambiarVista` a la vista activa | Sin origen pendiente es un no-op (no recarga) |
| Contenido al cambiar de vista | Se limpia el de la vista anterior (`turnos`/`bloqueos`/`proximaHoraLibre`/`dialogo` al ir a un resumen; `resumen` al ir a Día). Moverse dentro de la misma vista no limpia: la pantalla muestra el indicador de carga |
| Título de semana que cruza de mes | `d MMM – d MMM yyyy` aunque cruce de año (como el ejemplo `29 dic – 4 ene 2027`). Patrones con `DateTimeFormatter.ofPattern(..., Locale.getDefault())`; el mes, con `LLLL yyyy` (forma standalone) |
| Fecha hablada | `"%1$s %2$d de %3$s"` en `strings.xml`, con día y mes de `getDisplayName(TextStyle.FULL, Locale.getDefault())`. El "de" queda traducible |
| "Sin turnos" | String aparte: en español los plurales no tienen categoría `zero`. El `plurals` declara `one`, `many` y `other` |
| Colores del mes | Los niveles son `primary` con alfa compuesto sobre `surface`. Texto `onSurface` en Libre, Baja y Media, y `onPrimary` en Llena. Los rangos viven en `nivelOcupacion(horas)`, pura y testeada |
| Ícono de bloqueo en la semana | Decorativo (`contentDescription = null`): el nodo del día ya dice "con bloqueo" |
| Encabezado de iniciales del mes | Fuera del árbol de accesibilidad: cada celda ya dice el nombre del día |
| Fakes | `FakeTurnoRepository` gana `rangos`, como el de bloqueos. Los helpers `emitirDelDia` conservan el nombre: son API de test, no del repositorio |
