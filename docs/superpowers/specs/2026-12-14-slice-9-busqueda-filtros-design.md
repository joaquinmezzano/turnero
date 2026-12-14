# Slice 9 — Búsqueda y filtros: diseño

Estado: implementado (rama `slice-9`).
Fecha: 2026-12-14.

Buscar turnos por cliente, fecha, servicio y estado, combinando los filtros.

---

## 1. Decisiones

| Tema | Decisión |
|---|---|
| Dónde | Destino de primer nivel **Buscar** en la barra inferior (tercer ítem, ícono de lupa) |
| Qué se busca | Turnos vivos. El resultado se **observa**: un alta, edición o cambio de estado lo actualiza |
| Cliente | Texto libre contra el nombre del cliente, sin acentos ni mayúsculas (`normalizarParaBuscar`). Se filtra en Kotlin: `LIKE` de SQLite no ignora acentos |
| Fecha | Chips: **Próximos** (default, ascendente), **Pasados** y **Todos** (descendentes) y **Elegir fechas** (`DateRangePicker`, ambos días incluidos, ascendente) |
| Servicio | Menú con el catálogo vivo; "Todos los servicios" = sin filtro |
| Estado | Chips multiselección; ninguno elegido = todos |
| Combinación | AND entre criterios; OR entre estados |
| Bajas | El turno de un cliente o servicio dado de baja **aparece** (los `JOIN` no filtran su `deletedAt`, mismo criterio que `TurnoConServicio`) |
| Resultado | Lista con cliente, servicio, fecha, hora y estado, y el punto de color del servicio. Tocar abre el detalle |

## 2. Arquitectura

```
domain/busqueda/
  FiltroTurnos, PeriodoBusqueda (+ ventana(), descendente), TurnoEncontrado
  BuscarTurnosUseCase      ← resuelve período → instantes con ClockProvider + zona, estados vacíos → todos,
                              filtra el texto y ordena
domain/repository/TurnoRepository.observarBusqueda(desde?, hasta?, servicioId?, estados)
data/local/dao/TurnoDao.observarBusqueda   ← JOIN clientes + servicios, `turnos.deletedAt IS NULL`
ui/screens/busqueda/      ← BusquedaViewModel (flatMapLatest por filtro), BusquedaScreen
```

- El filtro vive en el `UiState` y se actualiza en forma sincrónica (el campo de texto lo lee
  de ahí); `flatMapLatest` cancela la consulta anterior en cada cambio.
- Un fallo se atrapa dentro del `flatMapLatest`: la pantalla muestra el error y el próximo
  cambio de filtro reintenta.
- **No cambia el schema.**

## 3. Tests

- `PeriodoBusquedaTest`, `BuscarTurnosUseCaseTest`, `BusquedaViewModelTest` (JVM).
- `TurnoDaoTest`: rango semiabierto y límites nulos, servicio + estado, `deletedAt`, y la
  excepción de clientes/servicios dados de baja (instrumentado, corre en `main`).
