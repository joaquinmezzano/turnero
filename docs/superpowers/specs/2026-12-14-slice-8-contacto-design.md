# Slice 8 — Contacto: diseño

Estado: implementado (rama `slice-8`).
Fecha: 2026-12-14.

Contacto directo con el cliente con un toque: llamada, WhatsApp, SMS y email, más una
plantilla de mensaje configurable desde Ajustes. Sin backend: todo son `Intent`s.

---

## 1. Decisiones

| Tema | Decisión |
|---|---|
| Dónde | Ficha del cliente (sin texto precargado) y detalle del turno (con el mensaje armado desde la plantilla) |
| Llamada | `ACTION_DIAL`, no `ACTION_CALL`: no requiere `CALL_PHONE` y el profesional confirma en el marcador |
| WhatsApp | `https://wa.me/<número>?text=<mensaje>`. Sin WhatsApp instalado lo abre el navegador |
| SMS | `ACTION_SENDTO` + `smsto:` y el extra `sms_body` |
| Email | `ACTION_SENDTO` + `mailto:` con `EXTRA_EMAIL`, `EXTRA_SUBJECT` ("Tu turno de Corte") y `EXTRA_TEXT` |
| Sin app | `ActivityNotFoundException` → snackbar "No hay ninguna app…". No se usa `resolveActivity` (exigiría `<queries>` en API 30+) |
| Plantilla | Marcadores `{cliente}`, `{servicio}`, `{fecha}`, `{hora}`. La por defecto vive en `strings.xml` (localizable); en DataStore solo se guarda la propia. Máx. 500 caracteres |
| Fecha en el mensaje | `FormatStyle.FULL` del locale del teléfono ("lunes, 14 de diciembre de 2026"); hora `HH:mm` |
| Número para WhatsApp | `wa.me` exige el código de país. Preferencia **código de país** (solo dígitos, máx. 4; p. ej. `549`) que se antepone a los teléfonos guardados sin `+` ni `00`, quitando el `0` de larga distancia |
| Validación del teléfono | No hay libphonenumber (~1 MB). Se limpian los adornos; con menos de 3 dígitos no se ofrece el botón |
| Email | Se ofrece solo si contiene `@` |

---

## 2. Arquitectura

```
domain/contacto/
  PreferenciasContacto              ← interfaz: plantilla (String?) y prefijoPais
  ObtenerPreferenciasContactoUseCase, GuardarPlantillaMensajeUseCase, GuardarPrefijoPaisUseCase
  PlantillaMensaje + DatosMensaje   ← puro: rellena los marcadores con valores ya formateados
  NumeroTelefono                    ← puro: paraMarcar / paraWhatsApp
  DestinosContacto                  ← teléfono, WhatsApp y email normalizados (null = sin botón)
  ErrorContacto
core/intent/ContactIntents.kt       ← arma los Intents; Context.abrirContacto() atrapa ActivityNotFound
data/preferencias/PreferenciasDataStore ← ahora implementa también PreferenciasContacto
di/ContactoModule.kt               ← desde el Slice 10, di/PreferenciasModule.kt
ui/components/AccionesContacto.kt   ← FlowRow con los botones que tienen destino
```

- `domain` no conoce `strings.xml` ni el locale: la UI resuelve la plantilla por defecto y
  formatea fecha y hora antes de llamar a `PlantillaMensaje.completar`.
- Los ViewModels de la ficha y del detalle exponen `destinos` (y el detalle, `plantilla`).
  Lanzar el `Intent` es de Android y vive en el composable.
- **No cambia el schema de Room.**

## 3. Ajustes

Sección nueva **Mensajes al cliente**: un campo de varias líneas con la plantilla (muestra la
por defecto si no hay propia), *Guardar* y *Restaurar el predeterminado*; y el código de país
con su *Guardar*. Los campos usan un borrador en el `UiState` (`null` = sin tocar) para que una
emisión de DataStore no pise lo que se está escribiendo.

## 4. Tests

- `NumeroTelefonoTest`, `PlantillaMensajeTest`, `DestinosContactoTest`,
  `PreferenciasContactoUseCasesTest` (dominio puro).
- `AjustesViewModelTest`, `ClienteDetalleViewModelTest`, `TurnoDetalleViewModelTest`:
  borradores, errores de validación y destinos con el prefijo.
- `ContactIntents` no tiene test JVM (es `android.net.Uri`); ver `config/TECH_DEBT.md`.
