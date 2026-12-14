# Deuda técnica registrada

Cada ítem dice **qué** se postergó, **por qué** se puede postergar y **qué** lo dispara. Un ítem
sin disparador conocido es una excusa, no una deuda.

Nada de esto bloquea el MVP. Todo esto explota en algún momento si no se atiende.

---

## Slice 1 — `Servicio`

### `servicios` sin índice sobre `nombre`

**Qué.** No hay ningún índice. La query es `WHERE deletedAt IS NULL ORDER BY nombre`.

**Por qué se puede postergar.** La tabla guarda el catálogo de un profesional: decenas de
filas, no millones. Un full scan con sort sobre 50 filas es submilisegundo. Además
`obtenerPorId` ya lo sirve el índice de la PK.

**La trampa.** Un índice normal sobre `nombre` **no sirve** este `ORDER BY`: SQLite ordena
el índice con collation `BINARY`, que no es la de la query, así que el planner igual va a
sortear. Hay que declarar la collation explícitamente:

```sql
CREATE INDEX idx_servicios_vivos_nombre
  ON servicios(nombre COLLATE NOCASE) WHERE deletedAt IS NULL;
```

Ojo: hoy el orden que ve el usuario lo aplica un `Collator` de locale en Kotlin
(`core/text/OrdenAlfabetico.kt`), no el `ORDER BY`. El índice cubre la query de SQL, no el
sort de Kotlin. Cuando la agenda consulte el catálogo por nombre, evaluá de nuevo.

**Disparador.** El catálogo pasa de ~100 filas, o aparecen búsquedas por nombre.

---

### TOCTOU en `ActualizarServicioUseCase`

**Qué.** El use case lee la fila y después la actualiza, sin transacción. En la ventana
intermedia otro flujo podría soft-deletearla; el `@Update` resuelve **por PK solamente** y no
mira `deletedAt`, así que escribiría la copia leída — con `deletedAt = null` — y
**resucitaría la fila**.

**Por qué se puede postergar.** La app es mono-usuario y offline. La UI abre un diálogo
modal, así que no hay dos escrituras concurrentes. La probabilidad real hoy es cero.

**Disparador.** Cualquier escritura concurrente sobre la misma fila: importación de un
catálogo, sync, o un ViewModel que dispare `actualizar` sin pasar por el diálogo.

**Cómo se arregla.** El patrón ya está en el repo: un `@Query` condicional que devuelve
`Int`, como `marcarEliminado` hace. Falta el equivalente
`UPDATE ... WHERE id = :id AND deletedAt IS NULL`, o un `@Transaction`.

---

### `capturandoErrores` no cubre `Error` ni `Throwable`

**Qué.** El helper captura `Exception`, no `Error`. Un `OutOfMemoryError` o un
`StackOverflowError` se propagan en vez de convertirse en `Result.failure`.

**Por qué está bien así.** `Error` no es recuperable: convertirlo en `Result.failure`
deja la app en un estado que no puede seguir. Que reviente es lo correcto.

**Disparador.** Ninguno. Está documentado para que nadie lo "arregle" a `Throwable`.

---

### El `SnackbarHost` del `Scaffold` queda detrás de los diálogos

**Qué.** `ServiciosRoute` compone los diálogos fuera del `Scaffold`, así que el
`SnackbarHost` que vive dentro queda por debajo del scrim. Un error que llegue con un
diálogo abierto no se ve.

**Por qué se puede postergar.** Hoy es inalcanzable: el diálogo se cierra de forma síncrona
antes de que un error pueda llegar.

**Disparador.** El primer flujo que deje un diálogo abierto mientras se dispara una
escritura. El Slice 3 (turnos) es el candidato: guardar un turno y volver atrás.

**Cómo se arregla.** ~~Mover el `SnackbarHost` a un `Box` raíz por encima de los
diálogos.~~ **No alcanza** (comprobado en el Slice 4): un `AlertDialog` vive en su propia
ventana y tapa cualquier snackbar de la pantalla, esté donde esté en el árbol. El patrón que
funciona es el del Slice 4: el error de escritura se muestra **inline en el diálogo**, que no
se cierra ante un error, con el estado del diálogo en el ViewModel. `TurnosScreen` ya no tiene
snackbar; `ServiciosRoute` sigue con el problema.

---

### Separador decimal del campo de precio hardcodeado

**Qué.** `aTextoPrecio()` produce `"$unidades,${resto}"` con coma fija, y `aCentavos()`
hace `replace(',', '.')` sin aceptar separador de miles. En un device en `en-US`, editar un
servicio precarga el campo con formato argentino, y `"1.234,56"` no parsea: el usuario ve
"El precio no puede ser negativo", que es un mensaje **falso**.

