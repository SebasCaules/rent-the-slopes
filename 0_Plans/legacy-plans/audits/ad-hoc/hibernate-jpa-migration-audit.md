# DICTAMEN FORENSE — AUDITORÍA HIBERNATE/JPA MIGRATION · Rent The Slopes (H-JPA)

> **Auditor:** overseer (auditoría estática independiente, read-only)
> **Caso:** `paw-2026a-10` · branch `main` · commit `bc64e96b`
> **Fecha:** 2026-06-03
> **Veredicto:** La migración JDBC→JPA/Hibernate está **completa (14/14 DAOs) y es de calidad alta**. Evita **todas** las trampas TP2 que la cátedra castiga como *error conceptual grave* (`docs/correcciones-cohorte.md §4.1`): cero `EAGER`, modelo 1+1 estricto en toda paginación, `@Async`/cron que jamás tocan relaciones lazy, precedencia `OR/AND` parentizada, FKs mapeadas como entidades, `em.flush()` en los writes con dirty-checking, `hbm2ddl.auto=validate`, `hsqldb` scope `test`, paridad de schema completa. **4 hallazgos: 0 CRÍTICOS · 0 ALTOS · 2 MEDIOS · 2 BAJOS** — ninguno bloquea entrega. El más relevante es arquitectónico (OSIV habilitado, en tensión con la postura anti-N+1) y uno de correctitud de `COUNT` en el catálogo filtrado por moneda.

---

## CONTEXTO

Auditoría **completamente nueva**, estática (sin ejecutar el build), enfocada exclusivamente en la superficie Hibernate/JPA y su cruce con las directivas de la cátedra.

Metodología:
1. Lectura de `PAW_Directives.md`, `CLAUDE.md` + `docs/correcciones-cohorte.md §4` (TP2 Hibernate/JPA), `docs/anti-patterns.md` (trampas TP2), `docs/architecture.md`, `docs/testing.md`, `docs/guidelines.md`, `docs/pagination-and-search.md`, y los planes de `0_Plans/persistence/`.
2. Inventario: 14 DAOs JPA, 15 entidades `@Entity`, config JPA (`WebConfig`), 15 archivos de test de persistencia, `web.xml`, ambos `pom.xml`, `schema.sql` y migraciones Flyway (45).
3. Búsquedas dirigidas: `EAGER`, `@Formula`, `setMaxResults`+`JOIN FETCH` de colección (HHH000104), `\bOR\b` en queries, `@Async`/`@Scheduled`, `.size()` sobre lazy, `em.flush`, `hsqldb` scope, `@PreAuthorize`/`SecurityContextHolder` en services, `java.sql.*` fuera de persistence.
4. Lectura completa de 4 DAOs representativos (`ProductJpaDao`, `RentJpaDao`, `ReviewJpaDao`, `ImageJpaDao`), entidades `Product`/`User`, `ProductViewServiceImpl`, cron de `RentServiceImpl`, firmas de `EmailServiceImpl`, y verificación de `em.flush()` end-to-end (`UserJpaDao` + `UserJpaDaoTest`).
5. Cada hallazgo respaldado por archivo + línea. Nada presumido. Lo que no pude confirmar leyendo código se marca explícitamente "a verificar".

---

## TREE de la superficie auditada

