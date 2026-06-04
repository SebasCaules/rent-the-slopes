# Horizontal H2 — PERSISTENCE Audit

**Scope:** `persistence-contracts/` (14 DAO interfaces), `persistence/src/main/java/` (14 JpaDao impls), `persistence/src/main/resources/db/migration/V1..V45.sql` (45 migrations), `persistence/src/test/resources/schema.sql`, `persistence/src/test/resources/populator.sql`.
**Branch / commit:** `main` @ `d005ce61`. Auditor forense, no confirmation bias.
**Convención de severidad:** S=Seguridad / L=Layering / A=Arquitectura / M=Modelo-Persistencia / V=Vista (n/a aquí) / T=Tests / B=Buenas prácticas / C=Compilación / I=Infra.

---

## RESUMEN EJECUTIVO

| Severidad | # | Lista |
|---|---|---|
| Crítico | 1 | I-01 |
| Alto    | 3 | L-01, M-02, B-01 |
| ~~Alto (resuelto)~~ | ~~1~~ | ~~M-01~~ |
| Medio   | 7 | A-01, M-03, M-04, A-02, M-05, T-01, B-02 |
| Bajo    | 3 | B-03, B-04, I-02 |
| Total   | 15 | |

Veredicto general: la capa de persistencia está madura — paginación 1+1 sistemática, ESCAPE en todos los LIKE, `@Enumerated(STRING)` y `@ManyToOne(LAZY)` por default, ningún `@Transactional` en DAOs, ningún `java.sql.*` fuera de `persistence`. La pasada de migración JDBC→JPA está completa (cero `*JdbcDao.java` en el classpath de producción). Quedan: (a) un **B-01** crítico de proceso (V41 editada post-apply, parche V45), (b) **L-01** BlockDao lee tabla `rents`, (c) un **A-17 reincidente** (loop INSERT en `ImageJpaDao.grantAccess(Collection)`) y otro nuevo en `ProductImagesJpaDao.addImages`/`setOrder`, (d) basura nominal: test stub `RentJdbcDaoTest.java` con 5 líneas de comentario, inconsistencia de `final` en interfaces, fórmulas de rating duplicadas entre `ProductJpaDao` y `ReviewJpaDao`.

---

## HALLAZGOS

### CRÍTICOS

#### I-01 (CRÍTICO) — Migración Flyway V41 editada post-apply (cardinal sin de Flyway)
- **Evidencia:** `persistence/src/main/resources/db/migration/V45__add_review_images.sql:1` → comentario textual `-- V41 quedó aplicada sin los ALTER TABLE de products (migración editada post-apply).` y V45 reaplica `ALTER TABLE products ADD COLUMN IF NOT EXISTS availability_from TIME;` para "rescatar" entornos donde V41 corrió sin esas cláusulas.
- **Lectura forense:** Flyway garantiza idempotencia por **inmutabilidad** del archivo aplicado — si V41 cambia después de ejecutarse, `mvn flyway:migrate` aborta con `FlywayException: Validate failed: Migration checksum mismatch` y bloquea el deploy. La cátedra penaliza esto como ruptura de la trazabilidad de schema (PAW_Directives + `docs/correcciones-cohorte.md` §3.2).
- **Fuente:** `docs/setup.md` "Every Flyway migration that changes database structure or constraints must also update `persistence/src/test/resources/schema.sql`" — y Flyway docs (regla "applied migrations must not be modified").
- **Fix:** dejar V41 ya aplicada como histórico, mantener V45 como la migración correctiva *real*, y documentar en el plan `audits/2daEntrega/plans/` que ningún ambiente nuevo se levanta con V41 sin V45.
- **Severidad:** Crítica (puede romper deploys nuevos por checksum mismatch — la pista la deja el propio comentario de V45).

---

### ALTOS

#### L-01 (ALTO) — `BlockJpaDao` lee la tabla `rents` (cross-aggregate read)
- **Evidencia:**
  - `persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java:41` → `"AND NOT EXISTS (SELECT r FROM Rent r WHERE r.block = b)"` dentro de `findPauseBlocksByProduct`.
  - `BlockJpaDao.java:50-51` → `"SELECT r.block FROM Rent r WHERE r.block.product.id = :productId AND r.status IN :statuses"` dentro de `getBlocksByProduct`.
  - `BlockJpaDao.java:67-68` → `"AND b.id NOT IN (SELECT r.block.id FROM Rent r)"` dentro de `findManualByProduct`.