**Por qué se puede postergar.** El MVP es para un usuario rioplatense. Fase 3 trae
localización y ahí hay que revisarlo.

**Disparador.** El primer device fuera de es-AR/es-ES, o el primer `import` de catálogo.

**Cómo se arregla.** `NumberFormat` con el locale, igual que ya hace bien
`CurrencyFormatter`.

---

### `precioCentavos` no se valida en `domain`

**Qué.** `validarServicio` chequea nombre, duración y precio, pero no `color`. El dominio
acepta cualquier `Int` como ARGB, incluido `0` (totalmente transparente).

**Por qué se puede postergar.** El único productor es `ServicioEditorDialog`, que ofrece
ocho tonos de `ServicioColors`. Es inalcanzable.

**Disparador.** Import de catálogo o sync: un payload remoto con `color = 0` pasa la
validación y renderiza un punto invisible.

---

### `ValidacionServicio.kt` es PascalCase para una función

**Qué.** Los archivos de función top-level en Kotlin se nombran en minúscula. Acá está en
PascalCase porque el nombre parece un tipo.

**Por qué no se movió.** Renombrarlo es cosmético y el nombre es legible. Detekt no lo marca.

**Disparador.** Cuando alguien más aplique el mismo criterio y el nombre quede inconsistente
con el resto.

---

### `javax.inject.Inject` en `domain`

**Qué.** Los use cases importan `javax.inject.Inject`. No es una violación de la regla 1
(`android`, `androidx`, `data`), y son anotaciones puras que se borran en runtime.

**Por qué se acepta.** README dice que `domain` "no depende de nada de Android **ni de
frameworks concretos**", y ahí hay tensión real. AGENTS.md prohíbe módulos nuevos durante el
MVP, así que la tensión no se puede resolver sin payload extra.

**Disparador.** El día que se quiera testear `domain` en un módulo JVM puro, esto es lo
primero que hay que sacar.

---

### `core/` no está protegido de importar Android

**Qué.** AGENTS.md dice que `core` es usable desde cualquier capa, y eso es lo que hace
legítimo que `domain` importe `ClockProvider`. Pero nadie verifica automáticamente que
`core/` siga siendo framework-free: hoy es una convención, no una garantía.

**Por qué no se agrega la regla.** Detekt no tiene una regla de imports prohibidos por
paquete. Habría que escribirla a mano o agregar un test de arquitectura.

**Disparador.** El primer `import android.*` en `core/`. En ese momento la pureza de
`domain` se rompe en silencio y el grep manual de AGENTS.md es lo único que lo detecta.

**Cómo se arregla.** Un test de arquitectura en `src/test` que falle si aparece
`android`/`androidx` en `core/`.

---

### Previews con strings en español hardcodeados

**Qué.** `ServiciosScreen.kt`, `ServicioEditorDialog.kt`, `ClientesScreen.kt`,
`ClienteEditorDialog.kt` y `ClienteDetalleScreen.kt` tienen `"Corte de pelo"`,
`"Coloración"`, `"Juan Pérez"`, `"Ana"` en sus `@Preview`.

**Por qué se deja.** No son `Text()`: son el campo `nombre` de un `Servicio` o `Cliente` de
prueba, y los previews nunca se componen en la app. AGENTS.md apunta a texto *visible al
usuario* y esto no lo es. Meterlos en `strings.xml` ataría el preview a un recurso.

**Disparador.** Si los previews se convierten en capturas de Play Store.

---

## Slice 2 — `Clientes`

### `clientes` sin índice sobre `nombre`

**Qué.** Mismo caso que `servicios`: `ClienteDao.observarTodos()` es
`WHERE deletedAt IS NULL ORDER BY nombre COLLATE NOCASE`, sin ningún índice. Nota que
`ClienteEntity.kt` ya apunta acá, así que la referencia estaba rota: el ítem no existía.

**Por qué se puede postergar.**Igual que en servicios: el archivo de un profesional son
cientos de filas, y un full scan con sort sobre eso es submilisegundo. Además la búsqueda
**no** va a SQL: es acento-insensible en Kotlin, imposible de expresar con `LIKE`.

**Disparador.** Miles de clientes, o el slice 2 de sync (Fase 2).

**Trampa igual a la de servicios:** el índice hay que declararlo con la collation explícita
o no sirve el `ORDER BY`.

---

### TOCTOU en `ActualizarClienteUseCase`

**Qué.** Espejo exacto del de `Servicio`: el use case lee la fila y después la actualiza
sin transacción; `ClienteDao.actualizar` es `@Update`, resuelve **por PK solamente** y no
mira `deletedAt`. Un soft delete en la ventana intermedia resucitaría la fila. El KDoc de
`ActualizarClienteUseCase.kt` ya lo declara, pero el ítem de acá solo nombraba a
`ActualizarServicioUseCase`.

