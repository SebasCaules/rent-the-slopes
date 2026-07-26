ESTADO: COMPLETA — 2026-06-07

# S2 — Horizontales (por capa, cross-feature)

> **Sección:** S2 del `PLAN_CHEQUEO_PRE-ENTREGA.md`. Agentes `overseer` H1–H3 corridos en paralelo, MODO READ-ONLY + CIEGO (sin leer LEDGER ni otros findings).
> **Escritor único de este archivo:** orquestador de S2. NO se tocó `LEDGER.md` ni otros `findings/*`.
> **Formato de fila:** `Sev | archivo:línea | hallazgo | fuente (doc/wiki §) | fix concreto | confianza`.
> **Sev:** `conceptual-grave` · `grave` · `medio` · `bajo` · `falso-positivo`. Reincidencia TP1→TP2 sube un nivel.

---

## Resumen de la sección

| Agente | Scope | conceptual-grave | grave | medio | bajo | falso-pos | Re-confirma ESTADO |
|--------|-------|:---:|:---:|:---:|:---:|:---:|:---:|
| H1 | persistencia entera (DAOs, entidades, Flyway, schema test) | 0 | 0 | 2 | 2 (+4 re-conf) | 6 | L-01, M-MOD-10, B-L-STATS-01/02 |
| H2 | config & build (poms, web.xml, logback, WebConfig/WebAuthConfig, GEH) | 0 | 1 (×5 poms) | 1 | 1 | 1 | — |
| H3 | tests (persistence + services + populator + schema) | 0 | 0 | 6 | 3 | 2 | B-10 (re-conf parcial) |

**Hallazgos NUEVOS (no en ESTADO.md):** 0 conceptual-grave · **1 grave** (versiones de plugin en 5 poms hijos — VERIFICADO físicamente por el orquestador) · ~9 medios · ~6 bajos · 9 falsos-positivos.
**Veredicto general:** la persistencia está conceptualmente sólida (cero EAGER cascada, cero `Long xId` pelado, cero `@Transactional` en DAOs, paréntesis OK, schema parity V47–V51 OK, single-owner por tabla). El único **grave** es de build: centralización de versiones de plugin incompleta (solo `webapp` migrado). Los medios de tests son recortables (tests pasamanos + gaps de cobertura + 1 regresión de `em.flush()`).

---

## H1 — Capa de persistencia

| Sev | archivo:línea | hallazgo | fuente | fix concreto | conf |
|-----|---------------|----------|--------|--------------|------|
| medio | `persistence/.../ProductJpaDao.java:358-359` | `findByCriteria`: el count query joinea `prices` via `buildPricesJoinForCount` (multi-row si hay default + especial activo misma currency) mientras la ids query usa `EFFECTIVE_PRICE_JOIN` (1 fila/producto) → con filtro de currency el `COUNT(*)` sobre-cuenta → `totalCount`/`lastPage`/clamp incorrectos | correcciones-cohorte.md §4.1 #2 (paginación); pagination-and-search.md (metadata) | `SELECT COUNT(DISTINCT p.id)` en el count, o reusar `EFFECTIVE_PRICE_JOIN` | media |
| medio | `persistence/.../ProductImagesJpaDao.java:30-49` | `addImages`: ventana de race entre `SELECT COALESCE(MAX(position),0)` y el INSERT; sin `UNIQUE (product_id, position)` (schema test:144-148 solo PK) ni lock → dos `addImages` concurrentes solapan posiciones (no crashea, ordena mal) | guidelines.md (Data Access — atomicidad); correcciones-cohorte.md §4.1 #9 | `INSERT ... SELECT COALESCE(MAX(position),0)+row_number()` en una SQL, o `findByIdForUpdate` sobre `Product` | media |
| bajo | `persistence/.../ImageJpaDao.java:38-43` | `copyImages` itera `copyImage` secuencial → 2N round-trips (réplica de 10 imágenes = 20). El comentario justifica NO materializar BLOB al heap (fix A-PMG-04); la secuencialidad sigue siendo lenta | correcciones-cohorte.md §4.1 #1; guidelines.md (Avoid N+1) | Opcional: `INSERT ... SELECT ... RETURNING id` en PostgreSQL; dejar el loop en HSQLDB. Tradeoff cross-DB aceptado y comentado | alta |
| bajo | `persistence/.../ProductJpaDao.java:171-180` | `findByProvider` escapa LIKE pero no valida `query.length()` antes del trim+regex (la capa form ya impone `@Size`, así que defensivo) | pagination-and-search.md (LIKE escape) | Sin acción si el form limita el largo (verificado en catalog) | baja |
| bajo (re-conf) | `persistence/.../BlockJpaDao.java:37-72` | Cross-aggregate: `BlockJpaDao` consulta entidad `Rent` directamente (`findPauseBlocksByProduct`, `getBlocksByProduct`, `findManualByProduct`) = **L-01** ya ABIERTO | guidelines.md (Layer Boundaries — 1 DAO/tabla); **ESTADO.md §2 L-01** | Mover a `RentDao` un `findBlockIdsWithRents(productId)` y consumirlo | alta |
| bajo (re-conf) | `persistence/.../RentJpaDao.java:440-454` | `avgRentDurationDaysByProduct` AVG en Java (`stream.mapToLong`) = **B-L-STATS-01** | correcciones-cohorte.md §4.1 #5; **ESTADO.md §3** | `AVG(...)` en JPQL/HQL | alta |
| bajo (re-conf) | `persistence/.../RentJpaDao.java:490-499` | `countRepeatRenters` `GROUP BY HAVING` + `getResultList().size()` = **B-L-STATS-02** | correcciones-cohorte.md §4.1 #5; **ESTADO.md §3** | `COUNT(*)` sobre subquery | alta |
| bajo (re-conf) | `persistence/.../LocationJpaDao.java:65-69` | `findByStatus` sin `JOIN FETCH requester`; `admin/locations.jsp:118` accede `loc.requester.name/surname` → N+1 = **M-MOD-10** | correcciones-cohorte.md §4.1 #2; **ESTADO.md §2** | `LEFT JOIN FETCH l.requester` (como `findByIdWithRequester`) | alta |

