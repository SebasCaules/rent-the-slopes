# Fix 08 — Frontend de pickup spots roto (perfil + publish/edit)

> **Tipo:** Bug fix de UI (post Etapas 05/06/07). Reportado por la usuaria.
> **Output:** selección de horario funcional + layout correcto en `/profile`, `/publish` y editar producto.

---

## Síntomas reportados

**`/profile`:**
1. Los botones de **editar/borrar** un pickup spot aparecen **debajo** en vez de al lado.
2. Al **agregar** un pickup spot **no deja seleccionar un horario**.
3. Al **editar** un pickup spot, mismo problema con el horario.
4. Al tocar **eliminar**, el modal se ve **deforme**.

**`/publish` (y editar producto):**
5. "Add a new pickup spot" se ve **horrible**: el campo de **descripción se superpone** con los de horario.
6. El botón de **eliminar** fila se ve mal.
7. No se puede elegir horario "como antes".

---

## Causa raíz

En las Etapas 05/06/07 usé **`<input type="time">` pelado con `class="profile-tw-select"`**, pero esa clase
(`css/time-wheel.css`) está pensada para ser el **campo oculto detrás del `<paw:time-wheel>`**:

```css
.profile-tw-select { position: absolute; opacity: 0; pointer-events: none; width: 0; height: 0; }
```

Es decir: el input quedaba **invisible y no clickeable** → de ahí "no deja seleccionar un horario" y el modal
"deforme" (el área de horario colapsaba a 0). El selector lindo "de antes" es el slot-machine
`<paw:time-wheel>` (drums hora : minuto AM/PM), que envuelve a ese input oculto y le da la UI.

La desviación 5 de la Etapa 06 ("no se reusó `<paw:time-wheel>`, se usaron `<input type="time">` nativos")
fue, en los hechos, un error: sin el wrapper del wheel, el input con esa clase es inusable.

Los problemas de layout (botones abajo, descripción superpuesta, botón de borrar feo) son CSS: faltaban reglas
para la fila de acciones del listado y para la fila de "spot nuevo" inline.

---

## Solución

Reintroducir el **`<paw:time-wheel mode="time-input">`** (como hacía el override de disponibilidad viejo) en
**todas** las superficies de horario de spots, y arreglar el CSS de layout.

### 1. `assets/js/time-wheel.js` — exponer init para filas dinámicas

El wheel se auto-inicializa en `DOMContentLoaded` (`initAll`), pero las **filas de "spot nuevo" en publish/edit
se agregan por JS** y no se inicializan. Igual que las special-prices exponen `window.initializeCalendarPickers()`,
exponer:

```js
window.PawTimeWheel = { init: initAll };   // initAll ya es idempotente (guard __twInit)
```

`initAll` re-inicializa solo los wheels nuevos y re-renderiza todos (respeta el pairing from<to).

### 2. `tags/product-details-fields.tag` — spots nuevos como tarjetas con wheel

- Cada fila de spot nuevo = **tarjeta** (como las special-prices) con: descripción (full width arriba) +
  par de `<paw:time-wheel>` (from/to, en su propio `data-time-wheel-group`) + botón eliminar.
- Render server-side de las filas existentes (re-render por error) **y** un `<template id="new-spot-template">`
  con `__INDEX__` para clonar.
- JS de "agregar": clona el template, renumera `newSpots[i].*`, llama `window.PawTimeWheel.init()`.
- Se elimina el `<input type="time">` pelado y el `profile-tw-select`.

### 3. `profile/index.jsp` — alta/edición con wheel; acciones al lado

- **Modal de alta** (`pickupSpotForm`): par de `<paw:time-wheel>` (vacío → el usuario elige). Errores inline +
  reapertura en error (ya existía).
- **Edición:** un **modal por spot** (markup plano, CSRF deshabilitado) con la descripción y el par de wheels
  **pre-poblados con los valores del servidor** (`value` + `data-has-time="true"`), porque un modal compartido
  poblado por JS no funciona: el wheel lee el input una sola vez en su init. En error de validación de edición →
  **flash** (PRG); el wheel ya garantiza from<to, así que el único error realista es descripción vacía.
- **Listado:** arreglar el markup/CSS para que editar+borrar queden **en línea** (la fila de acciones es flex; el
  `<form>` de borrado pasa a `display:inline-flex`, `margin:0`).
- **Borrado:** se mantiene `<paw:confirm-modal>` (igual patrón que "desactivar cuenta", que funciona).

### 4. `profile/pickup-spot-setup.jsp` (muro Etapa 07) — wheel

Mismo cambio: par de `<paw:time-wheel mode="time-input">` pre-poblado desde las columnas legacy.

### 5. `controller/ProfileController` — error de edición = flash

Como la edición pasa a modales por-spot con `<form>` plano, el path de error de
`editPickupSpot` deja de re-abrir con `<form:errors>` y pasa a **flash** + redirect (`pickupSpotEditError`).
El alta conserva errores inline. Nueva clave i18n `profile.flash.pickupSpotEditError`.

### 6. CSS

- `profile.css`: `.pickup-spot-list__actions` en línea (form de borrado inline); estilos del par de wheels en el
  modal de alta/edición (reusan `.profile-time-range`).