- **Fuente:** `docs/guidelines.md` "Each table has exactly one DAO. If `ProductDao` writes to `users`, that is wrong — it belongs in `UserDao`." Se nominó como caso emblemático `BlockDao consultando Rent` en el foco mismo de esta auditoría.
- **Análisis:** son **reads** (no writes), pero la regla cátedra es estricta — "una tabla → un DAO". El método `getBlocksByProduct` ni siquiera devuelve `Block` desde la tabla `blocks` directamente: devuelve `r.block` desde `Rent`, lo que invierte la dirección esperada (BlockDao debería ser autoridad sobre `blocks`).
- **Fix sugerido:** mover los tres reads a `RentDao` (devolviendo `List<Block>` o un proyecto de IDs) y dejar `BlockDao` con `findById`, `createBlock`, `findManualByProduct` reescrito solo contra `blocks` con un flag o columna que distinga pause vs rent-backed (alternativa: agregar `rent_id NULLABLE` a `blocks` y filtrar `WHERE rent_id IS NULL`).
- **Severidad:** Alta — cátedra-graded reincidente (TP1→TP2 mismo patrón en otros grupos).

#### M-01 (ALTO) — Loop `INSERT` en `ImageJpaDao.grantAccess(Collection)` (RECHEQUEO A-17 — **RESUELTO**)
- **Evidencia:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java:68-76`:
  ```java
  public void grantAccess(final Long imageId, final Collection<Long> userIds) {
      if (userIds == null || userIds.isEmpty()) return;
      for (final Long userId : userIds) {
          em.createNativeQuery("INSERT INTO image_access (image_id, user_id) VALUES (:imageId, :userId)")
                  .setParameter("imageId", imageId)
                  .setParameter("userId", userId)
                  .executeUpdate();
      }
  }
  ```
- **Fuente:** `docs/anti-patterns.md` y `docs/correcciones-cohorte.md` §3.1 — N+1 marcado conceptual grave por la cátedra; `INSERT` individual en loop es el mismo síntoma.
- **Fix:** un solo `INSERT ... VALUES (:img,:u1),(:img,:u2),...` con placeholders dinámicos, o `INSERT INTO image_access SELECT :img, u_id FROM (VALUES (:u1),(:u2),...) v(u_id)`.
- **Severidad:** Alta. **Reincidente desde V4 audit (A-17) — no se arregló.**

#### M-02 (ALTO) — Loop `INSERT`/`UPDATE` en `ProductImagesJpaDao.addImages`/`setOrder` (variante de A-17)
- **Evidencia:**
  - `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJpaDao.java:35-42` → `addImages` ejecuta un `executeUpdate` por imagen.
  - `ProductImagesJpaDao.java:105-113` → `setOrder` ejecuta un `UPDATE position` por imagen.
- **Fuente:** mismo paraguas N+1 cátedra (`docs/anti-patterns.md` "Avoid N+1 query patterns").
- **Fix:** mismo patrón que M-01 (batch INSERT/UPDATE). Para `setOrder`, alternativa con CTE de pares `(image_id, new_position)` y `UPDATE FROM`.
- **Severidad:** Alta — mismo conceptual error, no auditado antes (M-15 antes era el bean stale, no este loop).

#### B-01 (ALTO) — `RentJdbcDaoTest.java` es un comentario stub (test class vacía sin `@Test`)
- **Evidencia:** `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java:1-5` → archivo de 5 líneas, sin clase Java ni `@Test`, solo un comentario `// Tests de la implementación legacy JDBC reemplazada por RentJpaDao.` El nombre del archivo viola la convención (acabado en `Test.java` → Maven Surefire lo escanea).
- **Fuente:** `docs/anti-patterns.md` "Sin `bin/`, `out/`, `*.iml`, `.vscode/`, `target/` commiteados. Sin tests comentados." + `docs/testing.md` "Si existe un `*Test.java` o un `*Test.class` en esos módulos, debe eliminarse."
- **Fix:** borrar el archivo (no es un test, no compila como clase Java — verificar que Surefire no falle). `RentJpaDaoTest.java` ya existe.
- **Severidad:** Alta (basura commiteada explícitamente prohibida + viola la regla "no tests comentados" del checklist negativo).

