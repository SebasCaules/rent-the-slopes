# Parte A — Hibernate/JPA en el proyecto (transversal)

> 🏠 [Índice del dossier](../DEMO_DOSSIER.md) · 📂 [Archivos referenciados](archivos-referenciados.md). Citas como `Archivo.java:línea`.
>
> Estos 8 temas son el corazón de lo que el profe va a picar. Explicados una vez acá; cada feature los referencia.

## A.1 — Todo es `FetchType.LAZY` por default; dónde se materializa

- **Confirmado por grep: cero `EAGER` en `models/`.** Las 30+ relaciones declaran `fetch = FetchType.LAZY` explícito. Ejemplos: `Product.java:36,46` (provider, location), `Rent.java:30,34,38,46,50` (product/block/renter + pickupSpot + paymentImage), `User.java:54,108,134` (`@OneToOne` profilePicture, `@ManyToOne` deactivatedBy, `@ManyToMany` favorites), `Review.java:34,55`, `Report.java:30,34`.
- **Por qué:** una página de 20 productos con `EAGER` en `provider`→`User`→favoritos+imágenes dispara ~100-200 queries (trampa TP2 documentada). `LAZY` corta la cascada de raíz.
- **Dónde se materializa — 3 ejemplos reales (siempre en el DAO, con `JOIN FETCH`):**
  - `ProductJpaDao.findByIdsOrdered` (`ProductJpaDao.java:563-569`): `JOIN FETCH p.provider JOIN FETCH p.location` — cards del catálogo sin N+1.
  - `RentJpaDao.fetchByIds` (`RentJpaDao.java:598-606`): `JOIN FETCH r.product p JOIN FETCH p.provider JOIN FETCH r.block JOIN FETCH r.renter`.
  - `ReviewJpaDao.findByProductId` (`ReviewJpaDao.java:41`): `JOIN FETCH r.rent rent2 JOIN FETCH rent2.renter JOIN FETCH rent2.product`.
- **Caso "LAZY + FK plana sin cargar el blob":** `User.java:58-60` mapea `profilePictureId` como `@Column(insertable=false, updatable=false)` aparte del `@OneToOne profilePicture` LAZY → arma la URL `/images/{id}` sin tocar el BLOB de `Image`.

**P/R del profe**
- *¿Cómo evitan el N+1 si todo es lazy?* → La disciplina anti-N+1 vive en el DAO con `JOIN FETCH` / modelo 1+1; lazy es solo el default seguro. OSIV es red de seguridad, no la estrategia (A.5).
- *¿Algún EAGER justificado?* → Ninguno. `grep EAGER models/` da vacío; cualquier carga ansiosa es puntual con `JOIN FETCH`.

## A.2 — Patrón de paginación 1+1 (IDs paginados → `JOIN FETCH ... WHERE id IN (:ids)` → reordenar)

- **Mecánica (3 queries lógicas):** (1) `COUNT` para `totalCount`/clamp; (2) query que trae **solo los IDs** de la página (`setFirstResult`/`setMaxResults`); (3) query con `JOIN FETCH` filtrada por `WHERE id IN :ids` que rehidrata. Java reordena por la lista de IDs.
- **DAOs que lo usan:** `AdminActionJpaDao.findByCriteria` (`:91-104`), `ReportJpaDao.findByCriteria/findByProductId/findAwaitingProviderResponse` (`:100-118,140-154,262-276`), `ProductJpaDao.findByProvider/findByCriteria` (+`findByIdsOrdered` `:558-573`), `RentJpaDao.getRentsAs*/findDashboardRentsAs*` (vía `fetchByIds`), `ReviewJpaDao.findByProductId`, `UserJpaDao.searchPaginated`.
- **Por qué evita la paginación in-memory (HHH000104):** `JOIN FETCH` de una **colección** + `setMaxResults` en la misma query no puede paginar en SQL (el JOIN multiplica filas) → Hibernate trae todo a memoria y pagina en Java (warning `HHH000104`). El 1+1 pagina sobre una query escalar de IDs (sin JOIN), así el `LIMIT/OFFSET` baja a SQL.
- **Excepción válida (to-one):** `RentJpaDao.findByProduct` (`:550-565`) hace `JOIN FETCH r.block JOIN FETCH r.renter` directo porque ambos son `@ManyToOne` → no multiplica filas → `setMaxResults` seguro sin 1+1. Comentario explícito en `:552-553`.

**P/R del profe**
- *¿Por qué no `JOIN FETCH` directo con `setMaxResults` en las listas?* → Varias fetchean colecciones o multiplican filas; el 1+1 garantiza `LIMIT` en SQL. Donde es to-one puro lo hacemos directo (`findByProduct`).
- *¿Cómo conservan el orden tras el `IN (:ids)`?* → SQL no garantiza orden en `IN`; reordenamos en Java por la lista de IDs (`findByIdsOrdered`) o repetimos `ORDER BY` en la query de fetch.

