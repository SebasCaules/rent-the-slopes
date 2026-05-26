# Horizontal-Views — Raw Agent Output

Auditoria 2daEntrega/V2, branch `main`, commit `38f6d5f`.
Capa **VIEW** cross-features. JSPs (34) + tags (44) + CSS (27) + JS (5) + `web.xml`.

---

## SCOPE INVENTORY

- JSPs: 34 archivos (views/{statistics, landing, products, auth, rent, location, layout, favorites, catalog, admin, dashboard, edit, publish, profile, pauses, history, my-listings, error}).
- Tag files: 44 archivos en `WEB-INF/tags/`.
- CSS: 27 archivos en `webapp/src/main/webapp/css/`. Hay un `inline-replacements.css` (258 LOC) que documenta migracion explicita de `style="..."` → clases, y un `components.css` marcado `/*DEPRECATED*/` con 7336 LOC casi todas comentadas.
- JS: 5 archivos en `webapp/src/main/webapp/assets/js/` (review-form.js, price-conflict-modal.js, edit-images.js, rent-manage.js, publish-form.js).
- `web.xml` schema 3.0 (correcto). `<filter>` para springSecurityFilterChain presente. `<servlet>` correctamente declarado. `<session-config>` con `<tracking-mode>COOKIE</tracking-mode>` — descarta URL rewriting.

---

## HALLAZGOS

### [S1] CRITICO — `iconBg.style.background = '#fef3c7'` y otros HEX cableados en JS inline de JSP

Patrón repetido de hardcodear hex colors y `style.fontSize` en JS embebido en JSPs:

```
webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:530-533
webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:553-556
webapp/src/main/webapp/WEB-INF/views/admin/products.jsp:214-217
webapp/src/main/webapp/WEB-INF/views/admin/products.jsp:243-246
webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp:120-156
```

Codigo:
```js
iconBg.style.background = '#fef3c7';  // tono advertencia
iconEl.className        = 'bi bi-pause-circle';
iconEl.style.color      = '#d97706';
iconEl.style.fontSize   = '2.5rem';
```

Problema:
1. Tokens de color del design system (`--color-warning`, `--color-danger`) tienen que vivir en `colors.css`, no embebidos en JS. Si cambias el tono en CSS, este JS sigue mostrando el viejo.
2. Dark mode no aplica: el sistema usa variables CSS con tema; el HEX literal ignora `[data-theme="dark"]`.
3. Misma logica de "show confirm modal con icono" se duplica en 4 JSPs.

Fix: definir clases CSS `.confirm-modal__icon--danger`, `.confirm-modal__icon--warning` en `modals.css` y aplicarlas con `iconEl.classList.add(...)`. JS solo toggea clases, nunca toca `style.background/color/fontSize`.

### [S2] CRITICO — `<script>` inline masivo en tag files y JSPs (>15 KB de JS embebido)

Tags con inline `<script>`:
- `rent-action-panel.tag:624-883` — 259 LOC de JS (toggle de estados, calendario, paneles)
- `calendar.tag:157-712` — 556 LOC de JS (componente calendario completo)
- `modal.tag:107-294` — modal helpers (~188 LOC)
- `product-card.tag:253-end` — toggle handlers
- `rent-card.tag:280-end`, `image-carousel.tag:68-end`, `lang-toggle.tag:52-143`, `product-details-fields.tag:191-end`, `rent-tabs.tag:42-end`

JSPs con inline `<script>` >10 LOC:
- `head.jsp:29-249` — 6 scripts inline, ~220 LOC (theme bootstrap, toast helper, password toggle, password rules checklist, etc.)
- `products/detail.jsp` — 9 scripts inline (canonical URL replacer, price summary fetch, favorite burst, admin pause/delete/resume modals, report modal handler)
- `admin/products.jsp:204-262`, `admin/users.jsp:405-421`, `my-listings/products.jsp:110-end`
- `auth/login.jsp:164-208`, `auth/register.jsp:158-188`, `publish/publishProduct.jsp:74-end`, `edit/editProduct.jsp:85-end`, `landing/landing.jsp:138-148`