**H1 falsos-positivos verificados (limpio):** `EFFECTIVE_PRICE_JOIN` con subquery `ORDER BY ... LIMIT 1` devuelve 1 fila/producto (OK, el riesgo es solo del COUNT separado); `grantAccess(Collection)` ya es multi-VALUES INSERT (A-17 cerrado); **cero `@Transactional` en DAOs**, **cero `JdbcTemplate`/`RowMapper`/`SimpleJdbcInsert`**, **cero `java.sql.*` fuera de persistence**, **cero `FetchType.EAGER` en `models/`**, **cero `Long xId` pelado** (todos los `@ManyToOne` a la entidad); paréntesis explícitos en OR/AND (`RentJpaDao:235-246,461-470`); **schema parity HSQLDB↔Postgres OK para V47–V51**; tablas single-owner (`product_images`→ProductImagesJpaDao, `image_access`→ImageJpaDao, `user_favorites`→FavoriteJpaDao).

---

## H2 — Config & build

| Sev | archivo:línea | hallazgo | fuente | fix concreto | conf |
|-----|---------------|----------|--------|--------------|------|
| **grave** | `models/pom.xml:48-90`, `persistence-contracts/pom.xml:26-68`, `persistence/pom.xml:93-135`, `service-contracts/pom.xml:26-68`, `services/pom.xml:112-154` | **5 poms hijos con `<pluginManagement>` de versiones hardcodeadas** (clean 3.4.0, resources 3.3.1, compiler 3.13.0, surefire 3.3.0, jar 3.4.2, install 3.1.2, deploy 3.1.2, site 3.12.1, project-info-reports 3.6.1). Solo `webapp` migrado (commit c9f69e4b). El propio comentario dice "may be moved to parent pom". **VERIFICADO físicamente por el orquestador** | setup.md §Dependency Management; anti-patterns.md §"Versiones de dependencias en poms hijos"; correcciones-cohorte.md §2.1 (reincidente TP1 commons-fileupload) | Mover los 9 plugins a `<pluginManagement>` del padre (con versiones por `<properties>`) y borrar el bloque de los 5 hijos. **Requiere primero** agregar al padre los 3 que hoy NO gobierna (ver fila siguiente) | alta |
| medio | `pom.xml (raíz)` | Padre NO gobierna `maven-jar-plugin`, `maven-site-plugin`, `maven-project-info-reports-plugin` en `<pluginManagement>` → si se borran los hijos sin agregarlos al padre, Maven cae a defaults | setup.md §Dependency Management | Agregar esos 3 plugins (con `<properties>`) al `<pluginManagement>` del padre antes de limpiar los hijos | alta |
| bajo | `webapp/src/main/resources/logback.xml:8-12,43` | `console-appender` adjuntado al logger `ar.edu.itba` en config de PROD → en WAR/Tomcat termina en `catalina.out` (archivo genérico del contenedor) | logging.md §"Cátedra directives"; correcciones-cohorte.md §3.1 (loguear a archivos genéricos) | Quitar `<appender-ref ref="console-appender"/>` del logger en `logback.xml` (dejar solo el rolling file appender del proyecto); el console solo en `logback-test.xml` | media |
| falso-positivo | `webapp/.../config/WebAuthConfig.java:142` | `.csrf(...disable())` — CSRF disabled deliberado, patrón cátedra | docs/security.md §"CSRF — disabled on purpose"; wiki/concepts/spring-security.md:102 | N/A (cerrado) | alta |

