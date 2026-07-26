# Plan — Unificar el flujo de upload multipart en todos los inputs (post quita del MultipartFilter)

> **Tipo:** Refactor / Bug Fix · **Tópico:** `cross-cutting/`
> **Estado:** ✅ IMPLEMENTADO (2026-06-10). Ver "Resultado real" abajo — la premisa inicial sobre el
> comprobante de pago era incorrecta y el alcance final fue menor.

## Resultado real (corrige la premisa inicial)

Al leer el código en detalle, dos hallazgos cambiaron el alcance:

1. **El comprobante de pago YA tenía guard de tamaño client-side.** `rent-action-panel.tag` tiene un
   script inline (≈L994-1032) que en el `change` chequea `file.size > 10MB`, muestra
   `#payment-proof-size-error`, limpia el preview y **deshabilita el submit**. No estaba roto → **no se
   tocó**. (Mi grep inicial de "incluye `upload-handler.js`" dio vacío y asumí erróneamente que no había
   guard; el guard existe, es inline.)
2. **El único surface con el gap real era la foto de perfil.** `profile/index.jsp` tenía preview
   (`FileReader`) + barra de progreso, pero **no chequeaba tamaño ni bloqueaba el submit** — peor,
   generaba el preview pesado del archivo grande antes de subirlo.

**Decisión de implementación (revisa la recomendación de abajo):** el patrón de facto del código para
inputs de **un solo archivo** NO es `upload-handler.js` (ese widget es para grillas multi-archivo:
publish/edit/replicate/review), sino un **guard inline** (el del comprobante). Forzar `upload-handler.js`
sobre el preview de avatar era frágil (el riesgo de la Fase 2: el widget reescribe `input.files` y choca
con el preview inline). Por consistencia y menor riesgo, la foto de perfil se alineó al **patrón del
comprobante** (guard inline single-file), no a `upload-handler.js`.

**Cambios aplicados (solo `profile/index.jsp`):**
- Nuevo `<p id="profilePhotoSizeError" class="profile-field__error is-hidden">` con
  `validation.profile.picture.size` (clave ya existente es/en/fr).
- `change`: chequea `> 10MB` **antes** del `FileReader`; si excede, muestra el error y limpia
  `input.value` (no genera preview, no se puede submitear).
- `submit`: belt-and-suspenders — `preventDefault()` + muestra error si el archivo excede.
- Helpers `setPhotoSizeError` / `isPhotoOversized` + const `PHOTO_MAX_SIZE_BYTES = 10*1024*1024`.

Las 3 capas quedan equivalentes en los 3 estilos de surface: publish/edit/replicate/review
(`upload-handler.js`), comprobante (guard inline), foto de perfil (guard inline). Servidor sin cambios.

---

## (Histórico — análisis y plan original)
> **Origen:** commit `28fd1183` "Fix profile picture" sacó el `MultipartFilter` de `web.xml`. Hay que
> garantizar que esa quita no rompa los demás inputs de archivo (comprobante de pago, foto de perfil) y
> que **todos** sigan el mismo flujo de 3 capas que tiene "publicar producto" (el flujo *pre-filter*,
> que es el canónico de Spring MVC).

## Contexto / por qué

El `MultipartFilter` (agregado el 2026-04-27 en `a75d4cad` "fix: payment_images upload") parseaba el
multipart **en la cadena de filtros, fuera del `DispatcherServlet`**. Eso rompía el 413: la
`MaxUploadSizeExceededException` se lanzaba donde `@ControllerAdvice` no la ve → caía en `error/500`
(o página del contenedor) en vez de `error/413`. Su única razón de ser era dejar que el `CsrfFilter`
leyera el token CSRF del body antes del dispatcher — pero **CSRF está deshabilitado a propósito**
(`WebAuthConfig.filterChain` → `.csrf(disable)`, ver `docs/security.md`), así que el filtro no resolvía
ningún problema real y solo rompía el 413.

Sacarlo restauró el comportamiento canónico: el `multipartResolver` (bean en `WebConfig`) resuelve el
multipart **dentro** de `DispatcherServlet.doDispatch` (vía `checkMultipart()`, en el `try` que rutea a
los `HandlerExceptionResolver` que respaldan a `@ControllerAdvice`). Por eso ahora el 413 sale limpio.

### El flujo canónico ("igual que publicar producto") = 3 capas

1. **JS — primera barrera.** `upload-handler.js` bloquea archivos > `maxSizeMb` en el `change` (no los
   agrega, muestra mensaje) y en el `submit` (capture phase). Evita subir un archivo enorme que
   enlentezca la página.
2. **Validador `@Valid` — límite de negocio.** El validador del form (10 MB, tipo PNG/JPEG[/PDF],
   magic-bytes) re-renderiza el form con error de campo si el JS fue overrideado y el archivo pasó el
   límite duro del resolver.