Regla violada: `docs/views-and-jsp.md` y `docs/anti-patterns.md` — "JS en archivos `.js` separados, no inline".

Fix: extraer cada bloque inline a `webapp/src/main/webapp/assets/js/<nombre>.js`. Pasar parametros desde el JSP via `data-*` (patron que ya usan en `calendar.tag`, `detail.jsp:402-404`, `text-input.tag:74-75`, etc.). Eliminar la condicional `<c:if>` rodeando scripts: el JS verifica `if (!modalEl) return;` y se acaba.

### [L3] ALTO — `'<c:out value="${...}"/>'` interpolado dentro de string literal JS

`webapp/src/main/webapp/WEB-INF/views/admin/users.jsp:411-412`:
```js
var baseUrl = '<c:out value="${deactivateBaseUrl}"/>';
var introTemplate = '<c:out value="${deactivateIntroTemplate}" escapeXml="true"/>';
```

Problema: mezclar JSP en string-literal JS es fragil — `<c:out>` escapea entidades HTML (`&#39;` para apostrofe), pero NO escapa JS. Si el mensaje internacionalizado tiene un `'`, el codigo ejecuta `var s = 'foo&#39;bar'`, que tendra el string literal con la entidad HTML cruda (no se decodifica en runtime JS). Es bug latente con i18n.

Patron correcto: emitir `data-*` attributes (que SI se escapan correctamente por el browser) y leerlos con `dataset.foo`. Es el patron usado en el resto del proyecto.

### [L4] ALTO — Inline event handlers (`onclick=`, `onchange=`, `onsubmit=`) repartidos por 14+ JSP/tag

Conteo: ~30 `onclick=` inline, en:
- `views/products/detail.jsp:123,132,142,275`
- `views/auth/register.jsp:127,147`
- `views/location/requestLocation.jsp:78` (`onclick="history.back(); return false;"`)
- `views/rent/manage.jsp:522,910,911,912`
- `views/admin/products.jsp:162,168`
- `views/publish/publishProduct.jsp:60`
- `views/profile/index.jsp:372` (`oninput="this.value=this.value.replace(/\D/g,'')"`)
- `tags/image-gallery.tag:18` (`onclick="showImage(${image.id})"`)
- `tags/modal.tag:39,92`
- `tags/rent-card.tag:76,82,170,175`
- `tags/button.tag:82` (atributo)
- `tags/rent-action-panel.tag:133`
- `tags/product-card.tag:78,85,101,197,208,243`
- `tags/image-carousel.tag:24,33,40,44,56,57,59,61,63`

Regla violada: docs/views-and-jsp.md → "JS en archivos `.js` separados, no inline. `onclick=`, `onchange=`, `onsubmit=`, etc. inline en JSP → debería estar en JS externo (event listener)".

Fix: cada uno tiene que volverse `addEventListener` en el `.js` correspondiente. Para los formularios con `onsubmit="this.querySelector('[type=submit]').disabled=true"` (rent-card.tag:170,175), un solo event delegate global ya lo cubre (de hecho el `head.jsp:139` ya tiene un `document.addEventListener('submit', ...)` que hace lo mismo).

### [A5] MEDIO — `<script>` block en JSPs hace mas de "boot UI" — toca politica de negocio (price fetch)

`views/products/detail.jsp:427-480` — el inline script hace `fetch(quoteUrl + '?from=...&to=...')` y compone la price summary. Eso, en si, esta bien (es presentacion); el problema es que vive inline en JSP en vez de un `.js` separado. Mismo patron en `rent-action-panel.tag:624-883` (paneles complejos con calendario), `calendar.tag:157+`.

Si el JSP tiene >50 LOC de JS, casi siempre vale la pena moverlo. Estado actual: `rent-action-panel.tag` (259 LOC JS), `calendar.tag` (556 LOC JS), `head.jsp` (~220 LOC JS), `detail.jsp` (~150 LOC JS) deberian todos refactorizarse.

### [A6] MEDIO — `messages_es.properties` queda con 1 sola key

`webapp/src/main/resources/i18n/messages_es.properties`:
```
confirm.close=Cerrar
```