**H2 verificado limpio:** padre con todas las versiones de **deps** en `<properties>`+`<dependencyManagement>`; `javax.servlet-api` `provided` (línea 91); `hsqldb` `test` (línea 178), no declarado en webapp; `services` solo depende de `persistence-contracts` (no `persistence`) y sin `spring-web` (M-H3-03/B-H3-01 OK); `commons-fileupload` sin versión (TP1 §2.1 OK); URL base por `@Value("${app.base-url}")`; `rememberMeKey` por `@Value` + validación ≥32 (WebAuthConfig:54-58); orden de matchers correcto; `.logout(...)` declarativo; `web.xml` schema 3.0 (aprobado), `CharacterEncodingFilter` no duplicado; `logback.xml` root WARN / `ar.edu.itba` INFO / `RollingFileAppender` maxHistory 7 / `additivity="false"`; `logback-test.xml` excluido del WAR; `GlobalExceptionHandler` con handlers específicos (sin `catch Exception` ciego, sin mensajes user-facing hardcodeados); `application.properties` gitignored y no commiteado; `ErrorController` con `@GetMapping`; beans de `auth/` con `@Component`; cero `spring-boot-*`.

---

## H3 — Capa de tests

| Sev | archivo:línea | hallazgo | fuente | fix concreto | conf |
|-----|---------------|----------|--------|--------------|------|
| medio | `persistence/src/test/.../ProductJpaDaoTest.java:215` | `testCreateProductWhenActiveStatusPersistsAllColumns`: `createProduct()` (em.persist) → `JdbcTestUtils.countRowsInTableWhere` (L228) **sin `em.flush()`** en el medio — único test del archivo sin flush; regresión del patrón B-10 (ya cerrado en Rent/Block/Image) | testing.md §"em.flush() before write asserts"; correcciones-cohorte.md §4.1 #8 | Agregar `em.flush();` entre L214 y L216 | alta |
| medio | `services/src/test/.../BlockServiceImplTest.java:51,70,83,102` | 4 tests sobre métodos **pasamanos** (`findById`, `getBlocksByProduct` = `return blockDao.X(...)` sin lógica, BlockServiceImpl:42-50) | testing.md §"What to test in services" (no testear passthrough) | Borrar los 4 tests pasamanos | alta |
| medio | `services/src/test/.../BlockServiceImplTest.java` | **Cobertura ausente** de métodos CON lógica: `createManualBlock` (valida fecha pasada → `InvalidBlockDateException`), `deleteManualBlock` (ownership + `ResourceNotFoundException`), `getBlockedDateRanges` (merge 2 fuentes), `findManualBlockedRangesByProduct` | testing.md §"Required test coverage" (happy + unhappy) | Sumar happy + `assertThrows` por cada regla de negocio | alta |
| medio | `services/src/test/.../AdminActionServiceImplTest.java` | **Cobertura ausente**: `findReportTimeline` (branching no trivial: windowEnd, filtro por ventana, orden reverse) sin NINGÚN test; `findAllPaginated` sin test de la rama de clamp (`pageNumber<1`) | testing.md §"Required test coverage" | Tests de `findReportTimeline` (open vs resolved, ventana, orden) + 1 de `findAllPaginated` con `pageNumber=0` | alta |
| medio | `services/src/test/.../PriceServiceImplTest.java:38` | `testCreatePriceWhenValidInputReturnsCreatedPrice` testea pasamanos (`createPrice` solo loguea y delega, PriceServiceImpl:37-43) | testing.md §"no testear passthrough" | Borrar el test (cobertura en `PriceJpaDaoTest`) | alta |
| medio | `services/src/test/.../ReviewServiceImplTest.java:303,315` | 2 tests sobre `isEligibleForReview` pasamanos (`return reviewDao.isEligibleForReview(...)`, ReviewServiceImpl:137-139) | testing.md §"no testear passthrough" | Borrar los 2 tests | alta |
| bajo | `persistence/src/test/.../ImageJpaDaoTest.java` | **Cobertura ausente**: 8 métodos de escritura públicos, solo `createImage`/`copyImages` testeados; faltan `createProtectedImage`, `createImages`, `grantAccess` (×2), `deleteById`, `deleteByIds` | testing.md §"All flows that touch the DB must have tests" | Tests con `em.flush()`+`JdbcTestUtils` por método (protected=TRUE, count image_access, count restante tras delete) | alta |
| bajo | `persistence/src/test/.../ProductJpaDaoTest.java:665,672-673` | `pageSize=50` hardcodeado (el archivo ya tiene `PAGE_SIZE=2`/`CATALOG_PAGE_SIZE=12`) + asserts `size()+contains()` en vez de lista esperada exacta | testing.md §"size+contains misses extras" + §"page sizes as class constants" | Hoist a `LARGE_PAGE_SIZE` + `assertEquals(List.of(...), ids)` | media |
| bajo | `persistence/src/test/.../ProductJpaDaoTest.java:1635-1636,1651` | Asserts `ids.contains(...)`/`assertFalse(contains)` en tests de `minRating` en vez de comparar lista esperada exacta | testing.md §"size+contains misses extras" | `assertEquals(List.of(...), ids)` con todos los IDs esperados | media |
| falso-positivo | `persistence/src/test/.../ReviewJpaDaoTest.java:434` | `testAddReplyWhenAlreadyHasReplyReturnsFalse` sin `em.flush()` — refutado: `addReply` usa JPQL bulk `executeUpdate()` (SQL inmediato) y el assert verifica que NO se updateó | n/a | Ninguno | alta |
| falso-positivo | `persistence/src/test/.../ProductJpaDaoTest.java:689,724,744,764,784` | `testUpdate*` sin `em.flush()` — refutado: usan JPQL bulk `UPDATE ... executeUpdate()` (inmediato), `JdbcTestUtils` ve la BD ya actualizada | n/a | Ninguno | alta |

