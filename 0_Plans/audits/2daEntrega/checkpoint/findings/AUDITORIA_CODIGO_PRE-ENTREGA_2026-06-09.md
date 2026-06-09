ESTADO: COMPLETA - 2026-06-09

# Auditoria de codigo pre-entrega - 2026-06-09

Scope: auditoria read-only sobre `services`, `persistence`, `webapp`, JSP/i18n, tests y build, tomando como guia `0_Plans/audits/2daEntrega/PLAN_CHEQUEO_PRE-ENTREGA.md` y `checkpoint/CHARTER.md`.

No se modifico codigo. Este archivo no reemplaza `S1-S4` ni `LEDGER.md`; deja una lista nueva de errores verificados fisicamente y falsos positivos/stale detectados.

## Resumen

| Severidad | Cantidad | Nota |
|---|---:|---|
| grave | 5 | 1 seguridad real, 2 ownership duplicado en service, 2 tests conceptualmente fragiles |
| medio | 12 | performance DAO, MIME spoofing, fechas JSP, tests, i18n |
| bajo | 4 | lenient, tests con doble exercise, version en poms hijos |
| falso-positivo/stale | 6 | hallazgos previos ya corregidos o no aplicables |

## Hallazgos abiertos

| ID | Sev | archivo:linea | Error | Fuente | Fix concreto | Confianza |
|---|---|---|---|---|---|---|
| AUD-01 | grave | `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:1082` | `replicateProduct` copia `sourceImageIds` enviados por el form sin validar que pertenezcan al `sourceProductId`. `@PreAuthorize` cubre ownership del producto fuente, no de cada imagen inyectada. | `docs/security.md` Ownership declarative at web boundary | Ignorar IDs posteados y obtener los IDs reales del producto fuente desde `ProductImageService`/DAO, o validar subset exacto antes de `imageService.copyImages(...)`. | alta |
| AUD-02 | grave | `services/src/main/java/ar/edu/itba/paw/services/PickupSpotServiceImpl.java:67` | `updateSpot` repite decision de ownership en service via `requireOwnedBy`, aunque `ProfileController.java:201` ya usa `@PreAuthorize("@pickupSpotAccessHandler.isOwner(...)")`. | `docs/security.md` Ownership / ACL one home | Dejar authorization solo en `@PreAuthorize` + access handler. El service debe recibir `spotId` y hacer solo reglas de negocio/path-integrity, no lanzar `ForbiddenException` como gate primario. | alta |
| AUD-03 | grave | `services/src/main/java/ar/edu/itba/paw/services/PickupSpotServiceImpl.java:75` | `removeSpot` duplica el mismo gate de ownership en service; viola "one declarative place per resource". | `docs/security.md` ACL - where each rule lives | Igual que AUD-02; conservar solo regla de negocio `PickupSpotInUseException`. | alta |
| AUD-04 | grave | `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java:1613` | `Mockito.verify(productDao, never())` explicito; testea implementacion, no comportamiento observable. | `docs/testing.md` Why no Mockito.verify / Mockito.spy | Eliminar `verify`; assertar excepciones/retornos observables. Si el metodo `void` no expone resultado, considerar devolver un outcome testeable. | alta |
| AUD-05 | grave | `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java:1639` | Test nominal de `updateStatus` usa solo `assertDoesNotThrow` sobre metodo `void`; no valida comportamiento observable. | `docs/testing.md` Metodos void / no Mockito.verify | Cambiar contrato para devolver estado/resultado o mover la verificacion fuerte a persistencia; evitar test vacio de "no explota". | alta |
| AUD-06 | medio | `services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java:133` | Test nominal de `deleteManualBlock` usa solo `assertDoesNotThrow` sobre metodo `void`. | `docs/testing.md` Service tests / metodos void | Hacer observable el resultado o quitar test pasamanos y cubrir el write en DAO con `JdbcTestUtils`. | alta |
| AUD-07 | medio | `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductImagesValidator.java:42` | Valida imagenes con `MultipartFile.getContentType()`, controlado por el cliente; permite MIME spoofing antes de persistir bytes. | `docs/forms-and-validation.md` Custom validators; patron correcto en `PaymentProofValidator.java:93` | Reusar `ImageService.detectContentType(bytes)` y allowlist real PNG/JPEG antes de aceptar. | alta |
| AUD-08 | medio | `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ReviewImagesValidator.java:42` | Misma validacion por header cliente para imagenes de reviews. | `docs/forms-and-validation.md` Custom validators | Mismo fix que AUD-07. | alta |
| AUD-09 | medio | `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProfilePictureValidator.java:34` | Foto de perfil valida tipo por `getContentType()` en vez de magic bytes. | `docs/forms-and-validation.md`; `PaymentProofValidator.java:93-99` | Mismo helper/servicio comun de magic bytes. | alta |
| AUD-10 | medio | `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:427` | `sumRevenueByProductPerMonth` trae cada renta y agrupa/suma por `YearMonth` en Java. Escala con cantidad de rentas, no con buckets mensuales. | `docs/anti-patterns.md` N+1 queries / JOINs en Java; `docs/guidelines.md` Data Access & Performance | Query agregada con `GROUP BY` por anio/mes y `SUM(totalPrice)`. | alta |
| AUD-11 | medio | `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:445` | `findMonthsWithCompletedRents` trae todos los `blockTo` y deduplica meses en Java. | `docs/guidelines.md` Data Access & Performance | `SELECT DISTINCT`/`GROUP BY` mensual en DAO. | alta |
| AUD-12 | medio | `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:459` | `avgRentDurationDaysByProduct` materializa todas las filas y calcula promedio en Java. | `docs/anti-patterns.md` pedir registros y filtrar/calcular en memoria | Mover promedio a SQL/JPQL y devolver solo el agregado. | alta |
| AUD-13 | medio | `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:509` | `countRepeatRenters` hace `GROUP BY ... getResultList().size()` en vez de `COUNT`. | `docs/guidelines.md` Data Access & Performance | Usar query de conteo sobre subquery/buckets de renters repetidos. | alta |
| AUD-14 | medio | `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductViewJpaDao.java:119` | `sumViewsByProductPerMonth` trae cada `lastViewedAt, viewCount` y suma por mes en Java. | `docs/anti-patterns.md` N+1 / joins en Java | Query agregada por anio/mes con `SUM(viewCount)`. | alta |
| AUD-15 | medio | `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJpaDao.java:30` | `addImages` calcula `MAX(position)` y luego inserta; dos transacciones concurrentes pueden asignar posiciones solapadas porque no hay lock/constraint de `(product_id, position)`. | `docs/guidelines.md` Data Access & Performance / atomicidad de write | Hacer insercion atomica (`INSERT ... SELECT max+row_number`) o bloquear el producto/relacion y agregar constraint si aplica. | media |
| AUD-16 | medio | `webapp/src/main/webapp/WEB-INF/views/admin/report-detail.jsp:422` | Fecha visible con `fn:substring` + `replace` sobre `LocalDateTime`; reintroduce string-hack prohibido. | `docs/views-and-jsp.md` Formateo de fechas | Usar `${pawfn:fmtDateTime(a.createdAt)}`. | alta |
| AUD-17 | medio | `webapp/src/main/webapp/WEB-INF/views/admin/report-detail.jsp:440` | Fecha de reporte con el mismo string-hack. | `docs/views-and-jsp.md` Formateo de fechas | Usar `${pawfn:fmtDateTime(report.createdAt)}`. | alta |
| AUD-18 | medio | `webapp/src/main/resources/i18n/messages_fr.properties` | Faltan keys FR presentes en default/en: `NotNull.rentForm.pickupSpotId`, `modal.pickupSpot.label`, `manage.selectedPickupSpot.label`; usuario FR cae al espanol default. | `docs/views-and-jsp.md` i18n / Reglas de i18n | Agregar traducciones FR para las 3 keys. | alta |
| AUD-19 | medio | `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java:1168,1192,1213,1233,1253` | Asserts `JdbcTestUtils` de writes sin `em.flush()` previo en `updateProduct`/`updateStatus`/`updateStatusForLocation`. | `docs/testing.md` Persistence DAO tests; `em.flush()` before write asserts | Insertar `em.flush()` entre cada write DAO y asserts de BD. | alta |
| AUD-20 | bajo | `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java:135` | Helper compartido usa `Mockito.lenient()` y oculta stubs muertos bajo strict stubs. | `docs/testing.md` Strict stubs / no lenient default | Stubear pickup spots solo en tests que lo ejercitan. | media |
| AUD-21 | bajo | `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java:2020` | Test de orden por precio ASC llama `findByCriteria` dos veces en el Exercise. | `docs/testing.md` Unit Boundaries | Separar primera y ultima pagina en tests independientes. | media |
| AUD-22 | bajo | `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java:2041` | Mismo doble Exercise para orden por precio DESC. | `docs/testing.md` Unit Boundaries | Separar en dos tests. | media |
| AUD-23 | bajo | `service-contracts/pom.xml:12` y poms hijos equivalentes | Modulos hijos redeclaran `<version>1.0-SNAPSHOT</version>` propia. | `docs/anti-patterns.md` Versiones de dependencias en poms hijos; `docs/setup.md` Maven | Dejar version solo en el parent si el build lo permite; remover versiones redundantes de hijos. | media |

