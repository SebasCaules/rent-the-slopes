# 8. Estadísticas, imágenes, errores, i18n, seguridad, logging

> 🏠 [Índice del dossier](../DEMO_DOSSIER.md) · 📂 [Archivos referenciados](archivos-referenciados.md) · 🧩 [Parte A — Hibernate/JPA](00-hibernate-jpa.md). Citas como `Archivo.java:línea`.

## Estadísticas por producto
**Endpoints / capas:** `GET /products/{id}/stats` → `ProductStatisticsService.getStatistics` → agregaciones en `RentJpaDao`/`ProductViewJpaDao`/`ReviewJpaDao` → modelo `ProductStatistics`.

**Qué pasa en el back:**
- El service **orquesta** (no calcula): pide counts por status, revenue/mes, duración promedio, repeat renters, views/mes, rating.
- **Agregaciones en SQL, no en Java** (todas `GROUP BY`): `countByStatusForProduct`, `sumRevenueByProductPerMonth` (`GROUP BY EXTRACT`), `avgRentDurationDaysByProduct` (`AVG(block_to-block_from+1)`), `countRepeatRenters` (`COUNT` sobre subquery `GROUP BY HAVING COUNT(*)>=2`), `sumViewsByProductPerMonth`.
- **El modelo absorbe el cálculo de presentación:** `ProductStatistics` deriva en el constructor buckets de status, conversion rate, geometría del doughnut SVG, las series de 12 meses, el heatmap. `DoughnutSlice`/`MonthlyValue` son carriers puros.

**Detalle:** mezcla JPQL (`GROUP BY`) y nativo PostgreSQL (`EXTRACT`, corre OK en HSQLDB con `sql.syntax_pgs`). `getStatistics` `@Transactional(readOnly=true)`.

**P/R del profe:**
- *¿Dónde se calcula la geometría del doughnut?* En el modelo `ProductStatistics`, no en el controller ni la JSP.
- *¿Por qué `GROUP BY` y no contar en Java?* Evita materializar todos los rents/views.

## Manejo de imágenes
**Endpoints / capas:** `GET /images/{id}` → `ImageService.findViewableById` (ACL) + `detectContentType`. Escritura: `ProductImageService` + `ImageService.createImages`/`createRestrictedImage`.

**Qué pasa en el back:**
- Blobs en `images`, servidos de a uno; el agregado lleva solo `imageIds`.
- **ACL `isProtected` + `image_access`:** `findViewableById` → 404 si no existe; 403 si protegida sin grant (`hasAccess`). Único uso protegido: comprobante de pago (`createRestrictedImage(bytes, renterId, providerId)`).
- **`detectContentType` por magic bytes en el service** (PNG `89 50 4E 47`, JPEG, GIF, WebP, PDF) — fue finding de TP1 (`ImageController.detectContentType`) ya migrado al service.

**Detalle:** `/images/**` es `permitAll` a nivel URL; la decisión per-row la toma el service. `getBytes()` devuelve `bytes.clone()`.

**P/R del profe:**
- *¿Cómo controlan acceso si la URL es pública?* URL `permitAll`, pero `findViewableById` decide per-row (404/403).
- *¿Por qué detectar el MIME en runtime?* La columna guarda bytes crudos; con `nosniff` el `Content-Type` debe ser exacto.

> **Nota (hallazgo N-IMG-02 / N-01, [dictamen V7](../../audits/2daEntrega/V7/TODO_2daEntrega.md)):** que la **decisión** de ACL (tirar `ForbiddenException`) viva en el service en vez de un `@PreAuthorize`+access-handler es una desviación deliberada de `docs/security.md`. Defendible (no hay path limpio de access-handler para `/images/**`), pero el corrector podría picarlo.

## Manejo de errores
- `GlobalExceptionHandler` (`@ControllerAdvice` global) mapea excepción→status→vista: 404 (`ResourceNotFound`/`RentNotFound`/`MethodArgumentTypeMismatch`/`HttpRequestMethodNotSupported`), 400, 403 (`Forbidden`/`AccessDenied`), 409 (`Conflict`/`AlreadyReviewed`/`ReviewAlreadyReplied`/`MissingPickupSpot`), 413 (`MaxUploadSizeExceeded`), 410 (tokens inválidos), 500 (catch-all).
- **Excepciones de dominio en `service-contracts` sin `@ResponseStatus`** — `RuntimeException` planas; el mapeo HTTP vive solo en el handler (deja que services/DAOs/controllers las referencien sin depender de `spring-web`).
- 404 vs 403: recurso ajeno → 403 (no filtra existencia).

**P/R del profe:**
- *¿Por qué `@ResponseStatus` en el handler y no en la excepción?* Para que la excepción viva en `service-contracts` sin `spring-web`.
- *¿GET a un endpoint POST-only?* `HttpRequestMethodNotSupportedException` → 404.

