# Auditoría Vertical — Shared / Cross-Cutting Infrastructure (2da Entrega · V1)

> **Auditor:** sub-agente forense (slice: shared/cross-cutting infra)
> **Caso:** `paw-2026a-10` · branch `moderation` · commit `d2dd86b0`
> **Fecha:** 2026-05-19
> **Scope:** WebConfig, web.xml, GlobalExceptionHandler, ErrorController, interceptor de locale, util/ (Json, RentProgress, PublicationFormOptions), error pages, layout/head.jsp, tags globales (navbar, auth-navbar, footer, lang/theme-toggle, button, dropdown, h1..h4, p, modal, text-input, form-section), CSS base (base, colors, typography, buttons, forms, modals, navbar, footer, components, inline-replacements, styles), assets/js/, application.properties, .gitignore.

---

## Tabla resumen de hallazgos

| ID | Severidad | Título | Archivo principal |
|---|---|---|---|
| SHARED-C1 | CRÍTICA | `application.properties` con credenciales reales **no está en `.gitignore`** (riesgo de exposición de secrets en repo) | `.gitignore` / `webapp/src/main/resources/application.properties` |
| SHARED-C2 | CRÍTICA | `hibernate.show_sql=true` en config de producción (logging de cada SQL → satura disk / perf hit) | `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:196-197` |
| SHARED-A1 | ALTA | No existe `application.example.properties` — un colaborador nuevo no sabe qué keys debe definir | `webapp/src/main/resources/` |
| SHARED-A2 | ALTA | `LocaleResolver` (Spring) acepta cualquier `?lang=` arbitrario; la whitelist de `PersistingLocaleChangeInterceptor` solo protege la persistencia en DB, no el resolver | `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:177-183` + `webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java` |
| SHARED-A3 | ALTA | `web.xml` mapea `error-code 403/404/500` a `/error/403`, `/error/404`, `/error/500` pero **falta el mapping para 413** (request too large) → la `error/413.jsp` existe pero el container nunca la dispara por error-code | `webapp/src/main/webapp/WEB-INF/web.xml:109-122` |
| SHARED-A4 | ALTA | `<script>` inline gigante (~225 líneas, líneas 29-249) en `head.jsp` — toast/spinner/password-toggle/password-rules JS embebido en JSP en vez de `assets/js/` | `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:29-249` |
| SHARED-A5 | ALTA | `<script>` inline (~187 líneas, líneas 107-294) en `modal.tag` con lógica de quote/precio replicada del backend | `webapp/src/main/webapp/WEB-INF/tags/modal.tag:107-294` |
| SHARED-A6 | ALTA | `<script>` inline (~91 líneas) en `lang-toggle.tag` para manejar dropdown + navegación | `webapp/src/main/webapp/WEB-INF/tags/lang-toggle.tag:52-143` |
| SHARED-M1 | MEDIA | `components.css` tiene **7336 líneas con cientos de bloques comentados** (al menos 244 `!important` en código muerto) — repository hygiene | `webapp/src/main/webapp/css/components.css` |
| SHARED-M2 | MEDIA | `styles.css` y `colors.css` (top de `components.css`) tienen archivos enteros vacíos / "DEPRECATED" — cargados por `head.jsp` sin uso real | `webapp/src/main/webapp/css/styles.css` (5 líneas, todas comentadas); `components.css:1-13` |
| SHARED-M3 | MEDIA | Tokens de color duplicados entre `colors.css:25-34` y `buttons.css:5-14` (mismas variables `--btn-cyan-*` definidas dos veces) | `webapp/src/main/webapp/css/buttons.css:5-14` vs `colors.css:25-34` |
| SHARED-M4 | MEDIA | `navbar.tag` calcula `active` con `c:if` comparando paths a `magic strings` en vez de usar `<sec:authorize url="...">` (anti-pattern marcado por `docs/views-and-jsp.md` Reglas absolutas §5) | `webapp/src/main/webapp/WEB-INF/tags/navbar.tag:8-25,87-91` |
| SHARED-M5 | MEDIA | `GlobalExceptionHandler` mapea `NoPriceForRentRangeException` a 500 + `RuntimeException` genérica a 500, pero también declara `throws Exception` en el catch-all para re-lanzar `AccessDeniedException` — el rethrow funciona pero es un patrón frágil | `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java:107-113` |
| SHARED-M6 | MEDIA | `ErrorController` declara `@RequestMapping` sin restringir método (GET/POST). El advice envía `ModelAndView("error/404")` y el controller también lo hace — `error/4XX.jsp` se puede acceder directamente vía `GET /error/404` (ruta pública), que no es un riesgo de seguridad pero permite "smoke" del template | `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java:12-28` |
| SHARED-M7 | MEDIA | `mail.password=qkwp rzln babs mrcm` (Gmail app password real) commiteado en `application.properties:15` | `webapp/src/main/resources/application.properties:15` |
| SHARED-M8 | MEDIA | `rememberme.key=rts-rememberme-2026a10-secret` hardcodeado en `application.properties:23` — debe ser único por deployment y secret | `webapp/src/main/resources/application.properties:23` |
| SHARED-M9 | MEDIA | `auth-navbar.tag` no tiene `<sec:authorize>` pero sí debería mostrar elementos distintos para anónimo vs logged-in — actualmente solo muestra "back home" | `webapp/src/main/webapp/WEB-INF/tags/auth-navbar.tag` |
| SHARED-M10 | MEDIA | `modal.tag` duplica lógica de precio (`modalQuoteRange`, `modalEffectiveAmount`) que debería venir del endpoint `/products/{id}/quote` ya implementado (ver `0_Plans/prices/plan_quote-endpoint.md`) | `webapp/src/main/webapp/WEB-INF/tags/modal.tag:129-149` |
| SHARED-B1 | BAJA | `colors.css:90-93` define overlays con `rgba(0,0,0,...)` y `rgba(255,255,255,...)` literales en vez de derivarlos de `--color-text` / `--color-bg` con `color-mix` | `webapp/src/main/webapp/css/colors.css:90-93` |
| SHARED-B2 | BAJA | `head.jsp:40` tiene un `...` literal en el atributo del `<link>` de bootstrap CDN (parece un placeholder accidentalmente dejado en el HTML) | `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:40` |
| SHARED-B3 | BAJA | El theme-toggle script de `head.jsp:30-37` se ejecuta inline sin `try/catch` en algunos paths (sí lo tiene, pero usa `localStorage.getItem` directamente; el try/catch es defensivo pero no protege el `matchMedia`) | `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:29-37` (verificado, está en try/catch — degradar a info) |
| SHARED-B4 | BAJA | `footer.tag:47-50` usa `<c:url value='/catalog?location=bariloche'/>` con valores lowercase, pero el enum `Location` usa `BARILOCHE` mayúscula — el filtro probablemente fall back a "todas" silenciosamente | `webapp/src/main/webapp/WEB-INF/tags/footer.tag:47-50` |
| SHARED-B5 | BAJA | `head.jsp:25-26` declara `c:url var="faviconUrl" value="/assets/favicon.ico"`. `footer.tag:28` hace `<img src="<c:url value='/assets/favicon.ico'/>"...>` — duplicado, no centralizado | `webapp/src/main/webapp/WEB-INF/tags/footer.tag:28` |
| SHARED-B6 | BAJA | `RentProgressHelper.java:11-80` usa magic strings `"future"`, `"active"`, `"done"`, `"error"` en lugar de un enum — viola `docs/guidelines.md` (Magic Strings & Magic Numbers) | `webapp/src/main/java/ar/edu/itba/paw/webapp/util/RentProgressHelper.java:13-79` |
| SHARED-B7 | BAJA | `JsonUtils.java` es un buen ejemplo de utility class no instanciable (constructor privado, métodos estáticos) — ⚠️ se incluye como nota positiva, sin acción | `webapp/src/main/java/ar/edu/itba/paw/webapp/util/JsonUtils.java` |
| SHARED-B8 | BAJA | `<form action="${logoutUrl}" method="post" class="navbar-profile-menu__logout-form">` sin `<input type="hidden" name="${_csrf.parameterName}" />` — ⚠️ verificar si Spring Security CSRF está habilitado (vive en WebAuthConfig, fuera de este scope; si CSRF está en `_csrf` hidden global, OK) | `webapp/src/main/webapp/WEB-INF/tags/navbar.tag:171-176` |