## Falsos positivos / stale verificados

| ID | Veredicto | Evidencia |
|---|---|---|
| FP-01 | `ProductServiceImpl.updateStatus` ya no acepta cualquier estado arbitrario. | `ProductServiceImpl.java:68-69` define `PROVIDER_STATUS_TARGETS = EnumSet.of(ACTIVE, PAUSED, DELETED)` y `ProductServiceImpl.java:501-505` rechaza lo demas antes de persistir. |
| FP-02 | `LocationJpaDao.findByStatus` ya no tiene el N+1 reportado en estado anterior. | `LocationJpaDao.java:70-74` usa `LEFT JOIN FETCH l.requester`. |
| FP-03 | `BlockServiceImpl.getBlockedDateRanges` ya no devuelve lista mutable. | `BlockServiceImpl.java:70-74` usa `Stream.concat(...).collect(Collectors.toUnmodifiableList())`. |
| FP-04 | `BlockServiceImpl.createManualBlock` ya valida solapamientos con rentas y pausas manuales. | `BlockServiceImpl.java:89-96` chequea `rentService.hasConflictingRent(...)` y `overlapsExistingManualBlock(...)`. |
| FP-05 | Abreviaciones de mes en `statistics/product.jsp` ya no usan `fn:substring`. | `statistics/product.jsp:239,254,289,306,327` usa `spring:message code="month.abbrev..."`. |
| FP-06 | CSRF deshabilitado no se reabre. | `docs/security.md` lo declara explicitamente como decision de proyecto/catedra: "CSRF - disabled on purpose (NOT a finding)". |

## Notas

- La wiki externa del CHARTER no esta montada en este entorno; las fuentes normativas citadas son docs del repo.
- No corri `mvn test`: la tarea pedida fue auditoria read-only y escritura del informe.
