ESTADO: COMPLETA — 2026-06-07

# S1 — Verticales (raíz→punta por feature)

> **Sección:** S1 del `PLAN_CHEQUEO_PRE-ENTREGA.md`. Agentes `overseer` V1–V4 corridos en paralelo, MODO READ-ONLY + CIEGO (sin leer LEDGER ni otros findings).
> **Escritor único de este archivo:** orquestador de S1. NO se tocó `LEDGER.md` ni otros `findings/*`.
> **Formato de fila:** `Sev | archivo:línea | hallazgo | fuente (doc/wiki §) | fix concreto | confianza`.
> **Sev:** `conceptual-grave` · `grave` · `medio` · `bajo` · `falso-positivo`. Reincidencia TP1→TP2 sube un nivel.

---

## Resumen de la sección

| Agente | Scope | conceptual-grave | grave | medio | bajo | falso-pos | Re-confirma ESTADO |
|--------|-------|:---:|:---:|:---:|:---:|:---:|:---:|
| V1 | auth + users + account-lifecycle | 0 | 0 | 2 | 3 | 2 | — |
| V2 | products + images + prices | 0 | 1* | 4 | 4 | 1 | A-PMG-01, B-I-STATS-01, B-L-STATS-01/02 |
| V3 | rents + reviews | 0 | 0 | 2 | 4 | 1 | — |
| V4 | locations + moderation + admin | 0 | 0 | 5 | 3 | 2 | M-MOD-10, M-V-DATE-01 |

\* El único `grave` de V2 (IDOR replicateProduct) **es** A-PMG-01 ya ABIERTO en `ESTADO.md` — re-confirmación, no nuevo. El `grave` de V4 (CSRF disabled) se **resolvió como falso-positivo** (decisión del usuario 2026-06-07: es el patrón cátedra de clase 5) — ver §"Cruces entre ángulos".

**Conteo de hallazgos NUEVOS (no en ESTADO.md):** 0 conceptual-grave · 0 grave · ~11 medios · ~13 bajos · 6 falsos-positivos (CSRF resuelto como falso-positivo).
**Veredicto general:** las cuatro verticales están sólidas en lo conceptual-grave (cero lógica de dominio nueva en controllers, ownership declarativo correcto, sin `Mockito.verify`/`spy`, sin XSS crudo nuevo, tokens single-use OK). Lo pendiente son medios/bajos: i18n hardcodeado puntual, validators acoplados al form (reincidente TP1), clamps de paginación faltantes, idempotencia de `adminForce*`, y la decisión sobre CSRF.

---

## V1 — auth + users + account-lifecycle

| Sev | archivo:línea | hallazgo | fuente | fix concreto | conf |
|-----|---------------|----------|--------|--------------|------|
| medio | `services/.../UserServiceImpl.java:227-240` | `getMissingPublishPrerequisites` sin `@Transactional(readOnly=true)` (read method) | docs/architecture.md §Transaction management; docs/anti-patterns.md (`readOnly` faltante) | Agregar `@Transactional(readOnly = true)` al método | alta |
| medio | `webapp/.../controller/CurrentUserAdvice.java:56-58` | `navbarCounters` compone regla de dominio ("provider tiene acción pendiente") con OR de 2 servicios en el `@ControllerAdvice` | docs/domain-and-layering.md §Controllers; correcciones-cohorte.md §3.1 #1 (lógica en controllers, reincidente TP1) | Exponer `boolean hasProviderPendingSignal(Long)` en un servicio; el advice queda passthrough | media |
| bajo | `webapp/.../controller/PasswordResetController.java:43` | `LOGGER.debug(... email=...)` filtra el email submitted, contradice la anti-enumeración de `PasswordResetServiceImpl.requestReset:50` (en prod WARN/INFO no se materializa) | docs/logging.md §PII + anti-enumeración del service | Bajar a `trace`/eliminar; loguear solo `userId` resuelto | alta |
| bajo | `webapp/.../controller/VerifyEmailController.java:71` | `LOGGER.debug(... email=...)` mismo patrón que arriba | docs/logging.md §PII; nota anti-enumeración `EmailVerificationServiceImpl:99,104` | Idem fix anterior | alta |
| bajo | `models/.../Image.java:20-22` | `Image.bytes` no es `@Basic(fetch=LAZY)`; `User.profilePicture` `@OneToOne(LAZY)` opcional suele degradar a EAGER sin bytecode enhancement → navbar autenticado podría materializar bytes del avatar | correcciones-cohorte.md §4.1 #3 (EAGER cascada); plan `persistence/plan_image-bytes-lazy.md`; wiki hibernate-jpa.md | `@Basic(fetch=LAZY)` + bytecode enhancement, o sacar `bytes` de la entidad. **Verificar con SQL logs primero** | media |
| falso-positivo | `webapp/.../config/WebAuthConfig.java:142` | `.csrf(...disable())` — V1 lo descarta: `wiki/concepts/spring-security.md:102` muestra exactamente ese patrón cátedra | wiki/concepts/spring-security.md (clase 5) | N/A (pero ver disputa con V4) | alta |
| falso-positivo | `webapp/.../views/auth/verify-email-sent.jsp:44` | hidden `${_csrf.parameterName}` con CSRF disabled renderea `name=""` (input fantasma, no rompe) | WebAuthConfig.java:142 | Limpieza cosmética opcional | alta |