Solo 21 bytes. Cumple la regla "messages_es.properties existe" (convencion del equipo, deja explicito que `es` esta soportado), pero parece marginal. Vale aclarar que el resto se hereda de `messages.properties` (default) que ya esta en espanol — la herencia funciona. No es un fix critico, pero si la cátedra revisa, agregar un comentario en el header diciendo "Override-only file. Defaults heredados de messages.properties" evita ambigüedad.

### [A7] MEDIO — `components.css` esta lleno de codigo comentado y marcado DEPRECATED

`webapp/src/main/webapp/css/components.css` — 7336 LOC, linea 2 dice `/*DEPRECATED*/`. La mayor parte son reglas comentadas con `!important` adentro (lineas 1520-6858+). Aunque no estan activas, contaminan el repo y siguen apareciendo en el grep `!important` (~50 hits, todos en comentarios). Vale eliminar el archivo si efectivamente esta deprecated, o sacarle el bloque commented-out viejo.

### [M8] BAJO — Brand "RENT THE SLOPES" hardcodeada en 3 lugares

`tags/footer.tag:31`, `tags/navbar.tag:48`, `tags/auth-navbar.tag:18` repiten el literal "RENT THE SLOPES". Aceptable (es marca, no se traduce), pero centralizar en una constante `<c:set>` o `spring:message code="brand.name"` evita typos cuando rebrandean.

### [M9] BAJO — `lang-toggle.tag` codifica banderas via emoji literal en switch JSP

`tags/lang-toggle.tag:31-34`:
```jsp
<c:when test="${code eq 'es'}"><c:set var="flag" value="🇦🇷"/></c:when>
<c:when test="${code eq 'en'}"><c:set var="flag" value="🇺🇸"/></c:when>
<c:when test="${code eq 'fr'}"><c:set var="flag" value="🇫🇷"/></c:when>
```

Es presentacion + i18n switch mezclado. Lo limpio seria mover el mapping a `messages.properties` (`lang.flag.es=🇦🇷`, `lang.flag.en=🇺🇸`, `lang.flag.fr=🇫🇷`) o a un attribute del enum. No es bug grave pero rompe con la regla "todo texto/icono de UI en messages".

### [V10] BAJO — CDNs externos sin SRI en los stylesheets

`views/layout/head.jsp:40-41`:
```html
<link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet" ...>
<link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">
```

El JS de Bootstrap (linea 42) sí lleva `integrity="sha384-..."` y `crossorigin="anonymous"`. Los dos CSS no. Si el CDN se ve comprometido, un atacante puede modificar el CSS y filtrar input (selectores `:has` + `background: url(...)` para exfiltrar tokens). Vale agregar SRI o, mejor, servir bootstrap localmente.

### [T11] BAJO — Patron: `view.providerFullName ?: recipientLabel` (logica de fallback en JSP)

`views/rent/review.jsp:38-39`, `views/rent/manage.jsp:386-389`. La logica de "si no hay valor, usar este otro" deberia vivir en el ViewModel/DTO del service. El JSP no decide fallbacks. Es un anti-patron leve pero esta documentado en `docs/domain-and-layering.md`.

### [B12] OBSERVACION — `<sec:authorize>` se usa correctamente (sin magic strings)

8 usos en total, todos con `hasRole('ADMIN')`, ningun `<c:if test="${user.role == 'ADMIN'}">`. Patron OK.

### [B13] OBSERVACION — XSS coverage parece sólido

Toda la inspeccion da:
- `${var}` crudo en HTML body: solo en numeric loop indices (`${h}`, `${m}`, `${mm}`) y enums (`${img.id}` en `<script type="application/json">`). Safe.
- `value="${...}"` en atributos: o son enums con `.slug` (catalog), o numeros (`stats.*`), o se pasan a tags que escapean internamente (`paw:product-attribute`, `paw:h1/h3/p`).
- `data-*="${...}"`: en archivos importantes (rent/manage.jsp, profile/index.jsp, calendar.tag) usan `fn:escapeXml(...)`. Buenos.
- `href="${...}"` / `action="${...}"`: todos usan variables producidas por `<c:url>`. Safe.
- CSRF: `${_csrf.parameterName}` y `${_csrf.token}` se usan correctamente (no reportar como dead code segun reglas).

