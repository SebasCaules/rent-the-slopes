# TESTING — Fixes auditoría H-xx (Tiers 0–3, hallazgos sin asignar)

> Documento acumulativo: una sección por bloque, agregada al cerrar cada uno.
> Cada fix lista **cómo probarlo** (manual y/o automático). Comandos siempre desde la raíz del repo.
> Análisis frontend siempre contra `localhost:8080` (nunca pawserver).

**Bloques cubiertos hasta ahora:** B · E · C · H · G · I · J · K · L · M  — **(completo: 30 findings + 5 refutados)**

---

## Hallazgos refutados / ya cerrados (sin cambio de código)

Verificados contra el código actual el 2026-06-09. No aparecen en ningún commit.

| Finding | Veredicto | Evidencia |
|---|---|---|
| H-10 (`RentJpaDao` concatena SQL por string) | **Ya arreglado** | `RentJpaDao.getRentsAsRenter` normaliza el filtro con `EnumSet.allOf` y bindea `:userId`/`:statuses` como named params en JPQL y native; `updateStatus` es JPQL parametrizado. No queda concatenación condicional. |
| H-86 (`BlockJpaDaoTest` sin tests de `findManualByProduct`/`deleteBlock`) | **Ya arreglado** | Los 4 tests existen (`testFindManualByProductWhen*`, `testDeleteBlockWhen*`) — hoy adaptados a la firma nueva del Bloque B. |
| H-27 (price-sort según date-range duplicado controller/service) | **Ya arreglado** | SSOT en `ProductServiceImpl.effectiveCatalogOrderBy(requested, hasDateRange)`; `CatalogController` solo consume el resultado. |
| H-39 (`cancelRent` exige APPROVED, renter atrapado en PENDING) | **Ya arreglado** | `RentServiceImpl.cancelRent` acepta `PENDING` y `APPROVED` (`if (from != APPROVED && from != PENDING) throw`); la UI muestra el botón cancelar en PENDING (`rent-action-panel.tag:315` — "renter can cancel while waiting"). |
| H-69 (`mockPickupSpots()` con `Mockito.lenient()`) | **Descartado (falso positivo)** | `docs/testing.md` § "Strict stubs and lenient()" sanciona exactamente este uso: stub compartido necesario en algunos tests y no en todos. El helper es opt-in por test y lleva comentario explicativo. |

---

## Bloque B — `Fix: H-03` (BlockJpaDao cross-aggregate)

### Qué cambió

`BlockJpaDao` leía la tabla `rents` (agregado de `RentDao`) en 3 queries — violación de "una tabla = un DAO" (`docs/guidelines.md`). Ahora:

- `RentDao`/`RentJpaDao` ganan `findBlocksByProductAndStatuses(productId, statuses)` y `findRentedBlockIdsByProduct(productId)` (DISTINCT + ORDER BY) — las queries sobre `rents` viven en su DAO.
- `BlockDao`/`BlockJpaDao`: se elimina `getBlocksByProduct`; `findPauseBlocksByProduct` y `findManualByProduct` reciben `Collection<Long> rentedBlockIds` como lista de exclusión (queries puras sobre `blocks`).
- `BlockServiceImpl` orquesta: pide los IDs rentados a `RentService` (ya estaba inyectado `@Lazy`, no se agregó ciclo nuevo) y se los pasa a `BlockDao`. Constante `ACTIVE_RENT_STATUSES` (PENDING/APPROVED/PAYMENT_PENDING/PAYMENT_ACCEPTED).
- **La interfaz pública `BlockService` no cambió** — `PausesController` y `ProductAvailabilityController` intactos.

### Archivos tocados

- `persistence-contracts/.../RentDao.java` (+2 métodos)
- `persistence/.../RentJpaDao.java` (+2 impls)
- `service-contracts/.../RentService.java` (+2 métodos)
- `services/.../RentServiceImpl.java` (+2 passthroughs)
- `persistence-contracts/.../BlockDao.java` (firma nueva, −1 método)
- `persistence/.../BlockJpaDao.java` (reescrito sin tocar `rents`)
- `services/.../BlockServiceImpl.java` (orquestación)
- `persistence/src/test/.../BlockJpaDaoTest.java` (11 tests movidos afuera, 4 adaptados)
- `persistence/src/test/.../RentJpaDaoTest.java` (+13 tests)
- `services/src/test/.../BlockServiceImplTest.java` (stubs adaptados)

### Tests automáticos

```bash
mvn test -pl persistence -Dtest='BlockJpaDaoTest,RentJpaDaoTest'
mvn test -pl services -Dtest=BlockServiceImplTest
```

- `RentJpaDaoTest`: 11 tests `testFindBlocksByProductAndStatusesWhen*` (uno por status del populator) + 2 `testFindRentedBlockIdsByProductWhen*`.
- `BlockJpaDaoTest`: pause/manual ahora pasan la lista de exclusión explícita (`[]` para producto 23; `[1,16,17,18]` para producto 1).

### Prueba manual (localhost)

1. Abrir el detalle de un producto con reservas activas → el calendario debe seguir mostrando **bloqueadas** las fechas de reservas PENDING/APPROVED/PAYMENT_PENDING/PAYMENT_ACCEPTED y las pausas manuales (endpoint de detalle usa `getBlockedDateRanges`).
2. Como provider, ir a **gestionar pausas** de un producto (`/products/{id}/pauses`): las pausas manuales se listan igual que antes y se pueden crear/borrar.
3. Crear una pausa manual que pise una reserva activa → debe rechazar con conflicto (esa regla ya pasaba por `RentService.hasConflictingRent` y no cambió).
4. Verificación de regresión: una reserva CANCELLED/REJECTED **no** bloquea el calendario (igual que antes).