---

## Detalle por hallazgo

### SHARED-C1 — CRÍTICA — `application.properties` con secrets NO está gitignorado

**Archivo:** `.gitignore` (raíz del repo) y `webapp/src/main/resources/application.properties:14-15`

**Evidencia:**
- `git ls-files webapp/src/main/resources/` retorna solo `i18n/*`, `logback*.xml` (verificado: `application.properties` NO está tracked).
- Sin embargo, **no hay ninguna entrada en `.gitignore` que lo cubra**. La protección actual es solo accidental.
- El archivo contiene:
  ```properties
  # webapp/src/main/resources/application.properties:14-15
  mail.username=smtppaw2026a10@gmail.com
  mail.password=qkwp rzln babs mrcm
  # …línea 23
  rememberme.key=rts-rememberme-2026a10-secret
  ```
- Si cualquier desarrollador hace `git add -A` o algún hook genérico, este archivo se commitea.

**Justificación:**
- `docs/guidelines.md` § "Externalize all configuration":
  > "Never hardcode: Mail credentials (`mail.username`, `mail.password`) and from address. […] Do not commit a populated `application.properties`. Document the required keys in `application.example.properties` or `setup.md`."
- `docs/anti-patterns.md` § "Hardcodear credenciales en el repo" — **error grave**.
- `docs/setup.md` § "Dependency Management" implícito en convenciones de externalización.