**Por qué se puede postergar.** Mono-usuario y offline, y la UI abre un diálogo modal: no
hay dos escrituras concurrentes.

**Disparador.** Escritura concurrente sobre la misma fila: import de contactos, sync, o un
ViewModel que dispare `actualizar` sin pasar por el diálogo.

**Cómo se arregla.** `UPDATE ... WHERE id = :id AND deletedAt IS NULL` con un `@Query`
condicional que devuelva `Int`, como ya hace `marcarEliminado`.

---

### Un borrado concurrente se reporta como error genérico

**Qué.** Si `marcarEliminado` afecta 0 filas, `ClienteRepositoryImpl` (y
`ServicioRepositoryImpl`) hacen `check(...)`, que lanza `IllegalStateException`.
`capturandoErrores` la envuelve y `ErrorRes.kt` cae en `else -> R.string.error_generico`.
El dominio ya tiene `ErrorCliente.NoExiste` para ese caso y el usuario nunca lo ve.

**Por qué se puede postergar.** La ventana es chica: `EliminarClienteUseCase` consulta antes
de borrar, así que solo se alcanza con dos escrituras simultáneas, que hoy no existen.

**Disparador.** Lo mismo que la ventana TOCTOU de arriba. **Arreglarlos juntos**: en vez de
`check`, tirar `ErrorCliente.NoExiste` cuando el `@Query` devuelve 0.

---

### `OrdenAlfabetico` usa `Locale.getDefault()` dentro de `data/`

**Qué.** El orden que ve el usuario depende del locale del teléfono, y no es inyectable:
cambia el resultado sin que nadie cambie el código. Un test que afirme el orden corre bajo
el locale default de la JVM de CI.

**Por qué se puede postergar.** Es la misma clase de dependencia implícita de entorno que
`ClockProvider` vino a eliminar para el reloj, pero acá el locale es correcto por defecto en
un teléfono y en la JVM de CI también es estable.

**Disparador.** El primer test de orden que falle solo por locale, o un usuario con el
teléfono en un locale que no sea el de sus datos.

---

### Regex de contacto duplicadas entre `domain` y `ui`

**Qué.** `ValidacionCliente.kt` define `FORMATO_EMAIL` y `FORMATO_TELEFONO`; `ClienteEditorDialog.kt`
tiene copias idénticas para validar en vivo. Hoy son iguales carácter por carácter, y nada
ata las dos copias salvo un test de `ValidacionCliente`.

**Por qué se puede postergar.** La divergencia rompería el feedback inmediato del formulario
(el usuario escribe algo que el dominio va a rechazar y ve el error después), no la
correctitud: la validación autoritativa es la de `domain`.

**Disparador.** La primera regla nueva de validación, o el primer test de UI de un campo de
contacto.

**Cómo se arregla.** Exponer el validador del dominio como predicado público y que la UI lo
reuse, o mover los patrones a `core/`.

---

### Sin límites de longitud en `nombre` ni `notas`

**Qué.** `validarCliente` chequea presencia y formato, pero no tamaño, y el diálogo no usa
`maxLength`. No hay regla de contrato ni del README que lo exija.

**Por qué se puede postergar.** Hoy el único productor es el formulario.

**Disparador.** Fase 2: el import del **Contacts Provider** crea clientes sin pasar por el
formulario, y un contacto con un campo de notas gigante entra directo.

---

### `1.json` fue borrado: toda base v1 en disco crashea

**Qué.** Decisión deliberada: la v1 nunca salió de desarrollo, así que en vez de una
migración falsa se borró `app/schemas/.../1.json` y se exportó la v2. Room lanza
`IllegalStateException` al abrir, y **no** hay `fallbackToDestructiveMigration()` por
diseño.

**Por qué se acepta.** Una migración `1→2` inventada costaría más de lo que ahorra: nunca
hubo usuarios que perder.

**Consecuencias que hay que tener presentes.** (a) Ya no se puede escribir ni testear una
`Migration(1, 2)`: la historia del esquema se reinicia. (b) Cualquier emulador o máquina de
desarrollo con un `turnero.db` v1 **crashea al abrir la app**; se resuelve borrando los
datos de la app, no tocando el código. (c) `2.json` tiene que entrar al commit: sin el
schema versionado no se puede testear ninguna migración futura.

**Disparador.** El próximo bumpeo de versión. Ahí la v2 sí estará publicada y la historia
empieza en serio: `1.json` deja de ser borrable.

---

### El argumento de ruta de la ficha no está verificado end-to-end