---

## Bloque E — `Fix: H-30 H-32 H-48` (modal quote · sizeless desde server · skip special==default)

### Qué cambió

- **H-30** — `modal.tag` recomputaba el total de la reserva en JS (`modalEffectiveAmount`/`modalQuoteRange`). Ahora, al confirmar fechas, hace `fetch` al endpoint ya existente `GET /products/{id}/quote` (URL inyectada por JSP en `data-quote-url`) y renderiza total + desglose desde el JSON; se borró el cálculo local. Un guard de secuencia descarta respuestas de un request viejo. El símbolo de moneda sale de un `data-attr` renderizado por JSP (prepara H-64). **No se tocó `calendar-shared.js`** (Tiago).
- **H-32** — `publish-form.js` hardcodeaba `SIZELESS_GROUPS = ['EQUIPMENT','ACCESSORIES']`. Ahora el server agrega `sizelessGroups` (derivado de `Category.usesSize()`) al config JSON vía `PublicationFormOptionsHelper.buildSizelessGroups`; el JS lee `config.sizelessGroups`. SSOT en el enum, no en el JS.
- **H-48** — Dedup autoritativo server-side: en `ProductServiceImpl` (`createProductShell` + `updateProduct`) se saltean los special prices cuyo amount == precio default vigente (no-op), **antes** de los loops de persistencia, preservando la semántica de tombstones. El modal JS queda solo como UX de confirmación.

### Archivos tocados

- `webapp/.../WEB-INF/tags/modal.tag` (H-30)
- `webapp/.../util/PublicationFormOptionsHelper.java` (H-32)
- `webapp/.../assets/js/publish-form.js` (H-32)
- `services/.../ProductServiceImpl.java` (H-48)
- `services/src/test/.../ProductServiceImplTest.java` (H-48: +2 tests)

### Tests automáticos

```bash
mvn test -pl services -am -Dtest=ProductServiceImplTest -Dsurefire.failIfNoSpecifiedTests=false
```

- `testCreateProductWhenSpecialPriceEqualsDefaultSkipsIt` y `testUpdateProductWhenSubmittedSpecialEqualsNewDefaultSkipsIt` — usan strict-stubs como assert implícito (si el special se persistiera, el stub no-usado haría fallar el test).

### Prueba manual (localhost)

1. **H-30** — Abrir el detalle de un producto, elegir un rango de fechas en el modal. El total mostrado debe coincidir con el quote del server (probar un rango que cruce un precio especial: el total refleja el desglose por segmento, no un precio plano). Cambiar las fechas rápido varias veces: nunca queda pegado un total de un rango anterior.
2. **H-32** — En publicar/editar, seleccionar una categoría sin talle (EQUIPMENT/ACCESSORIES): el selector de talles se oculta/deshabilita igual que antes (ahora la lista viene del server).
3. **H-48** — Publicar/editar un producto cargando un precio especial con el **mismo** monto que el default vigente: no se persiste una fila de special redundante (verificable en la tabla `prices`).

---

## Bloque C — `Fix: H-76 H-78 H-79` (eliminar PAYMENT_EXPIRED · SSOT auto-expirable)

### Qué cambió

- **H-76** — `PAYMENT_EXPIRED` era un estado huérfano: ninguna transición lo escribía (los flujos `expirePayment`/`expireRent` ya no existen). Se elimina por completo:
  - `models/.../RentStatus.java`: se quita el valor. `valuesForDashboardCategory` no necesita cambio (itera sobre `values()`); se actualiza el comentario de `RentDashboardCategory` (bucket EXPIRED).
  - `RentServiceImpl.computeProgressBar`: se quita el `case PAYMENT_EXPIRED` (caía en el mismo grupo terminal que `EXPIRED`/`PAYMENT_CANCELLED`).
  - Vistas: `rent-status-badge.tag` (se borra la rama; `PAYMENT_ACCEPTANCE_EXPIRED` sigue reusando el modificador CSS `payment-expired`), `rent-action-panel.tag` (2 condiciones `or PAYMENT_EXPIRED` simplificadas), `manage.jsp` (rama tip4, var huérfana `step4PaymentExpiredText`, snapshot block, comentario).
  - i18n: 5 keys × 3 locales eliminadas (`enum.rent-status.payment-expired`, `manage.step4.panel.payment_expired`, `rent.status.badge.payment-expired`, `rentCard.outcome.payment-expired.{renter,provider}`). Las `rentCard.outcome.*` se resolvían dinámicamente por slug (`rent-card.tag:117`), así que sin el valor del enum quedan huérfanas.
  - Schema/datos: `schema.sql` (HSQLDB test) saca el valor del `CHECK chk_rent_status`; **migración `V58__drop_payment_expired_status.sql`** (forward-only) hace `UPDATE rents SET status='EXPIRED' WHERE status='PAYMENT_EXPIRED'` + recrea el constraint sin el valor. Las migraciones aplicadas V2/V9/V28 **no se tocan**.
  - Fixtures: rent 20 (producto 31) pasa de `PAYMENT_EXPIRED` → `EXPIRED` en `populator.sql` y `test.sql` (mismo dashboard category, mismo resultado en los tests). Se elimina el test redundante `testFindBlocksByProductAndStatusesWhenBlockHasPaymentExpiredRentReturnsEmpty` + su constante (el caso EXPIRED ya lo cubre producto 32).