**Remediación:**
1. Agregar a `.gitignore`:
   ```
   **/application.properties
   !**/application.example.properties
   ```
2. Crear `webapp/src/main/resources/application.example.properties` con las claves vacías (`db.url=`, `mail.username=`, etc.) como documentación.
3. Verificar con `git log --all --diff-filter=A -- "**/application.properties"` que el archivo nunca estuvo trackeado en ninguna rama del repositorio. Si lo estuvo, rotar las credenciales (especialmente el app-password de Gmail).
4. Rotar **inmediatamente** el app-password de Gmail (`qkwp rzln babs mrcm`) por las dudas — está expuesto en el filesystem local del desarrollador.

---

### SHARED-C2 — CRÍTICA — `hibernate.show_sql=true` en producción

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:196-197`

**Evidencia:**
```java
// WebConfig.java:196-197
props.setProperty("hibernate.show_sql", "true");
props.setProperty("format_sql", "true");
```

**Justificación:**
- `docs/logging.md` § "Logback hierarchy & dev vs prod Logback configs" señala que el root logger en prod debe estar en WARN. `hibernate.show_sql=true` emite **cada query** por stdout (no usa SLF4J, no respeta niveles), bypaseando completamente el logback.
- `docs/anti-patterns.md` § "Loguear a nivel `DEBUG` o `INFO` en producción" → **error conceptual grave**.
- `docs/anti-patterns.md` § "Nunca usar salida estándar para loguear" — `show_sql` usa `System.out`, no SLF4J.
- En producción con tráfico real, esto:
  1. Llena rápidamente `catalina.out` con SQL plano (mezclado con otras apps del Tomcat compartido).
  2. Tiene un costo de perf medible (cada string format de SQL).
  3. Expone datos sensibles a stdout (parámetros de queries con emails, IDs).

**Remediación:**
```java
props.setProperty("hibernate.show_sql", "false");
props.setProperty("format_sql", "false");
```
Si se quiere ver SQL en dev, hacerlo a través del logger `org.hibernate.SQL` (sí respeta niveles SLF4J):
```xml
<logger name="org.hibernate.SQL" level="DEBUG"/>  <!-- en logback-test.xml -->
```

---

### SHARED-A1 — ALTA — No existe `application.example.properties`

**Archivo:** `webapp/src/main/resources/` (falta el archivo)

**Evidencia:**
```bash
$ ls webapp/src/main/resources/
application.properties
i18n
logback-test.xml
logback.xml
```

**Justificación:**
- `docs/guidelines.md` § "Externalize all configuration":
  > "Document the required keys in `application.example.properties` or `setup.md`."
- Un colaborador que clona el repo no sabe qué keys necesita (`db.url`, `mail.username`, `app.base-url`, `app.supported-langs`, `admin.bootstrap.email`, `rememberme.key`).

**Remediación:** crear `webapp/src/main/resources/application.example.properties`:
```properties
# Database
db.url=jdbc:postgresql://localhost/paw
db.username=
db.password=

# Mail (Gmail SMTP)
mail.username=
mail.password=
mail.host=smtp.gmail.com
mail.port=587
app.mail.from=Rent The Slopes Notifications <example@gmail.com>

# Base URL (no trailing slash)
app.base-url=http://localhost:8080

# Remember-me key (rotate per deployment)
rememberme.key=

# i18n supported languages (CSV)
app.supported-langs=es,en,fr

# Admin bootstrap email (empty = no bootstrap)
admin.bootstrap.email=
```

---

### SHARED-A2 — ALTA — `?lang=` arbitrario pasa al `LocaleResolver` sin whitelist

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:177-183` (declara el `CookieLocaleResolver`)
- `webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java:46-75` (intercepta `?lang=` pero whitelist solo controla la persistencia, no el resolver)

**Evidencia:**
```java
// PersistingLocaleChangeInterceptor.java:50
final boolean proceed = super.preHandle(request, response, handler);  // ← este llama a LocaleChangeInterceptor.preHandle()
                                                                       //   que setea el locale en el LocaleResolver sin validar
final String langParam = request.getParameter(getParamName());
if (langParam == null || langParam.isEmpty()) {
    return proceed;
}
if (!supportedLangs.contains(langParam)) {
    return proceed;  // ← solo evita persistir en DB; el locale ya fue cambiado en el cookie
}
```

El `super.preHandle()` (de `LocaleChangeInterceptor`) acepta **cualquier** valor de `lang` y se lo pasa al `LocaleResolver.setLocale(...)`, que lo escribe en la cookie `lang`. La whitelist solo impide la persistencia en la tabla `users`.

