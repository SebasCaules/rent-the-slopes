# LEDGER — Registro consolidado de hallazgos del chequeo pre-entrega TP2

> **Consolidación S-FINAL · Paso 1 — 2026-06-07.** Escrito por el orquestador de S-FINAL leyendo `findings/S1..S4` + `ESTADO.md`.
> Formato y reglas: ver `CHARTER.md`. Estados: `ABIERTO` · `FALSO-POSITIVO` · `EN-FIX` · `ARREGLADO` · `RE-VERIFICADO-OK` · `REABIERTO`.
> Severidad calibrada a cátedra. Reincidencia TP1→TP2 sube un nivel.

---

## 0. Nota de consolidación

- **La lista de "9 bajos" del plan (Paso 2) está DESACTUALIZADA.** V5 ya cerró como STALE: B-02, B-03, B-05, B-10, B-11, B-12. Los bajos realmente ABIERTOS en `ESTADO.md` son: **B-06, B-07, B-I-STATS-01, B-T-STATS-01, B-STATS-01, B-L-STATS-01, B-L-STATS-02**. No se re-tocan los cerrados.
- **Cruce de 3 ángulos (S1 vertical / S2 horizontal / S3+S4 focalizado):** las coincidencias entre ángulos ciegos suben confianza; las divergencias se resolvieron en consolidación (ver §3).
- **Re-verificación física del orquestador:** F-01 (plugins, grep de 5 poms), F-02 (IDOR, ya en ESTADO), cluster i18n (F-12/13/14, grep es/en/fr), y 3 medios de código (F-13 `@Transactional`, F-08 `productId` @RequestParam, F-07 clamp) confirmados leyendo el archivo. El resto pasó por refutación de los agentes ciegos + coincidencias.
- **CSRF**: FALSO-POSITIVO definitivo (docs/security.md §"CSRF — disabled on purpose"). No se registra como ABIERTO.

---

## 1. Fix-list canónica (solo ABIERTO, ordenada por severidad)

### 🔴 GRAVE (2)

| ID | archivo:línea | Hallazgo | Fix | Fuente | Orig |
|----|---------------|----------|-----|--------|------|
| F-01 | `services/.../ProductServiceImpl.java` (replicateProduct ~1027) | **IDOR** (=A-PMG-01, ESTADO §1 ALTO): `copyImages(sourceImageIds)` acepta imageIds del form sin validar pertenencia al producto fuente; `@PreAuthorize` solo guarda el producto | Cargar `productImagesDao.findImageIdsByProduct(sourceProductId)` y usar la intersección; descartar IDs externos | correcciones-cohorte.md §IDOR | ESTADO §1 + S1-V2 + S3-C2 |
| F-02 | `models/pom.xml:48-90`, `persistence-contracts/pom.xml:26-68`, `persistence/pom.xml:93-135`, `service-contracts/pom.xml:26-68`, `services/pom.xml:112-154` | **Versiones de plugin hardcodeadas en 5 poms hijos** (solo `webapp` migrado); reincidente TP1 (commons-fileupload §2.1). Padre NO gobierna `maven-jar/site/project-info-reports` | 1º agregar esos 3 al `<pluginManagement>` del padre (versión por `<properties>`); 2º borrar el bloque de los 5 hijos | setup.md §Dependency Management; anti-patterns §"Versiones en poms hijos"; correcciones-cohorte.md §2.1 | S2-H2 (verif. orquestador) |

### 🟠 MEDIO (19)

