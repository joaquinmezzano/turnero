# Slice 10 — Tema y pulido: diseño

Estado: implementado (rama `slice-10`).
Fecha: 2026-12-14.

Último slice del MVP: tema claro/oscuro elegible, auditoría de `strings.xml` y de
accesibilidad, con Android lint como verificación.

---

## 1. Tema

| Tema | Decisión |
|---|---|
| Opciones | **Igual que el teléfono** (default), **Claro**, **Oscuro**; y **Colores del fondo de pantalla** (color dinámico, solo Android 12+, default activado) |
| Dónde | Ajustes → sección *Apariencia* |
| Persistencia | `PreferenciasDataStore` (`apariencia_modo_tema` por nombre de constante, `apariencia_color_dinamico`). Un nombre desconocido cae en el default |
| Aplicación | `MainActivity` observa `AparienciaViewModel.apariencia`; hasta leerla no pinta (se ve el fondo de la ventana), para no mostrar un frame con el tema equivocado |
| Barras del sistema | `enableEdgeToEdge` se vuelve a llamar con `SystemBarStyle.auto { oscura }` cuando cambia el tema: por defecto elige los íconos según el modo del teléfono y con un tema forzado quedaban ilegibles |

```
domain/apariencia/   ModoTema, Apariencia, PreferenciasApariencia, Obtener/GuardarModoTema/GuardarColorDinamico
ui/theme/            AparienciaViewModel, Apariencia.esOscura(), colorDinamicoDisponible
di/PreferenciasModule.kt   ← reemplaza a ContactoModule: contacto + apariencia
```

## 2. Auditoría de strings

- `grep` de `Text("`, `text = "` y `contentDescription = "` en `ui/`: sin literales fuera de
  `@Preview`. Las notificaciones ya usaban `getString`.
- `strings.xml` declara `tools:locale="es"`: el corrector de lint dejaba de marcar "momento".
- `turnos_resumen_horas_desc` pasa a `plurals` ("1 de 1 hora ocupada").

## 3. Accesibilidad y lint

- **`NonObservableLocale` (5 errores):** `Locale.getDefault()` en composables → `localeActual()`
  (`LocalConfiguration`), así un cambio de idioma recompone.
- Títulos de sección marcados como encabezados (`Modifier.encabezado()`): ficha de cliente,
  detalle del turno y Ajustes.
- Selector de color del servicio: `selectable` con rol radio, para que TalkBack anuncie cuál
  está elegido.
- Interruptor de color dinámico: la fila es `toggleable` con rol switch.
- `ModifierParameter`, `AutoboxingStateCreation`, `UseKtx` (`toUri()`), `RedundantLabel`.
- Queda `ObsoleteSdkInt` sobre `mipmap-anydpi-v26`: moverlo a `mipmap-anydpi` rompe el link
  de recursos de AAPT2 con este AGP. Los avisos de versiones nuevas se ignoran a propósito
  (toolchain fijado en `AGENTS.md`).

## 4. Tests

`AparienciaViewModelTest` (default, cambio de modo y de color dinámico, fallo al guardar).