> **Nota ([dictamen V7](../../audits/2daEntrega/V7/TODO_2daEntrega.md)):** varios handlers de conflicto declaran `@ResponseStatus(409)` pero renderizan la vista `error/400` — status↔vista incoherente (cosmético).

## i18n
- `MessageSource` (`ReloadableResourceBundleMessageSource`), basename `classpath:i18n/messages`, `setFallbackToSystemLocale(false)`, locale default `es`.
- Bundles: `messages.properties` (default español), `_en`, `_fr`, y `_es` **intencionalmente vacío** (declara `es`, hereda del default).
- **Pluralización con `choice` de `java.text.MessageFormat`, NO ICU** (`plural`/`select` tirarían `IllegalArgumentException` en runtime). Ej. `catalog.count={0,choice,0#...|1#...|1<...}`. El arg debe llegar como `Number` (un solo `arguments="${n}"`).
- **Locale del destinatario en mails** (`renter.getPreferredLanguage()`), nunca `LocaleContextHolder`.
- **`lang` dinámico en `<html>`:** `lang="${pageContext.response.locale}"`.

**P/R del profe:**
- *¿Por qué `choice` y no `plural` de ICU?* El `MessageSource` usa `java.text.MessageFormat`; ICU no está en el classpath y rompería en runtime.
- *¿Por qué `messages_es.properties` vacío?* El default ya está en español; el archivo declara el locale `es`, las claves se heredan.

## Seguridad declarativa
- `WebAuthConfig` (`@EnableWebSecurity` + `@EnableMethodSecurity(prePostEnabled=true)`) define el ACL grueso; `@PreAuthorize` + access-handlers hacen el ownership per-recurso.
- **Orden de matchers (first-match-wins):** públicos → `/admin/** → hasRole("ADMIN")` → `anyRequest().hasAnyRole("USER","ADMIN")`.
- **Ownership declarativo:** los handlers responden la **pregunta** (booleano), `@PreAuthorize` toma la **decisión** (403). **Confirmado: cero `@PreAuthorize` real en services.** Los SpEL `#id`/`#rentId` resuelven por `<parameters>true</parameters>`.
- **CSRF deshabilitado A PROPÓSITO** (`WebAuthConfig.java:148`): patrón de la cátedra (wiki `spring-security.md`), decisión del equipo, el deploy `pawserver` corre así. **No es un finding.**
- `rememberme.key` externalizada ≥32 chars; `POST /logout` lo maneja Spring; `accessDeniedPage("/error/403")`.

**Cómo defender CSRF-disabled en la demo:** "Está deshabilitado deliberadamente, siguiendo el material de la cátedra (clase 5 / `spring-security.md`), documentado en `docs/security.md` como decisión del equipo. El deploy `pawserver` corre por HTTP; si lo pidieran, se re-habilita con un token-repository y el `MultipartFilter` ya está ordenado antes de la cadena (`web.xml`) para que el token multipart se parsee a tiempo."

**P/R del profe:**
- *¿Ownership en el service?* No. La decisión es declarativa (`@PreAuthorize` + access-handler); el service responde booleano o carga el recurso (404 si no existe). Cero `@PreAuthorize` en services.
- *¿CSRF deshabilitado no es una vulnerabilidad?* Es el patrón de la cátedra y decisión documentada del equipo.

## Logging
- SLF4J (fachada) + Logback. Prod `logback.xml`; dev `logback-test.xml` (excluido del WAR).
- **Rolling files propios:** dos `RollingFileAppender` con `TimeBasedRollingPolicy` + `maxHistory=7` (`paw-2026a-10.log`, `paw-2026a-10-warnings.log`). Nunca a `catalina.out` (sin `ConsoleAppender` en prod).
- **Niveles prod WARN/INFO:** root `WARN`, `ar.edu.itba` `INFO` con `additivity="false"` (evita duplicados).
- **Sin PII:** IDs y a lo sumo email; nunca nombre/apellido/dirección/CBU/tokens. Parameterized (`{}`, no `+`).
- **`@Async` con try/catch + `ERROR`:** cada método `@Async` de `EmailServiceImpl` envuelve el cuerpo en `try { ... } catch (RuntimeException e) { LOGGER.error(...) }` — sin esto las fallas SMTP se perderían.

**P/R del profe:**
- *¿Por qué `additivity=false`?* Sin eso, cada log de `ar.edu.itba` se propaga al root y se duplica en el archivo de warnings.
- *¿Qué pasa si falla el SMTP en un `@Async`?* Se loguea `ERROR` con stack dentro del try/catch; el `@Async` se comería la excepción de otro modo.