3. **Resolver + `GlobalExceptionHandler` — límite duro / 413.** Si el archivo supera el límite del
   `multipartResolver` (10 MB/archivo, 30 MB total en `WebConfig`), la `MaxUploadSizeExceededException`
   se lanza dentro del dispatcher y se mapea a `error/413`.

La capa 3 ya quedó **uniforme y automática** para los 4 surfaces al sacar el filtro (el
`GlobalExceptionHandler` es global; el resolver es único). La capa 2 ya existe para los 4 forms. **El
gap es la capa 1 (JS) en foto de perfil y comprobante de pago.**

## Estado actual (verificado)

| Surface | JSP/tag | Validador (capa 2) | JS guard (capa 1) | 413 (capa 3) |
|---|---|---|---|---|
| Publicar producto | `publish/publishProduct.jsp` | `@ValidProductImages` | `upload-handler.js` ✅ | ✅ |
| Editar producto | `edit/editProduct.jsp` | `@ValidProductImages` | `upload-handler.js` ✅ | ✅ |
| Replicar producto | `replicate/replicateProduct.jsp` | `@ValidProductImages` | `upload-handler.js` ✅ | ✅ |
| Review (fotos) | `rent/review.jsp` | `@ValidReviewImages` | `upload-handler.js` ✅ | ✅ |
| **Comprobante de pago** | `tags/rent-action-panel.tag` | `@ValidPaymentProof` | **falta** ❌ | ✅ |
| **Foto de perfil** | `profile/index.jsp` (modal) | `@ValidProfilePicture` | **falta** ❌ | ✅ |

Datos clave del código:
- Reference JS: `webapp/src/main/webapp/assets/js/upload-handler.js` → `window.UploadHandler.init(opts)`.
  Soporta single-file (`maxFiles`), `previewGridId` opcional, busca el cartel de error vía
  `input.closest('.publish-field').querySelector('[data-size-error="true"]')`.
- Comprobante: `<paw:image-upload id="payment-proof-upload" path="paymentProof" multiple="false" ...>`
  (mismo componente que publish, ya emite `data-upload-root="true"`) + `<p id="payment-proof-size-error">`.
  Pero `rent-action-panel.tag` **no incluye** `upload-handler.js` (rent-manage.js solo hace
  preview/zoom/lightbox del comprobante, no el guard).
- Foto de perfil: `<form:input path="picture" type="file" id="profilePhotoInput">` plano (sin
  `data-upload-root`, sin elemento de error de tamaño), con JS inline propio solo para el preview
  (`profile/index.jsp` ~L653-680) y una barra de progreso en submit.

## Decisión de diseño (recomendada)

Reusar `upload-handler.js` (el widget de referencia) en ambos surfaces, **no** crear un segundo helper
de tamaño. Es lo que mejor cumple "el mismo flujo que publicar producto" y respeta SSOT
(`docs/domain-and-layering.md` — single source of truth) en vez de duplicar la lógica de chequeo.

- **Comprobante:** es trivial — ya usa `<paw:image-upload>`. Solo hay que incluir el script e
  inicializarlo, ajustando el cableado del cartel de error.
- **Foto de perfil:** init de `upload-handler.js` solo para el guard de tamaño (sin `previewGridId`,
  para no pisar el preview inline existente), agregando los hooks de markup mínimos que el widget
  espera.

> Alternativa descartada: extraer un `file-size-guard.js` nuevo. Introduce un segundo lugar donde vive
> la regla de tamaño (la capa 1 quedaría duplicada con la de `upload-handler.js`). Solo valdría la pena
> si se hiciera el refactor completo de que `upload-handler.js` delegue en él — fuera de alcance.

## Fases

### Fase 0 — Verificar el estado servidor (sin cambios de código)
- Confirmar que `web.xml` no tiene `MultipartFilter` y que el comentario explicativo está
  (`web.xml:88-96`). ✅ (ya hecho por `28fd1183`).
- Confirmar `GlobalExceptionHandler` mapea `MaxUploadSizeExceededException` + `MultipartException` →
  `error/413` (`GlobalExceptionHandler.java:89-92`). ✅
- Confirmar límites del resolver en `WebConfig` (10 MB/archivo, 30 MB total). ✅
- **Salida:** nada que tocar en servidor. La capa 3 ya es uniforme.

### Fase 1 — JS guard en el comprobante de pago (`rent-action-panel.tag`)
1. Incluir `upload-handler.js` en el tag (vía `<c:url>` + `<script src>`), **una sola vez**
   (ojo si el panel puede renderizarse más de una vez en la página — usar un guard de "ya cargado").
2. Inicializar:
   ```js
   window.UploadHandler && UploadHandler.init({
       inputId: 'payment-proof-upload',
       maxFiles: 1,
       maxSizeMb: 10,
       i18n: { sizeError: '<msg validation.paymentProof.size con {0}>' }
   });
   ```