**Qué.** `UuidSerializer` resuelve el `NavType` por `serialName` (androidx.navigation
compara contra `"kotlin.String"` y compañía, **no** por `kind`), así que el descriptor pide
el de `String.serializer()`. Ese contrato está fijado por un test JVM
(`UuidSerializerTest`), y `ClienteDetalleViewModelTest` cubre el ViewModel, pero que la
navegación escriba ese `String` en el `Bundle` y la ficha se abra de verdad solo se
comprueba con un emulador.

**Por qué se puede postergar.** No hay emulador local; `connectedDebugAndroidTest` corre
solo en `main` de CI.

**Disparador.** Primer CI sobre `main` de la rama con Slice 2, o el primer `adb` de
desarrollo. **Ahí hay que correr un test instrumentado que navegue a la ficha y vuelva
atrás**; `ClientesFilaSemanticaTest` no cubre navegación real.

---

### Layout no adaptativo para tablet

**Qué.** `ClientesScreen` y `ClienteDetalleScreen` usan `fillMaxSize()` sin tope de ancho. En
una tablet de 10" apaisada una `Card` se estira de borde a borde con 16dp de margen.

**Por qué se puede postergar.** `AlertDialog` ya viene capeado por Material 3 en 560dp, así
que los diálogos no son el problema. El MVP es para teléfono.

**Disparador.** Fase 3, o el primer `androidTest` en una pantalla de tablet.

---

### Nada ejercita la localización

**Qué.** `res/` tiene `values/` y `values-night/`, ningún `values-<lang>/`. Todo está
externalizado — la promesa estructural de Fase 3 está cumplida — pero un `%1$s` mal contado
o una `'` sin escapar en `strings.xml` no lo agarra CI.

**Por qué se puede postergar.** Fase 3 tiene que crear el esqueleto de traducciones; sin él,
un `values-es/` de prueba no compra nada.

**Disparador.** La primera traducción real.

---

## Slice 3+ — `Turnos`

### `idx_turnos_vivos_inicio` no es parcial

**Qué.** El diseño pide `CREATE INDEX idx_turnos_vivos_inicio ON turnos(inicio) WHERE
deletedAt IS NULL` y el índice que existe es **sin el `WHERE`**. Está declarado con
`@Index` en `TurnoEntity` y queda así en `3.json`:

```sql
CREATE INDEX IF NOT EXISTS idx_turnos_vivos_inicio ON turnos (inicio)
```

El nombre promete "vivos" y no lo entrega.

**Por qué se puede postergar.** El `@Index` de Room 2.8.5 sólo admite `value`, `orders`,
`name` y `unique`; no hay ninguna cláusula para un índice parcial. Y un índice completo
**sigue siendo correcto**: incluye las filas borradas, pero la query igual filtra
`deletedAt IS NULL` después de usar el índice, así que devuelve lo mismo. Se paga sólo en
tamaño — filas muertas que no van a ninguna parte.

**La trampa.** Para materializarlo de verdad hay que salirse del `@Index`: o SQL crudo en
un callback/migración, o un `@Query` de DDL. Eso lo saca del schema JSON exportado, así que
deja de aparecer en `3.json` y hay que verificarlo aparte.

**Disparador.** El histórico de turnos crece (acumular meses de soft-deleted), o alguien
reevaluando índices del slice. Si se implementa, borrar esta entrada.

---

### Reabrir un `CANCELADO` y su ventana de carrera

**Qué.** El chequeo de solapamiento se corre al `crear` y al `actualizar`, pero un turno en
`CANCELADO` no bloquea su franja: mientras estuvo cancelado, otro turno pudo tomar su hora.
`TurnoRepositoryImpl.cambiarEstado` ya vuelve a chequear cuando la transición hace que el
turno vuelva a bloquear (de `CANCELADO`/`AUSENTE` a `PENDIENTE`/`CONFIRMADO`), pero el
mismo hueco existe en dos variantes todavía:

1. **Editar la hora de un `CANCELADO` a una franja ocupada.** `actualizar` chequea contra
   los estados que *bloquean*, y como el turno editado no bloquea y se excluye a sí mismo,
   el chequeo pasa: la edición entra, y recién al revivirlo el choque se haría visible.
2. **La reversión sigue dos pasos por fuera de la transacción si algún día se delega a la
   UI** (leer el turno, decidir, escribir).

**Por qué se puede postergar.** Los caminos están cerrados en el repositorio, que es donde
vive la atomicidad. No hay forma de llegar a dos turnos solapados sin pasar por la
transacción que lo impide.

**La trampa.** Cualquier camino nuevo que escriba `estado` o `inicio` sin pasar por
`TurnoRepositoryImpl` reintroduce el problema sin ruido: no crashea, sólo se ven dos turnos
en la misma hora en la grilla.