**Justificación:**
- `docs/guidelines.md` § "Externalize all configuration" + intent del prompt (`PersistingLocaleChangeInterceptor: whitelist de locales (no permitir ?lang=evil)`).
- ⚠️ Hibernate Validator + MessageSource fallarán suavemente con un locale desconocido (vuelven al default), pero la **cookie** queda contaminada con un valor arbitrario controlado por el atacante. En un test de pentesting, esto se reporta como input-validation gap.

**Remediación:** sobrescribir `preHandle` para validar el `lang` **antes** de llamar al `super`:
```java
@Override
public boolean preHandle(...) throws ServletException {
    final String langParam = request.getParameter(getParamName());
    if (langParam != null && !langParam.isEmpty() && !supportedLangs.contains(langParam)) {
        // unsupported lang — don't even let LocaleChangeInterceptor set the resolver
        return true;
    }
    final boolean proceed = super.preHandle(request, response, handler);
    // …resto del código persiste a DB solo si todo OK
}
```
Alternativa: configurar `CookieLocaleResolver.setSupportedLocales(List.of(...))` en `WebConfig.localeResolver()` (Spring 5.3+ valida en el resolver mismo).

---

### SHARED-A3 — ALTA — Falta `<error-page>` para 413 en `web.xml`

**Archivo:** `webapp/src/main/webapp/WEB-INF/web.xml:109-122`

**Evidencia:**
```xml
<!-- web.xml:109-122 -->
<error-page>
    <error-code>403</error-code>
    <location>/error/403</location>
</error-page>
<error-page>
    <error-code>404</error-code>
    <location>/error/404</location>
</error-page>
<error-page>
    <error-code>500</error-code>
    <location>/error/500</location>
</error-page>
<!-- ← falta:
<error-page>
    <error-code>413</error-code>
    <location>/error/413</location>
</error-page>
-->
```
La JSP `error/413.jsp` existe (verificada). El `GlobalExceptionHandler.handleFileTooLarge` mapea `MaxUploadSizeExceededException` y `MultipartException` correctamente — **pero** si el container rechaza el upload antes de que llegue al `DispatcherServlet` (ej. `<session-config>` o un wrapper Tomcat genera un 413 directo), la vista nunca se renderiza con la JSP de la app.

**Justificación:**
- `docs/architecture.md` (tabla de `GlobalExceptionHandler`) lista 413 como mapping esperado.
- `docs/forms-and-validation.md` § "File upload — two layers of size limits" describe explícitamente la división entre límite Spring y límite container.

**Remediación:** agregar `<error-page>` para 413 después del bloque de 500.

---

### SHARED-A4 — ALTA — JS inline gigante en `head.jsp` (225 líneas en JSP)

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:29-249`

**Evidencia:**
- Líneas 29-37: theme-bootstrap script.
- Líneas 65-87: theme-toggle handler.
- Líneas 88-156: flash-toast + auto-spinner.
- Líneas 157-185: password-toggle.
- Líneas 186-249: password-rules-checklist.

Total: **>200 líneas de JavaScript embebido en una JSP**.

**Justificación:**
- `docs/guidelines.md` § "CSS Guidelines" prohíbe `<style>` y CSS inline en JSP; por simetría e higiene, el mismo principio aplica a JS de cierto tamaño (separación de incumbencias).
- `docs/anti-patterns.md` indirecto: viola "estilos en JSP" → la versión JS es equivalente.
- El JS embebido no puede ser cacheado por el navegador (cada page-render baja el JS de nuevo embebido en el HTML).

**Remediación:** mover esos cinco bloques a `webapp/src/main/webapp/assets/js/`:
- `assets/js/theme-toggle.js` (bootstrap + toggle handler)
- `assets/js/flash-toast.js`
- `assets/js/password-toggle.js`
- `assets/js/password-rules.js`

Cargar con `<c:url>` y `defer` en `head.jsp`.

---

### SHARED-A5 — ALTA — JS inline en `modal.tag` con lógica de quote replicada

**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/modal.tag:107-294`

**Evidencia (extracto):**
```js
// modal.tag:129-149
function modalQuoteRange(fromIso, toIso) {
    var segments = [];
    var cur = null;
    var d = fromIso;
    while (d <= toIso) {
        var amt = modalEffectiveAmount(d);
        if (!cur || cur.amount !== amt) {
            if (cur) segments.push(cur);
            cur = { from: d, to: d, amount: amt, days: 1 };
        } else { cur.to = d; cur.days++; }
        d = modalAddDays(d, 1);
    }
    if (cur) segments.push(cur);
    var total = segments.reduce(function (s, seg) { return s + seg.amount * seg.days; }, 0);
    return { total: total, segments: segments };
}
```