- **H-78/H-79** — SSOT del set auto-expirable del cron: constante `AUTO_EXPIRABLE = List.of(PENDING, APPROVED, PAYMENT_PENDING)` en `RentServiceImpl`, usada por la query del cron (Paso 1) y documentada en lockstep con el switch de `expiredStateFor` (que cubre exactamente ese set; el `default: throw` queda como fail-fast). Comentario explícito de idempotencia: toda transición sale del set (los destinos `EXPIRED`/`PAYMENT_ACCEPTANCE_EXPIRED` no están en `AUTO_EXPIRABLE`), por eso el cron no reprocesa.

### Archivos tocados

- `models/.../enums/RentStatus.java` · `models/.../enums/RentDashboardCategory.java`
- `services/.../RentServiceImpl.java`
- `persistence/src/main/resources/db/migration/V58__drop_payment_expired_status.sql` (nuevo)
- `persistence/src/test/resources/schema.sql` · `populator.sql` · `test.sql`
- `persistence/src/test/.../RentJpaDaoTest.java` (−1 test, −1 constante)
- `webapp/.../tags/rent-status-badge.tag` · `rent-action-panel.tag`
- `webapp/.../views/rent/manage.jsp`
- `webapp/.../i18n/messages.properties` · `messages_en.properties` · `messages_fr.properties`

### Tests automáticos

```bash
mvn test                      # build completo en reactor: 898 tests, 0 fallos
# o focalizado:
mvn test -pl persistence -am -Dtest='RentJpaDaoTest,BlockJpaDaoTest' -Dsurefire.failIfNoSpecifiedTests=false
mvn test -pl services    -am -Dtest='RentServiceImplTest,ProductStatisticsServiceImplTest' -Dsurefire.failIfNoSpecifiedTests=false
```

- Suite completa: **898 tests, 0 failures / 0 errors / 0 skipped**. `RentJpaDaoTest` 77 (−1), `RentServiceImplTest` 82, `ProductStatisticsServiceImplTest` 4.
- El cambio de schema + fixtures se valida en cada test de persistencia: si el `CHECK` o el populator quedaran inconsistentes, todos los tests de DAO fallarían al cargar `schema.sql`.

### Prueba manual (localhost)

1. **Regresión de display** — Abrir una reserva en estado terminal `EXPIRED` y otra `PAYMENT_ACCEPTANCE_EXPIRED` en `/rents/{id}/manage`: el badge, la barra de progreso (paso 4 en error) y el panel de acción se renderizan igual que antes; el badge de `PAYMENT_ACCEPTANCE_EXPIRED` conserva su estilo (reusa el modificador CSS `payment-expired`).
2. **Cron auto-expire** — Una reserva `PENDING`/`APPROVED` cuyo `block_from` es mañana se auto-expira a `EXPIRED`; una `PAYMENT_PENDING` a `PAYMENT_ACCEPTANCE_EXPIRED`. Correr el job dos veces seguidas no la vuelve a tocar (idempotente: el destino no está en `AUTO_EXPIRABLE`).
3. **Migración (deploy)** — En una BD con filas `PAYMENT_EXPIRED` legacy, aplicar V58 las convierte a `EXPIRED` y el nuevo `CHECK` rechaza inserts con el valor viejo.

---

## Bloque H — `Fix: H-22` (email dispatch diferido a after-commit)

### Qué cambió

`RentServiceImpl` disparaba sus 12 `emailService.send*` **dentro** de la transacción. Como el envío es `@Async` (fire-and-forget en otro thread), el mail podía salir aunque la transacción terminara en **rollback** — se notifica al usuario de un cambio que nunca se persistió.

Fix: helper privado `afterCommit(Runnable)`:
- Si hay una sincronización de transacción activa (`TransactionSynchronizationManager.isSynchronizationActive()`), registra el dispatch en `TransactionSynchronization.afterCommit()` → el mail solo sale si la TX commitea.
- Si no hay sincronización activa (tests de servicio con Mockito, o una llamada fuera de `@Transactional`), ejecuta el `Runnable` en el acto — preserva el comportamiento previo y deja los tests intactos.

El **payload se sigue construyendo dentro de la TX** (materializa relaciones lazy con la sesión Hibernate abierta); solo el dispatch se difiere. Los 12 sitios envueltos: `sendRentRequest`, `sendRentDecisionToRenter`, `sendPaymentAccepted`, `sendPaymentInitiated`, `sendReturnInitiated`, `sendReturnConfirmed`, `sendRentCancelled`, `sendPaymentCancelled` (acciones), y `sendRentExpired`, `sendRentReminder`, `sendReturnReminder`, `sendReturnLate` (cron). En el cron, diferir además cierra un agujero de doble-mail: si el job rollbackea, las iteraciones ya exitosas no mandan mail (y su flag de idempotencia tampoco se commitea, así que el próximo tick reintenta limpio).

`spring-tx` ya estaba disponible en `services` (lo usa `@Transactional`); no se agregó dependencia.

### Archivos tocados

- `services/.../RentServiceImpl.java` (helper `afterCommit` + 2 imports + 12 dispatches envueltos)

### Tests automáticos

```bash
mvn test -pl services -am -Dtest=RentServiceImplTest -Dsurefire.failIfNoSpecifiedTests=false
```

- `RentServiceImplTest`: **82 tests, 0 fallos** (sin cambios). En los tests no hay sincronización de TX activa, así que `afterCommit` corre el dispatch inline → cada assert de comportamiento (Rent devuelto, transición de estado, contadores del cron) sigue valiendo. La rama de diferido real (TX activa) es garantía del framework Spring y se valida manualmente (no se unit-testea para no acoplar el test al `TransactionSynchronizationManager` — sería testear implementación).

### Prueba manual (localhost)