**Disparador.** Aparecer un tercer escritor de turnos (sync, import, migración), o sumar la
edición de un `CANCELADO` como caso de uso visible en la UI.

---
### `Turno.duracionMin` ya está prometido en la UI

**Qué.** `strings.xml` ya le dice al usuario, al confirmar una baja: *"Los turnos que ya lo
tienen asignado no se modifican."* La capa de UI contrató un invariante de datos antes de
que exista el código que lo cumple.

**Disparador.** Slice 3. El soft delete de `Servicio` **no** puede tocar filas de `turno`:
ni por cascade, ni "actualizando la duración", ni reescribiendo snapshots. Y
`Turno.duracionMin` tiene que seguir siendo un `Int` copiado, no un JOIN.

Si alguien lo convierte en relación, ese string pasa a ser mentira y los turnos agendados
se mueven solos.

---

### `"dd/MM/yyyy"` y `"HH:mm"` hardcodeados en la capa de UI

**Qué.** `DateTimeFormatter.ofPattern("dd/MM/yyyy")` y `ofPattern("HH:mm")` viven sueltos en
`TurnosScreen.kt` y `TurnoDetalleScreen.kt` (el mismo patrón ya existía en
`ClientesScreen.kt` y `ClienteDetalleScreen.kt`). El separador y el orden de la fecha son
detalles de locale: en `en-US` lo correcto es `MM/dd/yyyy`, y hay locales donde el separador
no es `/`.

**Por qué se puede postergar.** El MVP es rioplatense (mismo criterio que el ítem de
`aTextoPrecio` en Slice 1): `dd/MM/yyyy` y `HH:mm` son correctos para es-AR/es-ES. La Fase 3
promete localización y ahí se centralizan los patrones junto con las traducciones.

**Cuidado.** `res/values/strings.xml` no formatea fechas: no alcanza con externalizar el
patrón como string. Hay que ir por `java.text.DateFormat` con el locale del device, o por
patrones de fecha vía `android.text.format.DateFormat`. Y el formateo queda en `ui/`, no
en `domain` ni `data`: es presentación.

**Disparador.** La primera traducción (Fase 3), o el primer device fuera de es-AR/es-ES.

---

### El nombre histórico del servicio se resuelve con `INNER JOIN` y no hay FK

**Qué.** La agenda, el historial y la ficha resuelven `servicioNombre`/`servicioColor` con un
`INNER JOIN servicios` que a propósito **no** filtra `servicios.deletedAt` (el nombre de un
turno es un hecho histórico). Pero `TurnoEntity` **no declara `foreignKeys`** y el schema
exportado tampoco las tiene: nada garantiza que `turno.servicioId` resuelva a una fila de
`servicios`.

**La trampa.** Hoy no es alcanzable: el único borrado de servicios es soft, así que la fila
siempre existe. El día que aparezca un `servicioId` colgado —una importación, un sync, una
baja dura futura—, el `INNER JOIN` **esconde el turno** de la grilla, del historial y de la
ficha, mientras que `obtenerQueSolapan` (sin JOIN) **sigue bloqueando esa hora** y
`observarConteosPorEstado` (sin JOIN) **lo sigue contando** en las estadísticas. Resultado:
una hora que se ve libre, no se puede reservar, y un historial que no cierra.

`servicioColor` es `Int?` justamente por ese caso, pero `servicioNombre` es `String` no-null:
con `INNER JOIN` la rama nula es inalcanzable, así que la nulabilidad está a medias.

**Por qué se puede postergar.** No hay forma de generar un `servicioId` colgado con el código
actual; requiere un escritor nuevo (sync/import) o cambiar el borrado de servicios.