| ID | archivo:línea | Hallazgo | Fix | Orig |
|----|---------------|----------|-----|------|
| F-03 | `i18n/messages_en.properties` | 4 keys `error.409.*` ausentes en EN → 409 en español para EN (verif: 4 default / 0 EN / 4 FR) | Agregar las 4 a EN | S3-C3 |
| F-04 | `i18n/messages_en.properties` + `messages_fr.properties` | `footer.destinations.title` + `footer.links.title` ausentes en EN **y** FR (footer en todas las páginas) | Agregar a EN y FR | S3-C3 |
| F-05 | `i18n/messages_fr.properties` | `admin.users.action.resetPassword.self.aria` ausente en FR | Agregar a FR | S3-C3 |
| F-06 | `persistence/.../ProductJpaDao.java:358-359` | `findByCriteria`: count joinea `prices` (multi-row) vs ids con `EFFECTIVE_PRICE_JOIN` (1 fila) → con filtro currency `COUNT(*)` sobre-cuenta → metadata/clamp mal | `COUNT(DISTINCT p.id)` o reusar `EFFECTIVE_PRICE_JOIN` | S2-H1 |
| F-07 | `persistence/.../ProductImagesJpaDao.java:30-49` | `addImages`: race entre `MAX(position)` e INSERT, sin `UNIQUE(product_id,position)` ni lock | `INSERT ... SELECT MAX+row_number()` en 1 SQL, o lock pesimista | S2-H1 |
| F-08 | `services/.../RentServiceImpl.java:498,506` (+ controller) | Dashboards clampean solo `page>=1`, no `page>totalPages` (`?page=999` → Page vacío). Idem `ReportServiceImpl:506-509` + listados admin | Clamp `page=min(page,max(totalPages,1))` en el controller (patrón M-05 de History/Catalog) | S1-V3, S1-V4 |
| F-09 | `webapp/.../controller/AdminController.java:369-373` | `startReview` toma `productId` por `@RequestParam` sin validar `== report.product.id` (verif: `@RequestParam("productId")` línea 370) → review sobre producto ajeno al reporte | Derivar `productId` del `report` cargado en el service; quitar el `@RequestParam` | S1-V4 |
| F-10 | `services/.../ProductServiceImpl.java:539-571` | `adminForcePause`/`adminForceResume` sin guard idempotente (doble-POST re-loggea + reenvía email); `adminForcePause` no rechaza `DELETED`/`UNDER_REVIEW` | Early-return si `status==target` + rechazar terminales con `ConflictException` | S1-V4 |
| F-11 | `webapp/.../controller/AdminController.java:161-164` | `deactivateUser` con binding error redirige a `/admin/users` perdiendo `BindingResult` | Re-render de `admin/users` con `BindingResult` (como `resolveReport`) | S1-V4 |
| F-12 | `services/.../PickupSpotServiceImpl.java:80-88` | `requireOwnedBy` tira `ForbiddenException` como gate primaria (decisión de ownership en service; reincidente B11) | Path-integrity: cargar spot y tirar `ResourceNotFoundException` si es ajeno (como `BlockServiceImpl.deleteManualBlock`) | S3-C2 |
| F-13 | `webapp/.../controller/CurrentUserAdvice.java:56-58` | `navbarCounters` compone regla de dominio (OR de 2 servicios) en el advice | Exponer `boolean hasProviderPendingSignal(Long)` en un servicio; advice passthrough | S1-V1 |
| F-14 | `services/.../UserServiceImpl.java:227-240` | `getMissingPublishPrerequisites` sin `@Transactional(readOnly=true)` (verif: solo `@Override` línea 227) | Agregar la anotación | S1-V1 |
| F-15 | `webapp/.../validation/validators/ProductSizeForCategoryValidator.java:17` (+ NoOverlappingSpecialPrices:12, NoSpecialMatchingDefault:10, RequiredNewImages:11) | 4 validators acoplados a `PublishProductForm` concreto (reincidente §3.2 G14) | Extraer contratos (`HasCategoryAndSize`, `HasSpecialPriceList`, ...) y validar contra interfaz | S1-V2 |
| F-16 | `persistence/src/test/.../ProductJpaDaoTest.java:215` | `testCreateProduct...` sin `em.flush()` antes del assert (regresión de B-10) | `em.flush()` entre Exercise y Assert | S2-H3 |
| F-17 | `services/src/test/.../BlockServiceImplTest.java:51,70,83,102` · `PriceServiceImplTest.java:38` · `ReviewServiceImplTest.java:303,315` | Tests **pasamanos** a borrar (=M-T-PAUSE-01 parcial) | Borrar los 7 tests passthrough | S2-H3 + ESTADO M-T-PAUSE-01 |
| F-18 | `services/src/test/.../BlockServiceImplTest.java` + `AdminActionServiceImplTest.java` + `persistence/.../BlockJpaDaoTest.java` + `ImageJpaDaoTest.java` | **Cobertura ausente** de métodos con lógica: BlockService manual-block happy/unhappy (=M-PAUSE-06/M-T-PAUSE-01), AdminAction `findReportTimeline`+clamp, BlockJpaDao `findManualByProduct`/`deleteBlock` (=T-PAUSE-03), ImageJpaDao 6 writes | Sumar happy + `assertThrows` + asserts de BD con `em.flush()` | S2-H3 + ESTADO |
| F-19 | `persistence/.../LocationJpaDao.java:65-69` | (=M-MOD-10) `findByStatus` sin `JOIN FETCH requester` → N+1 en admin panel | `LEFT JOIN FETCH l.requester` | ESTADO + S1-V4 + S2-H1 |
| F-20 | `webapp/.../views/admin/report-detail.jsp:422,440` | (=M-V-DATE-01) 2 `fn:substring` de fecha restantes | Migrar a `pawfn:fmtDateTime` | ESTADO |
| F-21 | `services/.../BlockServiceImpl.java:72-80` | (=M-PAUSE-06) `createManualBlock` sin detección de solapamiento con reservas/otros bloques | Validar overlap (`hasConflictingRent` + bloques manuales) antes de crear | ESTADO |

