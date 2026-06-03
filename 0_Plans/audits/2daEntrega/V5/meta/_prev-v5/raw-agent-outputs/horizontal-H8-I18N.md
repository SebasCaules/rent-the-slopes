# AUDITORÍA FORENSE — Capa I18N (H8)

**Proyecto:** Rent The Slopes — branch `main`, commit `caafdf0`
**Scope:** message bundles (`i18n/`), uso de `<spring:message>` en JSPs/tags, mensajes de validators, GlobalExceptionHandler, EmailServiceImpl, layout/head.jsp, hardcoded text en Java/JS.
**Veredicto general:** capa I18N **muy sólida**. 0 hallazgos CRÍTICA, 0 ALTA. Paridad de bundles perfecta (1574 keys idénticas en es/en/fr), 0 keys faltantes, 0 keys duplicadas, EmailService 100% i18n con locale del destinatario, validators 100% con `{key}`, GlobalExceptionHandler sin texto user-facing, `lang` dinámico en 41/41 JSPs. Único ruido: ~30 keys huérfanas (BAJA) y un `<title>` brand-only en landing (observación).

---

## RESUMEN EJECUTIVO (números)

| Métrica | Valor |
|---|---|
| Keys en `messages.properties` (default ES) | **1574** |
| Keys en `messages_en.properties` | **1574** |
| Keys en `messages_fr.properties` | **1574** |
| Keys en `messages_es.properties` | **0** (intencionalmente vacío, hereda del default) |
| Keys faltantes en `_en` respecto del default | **0** |
| Keys faltantes en `_fr` respecto del default | **0** |
| Keys extra en `_en` / `_fr` (no en default) | **0** |
| Keys duplicadas dentro de un mismo bundle | **0** (los 3 bundles) |
| Textos hardcodeados user-facing en JSPs/tags | **0** (solo brand "RENT THE SLOPES" / `<title>` landing — proper noun) |
| Textos hardcodeados en validators | **0** (16/16 usan `{key}`, 3 construyen `{key}` programáticamente) |
| Textos hardcodeados en GlobalExceptionHandler | **0** (solo devuelve nombres de vista) |
| Textos hardcodeados en EmailServiceImpl (subject/body) | **0** (200 keys `email.*` resueltas vía `MessageSource`) |
| Mails con locale del actor en vez del destinatario | **0** |
| `lang="es"` hardcodeado en `<html>` | **0** (41/41 usan `${pageContext.response.locale}`) |
| Bundles con anomalías | **0** |
| **Keys huérfanas genuinas** (definidas, nunca usadas) | **~30** (severidad BAJA) |
| Pluralización vía `c:choose`/ternario (regresión M-25) | **0** (usa `choice` correctamente) |

---

# PARTE A — HALLAZGOS INDIVIDUALES

## HALLAZGO [I-1] — Keys huérfanas: `footer.howToPublish.*` y `footer.howToRent.*` (9 keys) nunca referenciadas

- **Severidad:** BAJA
- **Archivo:** `webapp/src/main/resources/i18n/messages.properties` (+ `_en` línea homóloga + `_fr`)
  - `footer.howToPublish.title`, `.step1`, `.step2`, `.step3`
  - `footer.howToRent.title`, `.step1`, `.step2`, `.step3`, `.step4`
- **Código actual:** definidas en los 3 bundles; `grep -rn 'howToPublish\|howToRent' webapp/src services/src` (excluyendo `i18n/`) → **0 resultados**. Ningún JSP/tag/Java las consume (verificado contra `footer.tag` y todo el árbol de fuentes).
- **Problema:** keys muertas. No descuentan funcionalmente, pero son ruido de bundle que dificulta mantenimiento y pueden confundir al corrector (sugiere features removidas sin limpiar i18n).
- **Fix:** eliminar las 9 keys de los 3 bundles, o re-introducir el bloque "cómo publicar / cómo alquilar" en `footer.tag` si la feature se quería conservar.
- **Justificación:** `docs/views-and-jsp.md` (sección i18n) exige que las keys vivan en `messages*.properties` y se consuman; `docs/anti-patterns.md` → "tests comentados / código muerto" se castiga como repo hygiene (`docs/guidelines.md`, Repository hygiene). Una key huérfana es el equivalente i18n de código muerto.