**Disparador.** El primer import/sync de turnos, o cualquier baja dura de `Servicio`. El fix
natural es `LEFT JOIN` + `servicioNombre: String?` + un fallback en la UI ("Servicio
eliminado"), y declarar la FK para tener una invariante en vez de una convención.

---

### Queries de agenda/historial sin servicio quedaron muertas en producción

**Qué.** `TurnoDao.observarDelDia` y `TurnoDao.observarDeCliente` (las que devuelven
`TurnoEntity` sin el `JOIN`) ya no las llama el repositorio: la agenda y el historial usan las
variantes `...ConServicio`. Sólo las usan los tests instrumentados.

**Por qué se puede postergar.** Compilan y no rompen nada; son el camino viejo, que ya no está
enchufado.

**Cuidado.** Dejarlas invita a que un cambio futuro en `data/` las tome y reintroduzca una
agenda sin `servicioNombre`, que es exactamente el bug que la proyección vino a arreglar.

**Disparador.** La próxima vez que se toque `TurnoDao` o su repositorio: borrarlas y migrar sus
tests a las variantes con servicio, o marcarlas explícitamente como "sólo para tests que no
proyectan".

---

### `VentanaAtencion` es un valor fijo, no un `HorarioAtencion` por día

**Qué.** `VENTANA_POR_DEFECTO` (08:00–22:00) se inyecta como valor constante en
`CrearTurnoUseCase` y `ActualizarTurnoUseCase`. No hay horario por día de semana ni cierre
distinto según el día.

**Por qué se puede postergar.** El MVP atiende con una única ventana. La ventana se inyecta
como valor y no se lee dentro de la función justamente para que el Slice 6 cambie la
implementación sin tocar los call sites.

**Disparador.** Slice 6: `HorarioAtencion` por día de semana.

**Pagada en el Slice 6.** Los use cases leen la ventana del día desde
`HorarioAtencionRepository.obtenerVentana(dia)`; `provideVentanaAtencion()` se borró de
`ClockModule` y un día cerrado devuelve `ErrorTurno.DiaCerrado`.

---

### Excepción deliberada a `servicios.deletedAt` en los JOIN de turnos

**Qué.** `observarDelDiaConServicio`, `observarDeClienteConServicio`, `obtenerPorIdConServicio`
y `observarUltimaVisita` **no** filtran `servicios.deletedAt` (sí filtran `turnos.deletedAt`).
El nombre del servicio de un turno es un hecho histórico, no un dato vigente; `Turno` guarda
snapshot de `duracionMin` pero no del nombre, así que filtrar el servicio borraría el nombre
justo donde el dato existe.

**Por qué se acepta.** Está escrito con nombre y motivo en el KDoc de cada query, y cubierto
por `TurnoDaoTest` (`elNombreDelServicioSobreviveAlSoftDeleteDelServicio`).

**Disparador.** Cuando alguien aplique a ciegas el grep de `deletedAt` de AGENTS.md y "corrija"
una de estas queries sin leer el motivo. El test falla antes de que el bug llegue a la ficha.

---

### La grilla no conoce horarios de atención: 15 filas fijas

**Qué.** `construirGrilla` arma siempre las filas de 08:00 a 22:00, sin importar el día ni si
el profesional atiende distinto ese día.

**Por qué se puede postergar.** Depende de `HorarioAtencion`, que todavía no existe: la grilla
del Slice 3 es una lista de horas agendables, no una agenda con huecos.

**Disparador.** Slice 6: las filas de la grilla pasan a derivarse del horario del día.

**Pagada en el Slice 6.** `rangoDeGrilla` arma las filas desde la ventana del día, extendidas
a las horas con turnos fuera de horario (pintadas atenuadas y sin menú); un día cerrado sin
turnos muestra el cartel "Cerrado".

---

## Slice 4 — Agenda día y bloqueos

Las cinco deudas de la §8 de `docs/superpowers/specs/2026-10-28-slice-4-agenda-dia-design.md`.

### Bloqueos anclados a la hora

**Qué.** Un bloqueo empieza y termina en hora en punto, igual que los turnos. No se puede
bloquear de 13:30 a 14:15.

**Por qué se puede postergar.** La grilla entera es de una fila por hora; un bloqueo con
minutos necesita la misma granularidad que los turnos para tener sentido.

**Disparador.** Un caso de uso real con franjas parciales, o que los turnos admitan minutos.

---

### Bloqueos no recurrentes

**Qué.** Cada bloqueo es un rango único. "Todos los lunes de 13 a 14" se carga a mano, uno
por uno.

**Por qué se puede postergar.** El Slice 6 trae `HorarioAtencion` por día de semana, que
cubre lo recurrente más común (no atender ciertos días u horas).

**Disparador.** Un usuario con un bloqueo semanal repetido que no se resuelva con el horario
de atención.

---

### El FAB no recalcula la hora sugerida con el reloj en vivo

**Qué.** `proximaHoraLibre` se calcula cuando cambia la agenda o el día, no cuando pasa el
tiempo. Con la pantalla abierta de 09:55 a 10:05, el FAB sigue sugiriendo las 09:00.

**Por qué se puede postergar.** El editor de turno valida igual el horario. El peor caso es
una sugerencia vieja, no un turno inválido.

**Disparador.** Quejas de sugerencias en el pasado, o el Slice 7 (que ya va a necesitar un
"tick" de reloj para recordatorios).

---

### `idx_bloqueos_vivos_inicio` no es parcial

**Qué.** Mismo caso que `idx_turnos_vivos_inicio` (ver Slice 3+): `@Index` de Room no admite
`WHERE deletedAt IS NULL`, así que el índice incluye filas borradas.

**Por qué se puede postergar.** La query filtra `deletedAt IS NULL` igual; solo se paga en
tamaño. Una agenda tiene pocos bloqueos.

**Disparador.** El mismo que el de turnos. Arreglarlos juntos.

---

### "Hueco" sigue siendo celda libre de la ventana fija

**Qué.** La grilla y la próxima hora libre consideran libre cualquier hora de 08:00 a 22:00
sin turno ni bloqueo. No hay horario de atención real.

**Disparador.** Slice 6: `HorarioAtencion` y `ObtenerHuecosDisponiblesUseCase`.

**Pagada en el Slice 6.** "Hueco" es ahora `huecosDisponibles` de `domain` (ventana del día,
menos ocupadas, menos pasadas), expuesta por `ObtenerHuecosDisponiblesUseCase` y usada por el
FAB de la agenda.

---

### El diálogo de bloqueo no sobrevive a la muerte del proceso

**Qué.** El estado del diálogo (`TurnosUiState.dialogo`) vive en el ViewModel y sobrevive a
la rotación, y los campos del formulario usan `rememberSaveable`. Pero el *qué diálogo está
abierto* no va al `SavedStateHandle`: si el sistema mata el proceso con el diálogo abierto,
al volver la agenda aparece sin él.

**Por qué se puede postergar.** Es un formulario de cinco campos; perderlo tras una muerte de
proceso es una molestia, no una pérdida de datos.

**Disparador.** Formularios más largos en la agenda, o reportes de usuarios.

---

## Slice 5 — Agenda semana y mes

Las tres deudas de la §8 de `docs/superpowers/specs/2026-12-14-slice-5-agenda-semana-mes-design.md`.

### El resumen recalcula el período entero ante cualquier cambio

**Qué.** `ObtenerOcupacionUseCase` vuelve a correr `calcularOcupacion` sobre todos los días
del período cada vez que cambia un turno o un bloqueo del rango, aunque el cambio toque un
solo día.

**Por qué se puede postergar.** Un mes típico tiene decenas o pocos cientos de turnos; el
cálculo es lineal y en memoria, muy por debajo de un frame.

**Disparador.** El mes pasa de unos cientos de turnos.

---

### El flujo de turnos del resumen trae el `JOIN` con servicios sin usarlo

**Qué.** El resumen reutiliza `TurnoRepository.observarEnRango`, que resuelve nombre y color
del servicio con un `JOIN` que el resumen descarta.

**Por qué se puede postergar.** Es una sola suscripción, y a cambio el resumen ve exactamente
los mismos turnos que la grilla del día (incluida la limitación del `INNER JOIN`).

**Disparador.** El mismo que el anterior; ahí conviene una query sin `JOIN`.

---

### La vista elegida no sobrevive a la muerte del proceso

**Qué.** `vista`, `vistaOrigen` y la fecha ancla viven en `TurnosViewModel` y sobreviven a la
rotación, pero no van al `SavedStateHandle`: tras una muerte de proceso la agenda vuelve a
Día, en la fecha de hoy.

**Por qué se puede postergar.** Volver a elegir la vista es un toque; no se pierde ningún
dato.

**Disparador.** Reportes de usuarios.

---

## Slice 6 — Horarios de atención

Las tres deudas de la §6 de `docs/superpowers/specs/2026-12-14-slice-6-horarios-huecos-design.md`.

### Una sola franja por día (sin turno cortado)

**Qué.** `HorarioAtencion` tiene una única franja `[horaInicio, horaFin)` por día de semana.
Un horario de 9 a 13 y de 15 a 19 se carga como 9 a 19 con un bloqueo de 13 a 15, uno por
día.

**Por qué se puede postergar.** El bloqueo resuelve el caso sin pérdida de datos, y el
modelo de una franja mantiene simples la grilla, los huecos y la ocupación.

**Disparador.** Un profesional que corta al mediodía todos los días.

---

### Sin excepciones de horario por fecha

**Qué.** El horario es por día de la semana; no hay "este sábado puntual abro" ni "este
martes cierro" sin tocar el horario de todos los martes.

**Por qué se puede postergar.** Se resuelve hoy con un bloqueo (cerrar una fecha) o abriendo
y volviendo a cerrar el día en la pantalla de horarios (abrir una fecha).

**Disparador.** Usuarios que abren o cierran fechas sueltas con frecuencia.

---

### Cambiar el horario no avisa de los turnos que quedan fuera

**Qué.** Achicar el horario o cerrar un día no avisa ni mueve los turnos ya agendados que
quedan fuera. La grilla los sigue mostrando, en filas marcadas fuera de horario.

**Por qué se puede postergar.** Los turnos no se pierden ni se invalidan: siguen visibles en
la agenda del día y en el conteo del resumen.

**Disparador.** Primer reporte de un turno "perdido" fuera de horario.

---

## Slice 7 — Recordatorios

Las cuatro deudas de la §6 de `docs/superpowers/specs/2026-12-14-slice-7-recordatorios-design.md`.

### Sin recordatorio al cliente

**Qué.** El recordatorio llega solo al profesional. No se envía SMS ni WhatsApp automático al
cliente.

**Por qué se puede postergar.** La app es mono-usuario y offline; el envío automático requiere
backend o el permiso `SEND_SMS`, ambos fuera del MVP.

**Disparador.** Fuera del MVP: decisión de agregar backend, o pedido explícito de usuarios.

---

### Anticipación global, no por turno

**Qué.** La anticipación del recordatorio es una sola para todos los turnos (Ajustes).

**Por qué se puede postergar.** Cubre el caso común; el modelo de reconciliación permite
agregar un override por turno sin cambiar el programador.

**Disparador.** Pedido de usuarios.

---

### El horizonte de 30 días depende del tick inexacto

**Qué.** Solo se programan los turnos de los próximos 30 días. Si la app nunca se abre y no hay
reinicio, los turnos más lejanos entran a la ventana solo cuando corre el tick diario
(`setInexactRepeating`).

**Por qué se puede postergar.** El tick no necesita permiso y en la mayoría de los equipos
corre; abrir la app o reiniciar también sincroniza.

**Disparador.** El tick falla en algún OEM agresivo con el ahorro de batería.

---

### Sin test end-to-end de la notificación disparada

**Qué.** Los tests cubren el cálculo, la reconciliación, el DAO y el programador contra el
`AlarmManager` real, pero no que la notificación aparezca y abra el detalle.

**Por qué se puede postergar.** Las piezas están cubiertas por separado y el receptor es
delgado (relee el turno y publica).

**Disparador.** Infraestructura de UI Automator en CI.


---

## Slice 8 — Contacto

### Normalización de teléfonos heurística

**Qué.** `NumeroTelefono.paraWhatsApp` antepone el código de país configurado y quita los `0`
iniciales. No conoce planes de numeración: en Argentina un celular guardado como
`011 15 4321-1234` (con el `15` local) queda `54911154321…`, que WhatsApp rechaza.

**Por qué se puede postergar.** El profesional ve el error en WhatsApp y corrige la ficha;
guardar el número con `+` lo evita del todo. libphonenumber pesa ~1 MB.

**Disparador.** Quejas de números que no abren, o la importación desde Contacts Provider
(Fase 2), que trae formatos heterogéneos.

---

### `ContactIntents` sin test

**Qué.** Los `Intent` se arman con `android.net.Uri`, que en tests JVM es un stub. No hay
test que verifique el URI de `wa.me`, el `smsto:` ni los extras del email.

**Disparador.** El próximo cambio en `ContactIntents`: agregar un test instrumentado que
compare `intent.data` y los extras, o Robolectric si entra al proyecto.

---

## Slice 9 — Búsqueda y filtros

### La búsqueda por texto trae las filas a Kotlin

**Qué.** El filtro por nombre de cliente se aplica después de la consulta, sobre todas las
filas del período. Con "Todos" y sin otros filtros eso es la tabla entera de turnos.

**Por qué se puede postergar.** Un profesional individual acumula miles de turnos en años, no
millones; la lista es `LazyColumn` y Room corre la consulta fuera del hilo principal.

**Disparador.** Búsquedas que tardan más de ~100 ms, o más de ~20 000 turnos. El arreglo es
una columna `nombreNormalizado` en `clientes` (con migración) y un `LIKE` sobre ella, más un
`LIMIT` con paginación.

---

### "Próximos" y "Pasados" no se corren con el reloj

**Qué.** El `ahora` se toma al armar la consulta. Con la pantalla abierta, un turno que ya
pasó sigue en "Próximos" hasta el próximo cambio de filtro o de datos.

**Disparador.** Que alguien deje la búsqueda abierta durante horas y lo note; se resuelve
re-emitiendo el filtro con un tick por minuto.

---

## Slice 10 — Tema y pulido

### Sin test de UI del cambio de tema

**Qué.** `MainActivity` aplica el tema y vuelve a configurar las barras del sistema; no hay
test instrumentado que lo verifique, solo el del ViewModel.

**Disparador.** Un bug visual de contraste en las barras, o el primer test de Compose UI de
`MainActivity`.

---

### `mipmap-anydpi-v26` innecesario según lint

**Qué.** Con `minSdk 26` el calificador `-v26` sobra, pero renombrar la carpeta a
`mipmap-anydpi` hace fallar `processDebugResources` (no encuentra `ic_launcher`).

**Disparador.** Un bump de AGP: probar de nuevo el renombre.