<pre>
paw-2026a-10/
├── <a href="../../../pom.xml">pom.xml</a>                                                  ✅ hsqldb scope=test, versiones centralizadas
├── <a href="../../../persistence/pom.xml">persistence/pom.xml</a>                                      ✅ hsqldb sin version/scope (hereda del BOM)
├── <a href="../../../webapp/pom.xml">webapp/pom.xml</a>                                           ✅ hsqldb AUSENTE (correcto)
├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java">webapp/.../config/WebConfig.java</a>                         ✅ hbm2ddl=validate, @DependsOn("flyway"), JpaTransactionManager
├── <a href="../../../webapp/src/main/webapp/WEB-INF/web.xml">webapp/.../WEB-INF/web.xml</a>                               ❌ H-OSIV (OpenEntityManagerInViewFilter habilitado)
├── models/src/main/java/.../models/
│   ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Product.java">Product.java</a>                                         ✅ todo LAZY, @Transient hidratado por service, created_at insertable=false
│   ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/User.java">User.java</a>                                            ✅ deactivatedBy entity-FK, favorites LAZY documentado, @Convert role
│   ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Rent.java">Rent.java</a>                                            ✅ 5×@ManyToOne LAZY, flags reminderSent/returnReminderSent
│   ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Review.java">Review.java</a>                                          ✅ @ManyToMany images LAZY + @OrderColumn (single-owner)
│   └── (Block, Price, Image, Location, ProductView, Report, AdminAction, ProductDeliverySpot, RatingSummary) ✅ todos LAZY
├── persistence/src/main/java/.../persistence/
│   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java">ProductJpaDao.java</a>                                   ❌ H-COUNT (count COUNT(*) sobre join de precios) · ✅ 1+1, LIKE escape, OR parentizado
│   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java">RentJpaDao.java</a>                                      ✅ 1+1 en toda paginación, OR/AND parentizado y comentado
│   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java">ReviewJpaDao.java</a>                                    ✅ modelo 1+1 + initializeImages (HHH000104 evitado), em.flush
│   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java">ImageJpaDao.java</a>                                     ⚠️ C-STALETODO (TODO obsoleto líneas 95-97) · ✅ copyImage in-DB
│   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java">UserJpaDao.java</a>                                      ✅ dirty-check + em.flush en cada write
│   └── (Block, Price, Favorite, ProductImages, ProductView, Report, AdminAction, Location, ProductDeliverySpot) ✅ patrones verificados
└── persistence/src/test/java/.../persistence/
    ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java">RentJdbcDaoTest.java</a>                                 ❌ C-STALETEST (stub muerto de un DAO eliminado)
    └── (14 *JpaDaoTest.java)                                ✅ flush correcto (en DAO) / persist/executeUpdate inmediatos
</pre>

---

## TABLA DE HALLAZGOS

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| H-OSIV | MEDIA | Config / N+1 | `OpenEntityManagerInViewFilter` habilitado enmascara N+1 en vistas | `web.xml:39-45` |
| H-COUNT | MEDIA | Persistencia / Paginación | `findByCriteria` cuenta `COUNT(*)` sobre join de precios → `totalCount` inflado con filtro de moneda | `ProductJpaDao.java:288-293` |
| C-STALETEST | BAJA | Higiene / Testing | `RentJdbcDaoTest.java` es un stub muerto de un DAO ya eliminado | `RentJdbcDaoTest.java:1-4` |
| C-STALETODO | BAJA | Higiene | TODO obsoleto: su precondición ("once User is a Hibernate entity") ya se cumplió | `ImageJpaDao.java:95-97` |