1. **Happy path** — Crear una reserva, aprobarla, iniciar/aceptar pago, etc.: cada acción sigue mandando su mail (revisar el log `INFO`/SMTP). El mail llega **después** de que la operación commitea.
2. **Rollback no manda mail** — Forzar un fallo después de la mutación pero antes del commit (p. ej. simular una excepción en una capa posterior dentro del mismo `@Transactional`): el mail **no** debe salir. Antes del fix sí salía.
3. **Cron** — Correr el job de recordatorios/auto-expire: los mails salen al commitear el job; si el job falla a mitad, ninguna iteración manda mail (y se reintenta en el próximo tick sin doble-envío).

---

## Bloque G — `Fix: H-12 H-13 H-14 H-15` (agregaciones de stats Java → SQL)

### Qué cambió

Cinco métodos de stats materializaban filas y agregaban en Java (streams/`merge`/`.size()`). Ahora agregan en SQL nativo; el Java solo mapea las filas ya agregadas a las keys del modelo (`YearMonth`). Contratos y consumidor (`ProductStatisticsServiceImpl`) **sin cambios** — mismas firmas y retornos.

- **H-12** `RentJpaDao.avgRentDurationDaysByProduct` → `AVG(CAST(b.block_to - b.block_from AS INTEGER) + 1)` con `JOIN blocks`. PostgreSQL devuelve un entero de la resta de DATE directamente; HSQLDB (`sql.syntax_pgs=true`) devuelve un `INTERVAL`, así que el `CAST(... AS INTEGER)` explícito lo coacciona a un conteo de días — y es un no-op inofensivo en PostgreSQL. `AVG` sobre cero filas es `NULL` → `Optional.empty()`. (La forma sin CAST tiraba `incompatible data types in combination` en HSQLDB — confirmado y corregido con el CAST que sugería el plan.)
- **H-13** `RentJpaDao.countRepeatRenters` → `SELECT COUNT(*) FROM (… GROUP BY renter_id HAVING COUNT(*) >= 2) t`. El `GROUP BY`/`HAVING` ya estaba en SQL; lo que se va es el `List.size()` en Java.
- **H-14** `RentJpaDao.sumRevenueByProductPerMonth` + `findMonthsWithCompletedRents` → `EXTRACT(YEAR/MONTH FROM b.block_to)` + `SUM(r.total_price)` con `GROUP BY` (y `DISTINCT` para los meses). El bucket por mes lo hace SQL; Java arma el `YearMonth` desde `(year, month)` ya agrupados.
- **H-15** `ProductViewJpaDao.sumViewsByProductPerMonth` → ídem con `SUM(pv.view_count)` sobre `last_viewed_at`.
- Status `IN`: se bindea la lista de `.name()` (mismo patrón ya usado en `getRentsAsRenter`). Helper privado `finishedStatusNames()` en `RentJpaDao`.
- Limpieza: import `ChronoUnit` quitado de `RentJpaDao` (ya no se usa).

### Archivos tocados

- `persistence/.../RentJpaDao.java` (4 métodos a SQL nativo + helper `finishedStatusNames`, −import)
- `persistence/.../ProductViewJpaDao.java` (1 método a SQL nativo)

### Tests automáticos

```bash
mvn test -pl persistence -am -Dtest='RentJpaDaoTest,ProductViewJpaDaoTest' -Dsurefire.failIfNoSpecifiedTests=false
# o build completo:
mvn test    # 898 tests, 0 fallos
```

- Cada método ya tenía cobertura read positiva **y** negativa contra `populator.sql` (`testSumRevenueByProductPerMonthWhen{Has,No}…`, `testFindMonthsWithCompletedRentsWhen{Has,No}…`, `testAvgRentDurationDaysByProductWhen{Has,No}…`, `testCountRepeatRentersWhen{Some,No}…`, `testSumViewsByProductPerMonthWhen{Has,No}…`). Como las firmas/retornos no cambiaron, esos tests validan el refactor a SQL sin necesidad de tests nuevos.
- **Portabilidad:** la suite corre contra HSQLDB en modo `sql.syntax_pgs=true`. `EXTRACT(YEAR/MONTH …)`, `SUM`, `COUNT` y `COUNT(*)` sobre subquery son estándar (válidos en PostgreSQL y HSQLDB). El único punto sensible (resta de fechas en H-12) quedó cubierto por el `CAST` y verificado por los 2 tests de `avgRentDuration`.

### Prueba manual (localhost)

1. Abrir la página de estadísticas de un producto con varias reservas finalizadas (`/products/{id}/stats`): el promedio de duración, el revenue mensual, los meses con reservas, los repeat renters y las vistas mensuales deben coincidir con los valores esperados (mismos números que antes del refactor — es equivalencia, no cambio de comportamiento).
2. Producto sin reservas finalizadas / sin vistas: las secciones muestran sus estados vacíos (promedio ausente, mapas vacíos, 0 repeat renters).

---

## Bloque I — `Fix: H-55 H-56` (doble lookup en validator · N+1 de slugs)

### Qué cambió

- **H-55** — `ReactivatableAccountValidator` hacía `findByEmail(email)` **+** `verifyPassword(email, pw)`, y `verifyPassword` adentro vuelve a hacer `findByEmail` → **dos lookups** a la BD por validación. Fix: nuevo `UserService.findByEmailAndPassword(email, raw) → Optional<User>` con **un solo** lookup (devuelve el user sólo si el password matchea, vacío si el email no existe **o** el password es incorrecto). El validator lo usa una vez. Se preserva el orden anti-enumeración (credenciales primero: email desconocido y password incorrecto colapsan en el mismo error `credentials`, sin revelar el estado de la cuenta). `verifyPassword` se mantiene (lo sigue usando `CurrentPasswordMatchesValidator`).
- **H-56** — `CatalogController.resolveLocationSlugs` hacía N `findBySlug` en un loop (un query por slug). Fix: nuevo `LocationDao.findBySlugs(Collection<String>)` → `WHERE l.slug IN :slugs ORDER BY l.name ASC` (un query), expuesto por `LocationService.findBySlugs` (passthrough). El controller limpia null/blank y llama una sola vez. Input vacío/null → lista vacía (sin `IN ()` inválido).