3. Cablear el cartel de error: el widget busca `[data-size-error="true"]` dentro de `.publish-field`.
   El comprobante hoy usa `id="payment-proof-size-error"` y puede no estar dentro de `.publish-field`.
   Elegir **una** opción y dejarla consistente con publish:
   - (a) Que `<paw:image-upload>` emita el `<p data-size-error="true">` propio (preferido: centraliza el
     cartel en el componente y publish/edit/replicate se benefician igual), o
   - (b) Agregar `data-size-error="true"` al `<p id="payment-proof-size-error">` y envolver el input en
     `.publish-field` (más local, menos limpio).
4. Verificar que el guard de submit no choque con el doble-submit guard de `rent-manage.js` (el widget
   usa capture phase y `e.preventDefault()` — `rent-manage.js` debe respetar `e.defaultPrevented`).

### Fase 2 — JS guard en la foto de perfil (`profile/index.jsp`)
1. Incluir `upload-handler.js` (si no está ya por `head.jsp`).
2. Agregar al markup del modal los hooks mínimos que el widget necesita:
   - `data-upload-root="true"` en el contenedor del input (la `.profile-upload-zone` o el `<label>`).
   - Un `<p data-size-error="true" class="... is-hidden">` con el mensaje
     `validation.profile.picture.size` (i18n, vía `<spring:message>` + `<c:out>`).
   - El input ya tiene `id="profilePhotoInput"`.
3. Inicializar:
   ```js
   window.UploadHandler && UploadHandler.init({
       inputId: 'profilePhotoInput',
       maxFiles: 1,
       maxSizeMb: 10,
       i18n: { sizeError: '<msg validation.profile.picture.size con {0}>' }
       // sin previewGridId: se mantiene el preview inline existente
   });
   ```
4. **Riesgo a validar:** el handler `change` del widget reescribe `input.files` con `DataTransfer`
   (`syncInput`). El JS inline del preview lee `photoInput.files[0]` en su propio `change`. Verificar el
   orden de listeners / que el preview siga funcionando. Si hay conflicto, registrar el init del widget
   **antes** del listener de preview, o que el preview lea desde `getFiles()` del widget.

### Fase 3 — i18n
- Asegurar que las claves usadas por el JS existen en `messages.properties` / `_en` / `_fr`:
  - `validation.paymentProof.size` (ya existe — usada en el tag).
  - `validation.profile.picture.size` (ya existe — usada por el validador).
- El mensaje del widget usa `{0}` para el tamaño en MB; confirmar que las claves tienen el placeholder o
  ajustar el texto pasado a `i18n.sizeError`.
- `messages_es.properties` no debe quedar con claves nuevas hardcodeadas (hereda del default).

### Fase 4 — Verificación (manual + build)
Para **cada** surface (publicar, editar, replicar, review, comprobante, foto de perfil):
1. **Capa 1 (JS):** elegir un archivo > 10 MB → el input lo rechaza en el `change` y muestra el cartel;
   el submit queda bloqueado. (Confirmar que publish/edit/replicate/review **no regresionaron**.)
2. **Capa 3 (413):** con DevTools deshabilitar el JS (o quitar el `accept`/guard) y forzar el submit de
   un archivo > 10 MB → debe renderizar `error/413`, **no** `error/500` ni página del contenedor.
3. **Comprobante específicamente:** confirmar que el POST a `/rents/{id}/initiate-payment` con imagen
   **no da 403** (era la razón original del filtro; con CSRF off debe funcionar). Probar UPLOAD y CASH.
4. **Capa 2 (validador):** subir un archivo de tipo inválido (p.ej. `.txt` renombrado) dentro del
   límite → el form se re-renderiza con el error de campo (no 413, no 500).
5. `mvn clean package` verde (no se tocan tests; el cambio es JSP/JS — confirmar que no hay tests en
   `webapp/`).

## Archivos afectados (estimado)
- `webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag` (incluir + init upload-handler)
- `webapp/src/main/webapp/WEB-INF/views/profile/index.jsp` (markup hooks + init upload-handler)
- `webapp/src/main/webapp/WEB-INF/tags/image-upload.tag` (opcional — opción 3(a): emitir el `data-size-error`)
- `messages*.properties` (solo si falta el placeholder `{0}` en las claves de size)
- **Sin cambios** en `web.xml`, `WebConfig`, `GlobalExceptionHandler`, ni en los validadores/forms.

## No-objetivos
- No re-habilitar CSRF ni re-agregar el `MultipartFilter`.
- No tocar la capa servidor (413 ya es uniforme).
- No refactorizar `upload-handler.js` a un sub-helper de tamaño (alternativa descartada arriba).
- No cambiar los límites (10 MB) ni el `multipartResolver`.

## Notas para el futuro
- Si **algún día se re-habilita CSRF**, hay que volver a agregar el `MultipartFilter` **y** mapear el
  413 vía `<error-page>` en `web.xml`, porque el filtro vuelve a saltearse el `GlobalExceptionHandler`
  (ya anotado en `web.xml:88-96`).