## HALLAZGO [I-2] — Keys huérfanas: `adminInvite.accept.*` (8 keys) — el flujo usa `register.jsp`, no estas keys

- **Severidad:** BAJA
- **Archivo:** `webapp/src/main/resources/i18n/messages.properties` (+ `_en` + `_fr`)
  - `adminInvite.accept.title`, `.subtitle`, `.name`, `.surname`, `.email`, `.password`, `.confirmPassword`, `.submit`
- **Código actual:** el flujo de aceptación de invite reusa `auth/register.jsp` (con `<form:hidden path="adminInviteToken"/>`, ver `register.jsp:57`). Las keys `adminInvite.invalid.*` y `admin.users.invite.flash.*` SÍ se usan; las `adminInvite.accept.*` NO (`grep -rn 'adminInvite.accept' webapp/src services/src` → 0).
- **Problema:** keys muertas — probablemente sobraron de un diseño previo donde el accept tenía su propia vista.
- **Fix:** eliminar las 8 keys de los 3 bundles.
- **Justificación:** ídem [I-1] — `docs/views-and-jsp.md` (i18n) + `docs/guidelines.md` (Repository hygiene).

## HALLAZGO [I-3] — Keys huérfanas: variantes `admin.products.{delete,pause}.{title,subtitle,button,idPlaceholder}` — solo se usan las `.confirm.*`

- **Severidad:** BAJA
- **Archivo:** `webapp/src/main/resources/i18n/messages.properties` (+ `_en` + `_fr`)
  - `admin.products.delete.title`, `.subtitle`, `.button`, `.idPlaceholder`
  - `admin.products.pause.title`, `.subtitle`, `.button`, `.idPlaceholder`
- **Código actual:** las vistas (`products/detail.jsp:93-100`, `admin/products.jsp:17-18`) usan exclusivamente las variantes `admin.products.pause.confirm.{title,body,confirm,cancel}` y `admin.products.delete.confirm.{...}`. Las variantes planas `.title/.subtitle/.button/.idPlaceholder` no aparecen en ningún fuente (`grep` → 0).
- **Problema:** keys muertas (resto de un formulario admin "borrar por ID / pausar por ID" que fue reemplazado por modales de confirmación).
- **Fix:** eliminar las 8 keys de los 3 bundles.
- **Justificación:** ídem [I-1].

## HALLAZGO [I-4] — Keys huérfanas: `product.selfProvider.modal.{title,desc,cta}` — la UI usa `product.selfProvider.disabled` / `product.flash.selfProviderError`

- **Severidad:** BAJA
- **Archivo:** `webapp/src/main/resources/i18n/messages.properties` (+ `_en` + `_fr`)
  - `product.selfProvider.modal.title`, `.desc`, `.cta`
- **Código actual:** `products/detail.jsp:32` usa `product.selfProvider.disabled` y `:72` usa `product.flash.selfProviderError`. Las `*.modal.*` no se referencian (`grep -rn 'selfProvider.modal'` → 0).
- **Fix:** eliminar las 3 keys de los 3 bundles.
- **Justificación:** ídem [I-1].

## HALLAZGO [I-5] — Keys huérfanas sueltas (varias) — definidas, nunca consumidas