### Archivos tocados

- `service-contracts/.../UserService.java` (+`findByEmailAndPassword`)
- `services/.../UserServiceImpl.java` (+impl: un lookup + `filter` por match)
- `webapp/.../validators/ReactivatableAccountValidator.java` (usa el método nuevo, un lookup)
- `persistence-contracts/.../LocationDao.java` · `persistence/.../LocationJpaDao.java` (+`findBySlugs`)
- `service-contracts/.../LocationService.java` · `services/.../LocationServiceImpl.java` (+passthrough)
- `webapp/.../controller/CatalogController.java` (`resolveLocationSlugs` → un `findBySlugs`)
- `persistence/src/test/.../LocationJpaDaoTest.java` (+4 tests) · `services/src/test/.../UserServiceImplTest.java` (+6 tests)

### Tests automáticos

```bash
mvn test    # build completo (contratos cambiados): 908 tests, 0 fallos
mvn test -pl persistence -am -Dtest=LocationJpaDaoTest -Dsurefire.failIfNoSpecifiedTests=false
mvn test -pl services    -am -Dtest=UserServiceImplTest -Dsurefire.failIfNoSpecifiedTests=false
```

- **H-56** `LocationJpaDaoTest` (read, populator): `testFindBySlugsWhen{AllExist…OrderedByName, SomeMatchReturnsOnlyExisting, NoneMatchReturnsEmpty, EmptyInputReturnsEmpty}`. El test de orden pasa los slugs fuera de orden y assertea ids exactos `[Bariloche(1), Mendoza(3)]` (verifica el `ORDER BY name ASC`). Passthrough de service sin test (regla cátedra).
- **H-55** `UserServiceImplTest` (Mockito): 6 tests de `findByEmailAndPassword` espejando los de `verifyPassword` — match → user presente (id+email), mismatch → vacío, user inexistente → vacío, email null → vacío, password null → vacío, email con espacios/mayúsculas → normaliza y devuelve user. Sin `Mockito.verify`: se assertea el `Optional` devuelto.

### Prueba manual (localhost)

1. **H-55** — Intentar reactivar una cuenta auto-desactivada (form de login/reactivación): con password correcto y cuenta self-desactivada, reactiva; con password incorrecto **o** email inexistente, muestra el mismo error de credenciales (no revela si la cuenta existe). Cuenta baneada por admin con credenciales correctas → error "no self".
2. **H-56** — En el catálogo, seleccionar varias ubicaciones a la vez (`?location=bariloche&location=mendoza`): los productos filtran por todas; en el log de Hibernate se ve **un** `... slug in (?, ?)` en lugar de N selects por slug.

---

## Bloque J — `Fix: H-18 H-19 H-20 H-51 H-53 H-54` (favoritos/reviews paginación + isFavorite)

### Qué cambió

- **H-19** — `FavoriteJpaDao.findProductIdsByUser` paginado contaba e incluía productos `DELETED` → `totalCount` inflado y página corta (después la hidratación los filtraba). Fix: filtrar `status <> DELETED` en **ambas** queries (la COUNT JPQL con `p.status <> :deleted`, y la native con `JOIN products pr` + `pr.status <> :deleted`). Fixture nuevo en `populator.sql`: user 2 favoritea el producto 17 (DELETED) → debe excluirse.
- **H-54** — `FavoriteServiceImpl.getFavorites` usaba `productService.findByIds` (sin orden garantizado). Fix: nuevo `ProductService.findByIdsOrdered(List<Long>)` que reusa la hidratación de `findByIds` pero preserva el orden del `IN` (los ids de favoritos vienen `ORDER BY product_id ASC`). `findByIds` se refactoreó para compartir un helper `hydrateProducts` (mismo comportamiento).
- **H-18** — `FavoriteServiceImpl.getFavorites` sólo clampeaba el piso. Fix: clamp superior — si `page > totalPages && totalCount > 0`, refetch de la última página (regla cátedra: clamp, no página vacía).
- **H-20** — `ReviewServiceImpl.getReviewsByProduct`: mismo clamp superior.
- **H-51** — `AdminController.bulkResolve`: en error de validación re-renderizaba con `page=1` hardcodeado. Fix: `@RequestParam page` (default 1) en el POST + `<input type="hidden" name="page">` en el form del JSP, preservado en el re-render. `BindingResult` se mantiene inmediatamente después del `@Valid`.
- **H-53** — `ProductController.renderProductDetail` (path de error del POST `rentProduct`) no seteaba `isFavorite`. Fix: recibe `loggedUser` (el caller ya lo tiene) y resuelve `isFavorite` igual que el GET.

### Archivos tocados

- `persistence/.../FavoriteJpaDao.java` · `persistence/src/test/resources/populator.sql` · `persistence/src/test/.../FavoriteJpaDaoTest.java`
- `service-contracts/.../ProductService.java` · `services/.../ProductServiceImpl.java`
- `services/.../FavoriteServiceImpl.java` · `services/src/test/.../FavoriteServiceImplTest.java`
- `services/.../ReviewServiceImpl.java` · `services/src/test/.../ReviewServiceImplTest.java`
- `webapp/.../controller/AdminController.java` · `webapp/.../views/admin/reports-by-product.jsp`
- `webapp/.../controller/ProductController.java`