---

### MEDIOS

#### A-01 (MEDIO) — `ProductDeliverySpotJpaDao.deactivate` sin `em.flush()`
- **Evidencia:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductDeliverySpotJpaDao.java:37-42` — método de write que muta vía dirty-checking (`spot.deactivate()`) y nunca llama a `em.flush()`.
- **Fuente:** `docs/correcciones-cohorte.md` §4.1 #8 ("Tests de Hibernate sin `em.flush()` antes del assert"). Sin flush dentro del DAO, los tests de write que assertan con `JdbcTestUtils.countRowsInTableWhere` ven la tabla pre-mutación y el test pasa con BD vacía (cátedra-graded error grave en grupo 5 corrector B).
- **Fix:** agregar `em.flush();` después del `spot.deactivate();` para alinear con el patrón usado por `BlockJpaDao.deleteBlock` (línea 79) y `UserJpaDao.updateXxx` (líneas 201, 211, etc.).
- **Severidad:** Media — el bug solo se manifiesta en los tests; en producción la commit del @Transactional del service hace el flush.

#### M-03 (MEDIO) — Fórmula AVG rating duplicada entre `ProductJpaDao` y `ReviewJpaDao` (SoT roto)
- **Evidencia:**
  - `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:45-48` → constante `AVG_RATING_SUBQUERY` con `AVG(rv.rating * 1.0)`.
  - `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java:131-135` → `findRatingSummariesByProductIds` reimplementa `AVG(r.rating * 1.0)` en JPQL.
  - Comentario en `ReviewJpaDao.java:127-129`: "identical to the old @Formula" — confirma que ambas viven separadas pero deben coincidir.
- **Fuente:** `docs/domain-and-layering.md` "Single Source of Truth — Every business rule must have a single authoritative implementation." y `docs/correcciones-cohorte.md` §3 (RowMapper duplicado en `ReviewJdbcDao` ya marcado por la cátedra TP1).
- **Fix:** centralizar la subquery en un `@Formula("(SELECT COALESCE(AVG(...), 0) FROM ...)")` en `Product` (ya se discutió en `reviews/plan_product-card-rating.md`) o exponerla como helper estático en un único lugar. La sutileza `* 1.0` es lectura de HSQLDB y debería estar comentada en un solo sitio.
- **Severidad:** Media — divergencia silenciosa si alguien cambia uno y olvida el otro.

#### M-04 (MEDIO) — `RentJpaDao.findByProduct` carga la colección de bloques sin paginación con `DISTINCT` + `JOIN FETCH` (riesgo HHH000104 si crece)
- **Evidencia:** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:493-505` — `SELECT DISTINCT r FROM Rent r JOIN FETCH r.block b JOIN FETCH r.renter u WHERE r.product.id = :productId AND r.status IN :statuses ORDER BY b.blockFrom ASC` sin `setMaxResults`. Hoy se usa para calendarios (`getBlocksByProduct`/manage) y la cardinalidad por producto se contiene, pero si en el futuro se pagina o se ordena por algo con cardinalidad alta, el `JOIN FETCH` sobre `*ToMany` viola la regla 1+1.
- **Fuente:** `docs/correcciones-cohorte.md` §4.1 #2 ("Paginación con relaciones sin modelo 1+1 — error conceptual grave"). No es paginado hoy → severidad media, no alta.
- **Fix:** sostener "no paginar" como contrato del método (comment explícito) o migrarlo a 1+1 si se le agrega `setFirstResult`/`setMaxResults`.
- **Severidad:** Media — preventiva; hoy no rompe.

#### A-02 (MEDIO) — `ProductJpaDao.findByCriteria` arma SQL nativo con concatenación + placeholders posicionales (riesgo de SQLi controlado, pero frágil) **RESUELTO.**

> **RESUELTO.**  `List<Object> whereParams` + loop posicional `for (int i ... setParameter(i+1, ...))` reemplazados por clase interna `ParamMap` con contador monotónico que genera `:p1`, `:p2`, … cada `add(value)` devuelve el placeholder listo para insertar en el SQL. Eliminada la fragilidad posicional: el nombre y el valor viajan juntos. `placeholders(count)` eliminado. Todos los 82 tests de `ProductJpaDaoTest` pasan.