**V1 verificó limpio:** controllers sin lógica de negocio; ownership declarativo (`@PreAuthorize` en Favorites/Profile); tokens single-use con expiración + R3 (disabled no recibe reset/resend) + R5 (admin invite stub-aware); mails con locale del destinatario; validators desacoplados via interfaces (`EmailAndPasswordHolder`/`NewPasswordsMatching`, fix de reincidencia TP1); DAOs modelo 1+1 + LIKE escapado; JSPs con `<c:out>`/`<c:url>`/`<spring:message>`, `lang` dinámico, `aria-label` i18n; sin `Mockito.verify`/`spy`, sin `SecurityContextHolder` fuera de `webapp.auth`/`CurrentUserAdvice`, sin `Optional` campo/param, sin `@PreAuthorize` en services.

---

## V2 — products + images + prices

| Sev | archivo:línea | hallazgo | fuente | fix concreto | conf |
|-----|---------------|----------|--------|--------------|------|
| grave (re-conf) | `services/.../ProductServiceImpl.java:1027` | **IDOR en `replicateProduct`** (= A-PMG-01 ya ABIERTO): `imageService.copyImages(sourceImageIds)` acepta IDs arbitrarios del form sin validar pertenencia al producto fuente | correcciones-cohorte.md §IDOR/ownership; **A-PMG-01 ESTADO.md** | Antes de `copyImages`, cargar `imageIds` via `productImagesDao.findImageIdsByProduct(sourceProductId)` y filtrar intersección (descartar IDs externos) | alta |
| medio | `webapp/.../views/statistics/product.jsp:239,253,288,304,325` | (re-conf B-I-STATS-01) `fn:substring(mv.month.month,0,3)` hardcodea abreviaciones de mes en inglés, no respeta locale | docs/views-and-jsp.md §i18n; **B-I-STATS-01 ESTADO.md** | Claves `month.abbrev.{1..12}` + `<spring:message>` | alta |
| medio | `webapp/.../validation/validators/ProductSizeForCategoryValidator.java:17` | Validator acoplado a `PublishProductForm` concreto (reincidente TP1 §3.1 G14) → penalización doble | docs/forms-and-validation.md §"Decoupling validators"; correcciones-cohorte.md §3.2 | Extraer contrato `HasCategoryAndSize{getCategory();getSize();}` y validar contra la interfaz | media |
| medio | `webapp/.../validation/validators/NoOverlappingSpecialPricesValidator.java:12` (+ `NoSpecialMatchingDefaultValidator:10`, `RequiredNewImagesValidator:11`) | Mismos validators de precios/imágenes hardcodean `PublishProductForm` | docs/forms-and-validation.md §"Decoupling validators"; correcciones-cohorte.md §3.2 | Extraer interfaces (`HasSpecialPriceList`, etc.) y validar contra ellas | media |
| medio | `persistence/.../RentJpaDao.java:440-453` | (re-conf B-L-STATS-01) `avgRentDurationDaysByProduct` trae todos los Rent al heap y promedia con stream en Java | correcciones-cohorte.md §4.1 #5; **B-L-STATS-01 ESTADO.md** | Reemplazar por `AVG(...)` en JPQL/native portable | alta |
| medio | `persistence/.../RentJpaDao.java:490-499` | (re-conf B-L-STATS-02) `countRepeatRenters` materializa `getResultList().size()` en vez de `COUNT` | correcciones-cohorte.md §4.1 #5; **B-L-STATS-02 ESTADO.md** | `SELECT COUNT(...)` con subquery `GROUP BY ... HAVING COUNT>=2` | media |
| bajo | `webapp/.../views/products/detail.jsp:12` | `metaDescription` usa `${product.title}`/`${product.description}` cuando el atributo del modelo es `publication` → meta vacía " — " (bug SEO, no XSS) | (sin doc específica) | Reemplazar por `${publication.title}`/`${publication.description}` | alta |
| bajo | `webapp/.../form/PublishProductForm.java:215` (+ `ReviewForm.java:61`) | Mensaje hardcodeado español sin tilde en `ImageProcessingException` (no llega a UI, cae a 500) | docs/views-and-jsp.md §absolutas #4; correcciones-cohorte.md §3.1 (i18n) | Mover el texto a `LOGGER.error` o a una key i18n | media |
| bajo | `persistence/.../ProductViewJpaDao.java:62-68` | `recordView` TOCTOU: `findByUserAndProduct`+`save` no atómico, colisión bajo concurrencia (absorbida por catch genérico ruidoso) | correcciones-cohorte.md §4.1 #2 (patrón relacionado) | UPSERT `ON CONFLICT(user_id,product_id) DO UPDATE`, o atrapar `DataIntegrityViolationException` específico | media |
| bajo | `persistence-contracts/.../ImageDao.java:10-11` | `final` en parámetros de método de interfaz (ruido, inconsistente con `ProductImageDao`) | docs/guidelines.md §Code Style; **B-07 ESTADO.md** | Quitar `final` de los params de interfaz | alta |
| falso-positivo | `services/.../ProductImageServiceImpl.java:54` (`syncImages`) | Sospecha de IDOR descartada: `syncImages` carga `current` y solo retiene la intersección; `removeFromProduct`/`setOrder` filtran por `product_id` en SQL | n/a | Sin acción | alta |