- `publish.css`: `.new-spot-row` como **tarjeta** (columna: descripción arriba; abajo wheels + botón eliminar
  alineados), sin superposición. Se quita la dependencia de inputs `profile-tw-select` sueltos.

---

## Archivos tocados

| Archivo | Cambio |
|---|---|
| `assets/js/time-wheel.js` | Exponer `window.PawTimeWheel.init` |
| `tags/product-details-fields.tag` | Spots nuevos = tarjeta + wheel + template + init JS |
| `views/profile/index.jsp` | Alta (wheel) + edición por-spot (wheel, valores server) + acciones en línea |
| `views/profile/pickup-spot-setup.jsp` | Wheel en el muro |
| `controller/ProfileController.java` | Edición: error → flash |
| `css/profile.css` | Acciones en línea + wheels en modal |
| `css/publish.css` | `.new-spot-row` como tarjeta sin superposición |
| `i18n/messages*.properties` | `profile.flash.pickupSpotEditError` (es/en/fr) |

---

## Verificación

```bash
mvn -q -pl webapp -am compile
mvn clean test
cd webapp && mvn jetty:run   # smoke manual de las 7 fallas
```

Smoke: (a) /profile alta → elegir horario con el wheel; (b) editar spot → wheel pre-poblado; (c) acciones
editar/borrar en línea; (d) modal de borrado bien formado; (e) /publish "agregar spot nuevo" → tarjeta prolija,
descripción no se superpone, wheel funcional, botón eliminar ok; (f) idem en editar producto.

---

## Fix 08.1 — Modal de borrado seguía deforme

**Síntoma:** el modal de confirmación de borrado del pickup spot en `/profile` se veía mal.

**Causa:** el `<paw:confirm-modal>` renderiza un ícono "pelado" (`<div class="feedback-modal__icon">` +
`<i class="feedback-modal__icon-glyph">`) **sin** el glifo ni el modificador de color: el JS consumidor debe
configurarlos (es el patrón de toda la app, p. ej. `my-listings/products.jsp` para "eliminar producto"). Mi
script de borrado **no** lo hacía → círculo de 72px vacío y sin color. Además creaba `new bootstrap.Modal(el)`
**en cada click**, lo que apila backdrops y oscurece/deforma el modal.

**Fix** (en el `<script>` de `profile/index.jsp`, una sola vez):

```js
delIconBg.classList.add('modal-icon-bg--danger');
delIconEl.className = 'bi bi-trash modal-icon--danger';
delConfirm.classList.remove('btn-primary-custom');
delConfirm.classList.add('btn-danger-custom');
var bsDeleteModal = bootstrap.Modal.getOrCreateInstance(delModalEl);  // instancia única reutilizada
```

Mismo wiring que el modal de "eliminar producto" (convención existente). El cuerpo (`...-body`) se setea por
click con `textContent` (la descripción es texto del usuario → no innerHTML). Sin cambios de CSS ni de markup;
solo el script.

---

## Fix 08.2 — "Agregar punto de retiro" en /profile = tarjeta inline (igual que publish/editar)

**Pedido:** que el botón "Agregar punto de retiro" en `/profile` se vea/comporte igual que en `/publish` y
`/edit` (al tocarlo aparece la misma UI de descripción + selector de horario), en vez de abrir un modal.

**Cambio:** se reemplazó el **modal de alta** (`#pickupSpotAddModal`) por una **tarjeta inline** que reusa la
clase `.new-spot-row` (la misma tarjeta de la fila "spot nuevo" de publish/editar):

- El botón `#pickup-spot-add-toggle` revela la tarjeta (`<form:form id="pickup-spot-add-card"
  cssClass="new-spot-row ... d-none">`) y se oculta a sí mismo; "Cancelar" revierte. JS chico de toggle
  (mostrar/ocultar `d-none`), sin Bootstrap modal.
- Dentro: `description` + el par de `<paw:time-wheel mode="time-input">` (from/to) en un
  `data-time-wheel-group` + botones Guardar/Cancelar (`.new-spot-row__actions`).
- Postea al mismo endpoint `POST /profile/pickup-spots` (`pickupSpotForm`); en error de validación, la tarjeta
  queda **abierta** (clases `d-none` condicionadas a `pickupSpotAddHasErrors`) y muestra los `<form:errors>`
  inline — antes el error reabría el modal por JS.
- Las claves i18n de labels (`spotDescLabel`/`from`/`to`/`modalCancel`/`modalSave`) se declararon a **nivel de
  página** (antes del `<paw:form-section>`) para que sean visibles tanto en la tarjeta (dentro del cuerpo del
  tag) como en los modales de edición por-spot de más abajo.
- **CSS:** nueva regla `.new-spot-row__actions` en `publish.css` (Guardar/Cancelar alineados al final de la
  fila inferior). `publish.css` ya se carga en `/profile`.

> La **edición** sigue con un modal por-spot (necesita valores precargados del servidor para el wheel, ver Fix
> 08.1/Etapa 06). Solo el **alta** pasó a inline, que es lo pedido y lo que iguala la experiencia con
> publish/editar.