- **Evidencia:** `ProductJpaDao.java:284-309, 372-488` — `buildWhereClause` retorna `String` con `?` que se enumera con `for (int i ... setParameter(i+1, ...))`. La defensa contra SQLi es que **todos** los valores se pasan vía `setParameter`; no hay interpolación de strings de usuario. Sin embargo, el flujo `EFFECTIVE_PRICE_JOIN + buildPriceJoinIfNeeded + where` arma SQL sin tests dedicados a "currency + range + minRating" combinados.
- **Fuente:** `docs/guidelines.md` (data access) + `docs/correcciones-cohorte.md` §4.1 #7 (precedencia OR/AND). Acá el `(...)` está aplicado en `appendCurrencyAndPriceClause` (línea 437) y en `appendCategoryFiltersClause` (línea 467) — pero la regla es delicada y un futuro filtro mal anidado se cuela.
- **Fix:** cobertura específica con `ProductJpaDaoTest` para combinaciones cruzadas (locale+rating+price-range por moneda); auditar que nuevas cláusulas siempre se sumen dentro de `AND (...)`.
- **Severidad:** Media — defensa actual válida; foco preventivo.

#### M-05 (MEDIO) — Inconsistencia `INTEGER GENERATED BY DEFAULT AS IDENTITY` vs `BIGSERIAL` en migraciones
- **Evidencia:**
  - `V27__add_product_views.sql:2` → `id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY` (estándar SQL, portable).
  - `V41__product_availability_and_delivery_spots.sql:7` → `id BIGSERIAL PRIMARY KEY` (extensión PostgreSQL).
- **Fuente:** `docs/setup.md` "HSQLDB 2.3.1 (in-memory, tests only; uses `sql.syntax_pgs=true` for PostgreSQL compatibility)". El equipo ya concluyó (rechequeo B-04) que ambas son válidas en Postgres, pero la **inconsistencia** entre migraciones es la señal — usar una convención sola facilita el spot-check.
- **Fix:** elegir una (recomendado `BIGINT GENERATED BY DEFAULT AS IDENTITY` por ser ISO-SQL y compatible con HSQLDB).
- **Severidad:** Media (estilo).

#### T-01 (MEDIO) — `populator.sql` no incluye fixtures de `review_images`, `report_back_and_forth` ni `admin_invite_token` consumibles desde tests
- **Evidencia:** `persistence/src/test/resources/populator.sql:1-275` no contiene ninguna fila para la tabla `review_images` (V45). Esto bloquea el `WhenExists` de cualquier test futuro contra `ReviewJpaDao` que necesite reviews con imágenes (que la regla `docs/testing.md` exige resolver con populator, no con inserts en Arrange).
- **Fuente:** `docs/testing.md` "Read-method tests (`find...`, `get...`, `search...`, etc.) must have every required row, token, status, timestamp, and relationship already prepared in `persistence/src/test/resources/populator.sql`."
- **Fix:** sumar 1–2 fixtures de `review_images` (review con 0, 1, ≥2 imágenes) y reusarlas en el test `findByProductIdWhenReviewHasImages`.
- **Severidad:** Media — bloquea cobertura de la feature `review-photos` (V45).

#### B-02 (MEDIO) — Inconsistencia `final` en parámetros de interfaces DAO (B-07 RECHEQUEO — PRESENTE PARCIAL)
- **Evidencia:** conteos de `final` en interfaces `persistence-contracts`:
  - `RentDao.java` → 14 `final` (pero líneas 33-67 mezclan: `Page<Rent> getRentsAsRenter(Long, Set, int, int)` SIN `final`, mientras `Rent createRent(final Long, ...)` SÍ).
  - `UserDao.java` → 11 `final` (similar mezcla).
  - `ImageDao.java` → 9 `final`. `BlockDao.java` → 5 `final`. Otros 10 archivos → 0 `final`.
- **Fuente:** convención interna del repo (ver `docs/guidelines.md` access modifiers + estilo).
- **Fix:** elegir una política y pasarla — recomendado **sin `final`** en interfaces (los implementadores lo agregan; en interfaces es ruido), o **con `final` siempre**.
- **Severidad:** Media (estilo, pero la mezcla dentro del mismo archivo es la peor señal).

---

### BAJOS