- **Severidad:** BAJA
- **Archivo:** `webapp/src/main/resources/i18n/messages.properties` (+ `_en` + `_fr`). Lista verificada con `grep -rln <key> webapp/src services/src | grep -v i18n/messages` → 0:
  - `edit.currentPhotos.desc`
  - `navbar.back`
  - `manage.price.perDay`, `manage.price.multiPeriod.note`, `manage.price.total.breakdown`, `manage.price.totalDays`
  - `manage.status.approved.title`, `manage.status.approved.contact`, `manage.status.payment_cancelled.title`, `manage.status.payment_cancelled.body`, `manage.status.payment_expired.title`, `manage.status.payment_expired.body`
  - `manage.snapshot.respondedBy`, `manage.renter.coordinate.hint`, `manage.progress.tip.step4.completed`, `manage.provider.proof.pdf.click`, `manage.provider.proof.pdf.download`
  - `form.label.price`, `form.placeholder.title`, `form.placeholder.description`, `form.label.location.request.{title,name,region,back}`
  - `admin.report.detail.{created,resolution,resolved,resolvedBy,history.title,action.title,alreadyResolved,alreadyResolved.title,alreadyResolved.description}`
  - `admin.reports.filter.title`, `admin.reports.repeated.products.count`, `admin.reports.repeated.providers.count`
  - `admin.locations.column.id`, `admin.users.action.promote`, `admin.users.invite.{title,subtitle}`, `admin.users.reactivate.confirm.{title,body,confirm,cancel}`
  - `myListings.productReports.adminQuestion.label`, `myListings.productReports.providerResponse.label`
  - `reviews.form.{title,error.title,error.desc,sent.desc}`
  - `validation.publishProductForm.location.required` (el campo del form es `locationId`, ningún validator lo usa)
  - `validation.rentForm.dateRange.invalid` (los validators usan `validation.specialPrice.dateRange.invalid` y `validation.dateRange.invalid`)
  - `validation.publishProductForm.productImages.processing`
- **Problema:** ~30 keys muertas adicionales, restos de iteraciones de UI. **No hay riesgo funcional** (están las 3 paridades). Solo higiene de bundle.
- **Fix:** barrido de limpieza: eliminar de los 3 bundles tras confirmar individualmente con `grep`. Atención: hacerlo en los 3 archivos a la vez para no romper la paridad (que hoy es perfecta).
- **Justificación:** `docs/guidelines.md` (Repository hygiene), `docs/views-and-jsp.md` (i18n). Severidad BAJA porque no es reincidente ni rompe nada — la cátedra no penaliza keys sobrantes con la misma dureza que un texto hardcodeado o una key faltante.

## HALLAZGO [I-6] — `<title>Rent The Slopes</title>` hardcodeado en `landing.jsp` (sin sufijo de página)

- **Severidad:** OBSERVACIÓN ⚠️ (sin justificación canónica para marcarlo como falta)
- **Archivo:** `webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp:15`
- **Código actual:** `<title>Rent The Slopes</title>`
- **Contexto:** el resto del proyecto usa el patrón `<title><spring:message .../> — Rent The Slopes</title>` o `<title><c:out value="${pageTitle}"/> — Rent The Slopes</title>` (41 vistas). El sufijo "Rent The Slopes" es el **nombre de marca** (proper noun), no se traduce intencionalmente en ninguna vista. En landing, al ser la home, el título es solo la marca.
- **Problema:** inconsistencia menor de patrón. No es un texto traducible (es el brand), por lo que no viola la regla de i18n. Marcado como observación, no como falta.
- **Fix (opcional):** si se quisiera un título descriptivo de landing localizado, anteponer `<spring:message code="landing.title"/> — Rent The Slopes`. La key `landing.title` ya existe en los bundles.
- **Justificación:** `docs/views-and-jsp.md` exige i18n de textos visibles **al usuario**; los nombres de marca son la excepción habitual y el proyecto los trata uniformemente como literal. Sin regla canónica que prohíba el brand literal → observación.

---

# PARTE B — PATRONES (≥3 instancias) — POSITIVOS Y NEGATIVOS

## PATRÓN [I-P1] — ✅ POSITIVO: resolución dinámica de keys por enum/estado (NO son huérfanas)

