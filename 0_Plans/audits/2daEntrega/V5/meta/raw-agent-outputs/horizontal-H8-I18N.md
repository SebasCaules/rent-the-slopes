# H8 — Auditoría horizontal de internacionalización (i18n)

Branch: `main` · commit `d005ce61`.
Scope: `webapp/src/main/resources/i18n/messages*.properties` + todos los JSP/tags + validators (`message=`) + `GlobalExceptionHandler` + JS bajo `webapp/src/main/webapp/assets/js/`.

---

## 0. Inventario de bundles

```
messages.properties        2048 líneas — 1641 keys únicas (default, español)
messages_en.properties     2058 líneas — 1640 keys únicas
messages_es.properties       11 líneas — 0 keys (sólo comentario)
messages_fr.properties     2082 líneas — 1640 keys únicas
```

- `messages_es.properties` contiene únicamente comentario explicativo (líneas 1‑11) declarando que el locale `es` hereda del default. Fuente PAW: `docs/views-and-jsp.md` §i18n — "messages_es.properties debe existir, aunque esté vacío".
- Mantengo la nomenclatura de severidades I (principal) / V (vulnerabilidad o regresión) / C (cosmético).

---

## 1. Hallazgos

### I-H8-01 — Bundle EN/FR sin la clave parent `validation.reviewForm.reviewImages` (Severidad: BAJA-MEDIA)