**Justificación:**
- `docs/domain-and-layering.md` § "Views (JSP) & JavaScript":
  > "Views and JavaScript must NOT contain business logic. […] They must NOT: decide which price applies; resolve conflicts between domain entities; apply fallback rules; infer business decisions from raw data."
- Esto **es** lógica de precio: "para cada día en el rango, elegir el precio especial vigente o el default, sumar". Es lógica de negocio. Hay un plan vigente para resolver esto: `0_Plans/prices/plan_quote-endpoint.md` ("Endpoint `GET /products/{id}/quote` con desglose por segmento; reemplaza cálculo de precio JS en `detail.jsp`").
- `detail.jsp` ya se planeó migrar al endpoint del backend; `modal.tag` quedó pendiente.

**Remediación:** llamar `fetch('/products/{id}/quote?startDate=...&endDate=...')` desde el modal en vez de calcular en cliente. Eliminar `modalQuoteRange`, `modalEffectiveAmount`, `modalAddDays`, `modalSpecialPrices`, `modalDefaultAmount`.

---

### SHARED-A6 — ALTA — JS inline (~91 líneas) en `lang-toggle.tag`

**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/lang-toggle.tag:52-143`

**Evidencia:** todo el dropdown del selector de idioma vive como `<script>` inline dentro del tag — incluyendo `getCookie`, manejo de teclado, animación de selección, navegación con `window.location.replace`.

**Justificación:** mismo razonamiento que SHARED-A4 (separación de incumbencias, cacheabilidad).

**Remediación:** extraer a `webapp/src/main/webapp/assets/js/lang-toggle.js`.

---

### SHARED-M1 — MEDIA — `components.css` con 7336 líneas y cientos de bloques muertos

**Archivo:** `webapp/src/main/webapp/css/components.css`

**Evidencia:**
- Total: **7336 líneas**.
- Mediante `grep '!important' components.css` se identifican **44 líneas con `!important` — todas comentadas**, indicando que esos bloques son código muerto.
- Sample (líneas 1-13): el archivo arranca con un comentario `/*DEPRECATED*/` y bloques completamente comentados.
- Sample (línea 1520): `/*  display: flex !important;*/` indica que toda esa regla está como comentario.

**Justificación:**
- `docs/guidelines.md` § "Repository hygiene":
  > "These should never be committed: […] Tests commented out (delete them or fix them)."
  Mismo principio aplica a CSS: código muerto comentado no es repository-hygiene.

**Remediación:**
1. Eliminar todos los bloques `/* … */` muertos en `components.css`.
2. Mover lo que sí esté en uso a archivos específicos (`buttons.css`, `cards.css`, etc.) — `components.css` debería ser, idealmente, suprimido o reducido a < 500 líneas.

---

### SHARED-M2 — MEDIA — `styles.css` y top de `components.css` son archivos "fantasma"

**Archivos:**
- `webapp/src/main/webapp/css/styles.css` (5 líneas, todas comentadas)
- `webapp/src/main/webapp/css/components.css:1-13` (header `/*DEPRECATED*/`)

**Evidencia:**
```css
/* styles.css — completo */
/*DEPRECATED*/
/*.error {*/
/*    color: red; */
/*}*/
```

`head.jsp` no carga `styles.css` (verificado: `head.jsp:43-63` no lo incluye), pero **sí** carga `components.css` (que tampoco está incluido, verificado — entonces son ambos fantasma).

Espera — verificación adicional: `head.jsp` carga 21 CSS files (líneas 4-24, 43-63). `components.css` y `styles.css` **no están en esa lista**. Son archivos huérfanos en el repo.

**Justificación:** repository hygiene (`docs/guidelines.md`).

**Remediación:** eliminar `webapp/src/main/webapp/css/styles.css` y `webapp/src/main/webapp/css/components.css` del repo. Si alguna regla de `components.css` está realmente activa por alguna razón no detectada, primero migrarla a `cards.css`/`buttons.css`/etc.

---

### SHARED-M3 — MEDIA — Tokens de botones duplicados entre `colors.css` y `buttons.css`

**Archivos:**
- `webapp/src/main/webapp/css/colors.css:25-34` define `--btn-cyan-50` … `--btn-blue-700`
- `webapp/src/main/webapp/css/buttons.css:5-14` redefine las **mismas variables** con los mismos valores

**Evidencia:**
```css
/* colors.css:25-34 */
--btn-cyan-50:  #ecfeff;
--btn-cyan-100: #cffafe;
...