> **No se reportan como hallazgos** (verificados como correctos): EAGER en cascada, `@Async`+lazy, modelo 1+1, precedencia OR/AND, FK con `Long` pelado, `.size()` sobre lazy, contador manual vs `@Formula`, tests sin `em.flush()`, cron no idempotente, `hsqldb` scope compile, `@PreAuthorize` en services, `java.sql.*` fuera de persistence, paridad de schema. Ver [§ Fortalezas verificadas](#fortalezas-verificadas-trampas-tp2-evitadas).

---

## H-OSIV — `OpenEntityManagerInViewFilter` habilitado enmascara N+1 en las vistas

**Severidad:** MEDIA
**Estado:** ⬜ pendiente (decisión de equipo)

**Localización:** [`webapp/.../WEB-INF/web.xml:39-45`](../../../webapp/src/main/webapp/WEB-INF/web.xml)

**Problema:**
El filtro OSIV mantiene el `EntityManager`/sesión Hibernate abierto durante todo el render de la vista (se registra **antes** de `springSecurityFilterChain`, línea 99, así que envuelve todo el request). Ventaja: ninguna navegación lazy en el JSP tira `LazyInitializationException`. **Desventaja:** **oculta el N+1**. Si un JSP navega una relación lazy NO traída por el `JOIN FETCH` del modelo 1+1 (p. ej. `product.getProvider().getName()` sobre un `Product` que llegó por un camino que no hidrató `provider`), Hibernate dispara queries extra **en silencio** durante el render, en vez de fallar. Esto está en tensión directa con la prioridad central del TP2 de la cátedra (detección de N+1): la disciplina de DAO acá es excelente *precisamente* para no depender de OSIV, pero con OSIV encendido una regresión futura no falla ruidosamente en dev y puede llegar al corrector.

**Código actual:**
```xml
<!-- web.xml:38-45 — OSIV envuelve el request entero -->
<filter>
    <filter-name>openEntityManagerInViewFilter</filter-name>
    <filter-class>org.springframework.orm.jpa.support.OpenEntityManagerInViewFilter</filter-class>
</filter>
<filter-mapping>
    <filter-name>openEntityManagerInViewFilter</filter-name>
    <url-pattern>/*</url-pattern>
</filter-mapping>
```

**Fix propuesto:**
No es un fix mecánico obligatorio — es una **decisión arquitectónica**. Dos caminos defendibles:
- **(Recomendado) Desactivar OSIV** (quitar el filtro). Como los DAOs ya hidratan todo lo que la vista necesita con `JOIN FETCH` (modelo 1+1), cualquier acceso lazy accidental en un JSP pasaría a tirar `LazyInitializationException` en dev y se detectaría antes de entregar. Requiere una pasada de QA por las vistas para confirmar que ninguna depende hoy de un lazy-in-view no hidratado.
- **(Conservador) Mantener OSIV pero documentarlo**: dejar un comentario en `web.xml` explicando que es una red de seguridad y que la fuente de verdad anti-N+1 sigue siendo el `JOIN FETCH` del DAO, no OSIV. Útil si el equipo prefiere no arriesgar regresiones de render cerca de la entrega.

**Archivos a modificar:**
- [`webapp/src/main/webapp/WEB-INF/web.xml`](../../../webapp/src/main/webapp/WEB-INF/web.xml) — quitar (o comentar/justificar) el `openEntityManagerInViewFilter`.

**Justificación:**
- **`docs/correcciones-cohorte.md §4.1 #2/#3` y `§4.3`** — el N+1 y la paginación sin modelo 1+1 son las trampas estrella del TP2 (*error conceptual grave*, detectadas en >10 grupos). OSIV es exactamente el mecanismo que permite que un N+1 pase desapercibido en el render.
- **`docs/guidelines.md §Data Access & Performance`** — *"Avoid N+1 query patterns. … Controllers and services must be aware of query efficiency."* OSIV reduce la presión para que esa conciencia se mantenga.
- **Nota honesta:** la cátedra **no lista OSIV explícitamente** como finding en `docs/`. Por eso es MEDIA-arquitectónico ("riesgo/tensión"), no *error grave*. Es el ítem más defendible de "conviene mirar".

---

## H-COUNT — `findByCriteria` infla `totalCount` con filtro de moneda (COUNT(*) sobre join de precios)

**Severidad:** MEDIA
**Estado:** ⬜ pendiente — **a verificar en prod** (PostgreSQL)

**Localización:** [`ProductJpaDao.java:288-293`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java) (con `buildPricesJoinForCount`, líneas 331-335)

**Problema:**
La query de **count** del catálogo (`findByCriteria`) hace `SELECT COUNT(*) FROM products p` + `buildPricesJoinForCount`, que cuando hay filtro de moneda agrega un `INNER JOIN prices pr ON pr.product_id = p.id AND pr.price_from <= CURRENT_DATE AND (pr.price_to IS NULL OR pr.price_to > CURRENT_DATE)`. Ese join puede matchear **más de una fila de precio por producto** (el precio default `price_to IS NULL` **y** un precio especial activo, ambos en la moneda filtrada) ⇒ `COUNT(*)` cuenta ese producto **dos veces** ⇒ `totalCount` queda inflado. La query de **ids** (contenido), en cambio, usa `EFFECTIVE_PRICE_JOIN`, que selecciona **una sola** fila efectiva por producto. Resultado: `totalCount` > productos reales ⇒ número de páginas inflado ⇒ el usuario puede aterrizar en páginas vacías al final — justo el síntoma que la cátedra marca en paginación.

Hay además un **mismatch de borde** menor: el join del count usa `price_to > CURRENT_DATE` mientras el subquery efectivo usa `price_to >= CURRENT_DATE`; un especial que termina exactamente hoy entra al contenido pero no al count.

**Código actual:**
```java
// ProductJpaDao.java:288-293 — count
final Query countQuery = em.createNativeQuery(
        "SELECT COUNT(*) FROM products p" + buildPricesJoinForCount(criteria) + where);
...
// líneas 331-335 — el join que puede matchear N filas por producto
private static String buildPricesJoinForCount(final CatalogCriteria criteria) {
    if (criteria.getCurrencies().isEmpty()) return "";
    return " INNER JOIN prices pr ON pr.product_id = p.id"
            + " AND pr.price_from <= CURRENT_DATE AND (pr.price_to IS NULL OR pr.price_to > CURRENT_DATE)";
}
```

**Fix propuesto:**
```java
// Opción A (mínima): contar productos distintos, no filas del join
"SELECT COUNT(DISTINCT p.id) FROM products p" + buildPricesJoinForCount(criteria) + where
// Opción B (alineación semántica): que el count use el MISMO criterio de precio efectivo
//   que la query de ids (EFFECTIVE_PRICE_JOIN), no un join laxo que matchea default+especial.
```
La Opción A es de una línea y elimina el doble conteo. La Opción B además corrige el borde `>`/`>=`. Confirmar primero con un caso real: producto con default + especial activo en la misma moneda, filtrando por esa moneda.

**Archivos a modificar:**
- [`ProductJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java) — `findByCriteria` (count) y/o `buildPricesJoinForCount`.
- Agregar test de persistencia: `testFindByCriteriaWhenCurrencyFilterAndProductHasDefaultAndSpecial...` asertando que `totalCount` == cantidad de productos distintos.

**Justificación:**
- **`docs/pagination-and-search.md §Anti-patterns`** — *"`pag=999` muestra página 7 con resultados vacíos en lugar de clampear"* y *"asegurar metadata de paginación (`totalCount`) correcta"*. Un `totalCount` inflado produce exactamente páginas vacías al final.
- **`docs/testing.md §Pagination Tests`** — *"In every pagination scenario, assert all pagination metadata (`pageNumber`, `pageSize`, `totalCount`)"*: la regla existe precisamente para cazar este tipo de discrepancia count↔content.
- **Alcance honesto:** es una correctitud de SQL adyacente a la migración (la query se reescribió como nativa durante el trabajo JPA), no una de las trampas Hibernate del §4. Se reporta porque cae dentro del catálogo paginado, que es área sensible para el corrector.

---

## C-STALETEST — `RentJdbcDaoTest.java` es un stub muerto de un DAO eliminado

**Severidad:** BAJA
**Estado:** ⬜ pendiente

**Localización:** [`persistence/src/test/.../RentJdbcDaoTest.java:1-4`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java)

**Problema:**
El archivo quedó como comentario de 4 líneas tras migrar `RentJdbcDao`→`RentJpaDao` (ya no existe ningún `RentJdbcDao.java` en `src/main`). Es ruido de repo: un test sin métodos que apunta a una implementación inexistente.

**Código actual:**
```java
package ar.edu.itba.paw.persistence;
// Tests de la implementación legacy JDBC reemplazada por RentJpaDao.
// Ver RentJpaDaoTest para la suite activa.
```

**Fix propuesto:** Eliminar el archivo (`git rm RentJdbcDaoTest.java`). La suite activa es `RentJpaDaoTest.java`.

**Archivos a modificar:**
- [`RentJdbcDaoTest.java`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java) — borrar.

**Justificación:**
- **`docs/anti-patterns.md §Repository hygiene` / §estilo** — *"Tests comentados (delete them or fix them)"* y *"Pushear … tests comentados"* figuran en el checklist negativo. `docs/testing.md` además exige no dejar `*Test.java` stale.

---

## C-STALETODO — TODO obsoleto en `ImageJpaDao` (su precondición ya se cumplió)

**Severidad:** BAJA
**Estado:** ⬜ pendiente

**Localización:** [`ImageJpaDao.java:95-97`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java)

**Problema:**
El TODO dice *"once User is a Hibernate entity, replace grantAccess and hasAccess native queries with @ManyToMany(fetch = LAZY) on Image.authorizedUsers"*. `User` **ya es** `@Entity` (líneas 29-30 de `User.java`), así que la precondición se cumplió. El `image_access` se sigue manejando con SQL nativo: funciona y no es bug, pero el comentario quedó desactualizado y describe un trabajo que hoy ya es posible.

**Fix propuesto:** O bien (a) modelar `image_access` como `@ManyToMany(fetch = LAZY)` en `Image` (consistente con `User.favorites`) y eliminar los native queries, o (b) si se prefiere mantener el SQL nativo por simplicidad, **borrar el TODO** para que no induzca a error. Decisión de equipo; el SQL nativo actual es funcionalmente correcto.

**Archivos a modificar:**
- [`ImageJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java) — actualizar/eliminar el TODO (líneas 95-97).

**Justificación:**
- **`docs/correcciones-cohorte.md §4.1 #4`** — *"Foreign keys mapeadas con `Long xId` … Mapear con `@ManyToOne`/`@ManyToMany`, no con id pelado"*. El TODO apunta en esa dirección; mantenerlo vigente o cerrarlo evita ambigüedad sobre el estado del mapeo.

---

## Fortalezas verificadas (trampas TP2 evitadas)

Esto **no es relleno**: es el núcleo del veredicto. Cada ítem fue verificado contra el checklist de `docs/correcciones-cohorte.md §4.1` / `docs/anti-patterns.md`. La migración los cumple.

| # | Trampa cátedra (TP2) | Estado | Evidencia |
|---|---|---|---|
| 1 | **`@Async` + relación lazy sin materializar** (§4.1 #1, *conceptual grave*) | ✅ EVITADO | `RentServiceImpl.buildEmailPayload(rentId)` resuelve todo sincrónicamente en el thread del request; los ~17 métodos `@Async` de `EmailServiceImpl` reciben `RentEmailPayload`/primitivos, nunca entidades. `ReportServiceImpl:95-125` resuelve `email`/`name`/`title` antes del dispatch. `ProductViewServiceImpl.recordView` toma `Long` + `REQUIRES_NEW`. `User.favorites` documenta el hazard (líneas 125-128). |
| 2 | **Paginación sin modelo 1+1** (§4.1 #2, *conceptual grave*) | ✅ EVITADO | `ProductJpaDao` (count → ids nativos → `loadProducts` con `JOIN FETCH provider/location`), `RentJpaDao.fetchByIds` (`JOIN FETCH product/provider/block/renter`), `ReviewJpaDao` (`initializeImages` como 2ª query, con cita explícita a `HHH000104`). |
| 3 | **`FetchType.EAGER` en cascada** (§4.1 #3, *conceptual grave*) | ✅ EVITADO | `grep EAGER` en `models/`+`persistence/`+`services/` = **0 resultados**. Todas las relaciones (`@ManyToOne`/`@OneToMany`/`@ManyToMany`/`@OneToOne`) son `LAZY`. |
| 4 | **FK con `Long xId` pelado** (§4.1 #4) | ✅ EVITADO | `Product.provider`/`location`, `Rent.product/block/renter`, `User.deactivatedBy` (con comentario explicando la decisión), `Review.rent` — todas `@ManyToOne`/`@JoinColumn`. |
| 5 | **`.size()` sobre colección lazy** (§4.1 #5) | ✅ EVITADO | Los `.size()` en services son sobre listas en memoria (logging, sizing de `ArrayList`) o sobre result-lists de queries, no sobre colecciones lazy de entidades. Conteos vía `COUNT(...)`/subqueries. |
| 6 | **Contador mantenido por varios DAOs vs `@Formula`** (§4.1 #6) | ✅ EVITADO | `rating`/`ratingCount` son `@Transient` derivados por agregación batch `GROUP BY` (`ReviewJpaDao.findRatingSummariesByProductIds`), hidratados por el service. **No** hay columna desnormalizada escrita por dos DAOs. |
| 7 | **Precedencia `OR`/`AND` sin paréntesis** (§4.1 #7, *grave*) | ✅ EVITADO | `RentJpaDao:225-227` y `:451-454` parentizan el `OR` con comentario explícito; `ProductJpaDao.appendCurrencyAndPriceClause`/`appendCategoryFiltersClause` envuelven cada OR-enumeration en `(...)`. |
| 8 | **Tests Hibernate sin `em.flush()`** (§4.1 #8) | ✅ MANEJADO | Los writes con dirty-checking flushean **en el DAO** (`UserJpaDao.updatePassword:201`, `updateProfile:211`, `updateName:218`, etc.). Los `executeUpdate()` (JPQL bulk) y `em.persist` (IDENTITY) impactan la BD inmediatamente. Por eso `UserJpaDaoTest` asierta con `JdbcTestUtils` sin flush en el test y **ve** el write. `Review`/`Report`/`AdminAction`/`Location`/`ProductDeliverySpot` tests sí incluyen flush donde aplica. |
| 9 | **Cron sin flag idempotente** (§4.1 #9, *grave*) | ✅ EVITADO | `RentServiceImpl.sendUpcomingRentReminders` marca `reminderSent`/`returnReminderSent` (flags separados) **dentro de la misma `@Transactional` y ANTES** del dispatch `@Async`, con comentario que cita el finding. `markReminderSent`/`markReturnReminderSent` vía `executeUpdate`. |
| 10 | **`hsqldb` scope `compile` en webapp** (§4.1 #10, *conceptual*) | ✅ EVITADO | `hsqldb` está sólo en `persistence/pom.xml` (sin version/scope, hereda `test` del BOM del padre, `pom.xml:169`). **Ausente** de `webapp/pom.xml`. |
| 11 | **`@PreAuthorize`/`SecurityContextHolder` en services** (§4.1 #11) | ✅ EVITADO | Cero usos reales en `services/`; los hits del grep son **comentarios** que explican que el ownership vive en el controller (`@PreAuthorize`). |
| 12 | **Layering: DAO ajeno / `java.sql.*` fuera de persistence** | ✅ LIMPIO | Cada `*ServiceImpl` inyecta exactamente su propio DAO. Cero `import java.sql.*` en `models`/`services`/`*-contracts`. |
| 13 | **`hbm2ddl.auto` peligroso + paridad de schema** | ✅ CORRECTO | `WebConfig:219` = `validate`; `@DependsOn("flyway")` corre migraciones y luego Hibernate valida. `schema.sql` (HSQLDB) contiene todas las columnas/tablas recientes (`created_at`, `deactivation_source`, `deactivated_by_user_id`, `review_images`, `product_delivery_spots`, `status_before_review`, `reminder_sent`, `return_reminder_sent`, `exchange_rates`, `image_access`). |
| 14 | **HHH000104 (`setMaxResults` + `JOIN FETCH` colección)** | ✅ EVITADO | Los 3 casos de `setMaxResults`+`JOIN FETCH` (`ProductView.product`, `AdminAction.adminUser`, `Review.rent/renter/product`) son **to-one** (seguros). La única colección (`Review.images`) se trae en query aparte. |
| 15 | **LIKE sin escapar `%`/`_`** (reincidente TP1 — `correcciones-cohorte §2.1`) | ✅ CORREGIDO | `ProductJpaDao:121-124` y `:395-398` escapan `\`, `%`, `_` y usan `ESCAPE '\'`. |

---

## Reincidencias TP1→TP2 — estado

| Finding TP1 (Grupo 10, `correcciones-cohorte §2.1`) relacionado con persistencia | Estado en la migración |
|---|---|
| `LIKE` no escapa `%`/`_` | ✅ corregido (ver Fortaleza #15) |
| Ciclos llamando al DAO (N+1) | ✅ resuelto con modelo 1+1 + `JOIN FETCH` |
| `RowMapper` duplicado / reconstruir entidad de otro dominio inline (`ReviewJdbcDao`) | ✅ N/A — al pasar a Hibernate desaparecen los `RowMapper`; `Review.rent.renter` es navegación de entidad, sin reconstrucción manual |
| Tests con `AtomicReference + doAnswer` (= `Mockito.verify`) | ⬜ fuera de scope de este dictamen (es de services, no de la capa JPA) — verificar aparte con `/gp` |

---

## Apéndice A — Hallazgos NO cerrados

Ninguno descartado. Este dictamen es read-only (no se aplicaron fixes). Los 4 hallazgos quedan ⬜ pendientes de decisión del equipo. `H-OSIV` y `C-STALETODO` son explícitamente decisiones arquitectónicas, no fixes mecánicos.

## Apéndice B — Verificación de build

**No ejecutada.** Esta fue una auditoría **estática** (sólo lectura). No se corrió `mvn clean install` ni `mvn test`. El análisis de `em.flush()` (Fortaleza #8) se realizó leyendo el código de `UserJpaDao` + `UserJpaDaoTest` end-to-end, no ejecutando la suite.

**Recomendado antes de entregar:** `mvn clean test` para confirmar que la suite de persistencia pasa en verde tras cualquier fix de `H-COUNT` / borrado de `C-STALETEST`.

## Apéndice C — Glosario de referencias

- **`PAW_Directives.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md`
- **`CLAUDE.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/CLAUDE.md`
- **`docs/correcciones-cohorte.md`** — [§4 TP2 Hibernate/JPA + §5 checklist](../../../docs/correcciones-cohorte.md)
- **`docs/anti-patterns.md`** — [trampas TP2 (Hibernate/JPA)](../../../docs/anti-patterns.md)
- **`docs/pagination-and-search.md`** — [modelo 1+1, metadata de paginación](../../../docs/pagination-and-search.md)
- **`docs/guidelines.md`** — [§Data Access & Performance (N+1)](../../../docs/guidelines.md)
- **`docs/testing.md`** — [§Pagination Tests, em.flush](../../../docs/testing.md)
- **Wiki** — `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/` (`concepts/hibernate-jpa.md`, `sources/correcciones-segunda-entrega.md` — leer `wiki/index.md` para navegar).
- **Planes de migración** — [`0_Plans/persistence/`](../../persistence/) (Block, Favorite, Rent, ProductImages, block-product-ref, image-bytes-lazy).

---

*Auditoría estática. 4 hallazgos (0 críticos · 0 altos · 2 medios · 2 bajos). La migración Hibernate/JPA evita todas las trampas TP2 de la cátedra; prioridad de revisión: `H-COUNT` (correctitud de paginación) y `H-OSIV` (decisión arquitectónica).*