## A.3 — `@Transient` + hidratación en service (no `@OneToMany`/`@Formula`)

- **Campos `@Transient` de `Product`** (`Product.java:94-123`): `pickupSpots`, `imageIds` (solo IDs, **nunca** los bytes), `effectivePrice`, `defaultPrice`, `effectiveSpecialPrices`, `rating`, `ratingCount`. `Review.java:68` ídem con `imageIds`.
- **Por qué NO `@OneToMany`:** una colección mapeada se cargaría por entidad (N+1 / HHH000104 al paginar) y arrastraría datos que la card no necesita. `imageIds` es `List<Long>` y no `List<Image>` para que el agregado **nunca transporte el BLOB**.
- **Por qué NO `@Formula` para `rating`/`ratingCount`:** lo dice el comentario `Product.java:113-118` — eran dos subqueries `@Formula` correlacionadas, una por cada `Product` materializado (costo dominante al re-renderizar `/my-listings`). Reemplazadas por **una agregación bulk por página**.
- **Cómo hidrata en batch:** ratings con `ReviewJpaDao.findRatingSummariesByProductIds` (`:150-156`, un `GROUP BY` por página, default `(0.0,0)`); image IDs de reviews con `hydrateImageIds` (`:60-80`, proyección nativa `SELECT review_id, image_id` que nunca toca `images`); image IDs de productos vía `ProductImageService.findByProductIds()`.

**P/R del profe**
- *¿`rating` es columna denormalizada?* → No, sigue siendo derivado (nunca se persiste). Solo cambió la granularidad: agregación por página en vez de `@Formula` por fila.
- *¿Por qué `imageIds` y no `List<Image>`?* → El agregado solo necesita IDs para armar `/images/{id}`; cargar `Image` traería el BLOB. Los bytes los sirve `ImageController` de a uno.

## A.4 — `em.getReference` vs `em.find` — FK sin SELECT

- **`em.getReference(Entity.class, id)`** devuelve un **proxy** sin pegarle a la BD: setea una FK al persistir sin cargar la entidad. `RentJpaDao.createRent` (`:46-49`, Product/Block/renter/PickupSpot), `ReportJpaDao.create`, `AdminActionJpaDao.create`, `ProductViewJpaDao.save`, `ReviewJpaDao.save`, `ProductJpaDao.createProduct` (`:106-107`).
- **`em.find(Entity.class, id)`** sí ejecuta el SELECT: `ProductJpaDao.findById` (`:117`), `RentJpaDao.findById`, etc. Variante con lock: `ProductJpaDao.findByIdForUpdate` (`:140`) → `em.find(..., LockModeType.PESSIMISTIC_WRITE)` = `SELECT ... FOR UPDATE`.

**P/R del profe**
- *¿Por qué `getReference` y no `find` al crear un Rent?* → Solo necesito la FK, no los datos; `getReference` evita 3-4 SELECTs y deja un proxy que Hibernate resuelve a la FK al insertar.
- *¿Riesgo?* → Si la entidad no existe puede tirar `EntityNotFoundException` al usarse; acá los FKs siempre existen (IDs validados por la capa web/form).

## A.5 — `@Transactional` solo en services; OSIV como red de seguridad; `@Async` y ThreadLocal

- **`@Transactional` solo en services** (nunca DAO ni controller). Write sin flags, read `readOnly = true`.
- **OSIV deliberado como red de seguridad** (no estrategia): `web.xml` registra `OpenEntityManagerInViewFilter` mapeado a `/*`. El comentario `web.xml:38-45` es explícito: red de seguridad para que un acceso lazy accidental en una vista no explote; la disciplina anti-N+1 real vive en los DAOs (JOIN FETCH / 1+1).
- **`@Async` NO hereda tx/SecurityContext/Locale:** corre en otro thread → la sesión Hibernate ya no está (lazy → `LazyInitializationException`), `SecurityContextHolder`/`LocaleContextHolder` vacíos. Solución:
  - **Payload plano materializado dentro de la tx:** `RentServiceImpl.buildEmailPayload` (`:913-939`) resuelve product/renter/provider y arma un `RentEmailPayload` con strings ya calculados + el `Locale` de **cada destinatario** (`renter.getPreferredLanguage()`). El método `@Async` solo lee del payload.
  - **Dispatch `afterCommit`:** `RentServiceImpl.afterCommit` (`:400-411`) registra el envío con `TransactionSynchronization.afterCommit()` → el mail se manda **después** del commit (no se manda mail de una reserva que rollbackeó); sin tx activa (tests) corre inline.
  - **Locale del destinatario, no del actor:** si A reserva el producto de B, B recibe el mail en el idioma de B.