### Tests automáticos

```bash
mvn test    # build completo: 911 tests, 0 fallos
```

- **H-19** `FavoriteJpaDaoTest.testFindProductIdsByUserPaginatedExcludesDeletedFavorites` (read, populator): user 2 tiene 4 filas de favoritos (1,2,3 ACTIVE + 17 DELETED); assertea `totalCount == 3` y page 2 (size 2) = `[3]` — prueba que **ambas** queries filtran DELETED (si no, el count sería 4 y la page 2 tendría `[3, 17]`). Los tests existentes de user 2 (first/second page) también pasan a guardar implícitamente la exclusión.
- **H-18** `FavoriteServiceImplTest.testGetFavoritesWhenPageBeyondLastClampsToLastPage` (Mockito): page 5 de un resultado de 1 página refetchea la última (assertea pageNumber=1 + content). El test existente `…HasFavoritesReturnsPage` se actualizó a stubear `findByIdsOrdered` (H-54).
- **H-20** `ReviewServiceImplTest.testGetReviewsByProductWhenPageBeyondLastClampsToLastPage` (Mockito): análogo para reviews.
- Sin `Mockito.verify`: se assertea el `Page` devuelto (pageNumber + content).

### Prueba manual (localhost)

1. **H-19/H-18/H-54** — En `/favorites` con varios productos favoriteados (alguno luego eliminado): el contador y la paginación reflejan sólo los no-eliminados, sin páginas cortas; los productos salen en orden estable. Pedir una página más allá de la última (`?page=99`) cae en la última página, no en una vacía.
2. **H-20** — En el detalle de un producto con reviews, `?page=99` en la lista de reviews muestra la última página.
3. **H-51** — En `/admin/reports/by-product/{id}` parado en la página 2, enviar el bulk-resolve con un error de validación (ej. razón vacía): la página re-renderiza en la **página 2** con los errores inline, no salta a la 1.
4. **H-53** — Estando logueado, en el detalle de un producto favoriteado, enviar el form de reserva con un error (ej. fechas inválidas): al re-renderizar, el corazón sigue marcado como favorito.

---

## Bloque K — `Fix: H-37 H-38 H-64 H-65` (i18n: fr keys · exception handler · currency symbol · orphan sweep)

### Qué cambió

- **H-37** — `messages_fr.properties` no tenía 3 keys que sí estaban en es/en: `NotNull.rentForm.pickupSpotId`, `modal.pickupSpot.label`, `manage.selectedPickupSpot.label`. Agregadas (con la traducción fr).
- **H-38** — El mensaje hardcodeado "Ocurrió un error…" ya se había sacado (F-23): `PublishProductForm`/`ReviewForm` lanzan `ImageProcessingException(cause)`. Faltaba el handler: se agregó `@ExceptionHandler(ImageProcessingException.class)` en `GlobalExceptionHandler` → `error/500` (i18n) con `LOGGER.error`. Es un 500 (no input de usuario): la imagen ya pasó `@ValidProductImages`/`@ValidReviewImages`; el fallo es un IOException leyendo el multipart. Se borró el constructor `(String, Throwable)` muerto (sólo se usa el cause-only).
- **H-64** — `Currency` tenía los símbolos hardcodeados en el modelo (`US$`/`AR$`/`EUR€`) vía `getSymbol()` — equivalente al baneado `getDisplayName()`. Migrado a i18n: keys `currency.symbol.{usd,ars,eur}` (es/en/fr, mismo literal en todos los locales). Se borró `getSymbol()` + el campo `symbol` del enum, y `currencySymbol` de `QuoteResponse` (estaba muerto: el modal renderiza el total desde el data-attr `data-currency-symbol`, no desde el JSON del quote). Los **17 sitios EL** `${...currency.symbol}` en 8 archivos (rent-card.tag, product-card.tag, detail.jsp, availability.jsp, statistics/product.jsp, manage.jsp, editProduct.jsp, replicate.jsp, catalog.jsp) se migraron a `<spring:message code="currency.symbol.${...slug}" var="..."/>`. **No se tocó `calendar-shared.js`** (Tiago): su mapa compacto se sigue alimentando con los literales `US$`/`AR$`/`EUR€` (= valores i18n), así que sigue funcionando.
- **H-65** — Sweep de keys huérfanas: script temporal (en `/tmp`, **borrado al terminar** — regla de carpetas-auditoría solo-`.md`) que cruzó cada key de `messages.properties` contra **todos** los módulos (`webapp` + `services` + contracts + models + persistence; los emails referencian sus codes en `EmailServiceImpl`, no en webapp). Protegidos: prefijos de Bean Validation (`NotBlank.`, `Size.`, `Pattern.`, `typeMismatch.`, …), `enum.*` (messageCodes), y keys construidas dinámicamente (`code="prefijo.${…}"` o `"prefijo." +` en Java). De 1804 keys → **34 huérfanas confirmadas** (cada una verificada con grep en todo el repo: aparecían sólo en `0_Plans/*.md` de auditorías previas, en ningún `.jsp/.tag/.java/.js/.html`). Borradas de los 4 archivos de locale (es default está vacío → 0).

#### Keys huérfanas borradas (34)