- **Severidad:** N/A (patrón correcto — documentado para evitar falsos positivos en futuras pasadas)
- **Archivos afectados (muestra):**
  - `webapp/src/main/webapp/WEB-INF/tags/product-card.tag:37,39,43,45,46` → `enum.condition.${...slug}`, `enum.category.${...slug}`, `enum.size.${...slug}`, `enum.gender.${...slug}`, `enum.status.${...slug}`
  - `webapp/src/main/webapp/WEB-INF/tags/product-details-fields.tag:73,75,76,77,99,105` → `msgKeyPrefix="enum.category|size|gender|condition|currency"` (dropdown.tag concatena el slug)
  - `webapp/src/main/webapp/WEB-INF/tags/admin-reports-list-modal.tag:77,78` → `report.status.${r.status}`, `report.reason.${r.reason}`
  - `webapp/src/main/webapp/WEB-INF/views/admin/actions.jsp:82,120` → `admin.action.type.${a.actionType}`, `admin.action.reason.auto.${a.actionType}`
  - `webapp/src/main/webapp/WEB-INF/views/admin/reports-by-product.jsp:38,123,160` → `report.resolution.${...}`, `report.reason.${entry.key}`, `report.resolution.action.${opt}`
  - `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:721` → `report.reason.${reasonOpt}`
  - `webapp/src/main/webapp/WEB-INF/tags/rent-card.tag:114,117` → `rentCard.outcome.confirmed-upcoming.${role}`, `rentCard.outcome.${rentData.rentStatus.slug}.${role}`
  - `webapp/src/main/webapp/WEB-INF/views/dashboard/rents-list.jsp:26` → `dashboard.subtitle.${role}`
- **Por qué importa:** ~200 keys del bundle (`enum.*`, `report.*`, `admin.action.*`, `rentCard.outcome.*`, `dashboard.*`) se resuelven por interpolación `${...}` en el atributo `code=`. **NO son huérfanas** aunque un `grep` literal del key completo dé 0. Cualquier auditoría que las marque como huérfanas está alucinando un falso positivo. Verificado: las 296 candidatas iniciales se redujeron a ~30 reales tras descartar este patrón + la jerarquía de Bean Validation (ver I-P2).
- **Justificación:** `docs/views-and-jsp.md` (i18n — `<spring:message code="...${var}..."/>`), `docs/architecture.md` (Enum conventions — `getDisplayName()`/slug). Es el patrón canónico recomendado.

## PATRÓN [I-P2] — ✅ POSITIVO: keys de jerarquía Bean Validation (`{Constraint}.{form}.{field}`) resueltas en runtime (NO son huérfanas)

- **Severidad:** N/A (patrón correcto)
- **Archivos / keys (muestra):** `messages.properties` define overrides específicos por form que Hibernate Validator resuelve automáticamente sin referencia literal en código:
  - `NotBlank.publishForm.title`, `NotBlank.publishForm.description`, `Size.publishForm.{title,description,brand}`, `NotNull.publishForm.{location,locationId,price}`, `DecimalMin.publishForm.price`
  - `NotBlank.changePasswordForm.{currentPassword,newPassword,confirmPassword}`, `Size.changePasswordForm.newPassword`
  - `NotNull.rentForm.{startDate,endDate}`, `NotNull.reviewForm.rating`, `Min/Max.reviewForm.rating`, `Size.reviewForm.comment`
  - `NotNull.reportProductForm.reason`, `Size.reportProductForm.comments`
  - `typeMismatch.java.math.BigDecimal`
  - …y todas las `NotBlank./Size./NotNull./Pattern./Min./Max.` ligadas a forms reales.