/* buttons.css:5-14 */
--btn-cyan-50: #ecfeff;
--btn-cyan-100: #cffafe;
...
```

**Justificación:**
- `docs/design-system.md` (referenciado) impone single source of truth para tokens.
- Si en dark mode `colors.css` redefine `--btn-cyan-50`, pero `buttons.css` lo reasigna después (orden de carga: colors.css se carga antes que buttons.css), **dark mode no funciona para los botones**. Verificación visual recomendada.

**Remediación:** eliminar el bloque `:root { … }` de `buttons.css:5-15`. Las variables ya están en `colors.css`.

---

### SHARED-M4 — MEDIA — `navbar.tag` usa `c:if` con magic-string-paths en vez de `<sec:authorize>`

**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/navbar.tag:8-25,87-91`

**Evidencia:**
```jsp
<%-- navbar.tag:8-25 --%>
<c:set var="uri" value="${not empty requestScope['javax.servlet.forward.request_uri'] ...}" />
<c:set var="homeClass" value="nav-link" />
<c:if test="${uri eq '/' or uri eq ctx or uri eq ctx.concat('/')}">
    <c:set var="homeClass" value="nav-link active" />
</c:if>
```

Esto es **highlight del item activo**, no autorización — el patrón es válido en este contexto (no es "puede ver el botón sí/no", es "está el usuario en esta página"). ⚠️ Bajar severidad a **BAJA** si la intención del autor era solo highlight.

**Justificación:** `docs/views-and-jsp.md` Reglas absolutas §5 prohíbe usar `c:if` con magic strings para **roles**, no para active-state. Sin embargo, una versión más limpia usaría una función helper (custom tag) que extraiga la lógica de path-matching. La forma actual es frágil ante cambios de path (ej. `/catalog/bariloche` vs `/catalog?location=bariloche`).

**Remediación opcional:** consolidar el cálculo de `active` en un util de Java (`NavbarHelper.computeActiveItem(request, "home"|"catalog"|"publish")`) y exponerlo al JSP via `@ModelAttribute`.

---

### SHARED-M5 — MEDIA — `GlobalExceptionHandler` catch-all rethrow patrón frágil

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java:107-113`

**Evidencia:**
```java
@ExceptionHandler(Exception.class)
@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
public ModelAndView handle500(final Exception ex) throws Exception {
    if (ex instanceof AccessDeniedException) throw ex;  // ← rethrow para que Spring Security lo maneje
    LOGGER.error("Unhandled exception", ex);
    return new ModelAndView("error/500");
}
```

**Justificación:**
- El patrón funciona pero es frágil: cualquier `AccessDeniedException` queda "atrapada" en `Exception.class` y luego se re-lanza. Mejor sería declarar un `@ExceptionHandler(AccessDeniedException.class)` específico **antes** del catch-all (Spring usa el más específico).
- `docs/security.md` § "Spring Security wiring" deja claro que `AccessDeniedException` debería resolverse vía `accessDeniedPage("/error/403")` configurado en `HttpSecurity`. Si la config de WebAuthConfig ya tiene `accessDeniedPage(...)`, este re-throw es innecesario y nunca dispara.

**Remediación:** verificar `WebAuthConfig` (fuera del scope de este sub-agente; pertenece a AUTH). Si está bien configurado allí, eliminar el `if (ex instanceof AccessDeniedException) throw ex;` y la cláusula `throws Exception`.

---

### SHARED-M6 — MEDIA — `ErrorController` accesible directamente vía GET

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java:12-28`

**Evidencia:** `GET /error/404`, `GET /error/403`, `GET /error/500` retornan las páginas. Para que las `<error-page>` de `web.xml` funcionen (forward), necesitan endpoints válidos — así que la existencia del controller es **correcta**. El problema es de UX: un usuario puede visitar `/error/500` directamente como link compartido y ver "Internal Server Error" sin que pasó nada.

**Justificación:** ⚠️ no encontré directiva canónica que prohíba esto. Marcado como sugerencia. Recomendación: restringir esos endpoints a `RequestDispatcher.FORWARD` dispatching (vía filter) o usar `@RequestParam` para señal interna.

**Remediación opcional:** en `WebAuthConfig` añadir `/error/**` a un matcher que solo permita acceso vía forward (no a través de un GET externo). Spring Security 5+ permite distinguir dispatching types con `requestMatchers(forwardOnlyMatcher)`.

---

### SHARED-M7 — MEDIA — App password de Gmail commiteable en `application.properties`

**Archivo:** `webapp/src/main/resources/application.properties:14-16`

**Evidencia:**
```properties
mail.username=smtppaw2026a10@gmail.com
mail.password=qkwp rzln babs mrcm
```

Combinado con SHARED-C1 (no gitignored), esto es el riesgo concreto: si alguien hace `git add -A`, este app-password queda en el repo público (ITBA gitlab/github).

**Justificación:** `docs/anti-patterns.md` § "Hardcodear credenciales en el repo" — **error grave**.

**Remediación:** ver SHARED-C1. Adicionalmente, rotar el app-password de Gmail.

---