`footer.destinations.title`, `footer.links.title`, `manage.renter.status.approved.body.noCbu`, `manage.review.footer.posted`, `manage.price.multiPeriod.note`, `admin.users.action.deactivate`, `admin.users.action.reactivate`, `admin.users.deactivate.flash.validation`, `admin.actions.filter.targetType`, `admin.actions.filters.chip.targetType`, `admin.reports.byProduct.flash.validationError`, `admin.report.detail.{history.empty, history.empty.title, history.empty.description, created, resolved, resolution, resolvedBy, history.title, action.title, flash.askValidationError}`, `product.share.copied`, `email.report-received.{preheader, cta}`, `email.report-submitted-admin.preheader`, `email.report-resolved-broadcast.preheader`, `email.report-reviewed-reporter.preheader`, `email.product-moderated.preheader`, `email.admin-invite.preheader`, `manage.provider.pending.cbu.warning.{title, body, link}`, `product.pickupSpots.{select, required}`.

### Archivos tocados

- `models/.../enums/Currency.java` (−`getSymbol`/campo) · `webapp/.../dto/QuoteResponse.java` (−`currencySymbol`)
- `webapp/.../controller/GlobalExceptionHandler.java` (+handler) · `webapp/.../exception/ImageProcessingException.java` (−constructor muerto)
- `webapp/.../i18n/messages.properties` · `messages_en.properties` · `messages_fr.properties` (H-37 fr · H-64 keys · H-65 borrados)
- `webapp/.../tags/product-card.tag` · `rent-card.tag`
- `webapp/.../views/catalog/catalog.jsp` · `edit/editProduct.jsp` · `products/availability.jsp` · `products/detail.jsp` · `rent/manage.jsp` · `replicate/replicateProduct.jsp` · `statistics/product.jsp`

### Tests automáticos

```bash
mvn test    # build completo: 911 tests, 0 fallos
```

- No hay tests nuevos: H-37/H-65 son i18n, H-38 es config de `@ControllerAdvice`, H-64 es refactor de presentación. El compile + suite (911) valida el lado Java (Currency, QuoteResponse, handler). **Verificación de las JSP** (no compiladas por `mvn test`): grep final confirma **cero** `getSymbol`/`${...currency.symbol}` residual en todo el repo — un residual sería 500 en render. La paridad de locales se mantiene (las 34 borradas salieron de los 3 archivos no vacíos).

### Prueba manual (localhost)

1. **H-64** — Recorrer catálogo (cards + filtro de rango de precio por moneda), detalle de producto (precio, modal de reserva con total, calendario), `/products/{id}/availability`, `/products/{id}/stats`, `/rents/{id}/manage`, editar y replicar producto (modal de conflicto de precios): el símbolo de moneda (US$/AR$/EUR€) se ve igual que antes en todos lados. Cambiar de idioma no cambia el símbolo (es el mismo literal). El calendario sigue mostrando los precios por día con su símbolo (calendar-shared.js intacto).
2. **H-38** — Forzar un fallo de lectura de imagen al publicar/reseñar (difícil de reproducir a mano; el handler garantiza `error/500` i18n en vez de stack trace).
3. **H-37** — Con locale `fr`, abrir el modal de reserva (label "Point de retrait *") y enviar sin elegir punto de retiro (error "Sélectionnez un point de retrait.").
4. **H-65** — Smoke general de las pantallas tocadas; ninguna debe mostrar `??key??` (todas las borradas estaban sin uso).

---

## Bloque L — `Fix: H-41 H-42 H-43 H-68 H-71` (cobertura + `updateStatus` no-void)

### Qué cambió

- **H-41** — `ProductServiceImpl.buildCategorySizeFilters` no tenía test. Agregados **6 tests** AAA (lógica pura, sin stubs): categorías null → mapa vacío; categorías sin selección de talles → sets vacíos; talles válidos → se agregan; slug de categoría desconocido → ignorado; talle inválido para la categoría (`eu-42` en `JACKET`) → salteado; categoría sin talle (`HELMET`) → ignora los talles provistos. Cada uno comparte el mapa esperado completo y lo compara exacto.
- **H-43** — `ProductService.updateStatus` era `void` → ahora devuelve `Product` (regla cátedra: no pelear con `void`, devolver un valor asertable). Como `Product` no tiene `setStatus` y el DAO hacía un `UPDATE` masivo (bypassa la persistence context → la entidad cargada para los guards quedaba stale), se cambió `ProductJpaDao.updateStatus` a **mutación de entidad**: `em.find` (reusa la entidad que el service ya cargó, sin query extra) + `setStatus` (dirty-checking → un UPDATE al flush) + `return`. Se agregó `Product.setStatus` (consistente con los setters existentes). Contratos `ProductDao`/`ProductService` `void`→`Product`. Los 4 callers que ignoran el retorno (`EditProductController`, pause/resume/delete en el service) compilan sin cambios. El test `testUpdateStatusWhenResumeWithPickupSpotSucceeds` pasó de `assertDoesNotThrow` a assertar el retorno (`status == ACTIVE`).
- **H-42** — `ProductJpaDaoTest`: `em.flush()` antes de los `JdbcTestUtils.countRowsInTableWhere` en los 5 tests de escritura (`updateProduct`, `updateStatus`, `updateStatusForLocation` ×3). Para `updateStatus` (ahora mutación de entidad) el flush es **necesario** (sin él, el cambio queda en el first-level cache y el assert leería stale); para los bulk (`updateProduct`/`updateStatusForLocation`) es la convención cátedra (no-op inofensivo). Esto hace que H-42 sea sustantivo, no ceremonial.
- **H-68** — `ProductJpaDaoTest` tenía **2 tests con doble Exercise** (`testFindByCriteriaOrdersByPrice{Asc,Desc}WithMixedCurrencies` llamaban `findByCriteria` dos veces — primera y última página). Partidos en **4 tests** de un solo Exercise (first-page / last-page por dirección). No era refutado (la exploración inicial del plan lo había dejado como "a verificar").
- **H-71** — El test `testFindByCriteriaWhenOutOfRangePageClampsToLastPage` ya assertaba la lista ordenada exacta (`NON_DELETED_PRODUCT_IDS_NEWEST_FIRST`); los `contains`/`!contains` (PAUSED presente, DELETED ausente) eran redundantes. Eliminados (la comparación exacta ya los cubre).
- **H-69** — Sin código: descartado (falso positivo), documentado en la tabla de refutados arriba.