- **Verificado:** los forms existen en `webapp/src/main/java/ar/edu/itba/paw/webapp/form/` (PublishProductForm, ChangePasswordForm, ReviewForm, RentForm, ReportProductForm, etc.) y el binding name coincide — p.ej. `publishProduct.jsp:45` usa `modelAttribute="publishForm"` y `PublishProductController:41` usa `@ModelAttribute("publishForm")` ⇒ `NotBlank.publishForm.title` resuelve. `ReflectionTestUtils`-style hierarchy: `{Constraint}.{ClassName}.{field}` → `{Constraint}.{field}` → `{Constraint}.{type}` → `{Constraint}`.
- **Por qué importa:** ~40 keys de validación se resuelven por la **jerarquía de mensajes de Hibernate Validator**, no por referencia literal. NO son huérfanas. (Excepción: `validation.publishProductForm.location.required` y `validation.rentForm.dateRange.invalid` SÍ son huérfanas reales — ver I-5 — porque no corresponden a ninguna combinación form/constraint activa.)
- **Justificación:** `docs/forms-and-validation.md` (Validation message resolution — la jerarquía `{Constraint}.{ClassName}.{field}` está documentada textualmente).

## PATRÓN [I-P3] — ✅ POSITIVO: EmailServiceImpl 100% i18n + locale del destinatario + `@Async` con try/catch + retorno `Boolean`