### 🟡 BAJO (abiertos)

| ID | archivo:línea | Hallazgo | Fix | Orig |
|----|---------------|----------|-----|------|
| F-22 | `webapp/.../views/products/detail.jsp:12` | `metaDescription` usa `${product.X}` cuando el modelo es `publication` → meta vacía | `${publication.title}`/`${publication.description}` | S1-V2 |
| F-23 | `webapp/.../form/PublishProductForm.java:215` + `ReviewForm.java:61` | Mensaje hardcodeado español sin tilde en `ImageProcessingException` | Mover a logger o key i18n | S1-V2, S1-V3 |
| F-24 | `persistence/.../ProductViewJpaDao.java:62-68` | `recordView` TOCTOU (find+save no atómico) | UPSERT `ON CONFLICT` o catch `DataIntegrityViolationException` | S1-V2 |
| F-25 | `webapp/.../controller/PasswordResetController.java:43` + `VerifyEmailController.java:71` | `LOGGER.debug(...email...)` filtra email (contra anti-enumeración; prod WARN/INFO mitiga) | Bajar a `trace`/eliminar; loguear solo `userId` | S1-V1 |
| F-26 | `models/.../Image.java:20-22` | `Image.bytes` no `@Basic(LAZY)`; `@OneToOne(LAZY)` opcional degrada a EAGER → navbar carga avatar bytes | `@Basic(LAZY)`+bytecode enhancement, o sacar bytes (verificar con SQL logs) | S1-V1 |
| F-27 | `webapp/.../controller/RentRequestController.java:138` | flash `responseError` no consumido en `manage.jsp` | Renderizar el error o devolver vista con `BindingResult` | S1-V3 |
| F-28 | `webapp/.../controller/RentRequestControllerAdvice.java:21` | `handleInvalidRentState` redirige siempre a `/dashboard/my-rents` (mal para provider) | Discriminar destino por rol | S1-V3 |
| F-29 | `persistence/.../RentJpaDao.java:171,206,299,329,343` | nativeQuery con concatenación condicional + `transition()` con `findById` extra | `(:statuses IS NULL OR ...)` + devolver entidad managed | S1-V3 |
| F-30 | `webapp/.../controller/AdminLocationController.java:43,49,66,75` (+ MyListingsReports/ProductReports) | `@RequestMapping(method=POST)` en vez de `@PostMapping` (rompe convención) | Migrar a `@PostMapping` | S1-V4 |
| F-31 | `services/.../LocationServiceImpl.java:44-46` | `requestLocation` valida `exists(requesterId)` innecesario (caller siempre logueado) | Remover el check | S1-V4 |
| F-32 | `persistence/.../ImageJpaDao.java:38-43` | `copyImages` secuencial → 2N round-trips (tradeoff cross-DB documentado) | Opcional: `INSERT ... SELECT ... RETURNING` en PostgreSQL | S2-H1 |
| F-33 | `webapp/src/main/resources/logback.xml:8-12,43` | `console-appender` en logger `ar.edu.itba` en PROD → `catalina.out` | Quitar el appender-ref del logger en `logback.xml` (dejar rolling file) | S2-H2 |
| F-34 | `persistence/src/test/.../ProductJpaDaoTest.java:665,672-673,1635-1636,1651` | `pageSize=50` hardcoded + asserts `size()+contains()` (no lista exacta) | Hoist constante + `assertEquals(List.of(...), ids)` | S2-H3 |
| F-35 | `i18n/messages.properties:31` | `validation.reviewForm.reviewImages` key parent path muerto, falta en EN/FR | Eliminar la key (subkeys cubren) | S3-C3 |
| F-36 | `webapp/.../views/admin/users.jsp:263-264,308,316-317` | `<spring:message arguments="${u.email}">` en `alt`/`title`/`aria-label` sin escape (mitigado por `@Email` → defense-in-depth; **bajado de medio V4**) | `fn:escapeXml(${userAvatarAlt})` | S1-V4↓S3-C1 |
| F-37 | `services/.../UserServiceImpl.java:405,410` | `demoteFromAdmin` tira `ForbiddenException` (403) para reglas de estado (debería `ConflictException` 409); **NO es ownership** (C2). Bajado de medio V4 a semántica | Reemplazar por `ConflictException` | S1-V4↓S3-C2 |
| F-38 | `webapp/.../controller/AccountReactivateController.java:54-72` | `selfReactivate` TOCTOU: `ResourceNotFoundException`(404) si user borrado mid-flow rompe anti-enum | Catchear `ResourceNotFoundException` y bindear error genérico de credenciales | S4-C4a |
| F-39 | `webapp/src/main/resources/` (ausente) | **(COINCIDE C4a+C4b)** Falta `application.example.properties` con keys requeridas | Crear template (keys placeholder) + whitelist en `.gitignore` | S4 |
| F-40 | `webapp/.../validation/validators/ProductImagesValidator.java:42-50` + `ReviewImagesValidator.java:42-50` | Validación de tipo confía en `getContentType()` client, no magic bytes (mitigado al servir por `detectContentType`+`nosniff`) | Reusar `imageService.detectContentType(bytes)` en el validator | S4-C4b |
| F-41 | `webapp/.../controller/FavoritesController.java:45,56` | (=B-06) `@PathVariable` sin nombre explícito | `@PathVariable("id")` | ESTADO B-06 |
| F-42 | `persistence-contracts/.../dto/TotalPriceSummary.java` + `ImageDao.java:10-12` | (=B-07) dead code `TotalPriceSummary` + `final` inconsistente en params de interfaz | Borrar DTO muerto + quitar `final` de params de interfaz | ESTADO B-07 + S2-H1 |
| F-43 | `webapp/.../views/statistics/product.jsp:239,253,288,304,325` | (=B-I-STATS-01) `fn:substring(month,0,3)` abreviación EN hardcoded | 12 keys `month.abbrev.{1..12}` + `mv.month.monthValue` | ESTADO + S1-V2 + S3-C3 |
| F-44 | `persistence/src/test/.../ProductViewJpaDaoTest.java:330-331` | (=B-T-STATS-01) `findByUser` llamado 2 veces en el mismo Exercise | Dividir en 2 tests | ESTADO B-T-STATS-01 |
| F-45 | `webapp/.../controller/HistoryController.java:37-40` | (=B-STATS-01) doble query cuando `page>totalPages` | Paginar una vez con el número clampeado | ESTADO B-STATS-01 |
| F-46 | `persistence/.../RentJpaDao.java:440-454` | (=B-L-STATS-01) `avgRentDurationDaysByProduct` AVG en Java | `AVG(...)` en JPQL/HQL | ESTADO + S1-V2 + S2-H1 |
| F-47 | `persistence/.../RentJpaDao.java:490-499` | (=B-L-STATS-02) `countRepeatRenters` `getResultList().size()` | `COUNT(*)` sobre subquery | ESTADO + S1-V2 + S2-H1 |
| F-48 | `services/.../BlockServiceImpl.java:60-70` | (=L-PAUSE-04) `getBlockedDateRanges` devuelve lista mutable | `Collectors.toUnmodifiableList()` | ESTADO L-PAUSE-04 |

