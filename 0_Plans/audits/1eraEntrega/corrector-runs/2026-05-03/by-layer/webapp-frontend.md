# Corrector Eyes — TP1 — Capa: webapp · frontend (JSPs · tags · CSS · i18n · assets)

## Fuentes consultadas
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/index.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/sources/devolucion-tp1.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/sources/devolucion-tp1-referencia-15-grupos.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/concepts/jsp-views.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/sources/jstl-curated.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/CLAUDE.md` + `docs/architecture.md`, `docs/guidelines.md`, `docs/forms-and-validation.md`, `docs/domain-and-layering.md`

## Archivos auditados (todo el scope, no muestreo)

JSPs (21 archivos):
- `webapp/src/main/webapp/WEB-INF/views/auth/{login,register,reset-password,reset-password-invalid,verify-email-sent,verify-email-invalid}.jsp`
- `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp`
- `webapp/src/main/webapp/WEB-INF/views/dashboard/rents-list.jsp`
- `webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp`
- `webapp/src/main/webapp/WEB-INF/views/error/{400,403,404,413,500}.jsp`
- `webapp/src/main/webapp/WEB-INF/views/favorites/favorites.jsp`
- `webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp`
- `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp`
- `webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp`
- `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp`
- `webapp/src/main/webapp/WEB-INF/views/profile/index.jsp`
- `webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp`
- `webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp`

Tag files (39 archivos): todos en `webapp/src/main/webapp/WEB-INF/tags/`

CSS / assets / i18n:
- `webapp/src/main/webapp/css/*.css` (25 archivos)
- `webapp/src/main/resources/i18n/{messages,messages_es,messages_en,messages_fr}.properties`

---

## Resumen ejecutivo

| Severidad | Cantidad |
|-----------|----------|
| 🔴 GRAVES | 4 |
| 🟠 CÓDIGO | 12 |
| 🟡 ADVERTENCIAS | 9 |

**No se detectaron** scriptlets `<%`, `<%=`, ni etiquetas `<style>` inline, ni atributos `style="..."` con datos, ni `!important` activo (solo dentro de comentarios). Esos checks dieron limpios.

---

## 🔴 GRAVES (4 hallazgos)

### [G1] EL crudo dentro de `<script>` con bloque JSON server-renderizado · `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:383`
Código:
```jsp
<script type="application/json" id="product-special-prices">${productSpecialPricesJson}</script>
```
Problema: `${productSpecialPricesJson}` se inyecta crudo dentro de `<script>`. Es exactamente el anti-patrón de XSS en contexto JS que la cátedra señala como "error grave de XSS" en TP1 grupos 4, 6, 8 (`devolucion-tp1.md` §"Errores graves recurrentes › XSS"). Aunque hoy el contenido provenga de Jackson, el navegador termina la ejecución del bloque `<script>` apenas encuentra la subcadena `</script>` (HTML parser, no JSON parser). Si en el futuro un campo (e.g. `amount` formateado, un `from`/`to` con caracteres especiales, o cualquier extensión del DTO) llegara a contener esa subcadena, se cierra el script y se ejecuta lo que venga. Además, no es robusto frente a escapes incorrectos en JSON.
Cita: `wiki/concepts/jsp-views.md` §"Absolute Rules": "NEVER print user-supplied data with raw `${var}` — always use `<c:out>` to escape HTML"; `errores-comunes-tp1.md` §1 "XSS — nunca imprimir `${var}` con datos de usuario sin escapar".
Fix: serializar a un atributo `data-*` con `<c:out>` y leerlo desde JS (`element.dataset.specialPrices`), como ya hace `editProduct.jsp:75` con `data-config="<c:out value='${publishFormConfigJson}'/>"`. Patrón consistente.

### [G2] EL crudo dentro de `<script>` para construir URL de canonical (history.replaceState) · `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:367, 376`
Código:
```jsp
<script>
    history.replaceState(null, '', '${productCanonicalUrl}');
    ...
</script>
```
Problema: `${productCanonicalUrl}` viene de `<c:url>` que URL-encodea (no JS-escape). Si la URL contuviera el caracter `'` codificado o no codificado, se podría salir del literal JS y ejecutar código. Es el mismo patrón que `[G1]` pero en contexto JS-string. La cátedra lo marca como **error grave** porque los grupos 4/6/8 perdieron puntos por exactamente esto.
Cita: `wiki/concepts/jsp-views.md` §"XSS Prevention" — "todo valor que provenga de la DB o del usuario debe imprimirse con `<c:out>`".
Fix: emitir la URL en un `data-*` o `<meta>` y leerla con `element.dataset.canonical` desde JS. O al menos usar `<c:out>`. Se repite literalmente dos veces en este mismo archivo.

### [G3] EL crudo dentro de `<script>` (`currencySymbol`, `defaultAmount`) · `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:385, 391`
Código:
```jsp
<script>
    window.productDefaultAmount = '<c:out value="${productDefaultAmount}"/>';
</script>
<script>
(function () {
    ...
    var currencySymbol = '<c:out value="${currentPrice.currency.symbol}" />';
```
Problema: `<c:out>` aplica HTML-escape, **no** JS-escape. `'` se convierte en `&#39;` que dentro de un string JS sigue siendo válido pero rompería la lectura del símbolo. Más importante: el patrón "EL dentro de `<script>`" es el que la devolución TP1 señala como anti-patrón XSS (`devolucion-tp1.md` §"XSS — imprimir sin escapar en JSP"). Hoy el riesgo es bajo porque `currency.symbol` y `defaultAmount` vienen de enums controlados, pero la cátedra evalúa el patrón, no el valor concreto.
Cita: `wiki/analyses/errores-comunes-tp1.md` §1 "XSS"; `wiki/concepts/jsp-views.md`.
Fix: usar `data-currency-symbol` y `data-default-amount` en un wrapper, leídos por JS — patrón ya usado en `editProduct.jsp:75` y `modal.tag:27-28`.

### [G4] `messages_es.properties` está VACÍO (0 keys) · `webapp/src/main/resources/i18n/messages_es.properties`
Código:
```properties
# (archivo vacío)
```
Problema: el archivo de español específico no contiene **ninguna** key. Hoy la app funciona porque `messages.properties` (default, sin sufijo) está escrito en español, pero esto es un **error grave de configuración i18n**: si la JVM se ejecuta con `Locale.US` por default, Spring resuelve `messages_en.properties` directamente y nunca cae al default; al revés, si en el futuro alguien internacionaliza otro idioma como base, se rompe el español. La devolución TP1 marca como error "mensajes i18n con keys sin resolver" (G2: `wiki/sources/devolucion-tp1.md` §"Observaciones de Demo / UX"). El locale resolution chain documentado en `PAW_Directives.md` §5 es `messages_en_US.properties → messages_en.properties → messages.properties`; el archivo correcto para el español explícito es `messages_es.properties` y debe contener todas las keys.
Cita: `PAW_Directives.md` §5 "Mensajes de validación personalizados — Archivos por locale"; `devolucion-tp1.md` §"i18n".
Fix: copiar todo el contenido de `messages.properties` a `messages_es.properties` (o renombrar). El default `messages.properties` puede dejarse como espejo o como fallback genérico.

---

## 🟠 CÓDIGO (12 hallazgos)

### [C1] Diferencia ES vs EN: 30 keys faltan en `messages.properties` (default ES) y 18 keys faltan en `messages_en.properties`
Conteo y muestras:
- **18 keys en messages.properties (ES) que NO están en EN**: `filter.label.{currency,gender,location}`, `manage.confirm.{acceptPayment,cancel,cancelPayment}.message`, `manage.payment.proof.preview.alt`, `manage.progress.step{2,4}`, `manage.progress.tip.step1.pending.renter`, `manage.progress.tip.step2.{approved,done,rejected}.provider`, `manage.progress.tip.step3.{done,payment_pending.renter}`, `manage.progress.tip.step4.{expired,future}`, `validation.rentForm.conflictingReservation`.
- **30 keys en messages_en.properties que NO están en messages.properties**: `filter.label.{category,condition}`, `filter.sizes.nested.title`, `manage.action.{accept,info,initiatePayment}`, `manage.booking.{section,to}`, `manage.confirm.{acceptPayment,cancel,cancelPayment,title}.cta`, `manage.confirm.{cancel}`, `manage.price.totalDays`, `manage.progress.step{1,3}`, `manage.progress.tip.step1.{done,pending.provider}`, `manage.progress.tip.step2.{approved,rejected}.renter`, `manage.progress.tip.step3.{cancelled,payment_pending.provider}`, `manage.progress.tip.step4.{completed,error}`, `manage.result.{accepted,rejected}.title`, `manage.status.rejected.title`, `rent.status.badge.{pending,rejected}`, `validation.startDate.notInPast`.
Problema: bundles desincronizados → keys que un idioma resuelve y el otro no, dependiendo del locale del usuario. Un cambio de idioma en runtime mostrará "??key??" en muchos lugares (especialmente la pantalla `/rents/{id}` y los tabs del progress bar). La cátedra penaliza explícitamente "Mensajes i18n con keys sin resolver" en `devolucion-tp1.md`.
Cita: `devolucion-tp1.md` §"Internacionalización (i18n)" y §"Observaciones de Demo / UX recurrentes" — grupo 2 fue penalizado por exactamente esto.
Fix: regenerar paralelo ES/EN. La auditoría completa está en `/tmp/keys_default.txt` vs `/tmp/keys_en.txt`.

### [C2] Texto hardcodeado en español dentro de `<paw:form-section>` · `webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp:48`
Código:
```jsp
<paw:form-section title="Fotos actuales" description="Reordenás arrastrando, eliminás con ✕.">
```
Problema: dos textos visibles al usuario en español hardcodeado, no usan `<spring:message>`. Si el usuario está en EN/FR ve el texto en castellano.
Cita: `wiki/concepts/jsp-views.md` §"Internationalization": "All user-facing text should use `<spring:message>`"; `devolucion-tp1.md` §"i18n - Mensajes de error sin internacionalizar".
Fix: definir `edit.currentPhotos.title` y `edit.currentPhotos.desc` en los tres bundles.

### [C3] Texto hardcodeado en español dentro del JS del tag · `webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag:663, 678`
Código:
```js
if (summary) { summary.textContent = "No seleccionaste imágenes todavía."; }
```
Aparece dos veces (líneas 663 y 678). Es texto que el usuario lee, hardcodeado, sin pasar por el bundle.
Fix: pasar el mensaje al script vía `data-*` (`spring:message` → atributo → JS lee `element.dataset.foo`).

### [C4] Texto hardcodeado en español dentro del HTML · `webapp/src/main/webapp/WEB-INF/tags/image-upload.tag:111`
Código:
```jsp
<span ... data-upload-summary="true">
    No seleccionaste imágenes todavía.
</span>
```
Problema: en la rama `<c:otherwise>` (cuando no hay `modelAttribute`) el placeholder se renderiza hardcodeado en español, mientras que la rama anterior (línea 63-66) sí usa `imageUpload.none`. Inconsistente y rompe i18n para esa rama.
Fix: reusar la misma key `imageUpload.none` con `<spring:message>` en línea 110-112.

### [C5] Defaults i18n hardcodeados en castellano · `webapp/src/main/webapp/WEB-INF/tags/product-attribute-total.tag:22-23`
Código:
```jsp
<c:set var="resolvedPerDayLabel" value="${empty perDayLabel ? 'Precio por día' : perDayLabel}"/>
<c:set var="resolvedTotalDaysLabel" value="${empty totalDaysLabel ? 'Total días' : totalDaysLabel}"/>
```
Problema: si el caller no pasa el label (varios casos en el código), el tag escribe "Precio por día" / "Total días" siempre en castellano. Rompe la traducción al EN/FR.
Fix: usar `<spring:message code="..."/>` como default en lugar de string literal.

### [C6] `aria-label="Logo"` y `aria-label="Toggle navigation"` hardcodeados · `webapp/src/main/webapp/WEB-INF/tags/{auth-navbar.tag:14, navbar.tag:36, navbar.tag:49}`
Código:
```jsp
navbar.tag:36   alt="Logo">
navbar.tag:49   aria-label="Toggle navigation">
auth-navbar.tag:14   alt="Logo">
footer.tag:27   alt="Favicon" ...
```
Problema: textos accesibles en inglés/español mezclados, sin pasar por bundle. Especialmente serio porque "Toggle navigation" es accesibilidad para screen readers — debe estar traducido.
Fix: definir `navbar.logoAlt`, `navbar.menu.toggle`, `footer.faviconAlt` en los bundles.

### [C7] `aria-label="Close"` (inglés) hardcodeado en modales · `webapp/src/main/webapp/WEB-INF/views/profile/index.jsp:401, 453`
Código:
```jsp
<button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
```
Problema: dos modales del perfil tienen "Close" en inglés literal; el resto del proyecto usa `<spring:message code="confirm.close"/>`. Inconsistente y no traducible.
Fix: reemplazar por `aria-label="${confirmClose}"` con la key `confirm.close` ya definida en el bundle.

### [C8] `closeBtn.setAttribute('aria-label', 'Cerrar')` hardcodeado en JS del head · `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:108`
Código:
```js
closeBtn.setAttribute('aria-label', 'Cerrar');
```
Problema: el botón close del toast inyecta el label en castellano, hardcoded en JS. Se renderiza en cada toast, fuera del bundle.
Fix: emitir el label desde JSP en un `data-*` del `#rts-toast-container` y leerlo en JS.

### [C9] Atributo `value` SIN `fn:escapeXml` en `filter-checkbox.tag:53`
Código:
```jsp
<input ... value="${value}" .../>
```
Problema: el atributo `value` se imprime sin escape. Hoy todos los callers le pasan slugs de enums (`bariloche`, `skis`), pero el contrato del tag es un `String` arbitrario, sin validación. Es exactamente el patrón "EL crudo en atributo HTML" de los §1 errores comunes TP1, aunque no haya ataque hoy. Defensivo.
Fix: `value="${fn:escapeXml(value)}"`.

### [C10] `<c:out>` con la salida usada como contenido de tag, pero el patrón en `<confirm-modal.tag:42>` mezcla `${fn:escapeXml(...)}` directo en lugar de `<c:out>`
Código:
```jsp
<h5 class="..." id="${labelId}">
    ${fn:escapeXml(title)}
</h5>
```
Problema: `${fn:escapeXml(title)}` funciona (HTML-escapa el contenido), pero la convención del proyecto y de la cátedra es usar `<c:out value="${title}"/>`. Inconsistencia con el resto del codebase y rompe el principio "una sola forma de hacer las cosas".
Cita: `wiki/concepts/jsp-views.md` §"c:out — print with HTML escaping".
Fix: `<c:out value="${title}"/>`.

### [C11] Atributo HTML construido por concatenación de EL crudo + literal `&` en `pagination.tag:32, 48, 65, 85, 105, 122`
Código:
```jsp
<a class="page-link" href="${baseUrl}&page=${currentPage - 1}" ...>
```
Problema: el tag asume que `baseUrl` ya contiene `?` o `&` y le concatena `&page=N`. Los callers (`catalog.jsp:217-219`, `dashboard/rents-list.jsp:147`, `favorites.jsp:76`, `my-listings/products.jsp:93`, `products/detail.jsp:268`) construyen `baseUrl` de varias formas — algunos con `?` final, otros con un querystring previo, otros con `?${filterQueryString}`. Si `filterQueryString` está vacío, el resultado es `…/dashboard/x?&page=1` (con `?&` consecutivo), inválido pero tolerado por la mayoría de los browsers. No es XSS pero sí frágil y reproduce el patrón "URLs concatenadas a mano" del §`devolucion-tp1.md` "Otros".
Fix: que `pagination.tag` reciba siempre una URL sin `?`/`&` y los query params como un map, y construya la URL con `<c:url>` + `<c:param>`.

### [C12] Sintaxis ambigua de comillas en atributo HTML que envuelve `<c:out>` · `webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp:46`
Código:
```jsp
<input type="hidden" name="email" value="<c:out value="${email}" />" />
```
Problema: el atributo `value` está delimitado por `"`, y dentro hay otro `"` sin escapar. JSP procesa primero el tag custom `<c:out>` y luego inserta el resultado como string en el atributo, así que en runtime suele funcionar — pero es sintaxis ambigua y hay parsers (algunos linters, algunos containers) que la marcan como malformed XML. La convención del proyecto en otros archivos es: `value='<c:out value="${email}"/>'` (comillas externas simples) o usar `<spring:message ... var=...>` y luego `value="${var}"`.
Fix: comillas simples externas: `value='<c:out value="${email}"/>'`.

---

## 🟡 ADVERTENCIAS (9 hallazgos)

### [W1] `alt=""` en avatar de usuario · `webapp/src/main/webapp/WEB-INF/tags/navbar.tag:98`
Código: `<img src="${navbarAvatarUrl}" alt="" class="navbar-profile__avatar-img" />`
Problema: alt vacío es válido cuando la imagen es decorativa, pero un avatar de perfil **identifica al usuario**. Lectores de pantalla deberían anunciar "avatar de Sebastián" o equivalente.
Fix: `alt="<spring:message code='navbar.avatar.alt'/>"` o similar; o `aria-hidden="true"` si realmente es decorativa (no parece serlo).

### [W2] `alt="${name}"` sin escape defensivo · `webapp/src/main/webapp/WEB-INF/tags/location-card.tag:22`
Código: `alt="${name}"`
Problema: hoy todos los callers pasan `name` resuelto por `<spring:message>` (controlado), pero el tag debería escapar defensivamente como hace `product-card.tag:55` con `fn:escapeXml(resolvedTitle)`. Si mañana alguien pasa un nombre del usuario, se vuelve XSS.
Fix: `alt="${fn:escapeXml(name)}"`.

### [W3] EL crudo en string JS · `webapp/src/main/webapp/WEB-INF/views/profile/index.jsp:527`
Código: `img.alt = '${fn:escapeXml(photoAltPreview)}';`
Problema: `fn:escapeXml` HTML-escapa, no JS-escapa. Si el i18n contiene `'` (apóstrofe traducido), `fn:escapeXml` lo convierte en `&apos;` que dentro de un string JS sigue siendo un caracter literal y rompe el cierre de la cadena. El i18n actual no tiene `'`, pero el patrón es frágil.
Fix: pasar el valor por un `data-*` y leer con `dataset`.

### [W4] EL en string JS para `conflictBodyMsg` · `webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp:100`
Código: `var conflictBodyMsg = '<c:out value="${conflictModalBody}"/>';`
Mismo patrón que W3. Hoy seguro porque el i18n no contiene caracteres conflictivos, pero el patrón no es robusto.
Fix: emitir como atributo `data-conflict-body` en un wrapper.

### [W5] `data-blocked-ranges='${resolvedBlockedRanges}'` con comillas simples · `webapp/src/main/webapp/WEB-INF/tags/calendar.tag:52`
Código: `data-blocked-ranges='${resolvedBlockedRanges}'`
Problema: el atributo está delimitado por `'` y `resolvedBlockedRanges` es un JSON serializado. Si el JSON usa `'` (Jackson nunca usa por default), se rompe el atributo. Funciona hoy, pero no aplica `fn:escapeXml`.
Fix: `data-blocked-ranges="${fn:escapeXml(resolvedBlockedRanges)}"`.

### [W6] Reuso de tag files vs duplicación: 11 modales de feedback similares en JSPs
JSPs (`login.jsp`, `landing.jsp`, `detail.jsp`, etc.) repiten estructuras de modal con `<div class="modal fade">…<div class="feedback-modal__icon">…</div>…</div>` casi idénticas. Hay un `<paw:confirm-modal>` pero los modales "feedback" no están factorizados.
Cita: `wiki/concepts/jsp-views.md` §"Custom Tag Files" recomienda factorizar UI repetida.
Fix: crear un `<paw:feedback-modal>` con atributos `iconType`, `title`, `body`, `cta`.

### [W7] Pagination.tag asume que `baseUrl` viene con `?` o `&` final — convención implícita
Mismo issue de C11 desde otra cara: el contrato del tag (`baseUrl="${myListingsUrl}?"`, `baseUrl="${productCanonicalUrl}?"` etc.) requiere que el caller agregue manualmente el `?`. Convención frágil que no figura en los attribute docs del tag. Ya marcado en C11 como código.

### [W8] `mailto:${fn:escapeXml(providerEmail)}` sin URL-encoding · `webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag:245, 369, 479`
Código: `<a href="mailto:${fn:escapeXml(providerEmail)}" ...>`
Problema: `fn:escapeXml` no URL-encodea; si un email tuviera `?subject=` (un email malformado), un atacante podría inyectar headers en el mailto. La validación `@Email` del form lo previene, pero defensivamente mejor `<c:url>` con `value` codificada o `<spring:url>`.
Fix: validar en service que el email no tenga caracteres de control + URL-encode en el href.

### [W9] Encoding UTF-8 declarado consistentemente — OK con una excepción
`<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>` está en todas las JSPs. Sin embargo, los includes por `<%@ include file="/WEB-INF/views/layout/head.jsp" %>` no declaran `<meta charset>` antes del include — el `<meta charset="UTF-8">` está dentro de `head.jsp:25`. Si el `head.jsp` se incluyera fuera del `<head>` o si la convención cambia, podría haber problemas. Actualmente OK pero frágil.

---

## Lo que está BIEN (positivos destacados)

- ✅ **Cero scriptlets**. `grep` encontró 0 ocurrencias de `<%` (excluyendo directivas y comentarios) en todas las JSPs y tags.
- ✅ **Cero `<style>` inline ni `style="..."` con datos**. Todo el CSS vive en `webapp/src/main/webapp/css/*.css`.
- ✅ **Cero `!important` activo**. Las únicas ocurrencias están comentadas (`/* … !important */`) en `components.css`.
- ✅ **Mayoría abrumadora de outputs usa `<c:out>`** para datos de DB/usuario (`publication.title`, `loggedUser.email`, `review.comment`, `rentData.otherUser`, etc.).
- ✅ **`<c:url>` se usa para todos los enlaces internos y assets** — no hay paths hardcodeados que rompan con context-path.
- ✅ **CSRF tokens** incluidos correctamente con `${_csrf.parameterName}` / `${_csrf.token}` en todos los forms relevantes (login, logout, fav, rent respond, payment, etc.).
- ✅ **`<form:form modelAttribute="...">`** siempre con `modelAttribute` válido y consistente con el controller.
- ✅ **Tag files reutilizados extensivamente** (39 tags): `navbar`, `footer`, `product-card`, `rent-card`, `pagination`, `confirm-modal`, `image-carousel`, etc.
- ✅ **Spring Security taglib (`<sec:authorize>`)** no se usa, pero los chequeos de propiedad de recurso (`isOwner`) en JSP se hacen sobre datos ya resueltos por el controller, no con magic strings de roles.
- ✅ **Bootstrap utility classes** dominan; CSS custom solo donde no hay equivalente (cumple `docs/guidelines.md` §"Preferred approach").
- ✅ **i18n con `<spring:message>` masivamente usado** — la enorme mayoría de los textos están traducidos.

---

## Severidad — comentario al equipo

Los hallazgos GRAVES son **patrones**, no exploits ejecutables hoy:
- G1/G2/G3 son los tres lugares donde EL se mezcla con `<script>`. La cátedra penaliza el patrón aunque hoy los datos sean inocuos (enums, IDs Long), porque el corrector evalúa "¿estás seguro de cada output, o estás confiando en que ningún campo nunca sea hostil?". El fix es mecánico (mover a `data-*`).
- G4 es configuración: el archivo `messages_es.properties` debe existir y contener todas las keys de `messages.properties`.

Los CÓDIGO son principalmente i18n (C1-C8) y consistencia (C9-C12). C1 (drift ES/EN) es el único que se ve en producción inmediatamente al cambiar de idioma.

Las ADVERTENCIAS son patrones defensivos que, sin ser bloqueantes, mejoran la robustez frente a cambios futuros.