- **Severidad:** N/A (patrón ejemplar — cumple las trampas TP2)
- **Archivos:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java` (todos los ~29 métodos `@Async Boolean`)
- **Evidencia (muestra):**
  - **Subjects y bodies vía `MessageSource`:** helpers `t(code, locale, args)` (línea 1362) y `tStatic(code, locale)` (1358) envuelven `messageSource.getMessage(...)`. Cada `send(...)` recibe `t("email.<X>.subject", locale, ...)`. Las 200 keys `email.*` usadas existen en los 3 bundles (verificado: 0 faltantes en `_en`/`_fr`).
  - **Locale del DESTINATARIO, no del actor:** `email.rent-request.subject` usa `LocaleUtils.orDefault(payload.getProviderLocale())` (línea 145) porque el destinatario es el provider; `sendRentDecisionToRenter` usa `payload.getRenterLocale()` (224); `sendRentCancelled` resuelve el locale del recipiente real según quién canceló (`cancelledByProvider ? getRenterLocale() : getProviderLocale()`, líneas 414-416). **No hay un solo `LocaleContextHolder.getLocale()` en el archivo.**
  - **`@Async` con try/catch + ERROR log:** todos los métodos envuelven el cuerpo en `try { ... } catch (final RuntimeException e) { LOGGER.error(...); return false; }` (p.ej. 212-215, 288-292, 1302-1305). Las excepciones de SMTP no se pierden.
  - **`void` → `Boolean`:** firma `Boolean` (boxed por el proxy JDK de `@Async`) permite assertar el retorno en tests en vez de `assertDoesNotThrow` — alineado con `0_Plans/cross-cutting/plan_email-service-async-boolean.md`.
  - **`escapeHtml` en tokens dinámicos:** `HtmlUtils.htmlEscape` sobre nombres/títulos antes de inyectarlos en el HTML del mail (anti-XSS en mails).
- **Por qué importa:** este es exactamente el patrón que la cátedra exige (locale del destinatario — error grave reincidente A4; `@Async` exceptions silenciosas — error conceptual grave TP2; mensajes hardcodeados en services — error conceptual grave). El módulo `services` **no** referencia templates de `webapp/WEB-INF/` (los `.html` viven en `services/.../resources/email-templates/`, cargados con `ClassPathResource`), respetando la dirección de dependencias.
- **Justificación:** `docs/architecture.md` (Email service — recipient locale, `@Async`, try/catch), `docs/logging.md` (Async + ThreadLocal), `docs/anti-patterns.md` (locale del sender en mails = error grave; `@Async` + lazy/excepciones; services referenciando webapp), `docs/correcciones-cohorte.md §4.2` (locale del sender reincidente A4).

## PATRÓN [I-P4] — ✅ POSITIVO: validators usan `{key}` i18n (16 default + 3 programáticos), nunca texto literal

- **Severidad:** N/A (patrón correcto)
- **Archivos:** `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/`
  - **16 anotaciones con `message() default "{validation....}"`:** `NewUser`, `ExistingProductId`, `PasswordsMatch`, `FutureOrPresentDate`, `RequiredNewImages`, `NoOverlappingSpecialPrices`, `CurrentPasswordMatches`, `NewPasswordMatch`, `ValidDateRange`, `AvailabilityRange`, `NoSpecialMatchingDefault`, `ProductSizeForCategory`, `PaymentProofRequiredIfUpload`, `ValidRentAvailability`, `NotSelfProvider`, `AtLeastOneImage` — las 16 keys existen en default (`grep` → 1 c/u).
  - **3 anotaciones con `default ""` que construyen el `{key}` en el validator:** `ValidProfilePicture` → `ProfilePictureValidator` (líneas 27,39,47: `{validation.profile.picture.required|type|size}`), `ValidProductImages` → `ProductImagesValidator` (36,47,54: `{validation.publishProductForm.productImages.max|type|size}`), `ValidPaymentProof` → `PaymentProofValidator` (27,40,47: `{validation.paymentProof.required|type|size}`). Las 9 keys programáticas existen en los 3 bundles (verificado: es=en=fr=1 c/u).
- **Por qué importa:** **0 textos hardcodeados en EN/ES dentro de validators** (la trampa "Validators con default message sin clave `{key}`"). Todo pasa por `MessageSource` con `buildConstraintViolationWithTemplate("{key}")`.
- **Justificación:** `docs/forms-and-validation.md` (Custom annotation skeleton — `message() default "{...}"`; "Validator that talks to the DB" + i18n), `docs/anti-patterns.md` (Validator acoplado / textos hardcodeados).

## PATRÓN [I-P5] — ✅ POSITIVO: `lang` dinámico en 41/41 JSPs + `aria-label`/`title`/`placeholder`/`alt` siempre vía variable i18n

- **Severidad:** N/A (patrón correcto — anti-regresión del finding "`lang=es` hardcodeado")
- **Archivos:** los 41 JSPs con `<html ...>` usan `lang="${pageContext.response.locale}"` (verificado exhaustivamente: `landing.jsp:13`, `catalog.jsp:9`, `detail.jsp:10`, `profile/index.jsp:38`, los 5 `error/*.jsp:14`, etc.). **0 ocurrencias de `lang="es"` / `lang="en"` literal.**
- **Atributos accesibles:** `grep -rEn 'aria-label="[^$<"]'`, `'title="..."'`, `'placeholder="..."'`, `'alt="..."'` (con texto literal) → **0 resultados**. Todos los `aria-label` se alimentan de variables resueltas con `<spring:message var=...>` (p.ej. `profile/index.jsp` `${actionEdit}`, `catalog.jsp` `${fn:escapeXml(filterLabelMinRating)}`, `admin/users.jsp:242` `<spring:message code='admin.users.column.avatar'/>` inline). En `head.jsp:104` el toast usa `<spring:message code="confirm.close" javaScriptEscape="true"/>` dentro de JS.
- **Por qué importa:** dos findings reincidentes evitados: `lang="es"` hardcodeado (error grave, grupo 7 corrector B TP2) y `aria-label` sin i18n (finding nominal del Grupo 10 TP1).
- **Justificación:** `docs/views-and-jsp.md` (i18n — `alt`/`title`/`aria-label` requieren clave; `lang` del locale activo), `docs/anti-patterns.md` (`lang="es"` hardcodeado = error grave), `docs/correcciones-cohorte.md §2.1` (aria-label hardcodeado en inglés — nuestro TP1), `§4.1 #13` (lang hardcodeado grupo 7 B).

## PATRÓN [I-P6] — ✅ POSITIVO: pluralización vía `MessageFormat` `choice` (M-25 sigue cerrado, ICU `plural` no reaparece)

- **Severidad:** N/A (anti-regresión verificada)
- **Archivos/keys:** `catalog.count`, `catalog.days`, `reviews.count`, `admin.reports.repeated.count` — definidas con sintaxis `{0,choice,...}` en los 3 bundles (p.ej. `messages.properties:158 catalog.count={0,choice,0#{0} productos encontrados|1#1 producto encontrado|1<{0} productos encontrados}`).
- **Consumo correcto (arg único, no separado por coma):** `catalog.jsp:27` `arguments="${page.totalCount}"`, `product-card.tag:166` `arguments="${publication.ratingCount}"`, `:206` `arguments="${rentDays}"`, `reports-repeated.jsp:124,204` `arguments="${p.reportCount}"`, `detail.jsp:36` `arguments="${reviews.totalCount}"`. Todos pasan **un solo argumento** ⇒ llega como `Number` a `ChoiceFormat` (no se parte por coma → no rompe). **0 usos de `{0, plural, ...}` (ICU) en los bundles.**
- **`c:choose` existente** (`product-attribute.tag`, `rent-card.tag`, `dropdown.tag`, etc.) es para **branching de display** (qué badge/ícono mostrar), **no** para pluralización manual — verificado: ningún `c:choose`/ternario selecciona entre `x.single`/`x.many`.
- **Justificación:** `docs/views-and-jsp.md` (Pluralización — `choice`, NO ICU `plural`; arg único para preservar `Number`), `0_Plans/audits/2daEntrega/archive/` (M-25 V4 cerrado).

## PATRÓN [I-P7] — ✅ POSITIVO: `MessageSource` bien configurado (UTF-8 + `fallbackToSystemLocale=false`) y `messages_es.properties` vacío correcto

- **Severidad:** N/A (config correcta)
- **Archivos:**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:90-96`: `ReloadableResourceBundleMessageSource`, `setBasename("classpath:i18n/messages")`, `setDefaultEncoding("UTF-8")`, `setFallbackToSystemLocale(false)` (crítico: el fallback determinístico es `messages.properties`, no el locale del SO del server), `setCacheSeconds(5)`. Línea 102: `validator.setValidationMessageSource(messageSource())` ⇒ los `{key}` de validators resuelven por el mismo bundle.
  - `messages_es.properties` (11 líneas, 0 keys): solo comentario explicando que `es` hereda del default. **Correcto** según convención del equipo (declara que `es` está soportado sin duplicar keys). NO tiene 1-2 keys sueltas (eso sería anomalía) — está limpio.
- **Justificación:** `docs/views-and-jsp.md` ("`messages_es.properties` debe existir aunque esté vacío"; jerarquía `messages_es_AR → messages_es → messages`), `docs/anti-patterns.md` (faltar `messages_es.properties`). Los archivos `.properties` son UTF-8 y además usan `\u`-escapes (779 en FR) — ambas formas conviven sin conflicto bajo `setDefaultEncoding("UTF-8")`.

---

## NOTA fuera de scope I18N (referida a otra capa, no contabilizada acá)

- `head.jsp:38-39`: los `<link>` de Bootstrap CSS / bootstrap-icons desde CDN **no** llevan atributo `integrity` (SRI), mientras que el `<script>` de bootstrap.bundle.js (línea 40) **sí**. Esto es un hallazgo de **capa Seguridad / dependencias**, no I18N — se deja anotado para el agente de seguridad (H-Security), no se computa en el resumen I18N.

---

## CONCLUSIÓN

La capa I18N de Rent The Slopes está en **estado de entrega**. No hay hallazgos CRÍTICA ni ALTA. Los únicos hallazgos son **~30 keys huérfanas de severidad BAJA** (I-1 a I-5, restos de UI removida — limpieza de higiene, sin riesgo funcional) y **una observación** sobre el `<title>` brand-only de landing (I-6, no es texto traducible). Todos los puntos de alto riesgo de la cátedra (locale del destinatario en mails, `@Async` + excepciones, validators sin `{key}`, mensajes hardcodeados en `GlobalExceptionHandler`/services, `lang="es"`, pluralización con `c:choose`, paridad de bundles) están **resueltos correctamente** (patrones I-P1 a I-P7). Recomendación pre-entrega: barrido opcional de las ~30 keys huérfanas en los 3 bundles a la vez (preservando la paridad perfecta actual).