- **Archivos:**
  - `webapp/src/main/resources/i18n/messages.properties:32` define `validation.reviewForm.reviewImages=Las imágenes no son válidas.`
  - `webapp/src/main/resources/i18n/messages_en.properties:30‑32` define solo `.max`, `.type`, `.size` (no la parent).
  - `webapp/src/main/resources/i18n/messages_fr.properties:30‑32` ídem.
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/ValidReviewImages.java:19` declara `default "{validation.reviewForm.reviewImages}"`.

- **Síntoma:** si `ReviewImagesValidator` cae por una ruta que no invoca `buildConstraintViolationWithTemplate(...)` específico (ej. excepción inesperada o futuro refactor que devuelva `false` sin custom template), Spring resuelve la message-key default. En `en` / `fr` esa clave **no existe** y el fallback es el literal `{validation.reviewForm.reviewImages}` o NoSuchMessageException (depende del `useCodeAsDefaultMessage`).
- **Fuente:** `docs/forms-and-validation.md` §"Custom annotation skeleton" — la `message()` default debe resolverse vía MessageSource en todos los locales soportados.
- **Acción:** agregar la clave parent al EN/FR (traducciones equivalentes) o eliminar la dependencia del default literal del annotation y mover `disableDefault()` al validador.

---

### I-H8-02 — 143 keys orphan en `messages.properties` (Severidad: BAJA)

- 143 claves definidas en el bundle default pero sin referencia ni estática (`<spring:message code="X"/>`) ni dinámica reconocible (`admin.action.type.${...}`, `manage.progress.tip.*`, `rent.status.badge.*`, `dashboard.*`, bean-validation hierarchy). Muestras verificadas con `grep -rn` en `webapp/src/main/webapp/WEB-INF`:
  - `admin.products.delete.button`, `admin.products.delete.title`, `admin.products.delete.subtitle`, `admin.products.delete.idPlaceholder` — 0 hits.
  - `admin.products.pause.*` — 0 hits.
  - `admin.users.action.promote`, `admin.users.invite.title`, `admin.users.invite.subtitle`, `admin.users.empty.searched`, `admin.users.reactivate.confirm.*` — 0 hits.
  - `admin.report.detail.created`, `admin.report.detail.resolution`, `admin.report.detail.resolved`, `admin.report.detail.resolvedBy`, `admin.report.detail.alreadyResolved.*`, `admin.report.detail.history.*`, `admin.report.detail.action.title` — 0 hits.
  - `admin.reports.empty`, `admin.reports.repeated.empty`, `admin.reports.repeated.products.count`, `admin.reports.repeated.providers.count` — 0 hits.
  - `admin.actions.empty`, `admin.locations.column.id` — 0 hits.
  - `adminInvite.accept.*` (8 keys) — 0 hits.
  - `email.admin-invite.preheader`, `email.product-moderated.preheader`, `email.report-received.cta` — 0 hits.
  - `cbu.invalid`, `edit.currentPhotos.desc` — 0 hits.
- **Riesgo:** ruido — no rompe ejecución, pero ensucia los bundles, dificulta diffs y nos expone a divergencias futuras.
- **Acción:** correr una pasada de cleanup (skill `/i18n`) para eliminarlas; documentar las dinámicas que el script no infiere (con un comentario en línea o en `docs/views-and-jsp.md`).

---

### C-H8-03 — Posición de `messages_es.properties` correcta y documentada (Severidad: N/A — info)

- `webapp/src/main/resources/i18n/messages_es.properties:1‑11` contiene el comentario canónico (orden de resolución `messages_es_AR → messages_es → messages.properties`).
- Cumple `docs/views-and-jsp.md` §i18n.

---

## 2. Patrones observados

1. **Resolución dinámica con guardas** — varios callsites usan `<spring:message code="${k}" var="..." text=""/>` (`webapp/.../admin/actions.jsp:120`) para no explotar si la key derivada no existe. Buen patrón.
2. **Keys derivadas en EL** — `manage.jsp` y `rents-list.jsp` derivan keys con `<c:set var="...Key" value="..." />` + `<spring:message code="${...Key}" var="..."/>`. Todas las combinaciones (`manage.progress.tip.step{1‑5}.*.{provider,renter}`, `dashboard.{rents,received}.empty.{title,message}`) verificadas existen en los 3 bundles.
3. **JS lee i18n vía spans ocultos** — patrón `<span id="X" hidden><c:out value="${spring:message...}"/></span>` consumido por `getElementById(...).textContent` (`review-photos.js:19‑35`, `upload-handler.js:149‑162`, `edit-images.js:65‑77`). Mantiene los strings traducibles en el server. Aceptable.
4. **Validators delegan al annotation default** — todos los `buildConstraintViolationWithTemplate(...)` usan `getDefaultConstraintMessageTemplate()` o `"{...key...}"` resolvible por MessageSource (`PaymentProofRequiredIfUploadValidator.java:29`, `ProductSizeForCategoryValidator.java:46‑51`, `ReviewImagesValidator.java:36‑54`, etc.).
5. **`GlobalExceptionHandler` no escribe a `Model`** — sólo forwards a `error/4xx.jsp` (los textos viven en el JSP). Cumple `docs/correcciones-cohorte.md` §B-13.

---

## 3. Rechequeo obligatorio (V5)

### B-09 — Claves duplicadas en `messages_fr.properties` (`enum.currency.*`, `manage.confirm.reset`)

- **Veredicto:** RESUELTO.
- **Evidencia:** `grep -E '^[a-z][a-zA-Z0-9._-]*=' messages_fr.properties | sed 's/=.*//' | sort | uniq -d` → vacío. Lo mismo para `messages.properties` y `messages_en.properties`.

### B-13 — `messages_es.properties` vacío/comentario o con keys sueltas

- **Veredicto:** RESUELTO (canónico).
- **Evidencia:** `messages_es.properties:1‑11` sólo contiene el bloque de comentario explicativo; 0 claves activas.

### M-16 — Strings UI español hardcodeados en `ProductStatisticsServiceImpl` ("Activas", "Finalizadas", "Expiradas", "Rechazadas")

- **Veredicto:** RESUELTO.
- **Evidencia:** `services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java:154‑184` construye `DoughnutSlice(null, count, percent, dashLength, dashOffset, cssClass)` — el `label` siempre es `null`. El comentario en línea 182 documenta que la JSP resuelve el label vía i18n. CSS classes `doughnut-slice--{active,finished,expired,rejected}` no son strings UI.

### M-24 — aria-label/textos hardcodeados en `publish-form.js`/`edit-images.js`

- **Veredicto:** RESUELTO.
- **Evidencia:** `publish-form.js:12,23,129,204` y `edit-images.js:65,77` y `upload-handler.js:149,162` leen el texto desde el objeto `I18N`/`i18n` que el JSP pasa por config. Las cadenas de fallback (`''`) garantizan que si falta la traducción no se renderea texto inglés cualquiera.
- **Observación menor:** `review-photos.js:21,29,35` usa fallback en inglés (`'Close'`/`'Previous'`/`'Next'`) si el `<span>` oculto no existe. En la práctica el span siempre está presente (`detail.jsp:882‑884`, `manage.jsp:989‑991`).

### M-25 — Pluralización con `choice` (no ICU `plural`) en `catalog.count`, `catalog.days`, `reviews.count`, `admin.reports.repeated.count`

- **Veredicto:** RESUELTO.
- **Evidencia:**
  - `messages.properties:163,194,1325,1848`
  - `messages_en.properties:252,756,1364,1823`
  - `messages_fr.properties:142,1319,1744,2021`
  - Total `choice` patterns: 5 en cada bundle.
  - `grep -nE '\{[0-9]+\s*,\s*plural\b|\{[0-9]+\s*,\s*select\b' messages*.properties` → vacío. No hay ICU `plural`/`select` (que tiraría `IllegalArgumentException` en runtime con el `ReloadableResourceBundleMessageSource` actual, ver `docs/views-and-jsp.md`).
  - No se observa `c:choose` manual reemplazando estas claves: `catalog.jsp`, `detail.jsp`, `actions.jsp` consumen los `choice` directamente vía `<spring:message arguments="${n}" var="..."/>`.

### M-33 — Keys `admin.action.target-type.{USER,PRODUCT,REPORT}` ausentes

- **Veredicto:** RESUELTO (false-positive del finding original — el código usa otro naming).
- **Evidencia:**
  - JSP usa `admin.actions.target.{user,product,report}` (`actions.jsp:83‑92`).
  - `messages.properties` define las 3 claves (líneas no listadas — `grep -E '^admin\.actions\.target\.' messages.properties` devuelve `admin.actions.target.user=Usuario #{0}`, `.product=Producto #{0}`, `.report=Reporte #{0}`).
  - EN/FR definen las 3 claves equivalentes.
  - No existe ni se necesita `admin.action.target-type.*`.