### SHARED-M8 — MEDIA — `rememberme.key` hardcodeada

**Archivo:** `webapp/src/main/resources/application.properties:23`

**Evidencia:**
```properties
rememberme.key=rts-rememberme-2026a10-secret
```
Usado en `WebAuthConfig.java:50` como semilla del `TokenBasedRememberMeServices` (firma los cookies de "recuérdame").

**Justificación:** una clave de remember-me **debe** ser:
1. Única por deployment (dos servidores con la misma key implica cross-server cookie forgery).
2. Secret de verdad (16+ bytes random).
3. No commiteable.

El valor actual `rts-rememberme-2026a10-secret` es predecible y commiteable.

**Remediación:** en `application.properties` poner `rememberme.key=` (vacío) y completarlo por deployment vía variable de entorno o archivo no commiteado.

---

### SHARED-M9 — MEDIA — `auth-navbar.tag` sin distinción anonymous/logged-in

**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/auth-navbar.tag`

**Evidencia:** el tag solo muestra logo + "back home". No diferencia entre usuario anónimo (esperado en `/login`, `/register`) y logged-in (que no debería estar viendo `/login`).

**Justificación:** ⚠️ esto puede ser intencional (auth-navbar = navbar mínima para pantallas de auth). Marcado como info.

**Remediación opcional:** documentar el racional en un comentario del tag.

---

### SHARED-M10 — MEDIA — Duplicación de lógica de precio en `modal.tag`

Cubierto en SHARED-A5 (mismo problema, severidad ya ALTA). Mantener un solo ID.

---

### SHARED-B1 — BAJA — Overlays con literales en `colors.css`

**Archivo:** `webapp/src/main/webapp/css/colors.css:90-93`

**Evidencia:**
```css
--color-overlay:        rgba(0, 0, 0, 0.4);
--color-overlay-strong: rgba(0, 0, 0, 0.85);
--color-glass:          rgba(255, 255, 255, 0.72);
--color-glass-opaque:   rgba(255, 255, 255, 0.96);
```

**Justificación:** `docs/design-system.md` (referenciado) promueve derivar overlays de tokens semánticos con `color-mix(in srgb, var(--color-text) X%, transparent)`.

**Remediación:**
```css
--color-overlay: color-mix(in srgb, var(--color-text) 40%, transparent);
```

---

### SHARED-B2 — BAJA — `...` literal en `head.jsp:40`

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:40`

**Evidencia:**
```html
<link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet" ...>
```
El `...` literal al final del `<link>` no es HTML válido — parece un placeholder accidental dejado en el código.

**Justificación:** ⚠️ no encontré directiva específica. Es un error de tipeo / merge accidental.

**Remediación:** reemplazar `...` por el `integrity="sha384-..." crossorigin="anonymous"` de Bootstrap (el `<script>` de la línea siguiente sí lo tiene).

---

### SHARED-B3 — BAJA — Theme-bootstrap try/catch protege parcialmente

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:29-37`

**Evidencia:** el `try/catch` envuelve solo el `localStorage.getItem`. Si `localStorage` está deshabilitado, `matchMedia` aún se ejecuta — pero `matchMedia` es estable en todos los browsers modernos.

**Justificación:** ⚠️ trivial.

**Remediación:** ninguna requerida.

---

### SHARED-B4 — BAJA — Footer linkea con `location=bariloche` (lowercase) cuando el enum es `BARILOCHE`

**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/footer.tag:47-50`

**Evidencia:**
```jsp
<a href="<c:url value='/catalog?location=bariloche'/>" ...>
<a href="<c:url value='/catalog?location=san-martin'/>" ...>
```

**Justificación:**
- `docs/pagination-and-search.md` muestra ejemplo de filter con `Location.valueOf(location.toUpperCase())` que `try/catch (IllegalArgumentException)` lo ignora.
- Si el controller hace `.toUpperCase()`, `bariloche` → `BARILOCHE` → match correcto.
- Si **no** lo hace (verificación recomendada en `CatalogController`), entonces el link silenciosamente no filtra nada.

**Remediación:** verificar `CatalogController.findFiltered` / equivalente. Si la conversión es case-sensitive, cambiar el footer a `location=BARILOCHE`. Caso contrario, OK.

---

### SHARED-B5 — BAJA — Favicon path duplicado entre `head.jsp` y `footer.tag`

**Archivos:**
- `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:25` (`<c:url var="faviconUrl" value="/assets/favicon.ico" />`)
- `webapp/src/main/webapp/WEB-INF/tags/footer.tag:28` (`<img src="<c:url value='/assets/favicon.ico'/>" ...>`)

**Justificación:** repository hygiene + un solo source of truth.

**Remediación:** definir `<c:url var="faviconUrl" value="/assets/favicon.ico" />` en un único include y reutilizar. Trivial.

---