**V2 verificó limpio:** precio efectivo única fuente de verdad en service (`Price.EFFECTIVE_ORDER`+`selectEffectivePrice`); LIKE escapa `%`/`_`/`\`; catálogo filtra `provider.enabled` (C-01 cerrado); paginaciones de catálogo con modelo 1+1 `JOIN FETCH`; imágenes id-only no materializan BLOBs; `copyImages` copia BLOBs en BD sin heap; validación de criteria GET con clamp (no 500); XSS en detail/catalog/product-card escapado; `@PreAuthorize` en controllers (no services); enums con `.name()`/`messageCode`/`slug` correctos.

---

## V3 — rents + reviews

| Sev | archivo:línea | hallazgo | fuente | fix concreto | conf |
|-----|---------------|----------|--------|--------------|------|
| medio | `services/.../RentServiceImpl.java:498` | `getRenterDashboardRents`/`getProviderDashboardRents` solo clampean `page<1`, no `page>totalPages` → `?page=999` devuelve Page vacío con `pageNumber=999` | docs/pagination-and-search.md (clamp a 1/totalPages); anti-patterns §pagination | Clamp `page=min(page,max(totalPages,1))` (espejo del fix M-05 de History/Catalog) | alta |
| medio | `webapp/.../form/ReviewForm.java:61` | (coincide con V2) Mensaje hardcodeado español sin tilde en `ImageProcessingException`, sin handler dedicado → 500 | docs/views-and-jsp.md §textos; anti-patterns §i18n | Key i18n o solo logger; mismo fix que `PublishProductForm:215` | alta |
| bajo | `webapp/.../controller/RentRequestController.java:138` | `respond()` setea flash `responseError` y redirige, pero `manage.jsp` no consume `responseError` → error de validación silenciado | docs/forms-and-validation.md §controller rules #2 | Renderizar `responseError` en `manage.jsp` o devolver la vista con `BindingResult` | media |
| bajo | `webapp/.../controller/RentRequestControllerAdvice.java:21` | `handleInvalidRentState` redirige siempre a `/dashboard/my-rents` (renter), aunque el actor sea provider (debería ir a `my-products-rents`) | anti-patterns (rol semántico) | Discriminar destino por rol o re-render del manage | media |
| bajo | `persistence/.../RentJpaDao.java:171,206,299,329` | `getRentsAsRenter/Provider` arman nativeQuery con concatenación condicional (`+ " AND r.status IN :statuses"`) — hoy seguro (solo AND), pero es el patrón que llevó al finding §4.1 #7 en otros grupos | correcciones-cohorte.md §4.1 #7; architecture.md §Persistence | Una query con `(:statuses IS NULL OR r.status IN :statuses)` o builder centralizado (hay duplicación entre los 2 métodos) | media |
| bajo | `persistence/.../RentJpaDao.java:343` | `transition()` hace read + UPDATE + read extra (`findById` final) → round-trip evitable | docs/guidelines.md §Data Access | Devolver la entidad ya managed/mutada en sesión o `em.refresh()` | media |
| falso-positivo | `webapp/.../tags/review-card.tag:13` | `<spring:message arguments="${review.reviewer.name}">` parecía XSS, pero el resultado se renderea dentro de `fn:escapeXml(rcPhotoAlt)` (líneas 58,62) | docs/views-and-jsp.md §XSS | Sin acción | alta |

**V3 verificó limpio:** máquina de estados blindada por `transition()` con assertion del estado esperado; **idempotencia del cron probada** (`testSendUpcomingRentRemindersIsIdempotentAcrossRuns`, mark-before-async); lock pesimista en `createRent` + re-check `hasConflictingRent` en la tx (M-06); `@Async` toca solo campos simples del User materializado (sin lazy traversal); DAOs modelo 1+1, `findByProductId` con `LEFT JOIN FETCH images`, `addReply` con UPDATE condicional `WHERE reply IS NULL`; ownership 100% declarativo (`@PreAuthorize`+`RentAccessHandler`); JSPs con `<c:out>`/`fn:escapeXml` (incl. `data-*`); tests: 92 `@Test` en RentService, 20 en ReviewService, 0 `verify`/`spy`/`AtomicReference`, happy+unhappy cubiertos.

---

## V4 — locations + moderation + admin

| Sev | archivo:línea | hallazgo | fuente | fix concreto | conf |
|-----|---------------|----------|--------|--------------|------|
| falso-positivo | `webapp/.../config/WebAuthConfig.java:142` | **CSRF disabled global** — RESUELTO falso-positivo: es el patrón cátedra de clase 5; V4 lo había marcado grave pero el equipo ya estableció la política | wiki/concepts/spring-security.md:102 + wiki/sources/clase-5-spring-security-logging.md:107 (`.csrf().disable()`); decisión del usuario 2026-06-07 | N/A — sin acción | alta |
| medio | `webapp/.../controller/AdminController.java:373` | `adminStartReview` recibe `productId` por `@RequestParam` sin verificar `== report.product.id` → admin puede iniciar review sobre producto ajeno al reporte (rompe integridad de auditoría) | docs/domain-and-layering.md §Controllers; guidelines.md §Domain identity | Derivar `productId` del `report` cargado; eliminar el `@RequestParam("productId")` | alta |
| medio | `services/.../ProductServiceImpl.java:539-553,557-571` | `adminForcePause`/`adminForceResume` sin guard idempotente: doble-POST re-loggea y reenvía email; `adminForcePause` no rechaza `DELETED`/`UNDER_REVIEW` (pisa snapshot) | correcciones-cohorte.md §4.1 #9; audit admin-panel ("adminForce* sin guard") | Early-return si `status==target` + rechazar terminales con `ConflictException` (como `adminStartReview`) | alta |
| medio | `webapp/.../controller/AdminController.java:161-164` | `deactivateUser` con errores de binding redirige a `/admin/users` perdiendo el `BindingResult` (solo toast genérico, sin field-errors) | docs/forms-and-validation.md §controller rules ("no redirect en validation error") | Re-render de `admin/users` con el `BindingResult` (como `resolveReport`/`bulkResolve`) | media |
| medio | `services/.../UserServiceImpl.java:405,410` | `demoteFromAdmin` lanza `ForbiddenException` (403) para "self-demote"/"last admin" — son reglas de **estado**, no autorización; deberían ser 409 | docs/security.md (decisión ownership en service); architecture.md (ConflictException→409) | Reemplazar por `ConflictException`; 403 queda para `@PreAuthorize` | media |
| medio | `webapp/.../views/admin/users.jsp:270-271` (+ 315,360,375) | `<spring:message arguments="${u.email}" var=...>` no escapa HTML y se renderea en `alt`/`title`/`aria-label` SIN `<c:out>` (defense-in-depth XSS) | docs/views-and-jsp.md §XSS (aplica a `alt`/`title`) | `<c:out value="${userAvatarAlt}"/>` en el atributo, o key sin interpolar input | media |
| bajo | `webapp/.../controller/AdminLocationController.java:43,49,66,75` (+ `MyListingsReportsController:53,66,74`, `MyListingsProductReportsController:51`) | `@RequestMapping(method=POST)` en vez de `@PostMapping` (declara method, pero rompe la convención ya migrada del resto) | correcciones-cohorte.md §2.1 (ErrorController a `@GetMapping`) | Reemplazar por `@GetMapping`/`@PostMapping` | alta |
| bajo | `services/.../ReportServiceImpl.java:506-509` | `findReportsAwaitingProviderResponse` solo clamp `page<1`, no `page>totalPages` (mismo patrón que V3) | docs/pagination-and-search.md; M-05 ya cerrado en otros | Clamp en el controller `MyListingsReportsController.listAwaiting` (+ `listReports`/`listProducts`/`listActions`/`listUsers`) | media |
| bajo | `services/.../LocationServiceImpl.java:44-46` | `requestLocation` valida `userService.exists(requesterId)` aunque el caller es siempre `loggedUser.getId()` (query extra innecesaria) | docs/guidelines.md §Data Access | Remover el check (el DAO ya usa `em.getReference`) | media |
| falso-positivo | `services/.../ReportServiceImpl.java:247,257,325,438,443,479,482,485,536,580` | `ConflictException("Report ... is not pending")` mensajes hardcodeados en inglés, pero NO se renderean al usuario (handler rinde `error/409.jsp` i18n; el msg va solo a logs) | correcciones-cohorte.md §4.1 #12 | Sin acción (mensajes técnicos para logs) | alta |

**V4 verificó limpio:** `@PreAuthorize` ausente en services (solo comentarios); `GlobalExceptionHandler` sin mensajes user-facing hardcodeados (logs + view names); `approve`/`reject` Location usan `findByIdWithRequester` (JOIN FETCH) y tiran `ConflictException` (409) si no está PENDING; `WebAuthConfig` orden de matchers `/admin/**` antes de `anyRequest()` correcto.

---

## Cruces entre ángulos (señales para S-FINAL)

> Estos cruces los formaliza S-FINAL al consolidar S1–S4; se anotan acá porque emergen dentro de la propia S1.

1. **✅ RESUELTO — CSRF disabled `WebAuthConfig.java:142`.** Divergencia V1 (falso-positivo) vs V4 (grave) **cerrada como FALSO-POSITIVO** por decisión del usuario (2026-06-07): es el patrón cátedra, mostrado en `wiki/concepts/spring-security.md:102` y `wiki/sources/clase-5-spring-security-logging.md:107` (`.csrf().disable()`). Nota: el `docs/` del repo NO menciona CSRF (grep vacío), así que la cita de `admin-panel-and-deactivation-audit.md` A-SEC1 a `docs/correcciones-cohorte.md §3.1` es **inexacta** (ese texto no existe). S-FINAL: tratar como falso-positivo, **no reabrir**.

2. **COINCIDE — mensaje hardcodeado español de procesamiento de imágenes.** V2 (`PublishProductForm.java:215`) y V3 (`ReviewForm.java:61`) reportan el mismo string duplicado. Fix único compartido. Confianza alta.

3. **COINCIDE — clamp de paginación `page>totalPages` faltante.** V3 (`RentServiceImpl` dashboards) y V4 (`ReportServiceImpl` awaiting + listados admin) reportan el mismo patrón. Mismo fix conceptual (M-05 ya aplicado en History/Catalog). Confianza alta.

4. **PATRÓN — `<spring:message arguments="${userData}">` sin escape posterior.** V4 lo marca real en `admin/users.jsp`; V3 lo marca falso-positivo en `review-card.tag` (porque ahí sí hay `fn:escapeXml` después); V1 lo roza en `verify-email-sent.jsp`. Conviene un barrido C1/C3 (S3) de **todos** los `arguments=` que terminen en atributo HTML sin `<c:out>`/`fn:escapeXml`.

5. **PATRÓN — validators acoplados al form concreto.** V2 lo reporta para 4 validators de products/prices (reincidente TP1). S2-H? / S3 podrían confirmar si quedan más en auth (V1 reportó que los de auth YA están desacoplados — bien).

---

## Re-confirmaciones de ítems ya en ESTADO.md (no son nuevos)

| ID ESTADO | Re-confirmado por | archivo:línea | Estado |
|-----------|-------------------|---------------|--------|
| A-PMG-01 (IDOR replicateProduct) | V2 | `ProductServiceImpl.java:1027` | sigue ABIERTO |
| B-I-STATS-01 (month abbrev EN) | V2 | `statistics/product.jsp:239,253,288,304,325` | sigue ABIERTO |
| B-L-STATS-01 (avgRentDuration heap) | V2 | `RentJpaDao.java:440-453` | sigue ABIERTO |
| B-L-STATS-02 (countRepeatRenters .size) | V2 | `RentJpaDao.java:490-499` | sigue ABIERTO |
| M-MOD-10 (LocationJpaDao.findByStatus N+1) | V4 | `LocationJpaDao.java:65-69` | sigue ABIERTO (no re-reportado en tabla) |
| M-V-DATE-01 (report-detail fn:substring) | V4 | `report-detail.jsp:422,440` | sigue ABIERTO (no re-reportado en tabla) |
| B-07 (`final` en interfaces DAO) | V2 | `ImageDao.java:10-11` | sigue ABIERTO |

---

ESTADO: COMPLETA — 2026-06-07