**P/R del profe**
- *¿OSIV no es un anti-patrón?* → Lo usamos como red de seguridad explícita y documentada (`web.xml:38-45`), no para tapar N+1. La paginación 1+1 y los `JOIN FETCH` resuelven el N+1 en el DAO.
- *¿Cómo evitan `LazyInitializationException` en `@Async`?* → Materializamos un payload plano dentro de la tx y lo pasamos al método async; nunca navegamos lazy desde el thread async. El envío va en `afterCommit`.

## A.6 — Queries nativas PostgreSQL en `ProductJpaDao` (CTEs `generate_series`/`ROW_NUMBER`)

- **Dónde:** `computeRentTotals` (`:454-496`) y `findPagedRentTotalsByCriteria` (sort `TOTAL_PRICE`, `:505-555`) usan CTEs `DAYS_CTE`/`RANKED_CTE`/`TOTALS_CTE` (`:70-95`): `generate_series` expande el rango a una fila por día, `ROW_NUMBER() OVER (PARTITION BY producto,día ORDER BY precedencia)` elige el precio efectivo por (producto, día), y se suma. Sort cross-currency normaliza a USD con `LEFT JOIN exchange_rates`.
- **Por qué nativa y no JPQL:** `generate_series`, window functions y CTEs no existen en JPQL. La alternativa sería calcular el total día-a-día en Java (N+1 + lógica fuera de SQL).
- **Sutileza Hibernate:** `CAST(... AS date)` y no `::date` porque el parser lee el segundo `:` de `::` como named-param.
- **Implicancia para tests HSQLDB:** estas dos rutas son **PostgreSQL-only** y no tienen test de persistencia HSQLDB (excepción concedida por la cátedra, comentarios `:63-64,452,503`). HSQLDB corre con `sql.syntax_pgs=true` (compat parcial), suficiente para el resto del DAO.

**P/R del profe**
- *¿Por qué SQL nativo rompe la portabilidad de tests?* → `generate_series`/`ROW_NUMBER` son PostgreSQL; HSQLDB no los soporta. Lo marcamos como excepción y testeamos el resto con HSQLDB.
- *¿No es lógica de negocio en el DAO?* → La regla de precedencia (`Price.EFFECTIVE_ORDER`) es single-source-of-truth; expresarla en SQL evita un N+1 día-a-día y saca la decisión "qué precio aplica" de la vista.

## A.7 — Paréntesis explícitos en `WHERE` dinámicos (`OR`/`AND`)

- **Por qué importa:** `WHERE a AND b OR c` evalúa como `(a AND b) OR c` y puede fugar datos (caso real del corrector).
- **Ejemplo bien parentizado** — `RentJpaDao.existsRenterPendingAction` (`:266-269`): `WHERE r.renter.id = :renterId AND (r.status = :approved OR (r.status = :paymentAccepted AND r.block.blockTo <= :today))`. Comentario `:265`: "Parentheses are explicit so the OR cannot swallow the renter-id filter."
- Otro: `RentJpaDao.hasRentsInStatuses` (`:506-510`). En los `buildWhereClause` dinámicos de `ProductJpaDao` (`appendCurrencyAndPriceClause:679-698`, `appendCategoryFiltersClause:706-724`) cada rama OR va en su propio `(...)`.

**P/R del profe**
- *¿Cómo garantizan precedencia en WHERE armados con StringBuilder?* → Cada grupo OR se parentiza explícitamente y los métodos `exists*` lo documentan. Nunca `AND ... OR ...` plano.

## A.8 — `em.flush()` en TESTS antes de asserts `JdbcTestUtils` (no en DAOs)

- **Confirmado por grep: cero `em.flush()` en los DAOs (`persistence/src/main/java`).** Los flush viven en los tests (ej. `ProductImagesJpaDaoTest.java:66,83,102,117`) justo antes de cada `JdbcTestUtils.countRowsInTableWhere(...)`.
- **Por qué:** sin `flush()`, el write JPA queda en el first-level cache y todavía no bajó como SQL; `JdbcTestUtils` lee la BD por JDBC crudo (fuera de la sesión) → contaría 0 filas (falso verde, error grave del corrector). `em.flush()` fuerza el SQL a la BD.
- **Por qué en el test y no en el DAO:** el DAO no debe forzar flush (rompe el batching de Hibernate y mete una preocupación de testing en producción). Patrón documentado en `fix-a03-em-flush-in-tests-not-daos.md`.

**P/R del profe**
- *¿Por qué el assert necesita `flush`?* → `JdbcTestUtils` lee por JDBC fuera de la sesión; sin flush el INSERT vive en el cache y la BD está vacía → assert falso-verde.
- *¿Por qué no flushear en el DAO?* → Forzaría sincronización en producción rompiendo el batch; el flush es necesidad del test.