---

## 2. Tabla de estado (todas las filas)

> Estado inicial de Paso 1: todo `ABIERTO` salvo los falsos-positivos. Verif-por: S-FINAL-P1.

| ID | Sev | Estado | Confianza | COINCIDE |
|----|-----|--------|-----------|----------|
| F-01 | grave | ABIERTO | alta | ESTADO+S1+S3 |
| F-02 | grave | ABIERTO | alta (verif. orquestador) | S2 |
| F-03..F-05 | medio | ABIERTO | alta (verif. grep) | S3 |
| F-06..F-07 | medio | ABIERTO | media | S2 |
| F-08 | medio | ARREGLADO (2026-06-08) | alta | S1-V3+S1-V4 |
| F-09..F-11 | medio | ABIERTO | alta | S1-V4 |
| F-12 | medio | ABIERTO | alta | S3-C2 |
| F-13..F-14 | medio | ABIERTO | alta (verif.) | S1-V1 |
| F-15 | medio | ABIERTO | media | S1-V2 |
| F-16..F-18 | medio | ABIERTO | alta | S2-H3+ESTADO |
| F-19 | medio | ABIERTO | alta | ESTADO+S1+S2 |
| F-20..F-21 | medio | ABIERTO | alta | ESTADO |
| F-22..F-48 | bajo | ABIERTO | media-alta | varios |
| (CSRF) | — | **FALSO-POSITIVO** | alta | docs/security.md |