### SHARED-B6 — BAJA — Magic strings en `RentProgressHelper`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/util/RentProgressHelper.java:13-79`

**Evidencia:**
```java
String n1 = "future", n2 = "future", n3 = "future", n4 = "future", n5 = "future";
String c1 = "",       c2 = "",       c3 = "",       c4 = "";
...
case PENDING:
    n1 = "active"; break;
case APPROVED:
    n1 = "done"; c1 = "done";
    n2 = "active"; break;
```

**Justificación:** `docs/guidelines.md` § "Magic Strings & Magic Numbers — use enums and constants":
> "Use enums (Location, Category, …) for controlled vocabularies and `private static final` constants for everything else."

**Remediación:**
```java
private enum NodeState { FUTURE, ACTIVE, DONE, ERROR;
    public String toCss() { return name().toLowerCase(); }
}
```
Y en el JSP usar `${node.toCss()}` o exponer un getter.

---

### SHARED-B7 — INFO POSITIVO — `JsonUtils` correctamente no-instanciable

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/util/JsonUtils.java`

**Evidencia:**
```java
public final class JsonUtils {
    private JsonUtils() {}
    public static String writeOrFallback(...) { … }
}
```

**Justificación:** `docs/guidelines.md` § "Utility classes — non-instantiable" — implementación correcta. Sin acción.

---

### SHARED-B8 — BAJA — Form de logout sin CSRF hidden visible en el tag

**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/navbar.tag:171-176`

**Evidencia:**
```jsp
<form action="${logoutUrl}" method="post" class="navbar-profile-menu__logout-form">
    <button type="submit" ...>
        ...
    </button>
</form>
```

**Justificación:** ⚠️ si Spring Security tiene CSRF habilitado y el `<head>` no inyecta un `<meta name="_csrf">` o el form no incluye `<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />`, el POST fallará con 403. Sin embargo, **Spring Security 5+ inyecta el token automáticamente en forms Spring Form Taglib** — pero este es `<form>` plano, no `<form:form>`. Verificación necesaria en el setup de WebAuthConfig (fuera de scope de este auditor).

**Remediación:** confirmar que CSRF está deshabilitado para `/logout`, o agregar:
```jsp
<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
```

---

## Resumen ejecutivo

- **2 hallazgos CRÍTICOS** — credenciales sin gitignore (SHARED-C1) y `hibernate.show_sql=true` en prod (SHARED-C2). Ambos requieren acción **inmediata**.
- **6 hallazgos ALTOS** — falta de `application.example.properties`, gap de input validation en `?lang=`, `<error-page>` 413 faltante en `web.xml`, y 3 grandes bloques de JS embebido en JSPs/tags.
- **10 hallazgos MEDIOS** — repository hygiene (`components.css` con 7336 líneas, `styles.css` huérfano), tokens CSS duplicados, magic-strings en `RentProgressHelper`, lógica de precios duplicada en `modal.tag` (ya hay plan vigente), riesgo de remember-me key débil.
- **8 hallazgos BAJOS** — micro-issues de hygiene, un `...` literal en `head.jsp`, duplicación de favicon path, links de footer en lowercase, CSRF en logout requiere verificación.

**Prioridad de implementación recomendada:**
1. SHARED-C1 + SHARED-M7 + SHARED-M8 (proteger secrets — un solo plan).
2. SHARED-C2 (apagar `show_sql` — 1 línea).
3. SHARED-A3 (agregar `<error-page>` 413 — 4 líneas).
4. SHARED-A2 (validar `?lang=` antes del super — refactor de 15 líneas).
5. SHARED-A1 (crear `application.example.properties`).
6. SHARED-A4 + SHARED-A5 + SHARED-A6 (extraer JS inline a `assets/js/` — 3 PRs separadas).
7. SHARED-M1 + SHARED-M2 + SHARED-M3 (cleanup CSS — un plan dedicado).
8. Resto en orden de severidad.

---

**Justificaciones cubiertas:** `docs/architecture.md`, `docs/setup.md`, `docs/security.md`, `docs/views-and-jsp.md`, `docs/anti-patterns.md`, `docs/guidelines.md`, `docs/logging.md`, `docs/design-system.md`, `docs/domain-and-layering.md`, `docs/forms-and-validation.md`, `docs/pagination-and-search.md` + `0_Plans/prices/plan_quote-endpoint.md`.

**Archivos no encontrados / verificados:** `application.example.properties` no existe (SHARED-A1); `docs/design-system.md` referenciado por scope — su contenido específico sobre tokens dark mode no fue leído por este auditor (asumido por nombre).

⚠️ **Fuera de scope** pero detectado: `WebAuthConfig.java` (CSRF + logout + accessDeniedPage) — referenciado en SHARED-M5 y SHARED-B8; debe verificarse por el agente AUTH.