### Archivos tocados

- `models/.../Product.java` (+`setStatus`)
- `persistence-contracts/.../ProductDao.java` · `persistence/.../ProductJpaDao.java` (`updateStatus` → `Product`, mutación de entidad)
- `service-contracts/.../ProductService.java` · `services/.../ProductServiceImpl.java` (`updateStatus` → `Product`)
- `persistence/src/test/.../ProductJpaDaoTest.java` (H-42 flush ×5 · H-71 ·  H-68 split)
- `services/src/test/.../ProductServiceImplTest.java` (H-43 test · H-41 ×6)

> `EditProductController` **no** se tocó: `productService.updateStatus(id, status);` ignora el nuevo retorno y compila igual.

### Tests automáticos

```bash
mvn test    # build completo (contratos + models cambiados): 919 tests, 0 fallos
```

- Total **919** (+8: 6 de `buildCategorySizeFilters` + 2 del split de H-68). `ProductJpaDaoTest` 112 (+2), `ProductServiceImplTest` 91 (+6).
- El cambio de comportamiento de H-43 (bulk → mutación de entidad en `updateStatus`) está validado por la suite completa: el test del DAO (con `em.flush`), el del service (asserta el retorno ACTIVE) y todos los tests que ejercitan los otros 3 callers (`markDeleted`/pause/resume) siguen verdes.

### Prueba manual (localhost)

1. **H-43** — Como provider, pausar / reactivar / eliminar una publicación desde `/my-listings`: las transiciones funcionan igual que antes (el controller redirige; el retorno nuevo no cambia el flujo). Reactivar una publicación sin punto de retiro sigue fallando (guard `MissingPickupSpotException`).
2. **H-41/H-42/H-68/H-71** — Sin impacto en runtime (solo tests). El catálogo con filtros de talle por categoría sigue comportándose igual (la lógica de `buildCategorySizeFilters` no cambió, solo se cubrió con tests).

---

## Bloque M — `Fix: H-05` (autoLogin no loguea cuentas deshabilitadas)

### Qué cambió

`AuthSupport.autoLogin` (usado tras verificar email / completar registro) seteaba el `SecurityContext` **sin** chequear el estado de la cuenta — un autoLogin manual **saltea** el gate del `AuthenticationProvider`, así que una cuenta deshabilitada (deactivada por admin, o self-deactivated) terminaba logueada al verificar su email. Fix (en `webapp.auth`, lugar permitido para tocar el `SecurityContext`):

- `autoLogin` pasó de `void` a **`boolean`**: tras `loadUserByUsername`, si `!userDetails.isEnabled()` devuelve `false` y **no** setea el contexto. `true` cuando sí estableció la sesión.
- `AuthUser.isEnabled()` = `isVerified() && isEnabled()`. En los 2 call sites el usuario ya está verificado (`VerifyEmailController` acaba de verificarlo; `LoginController` sólo llega a autoLogin cuando `requiresVerification()` es false = `user.isVerified()` true), así que el flag colapsa al de **deactivación** — el guard apunta exactamente a H-05 sin romper el manejo de "no verificado".
- `VerifyEmailController.verify`: usa el retorno → redirige a `/login` si `false` (el flash `verifySuccess` se mantiene: el email **sí** se verificó, sólo no se loguea). Si `true`, redirige a `/`.
- `LoginController` (post-registro): mismo patrón, `/login` si `false` (defensa en profundidad; un registro recién completado está habilitado, así que normalmente da `true`).
- **Flujo de reactivación intacto:** los 2 únicos callers de `autoLogin` son esos dos (grep). La reactivación de cuenta re-habilita **antes** y usa form-login estándar, no `autoLogin`, así que el guard no la afecta.

### Archivos tocados

- `webapp/.../auth/AuthSupport.java` (`autoLogin` void→boolean + guard)
- `webapp/.../controller/VerifyEmailController.java` · `webapp/.../controller/LoginController.java` (manejan el boolean)

### Tests automáticos

```bash
mvn test    # build completo: 919 tests, 0 fallos (webapp compila; sin tests en webapp por regla del proyecto)
```

- No hay tests nuevos: `webapp` no tiene tests (regla del proyecto — solo `persistence` y `services`). El cambio es de la capa web/seguridad; se valida por compilación + smoke manual.

### Prueba manual (localhost)

1. **Happy path** — Registrarse / verificar email de una cuenta normal (habilitada): queda logueada y aterriza en `/` (sin cambios respecto de antes).
2. **H-05** — Deshabilitar una cuenta (admin deactivate) que tenga un token de verificación pendiente, y abrir su link de verificación: el email queda verificado (flash de éxito) pero **no** se establece sesión → redirige a `/login`. Antes del fix, quedaba logueada pese a estar deshabilitada.

---

## Estado final

Los **10 bloques** (B · E · C · H · G · I · J · K · L · M) están implementados y verdes — **30 findings arreglados** + **5 refutados** documentados. Build completo: **919 tests, 0 fallos**. Cada bloque se commiteó por separado con su frase `Fix: H-xx …`.