---

## 3. Bitácora de fases

| Fase | Skill / acción | Hallazgos nuevos | Re-verificados | Falsos positivos | Notas |
|------|----------------|------------------|----------------|------------------|-------|
| 0 | kickoff + baseline | — | — | — | CHARTER+LEDGER fijos |
| S1 | 4 overseer verticales | ~24 (0 cg) | — | 5 | CSRF V1/V4 divergencia |
| S2 | 3 overseer horizontales | ~16 (1 grave) | 5 re-conf ESTADO | 9 | plugin grave verif. orquestador |
| S3 | 3 overseer controles | ~8 (0 cg/grave) | — | 6 | XSS limpio; cluster i18n |
| S4 | 2 overseer seguridad | ~4 bajos | — | 6 | superficie sólida; COINCIDE app.example |
| S-FINAL P1 | consolidación | **48 ABIERTO** (2 grave · 19 medio · 27 bajo) | i18n+3 medios+grave físicos | CSRF + ~26 de las secciones | divergencias resueltas (§ fix-list F-36/F-37 bajados) |

**Divergencias resueltas en consolidación:**
- CSRF: V1 (FP) vs V4 (grave) → **FALSO-POSITIVO** (docs/security.md establecido 2026-06-07).
- `admin/users.jsp` spring:message email: V4 (medio) vs C1/XSS (defense-in-depth) → **bajo** (F-36), mitigado por `@Email`.
- `demoteFromAdmin` ForbiddenException: V4 (medio ownership) vs C2 (no es ownership) → **bajo semántica 403/409** (F-37).

---

**Próximo paso:** Paso 2 — FIXES por clusters (tras confirmación del usuario). NO se aplica nada hasta el gate.