**H3 verificado limpio:** **0** `Mockito.verify`/`spy`/`doAnswer`/`AtomicReference`; **0** `assertDoesNotThrow` como contrato único; **0** JUnit 3/4; **0** `queryForObject` en Assert; **0** tests en `webapp/`/`models/`; solo **2** `lenient()` (ProductServiceImplTest:125,127, comentados — B-12 ya muy por debajo de 10); `populator.sql` cumple invariantes (product→default price, CLOTHING/FOOTWEAR con size, ACCESSORIES/EQUIPMENT NULL); `schema.sql` paridad con V50/V51; **B-10 confirmado fixeado** en RentJpaDaoTest/BlockJpaDaoTest/ImageJpaDaoTest (49 ocurrencias de flush) — EXCEPTO la regresión nueva en `ProductJpaDaoTest:215`.

---

## Cruces entre ángulos (señales para S-FINAL)

1. **🟠 SINGLE-ANGLE de alta severidad — versiones de plugin en poms hijos (H2).** Solo H2 cubría build, así que no hay segundo ángulo que confirme. **Mitigado:** el orquestador lo verificó físicamente (grep de los 5 poms) → es REAL, no sesgo. Es **reincidente TP1** (commons-fileupload §2.1) → severidad grave sostenida. Para S-FINAL: el fix tiene orden obligatorio (1. agregar jar/site/project-info-reports al padre; 2. borrar bloques hijos) o rompe el build.

2. **COINCIDE parcial — `em.flush()` en write-tests.** H3 encontró la regresión `ProductJpaDaoTest:215` (mismo patrón que B-10, ya cerrado en ESTADO.md para otros DAOs). No es nuevo conceptualmente, pero la ubicación SÍ es nueva → tratar como regresión puntual a tapar.

3. **PATRÓN — tests pasamanos + gaps de cobertura (H3).** 7 tests pasamanos a borrar (Block ×4, Price ×1, Review ×2) y 3 services con lógica sin cobertura (Block manual blocks, AdminAction timeline, +ImageJpaDao writes). Es un cluster de tests coherente para un solo agente de fix.

4. **TOCA misma clase desde 2 ángulos — `ImageJpaDao`.** H1 (copyImages secuencial) y H3 (cobertura ausente de 6 writes) apuntan a la misma clase → agruparlos en el mismo cluster de fix evita pisarse.

5. **Pendiente cross-sección:** la paginación `findByCriteria` count-drift (H1) y los clamps de paginación faltantes (S1 V3/V4) son del mismo dominio "paginación correcta" — S-FINAL debería revisarlos juntos.

---

## Re-confirmaciones de ítems ya en ESTADO.md (no son nuevos)

| ID ESTADO | Re-confirmado por | archivo:línea | Estado |
|-----------|-------------------|---------------|--------|
| L-01 (BlockJpaDao cross-aggregate) | H1 | `BlockJpaDao.java:37-72` | sigue ABIERTO |
| M-MOD-10 (LocationJpaDao N+1 requester) | H1 | `LocationJpaDao.java:65-69` | sigue ABIERTO |
| B-L-STATS-01 (avgRentDuration heap) | H1 | `RentJpaDao.java:440-454` | sigue ABIERTO |
| B-L-STATS-02 (countRepeatRenters .size) | H1 | `RentJpaDao.java:490-499` | sigue ABIERTO |
| B-10 (em.flush en write-tests) | H3 | regresión nueva en `ProductJpaDaoTest.java:215` (los originales Rent/Block/Image ya cerrados) | parcialmente reabierto (1 ubicación nueva) |

---

ESTADO: COMPLETA — 2026-06-07