No encontre patron XSS explotable (3+ JSP con `${user.X}` crudo). El proyecto esta limpio en este eje.

### [C14] OBSERVACION — `<style>` inline / `style=` inline → 0 ocurrencias en JSP/tags

Confirmado con `grep -rEn 'style=' webapp/.../views webapp/.../tags`. Cumple la regla.

### [C15] OBSERVACION — `!important` activo en CSS: 0

Las 50 ocurrencias de `!important` estan TODAS en codigo comentado dentro de `components.css` (marcado DEPRECATED). El comentario en `inline-replacements.css:1` lo dice explicito: "no !important so JS toggles via style.display work". Cumple la regla.

### [I16] OBSERVACION — `web.xml` correcto

Schema 3.0, `springSecurityFilterChain` configurado con `DelegatingFilterProxy`, multipart filter antes que security para que CSRF + multipart convivan, `session-config` con `COOKIE` tracking-mode (descarta `;jsessionid=` en URLs). `<error-page>` para 403/404/500.

### [I17] OBSERVACION — `<c:url>` cobertura completa

`grep` no encuentra `href="/css/..."`, `src="/js/..."`, `action="/...` literales. Todo pasa por `<c:url var="...">` (head.jsp tiene 23 declaraciones `<c:url>`). Cumple regla.

---

## PATRONES (3+ JSP con mismo issue)

### P1 — JS inline para "confirm modal con icono custom"
4 JSPs (`products/detail.jsp` x2, `admin/products.jsp` x2, `my-listings/products.jsp` x2). Mismo codigo pegado, mismo HEX hardcodeado. → Una clase CSS + un helper JS resuelve los 4.

### P2 — `<script>` inline >100 LOC en tag file
3 tags (`calendar.tag` 556 LOC, `rent-action-panel.tag` 259 LOC, `modal.tag` 188 LOC). Mover a `.js` con `data-*` para parametros.

### P3 — `onclick=` inline con llamada a global JS function
14+ archivos: `onclick="openModal()"`, `onclick="window.detailAdminConfirmDelete()"`, `onclick="openPaymentLightbox(this.src)"`, etc. Mover a event listeners en el `.js` correspondiente, usando `data-*` para identificar el target.

### P4 — `onsubmit="this.querySelector('[type=submit]').disabled=true"`
`rent-card.tag:170,175`. Pero ya hay un `document.addEventListener('submit', ...)` global en `head.jsp:139` que hace exactamente esto, asi que es codigo muerto / redundante.

### P5 — `<spring:hasBindErrors>` para detectar errores y mostrar modal de error
`products/detail.jsp:406`, `tags/product-details-fields.tag:107`, `admin/users.jsp:113`. Patron OK, pero a veces se acompana de inline `<script>` para abrir el modal (`detail.jsp:407-412`). Mover a `.js`.

---

## RESUMEN

- **Critico**: 2 hallazgos (HEX colors + style.fontSize en JS embebido; `<script>` inline masivo en tags y JSPs).
- **Alto**: 2 (`c:out` dentro de JS string literal; ~30 inline event handlers).
- **Medio**: 3 (script con fetch en JSP; `messages_es.properties` 1 sola key; `components.css` 7000 LOC commented-out con `!important`).
- **Bajo**: 4 (brand hardcoded; emoji flag switch en tag; CDN sin SRI; logica de fallback en JSP).
- **OK**: XSS sin patron explotable; `<style>` 0 inline; `!important` activo 0; `web.xml` correcto; `<c:url>` cobertura completa; `<sec:authorize>` sin magic strings; `messages_es.properties` presente.

**Recomendacion**: priorizar S1+S2 (HEX en JS + inline script). Bajan el "JS-en-JSP" significativamente y eliminan acoplamiento con design tokens. P3 (onclick inline) se puede automatizar con un find/replace + un solo `.js` de event delegation.