### Conteo de líneas por bundle

- `wc -l`: 2048 (es default) / 2058 (en) / 11 (es) / 2082 (fr) → 6199.
- Claves únicas: 1641 / 1640 / 0 / 1640. Sólo `validation.reviewForm.reviewImages` (parent default de `@ValidReviewImages`) está en `default` pero no en `en` / `fr` — ver I-H8-01.

---

## 4. Resumen

- **Bundles bien sincronizados** — sólo 1 key parent de validación (`validation.reviewForm.reviewImages`) ausente en EN/FR (BAJA-MEDIA; fix simple). El sub-key `.max`, `.type`, `.size` están en los 3 bundles.
- **0 duplicadas** en cualquier bundle (B-09 resuelto).
- **0 keys faltantes** detectadas vía `<spring:message code="…">` estático (1025 keys únicas usadas, todas resuelven).
- **0 keys faltantes** vía dinámica reconocida (`manage.progress.tip.*`, `dashboard.*`, `rent.status.badge.*`, `admin.action.type.*`).
- **143 keys orphan** en default sin uso aparente (BAJA — ruido, no rompe nada). Conviene cleanup con `/i18n`.
- **0 strings UI hardcodeados** detectados en controllers, services, JS (M-16/M-24 resueltos) ni en JSPs/tags.
- **0 ICU `plural`/`select`** (M-25 resuelto — todo usa `choice` compatible con `java.text.MessageFormat`).
- **`GlobalExceptionHandler` limpio** — no escribe mensajes al modelo; sólo forwards a `error/4xx`.
- **`messages_es.properties` correcto** — vacío con comentario explicativo (B-13).

### Pendientes recomendados

| ID | Severidad | Acción |
|---|---|---|
| I-H8-01 | BAJA-MEDIA | Agregar `validation.reviewForm.reviewImages` a EN y FR (o eliminar el default literal de la annotation). |
| I-H8-02 | BAJA | Cleanup de ~143 claves orphan (skill `/i18n`). |

Sin findings de severidad alta o crítica nuevos en este audit horizontal.