#### B-03 (BAJO) — `dto/TotalPriceSummary` no existe (RECHEQUEO B-07 — RESUELTO)
- **Evidencia:** `find . -name 'TotalPriceSummary*'` → vacío. `grep -rn 'TotalPriceSummary' --include='*.java' .` → vacío.
- **Veredicto:** ya no hay dead code de `TotalPriceSummary` en el repo. **Cerrar el rechequeo.**

#### B-04 (BAJO) — DTOs en `service-contracts/dto/` parecen vivos
- **Evidencia:** los 15 DTOs (CatalogItem, DoughnutSlice, MonthlyValue, PriceSegment, ProductPriceBundle, ProductReportSummary, ProductStatistics, RentDashboardView, RentData, RentEmailPayload, RentManageView, RentPriceResult, RentReminderSummary, RepeatedReportsView, SpecialPriceDto, BulkResolutionResult) están todos usados (`grep -rn` confirma).
- **Veredicto:** sin dead code de DTO. **Cerrar el rechequeo.**

#### I-02 (BAJO) — `V27` y `V44` usan `IF NOT EXISTS` para índices/constraints (defensivo, no idempotente para Flyway)
- **Evidencia:** `V27:9, V27:11, V44:11-14` → `CREATE INDEX IF NOT EXISTS`. Flyway ya garantiza no re-ejecutar una migración exitosa, así que el `IF NOT EXISTS` es **redundante** y oculta divergencias entre ambientes.
- **Fuente:** docs Flyway + `docs/setup.md`.
- **Fix:** quitar `IF NOT EXISTS` en migraciones nuevas (las viejas dejarlas). Si un ambiente tiene el índice manual, fallar fuerte y obligar baseline manual.
- **Severidad:** Baja (estilo defensivo justificable).

---

## PATRONES (≥3 archivos)

### Patrón P-01 — Paginación 1+1 implementada consistentemente (POSITIVO)
Todos los métodos paginados aplican el modelo 1+1 (count query JPQL + ids query JPQL/native + fetch query JPQL con `JOIN FETCH`):
- `ProductJpaDao.findByProvider` (línea 86-103), `findByProvider(filtros)` (línea 107-143), `findAllPaginated` (línea 165-177), `findByCriteria` (línea 284-309)
- `RentJpaDao.getRentsAsRenter` (línea 148-180), `getRentsAsProvider` (línea 183-217), `findDashboardRentsAsRenter` (línea 274-301), `findDashboardRentsAsProvider` (línea 304-332)
- `ReviewJpaDao.findByProductId` (línea 32-50) + `initializeImages` (línea 58-65, comment explícito sobre HHH000104)
- `ReportJpaDao.findAll` (línea 47-97), `findByProductId` (línea 100-133), `findAwaitingProviderResponseByProviderId` (línea 219-251)
- `AdminActionJpaDao.findAll` (línea 45-71)
- `UserJpaDao.searchPaginated` (línea 133-196)
- `FavoriteJpaDao.findProductIdsByUser(paginado)` (línea 63-89)
- `ProductViewJpaDao.findByUser` (línea 57-78) — única excepción intencional: la entidad ya viene con `JOIN FETCH pv.product` sin colecciones; paginación simple aceptable.

**Veredicto:** patrón sano y replicado. El comment en `ReviewJpaDao.java:53-57` explica la sutileza HHH000104, demuestra que el equipo entendió la regla TP2 (modelo 1+1).

### Patrón P-02 — `ESCAPE '\\'` en todos los LIKE de búsqueda (POSITIVO)
- `ProductJpaDao.java:125, 399` → `LIKE LOWER(:title) ESCAPE '\\'` con escape manual de `%`/`_`/`\\` en líneas 121-124 y 395-398.
- `UserJpaDao.java:137, 145-147, 165-167` → mismo patrón.
- Cero LIKE sin ESCAPE en toda la capa.

**Veredicto:** finding TP1 de la cátedra ("LIKE no escapa `%` ni `_`") completamente arreglado.

### Patrón P-03 — `em.flush()` después de mutaciones (MIXTO)
- **Con flush:** `BlockJpaDao.deleteBlock` (línea 79), `UserJpaDao.updateXxx` (~13 métodos, ej. 201, 211, 218), `ReviewJpaDao.save` (línea 84), `ReviewJpaDao.addReply` (línea 174), `ProductViewJpaDao.save/touch` (líneas 46, 53).
- **Sin flush:** `ProductDeliverySpotJpaDao.deactivate` (ver A-01), `LocationJpaDao.updateStatus/updateSlug` (no usan dirty checking, usan `executeUpdate` que es auto-flush, OK).
- **N/A (executeUpdate):** la mayoría de los `UPDATE x SET ... WHERE id = :id` no necesitan flush porque Hibernate flushea antes del executeUpdate.

**Veredicto:** una sola inconsistencia (A-01).

### Patrón P-04 — `@ManyToOne(fetch = LAZY)` sistemático (POSITIVO)
Conteo en `models/`: 0 EAGER explícito, ~20 LAZY explícito. El default Hibernate para `@ManyToOne` es EAGER, así que el equipo sobreescribe correctamente en cada caso. Misma política en `@OneToOne` (`User.profilePicture` línea 53) y `@ManyToMany` (`User.favorites` línea 129, `Review.images` línea 56). **Finding TP2 cátedra "EAGER en cascada" no aplica.**

### Patrón P-05 — `@Enumerated(EnumType.STRING)` en todos los enums persistidos (POSITIVO)
Sin `ORDINAL` (default). 20+ apariciones en `Product`, `Rent`, `User`, `Location`, `Review`, `Report`, `AdminAction`, `Price`. La cátedra penaliza ORDINAL por fragilidad ante reordering de `enum`.

---

## RECHEQUEO OBLIGATORIO

| Item | Estado | Evidencia |
|---|---|---|
| **A-17** ImageJpaDao.grantAccess(Collection) loop INSERT | **PRESENTE** | `ImageJpaDao.java:68-76` — sigue siendo loop individual. Reincidente. Ver M-01. |
| **A-15** 5 `*JdbcDao.java` zombi (Product/Rent/Review/Price/Favorite) | **RESUELTO** | `find . -path '*/main/*' -name '*Jdbc*.java'` → vacío. Solo queda `RentJdbcDaoTest.java` en tests (5 líneas, comment stub — ver B-01). |
| **M-15** ImageJdbcDao bean muerto | **RESUELTO** | Único `ImageDao` impl vivo = `ImageJpaDao` con `@Primary @Repository` (línea 15-16). No hay `ImageJdbcDao.java`. |
| **B-07a** dto/TotalPriceSummary dead | **RESUELTO** | `grep -rn 'TotalPriceSummary'` → vacío. No existe. |
| **B-07b** `final` inconsistente en params de interfaces DAO | **PRESENTE** | Mix dentro de `RentDao` (final en `createRent`, sin final en `getRentsAsRenter`); 4 interfaces con `final`, 10 sin. Ver B-02. |
| **B-04** V27 `GENERATED BY DEFAULT AS IDENTITY` problema en Postgres | **NO ES BUG** | Confirmado: cláusula ISO SQL válida en Postgres 10+. Pero **inconsistencia** con V41 `BIGSERIAL` → ver M-05. |
| **OJO especial:** `RentJdbcDaoTest.java` existe pero ¿testea clase viva? | **STUB MUERTO** | El archivo tiene 5 líneas y solo un comentario `// Tests de la implementación legacy JDBC reemplazada por RentJpaDao.` — no compila como clase Java (no hay `public class`). Maven Surefire podría tirar warning. Ver B-01. |

---

## CONCLUSIÓN

La capa de persistencia tiene **arquitectura sólida y madura**: paginación 1+1 generalizada, LAZY por default, STRING enums, ESCAPE en LIKE, cero `@Transactional` en DAOs, cero `java.sql.*` fuera de `persistence`, cero `*JdbcDao.java` en producción. Las migraciones siguen el patrón Flyway estándar, schema.sql sincronizado con migraciones V36-V45.

**Las 4 grietas que el corrector va a marcar fuerte:**
1. **I-01 — V41 editada post-apply** (crítica de proceso, deja una bomba para deploys nuevos).
2. **L-01 — BlockDao consultando Rent** (regla cátedra "una tabla → un DAO" textual).
3. **M-01 — loop INSERT en `grantAccess`** (A-17 reincidente, ya marcado en V4 audit, **no se arregló**).
4. **B-01 — `RentJdbcDaoTest.java` stub commiteado** (basura explícitamente prohibida + viola "no tests comentados").

Las demás (M-02, A-01, M-03, M-04, A-02, M-05, T-01, B-02) son trade-offs preventivos o estilo, no graves.
