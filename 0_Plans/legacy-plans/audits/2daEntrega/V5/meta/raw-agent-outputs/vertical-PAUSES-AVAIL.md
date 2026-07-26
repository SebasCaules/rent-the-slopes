# Vertical Audit — PAUSES + AVAILABILITY + DELIVERY SPOTS

- **Repo root:** `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10`
- **Branch / commit:** `main` @ `d005ce61`
- **Scope:** Pausas programadas por proveedor + override horario por publicación + delivery spots (free-text) + calendario.

---

## ⚡ RE-VERIFICACIÓN CONTRA CÓDIGO ACTUAL (2026-06-07)

| ID | Finding | Veredicto |
|----|---------|-----------|
| T-PAUSE-02 | `BlockJpaDaoTest` sin `em.flush()` antes del assert | **STALE** — `em.flush()` en `BlockJpaDaoTest.java:79` |
| V-PAUSE-07 | `pauses/manage.jsp` usa `fn:substring` para fechas | **STALE** — usa `pawfn:fmtDate` en líneas 66-67 |
| T-PAUSE-01 | `BlockServiceImplTest` — cobertura insuficiente (sin unhappy paths, sin tests para `deleteManualBlock`/`getBlockedDateRanges`) | **ABIERTO** — solo 5 tests passthrough, sin `assertThrows` → **ESTADO.md: M-T-PAUSE-01** |
| T-PAUSE-03 | `BlockJpaDaoTest` sin tests para `findManualByProduct` ni `deleteBlock` | **ABIERTO** — confirmado por grep: ningún test con esos nombres → **ESTADO.md: T-PAUSE-03** |
| L-PAUSE-04 | `getBlockedDateRanges` devuelve lista mutable (`Collectors.toList()` + `forEach(ranges::add)`) | **ABIERTO** — `BlockServiceImpl.java:60-70` → **ESTADO.md: L-PAUSE-04** |
| M-PAUSE-06 | `createManualBlock` sin detección de solapamiento con rents/bloques existentes | **ABIERTO** — solo chequea `blockFrom.isBefore(LocalDate.now())` → **ESTADO.md: M-PAUSE-06** |

---
- **Sources cited:** `docs/testing.md`, `docs/anti-patterns.md`, `docs/correcciones-cohorte.md`, `docs/domain-and-layering.md`, `docs/forms-and-validation.md`, `docs/architecture.md`, `docs/views-and-jsp.md`, `0_Plans/products/plan_blocked-dates-json-cleanup.md`, `0_Plans/products/product-availability-and-delivery/soft-delete/00-index.md`.

---

## Resumen ejecutivo

| ID | Severidad | Categoría | Capa | Título |
|----|-----------|-----------|------|--------|
| T-PAUSE-01 | ALTA | Tests | services | `BlockServiceImplTest` solo cubre passthroughs; los 3 métodos con lógica real (`createManualBlock`, `deleteManualBlock`, `getBlockedDateRanges`) quedan sin tests. Ningún `assertThrows`. |
| T-PAUSE-02 | ALTA | Tests | persistence | `BlockJpaDaoTest.testCreateBlockReturnsBlock` lee con `JdbcTestUtils.countRowsInTableWhere` después de `dao.createBlock` sin `em.flush()` — write queda en el L1 cache, el assert puede pasar contra BD vacía. |
| T-PAUSE-03 | MEDIA | Tests | persistence | `BlockJpaDaoTest` no cubre `findManualByProduct` ni `deleteBlock` (los dos métodos del DAO que ejercita `PausesController`). |
| L-PAUSE-04 | MEDIA | Layering | services | `BlockServiceImpl.getBlockedDateRanges` muta la `List<BlockedDateRange>` colectada con `Collectors.toList()` (vía `forEach(ranges::add)`) y devuelve la lista mutable. La cátedra penalizó "listas mutables pasadas por referencia entre capas" en TP1 (G10). |
| L-PAUSE-05 | MEDIA | Layering | services | `BlockServiceImpl.findManualByProduct` y `getBlocksByProduct` son passthroughs puros — la doc `testing.md` dice "no testear passthroughs", pero la otra cara es que la cátedra también marca services con métodos passthrough no triviales como ruido cuando hay forma de combinarlos en el caller. Bajo impacto pero rompe el principio "service = lógica". |
| M-PAUSE-06 | MEDIA | Business rule | services | `BlockServiceImpl.createManualBlock` rechaza fecha pasada pero NO detecta solapamiento con rents activos ni con pausas existentes (`PausesController` → `blockService.createManualBlock`). Un provider puede crear una pausa que pisa una reserva en `APPROVED`/`PAYMENT_ACCEPTED`. La validación de overlap solo se hace en el lado de creación de rents, no de pausas. |
| V-PAUSE-07 | MEDIA | View / JSP | webapp | `pauses/manage.jsp:66-67` imprime `${pause.blockFrom}` / `${pause.blockTo}` con `<c:out>` — `LocalDate.toString()` da `yyyy-MM-dd`, no respeta el locale del usuario. El resto del proyecto usa `fmt:formatDate` con `dd/MM/yyyy` (ver detail.jsp, manage.jsp de rents). Inconsistencia de UX, no de seguridad. |
| L-PAUSE-08 | BAJA | Layering | services | `BlockServiceImpl.findManualBlockedRangesByProduct` (línea 104) usa FQCN (`ar.edu.itba.paw.models.BlockedDateRange`, `java.util.stream.Collectors`) en lugar de imports — ruido estilo. Mismo FQCN ya aparece en `RentServiceImpl.findActiveRentedRangesByProduct:812`. |
| L-PAUSE-09 | BAJA | Layering | services | `ProductDeliverySpotServiceImpl.syncDeliverySpots` recorre `currentActives` y llama `dao.deactivate(spot.getId())` row-by-row (N queries) y luego inserta los nuevos row-by-row. Para listas chicas (≤8) es aceptable, pero es N+1 latente si crece. La doc señala N+1 como **error conceptual grave**. ⚠️ Baja porque el form limita a 8 entradas. |
| C-PAUSE-10 | BAJA | Cleanliness | webapp | Mission references `resolveEffectivePickupDetails` que NO existe en el código (solo `resolveEffectiveAvailability`). El plan `products/plan_product-pickup-overrides.md` lo prevé. Posible drift entre plan y código. |
| L-PAUSE-11 | BAJA | Layering | services | `BlockServiceImpl` tiene 2 métodos casi idénticos: `getBlocksByProduct` (rents activos) vs `findPauseBlocksByProduct` (sin rent). El primero hace `SELECT r.block FROM Rent r ...` — está modelado a través de `Rent`, no de `Block`. Lo correcto sería que `RentDao.findActiveBlocksByProduct` lo provea, no `BlockDao` (cruzar el límite por la otra punta). |
| B-PAUSE-12 | BAJA | Layering / control flow | services | `BlockServiceImpl.deleteManualBlock` chequea `block.getProduct() == null` antes de comparar IDs (línea 89). La columna `product_id` es `NOT NULL` en schema (V41 / schema.sql:112) y el `@ManyToOne(optional = false)` lo confirma — el null-check es código defensivo imposible de alcanzar. Cosmético. |
| S-PAUSE-13 | OK | Security | webapp | Los 3 endpoints de `PausesController` y `ProductAvailabilityController` usan `@PreAuthorize("@productAccessHandler.isOwner(...)")` con `#productId` / `#id` — ownership declarativa correcta. Cumple `docs/security.md`. ✓ |
| S-PAUSE-14 | OK | Security | services | `ProductDeliverySpotServiceImpl` no tiene `@PreAuthorize` ni gating de ownership: vive en `services`, todos los call sites (`ProductServiceImpl.createProduct/updateProduct/replicateProduct`) ya tienen `@PreAuthorize` en el controller. Cumple regla "autorización en web layer únicamente". ✓ |
| I-PAUSE-15 | OK | i18n | webapp | Las claves de pausas/availability/deliverySpots están en `messages.properties` (default es), `messages_en.properties` y `messages_fr.properties`. `messages_es.properties` está vacío y hereda — cumple convención. ✓ |
| V-PAUSE-16 | OK | View / JSP | webapp | `pauses/manage.jsp` y `products/availability.jsp` envuelven cada `${...}` user/DB en `<c:out>` y usan `<c:url>` + `<spring:message>` en todo path. JSON inline en `availability.jsp:59` escapa cada campo con `<c:out value='${sp.priceFrom}'/>` — comentado explícitamente como defensa contra raw EL en JSON. ✓ |
| V-PAUSE-17 | OK | View / JSP | webapp | `availability-calendar.tag` envuelve TODOS los `data-*` attributes con `fn:escapeXml(...)` (líneas 63-70, 101-103). JSON heredado y currency symbol incluidos. ✓ |
| C-PAUSE-18 | OK | Cleanliness | webapp | `JsonUtils.writeArrayOrEmpty` está implementado (líneas 38-40) y usado en `PausesController:91-92` y `ProductAvailabilityController:53-54`. Plan `plan_blocked-dates-json-cleanup.md` cumplido. ✓ |
| C-PAUSE-19 | OK | Cleanliness | webapp | Endpoint muerto `GET /products/{id}/blocked-dates` no existe — confirmado con `grep -rn "blocked-dates" webapp/src` (sin matches). Plan cumplido. ✓ |
| V-PAUSE-20 | OK | View / JSP | webapp | `pauses/manage.jsp:9` y `availability.jsp:9` usan `<html lang="${pageContext.response.locale}">` (no hardcoded `lang="es"`). ✓ |
| M-PAUSE-21 | OK | Model | models | `ProductDeliverySpot.deactivate()` es la única mutación pública; `active` empieza `true`, sin setters; constructor `protected` para Hibernate. Aplica patrón "domain mutation method", coherente con `docs/architecture.md`. ✓ |
| S-PAUSE-22 | OK | Security | services | `BlockServiceImpl.deleteManualBlock` verifica integridad de path (block.productId == productId del path) **además** de `@PreAuthorize` — defensa en profundidad correcta. ✓ |
| L-PAUSE-23 | OK | Layering | services | `ProductDeliverySpotServiceImpl` es el único writer de `product_delivery_spots` (regla "una tabla = un DAO"). `ProductServiceImpl` delega vía service-to-service. ✓ |
| L-PAUSE-24 | OK | Layering | services | El comentario de `UniqueDeliverySpotsValidator` reconoce explícitamente que es la única garantía de unicidad (no hay UNIQUE en DB por la estrategia insert-always); el validador y el service están coordinados. ✓ |

---

## Detalle de findings

### T-PAUSE-01 — `BlockServiceImplTest` testea solo passthroughs y omite todos los unhappy paths (ALTA · Tests · services)

**Ubicación:** `services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java:28-114`

**Hechos observados:** El test class contiene 5 tests, todos sobre métodos passthrough (`createBlock` línea 29, `findById` líneas 51 y 70, `getBlocksByProduct` líneas 83 y 102). Los tres métodos con lógica de negocio real no están cubiertos:

- `BlockServiceImpl.createManualBlock(...):72-81` — rechaza `blockFrom.isBefore(LocalDate.now())` con `throw new InvalidBlockDateException(blockFrom);`. Sin test del unhappy path.
- `BlockServiceImpl.deleteManualBlock(...):85-94` — 404 cuando el blockId no existe + 404 cuando el block no pertenece al productId. Sin tests.
- `BlockServiceImpl.getBlockedDateRanges(...):60-68` — fusiona dos listas (`getBlocksByProduct` + `findManualByProduct`). Sin test.

**Fuente:** `docs/testing.md` "Required test coverage": *"For each service method that mutates state: one test for the happy path. One test per business rule that can reject the input. The unhappy paths assert the thrown exception with `Assertions.assertThrows(...)`."* Y `docs/anti-patterns.md` §"Tests sin paths de error (`assertThrows` ausente)" — marcado en grupos 1 y 6.

Adicionalmente: `docs/testing.md` "What to test in services": *"If a service method is a passthrough to a DAO, do not write a service test"*. Los 5 tests existentes están sobre passthroughs y violan esta regla.

**Riesgo:** Aprobado por inspección, el cátedra suele marcar "tests sin valor" como error grave y la ausencia de coverage de los unhappy paths como reincidente TP1→TP2 (penalización doble).

**Recomendación:** Borrar los 5 tests passthrough y agregar al menos:
- `testCreateManualBlockWhenDateInPastThrowsInvalidBlockDateException`
- `testDeleteManualBlockWhenBlockNotFoundThrowsResourceNotFound`
- `testDeleteManualBlockWhenBlockBelongsToOtherProductThrowsResourceNotFound`
- `testDeleteManualBlockWhenValidThenDelegatesToDao` (con assert de que `findById` se llama y la op no tira)
- `testGetBlockedDateRangesMergesRentAndManualBlocks`

---

### T-PAUSE-02 — `BlockJpaDaoTest.testCreateBlockReturnsBlock` no llama `em.flush()` antes del assert con `JdbcTestUtils` (ALTA · Tests · persistence)

**Ubicación:** `persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJpaDaoTest.java:66-84`

**Hechos observados:** El test no inyecta `EntityManager` (verificado con grep `PersistenceContext|EntityManager` → 0 matches). Llama `blockDao.createBlock(...)` (que internamente hace `em.persist(...)` sin `em.flush()`, ver `BlockJpaDao:21-26`) y luego assert con `JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BLOCKS_TABLE, "id = ... AND ...")` que va por JDBC pelado.

**Fuente:** `docs/correcciones-cohorte.md` §4.1 #8: *"Tests de Hibernate sin `em.flush()` antes del assert — Sin `flush()`, las modificaciones quedan en el first-level cache; `JdbcTestUtils.countRowsInTableWhere(...)` lee la BD subyacente y el assert pasa con BD vacía. Llamar `em.flush()` antes del assert."* Y `docs/anti-patterns.md` §"Tests de Hibernate sin `em.flush()`" — marcado como **error conceptual grave** del TP2 corrector B grupo 5.

**Contraste:** `ProductDeliverySpotJpaDaoTest:95,115,135` SÍ llama `em.flush()` explícitamente — el patrón está aplicado en una clase y olvidado en la otra.

**Recomendación:** Inyectar `@PersistenceContext EntityManager em;` en `BlockJpaDaoTest` y llamar `em.flush()` después de `blockDao.createBlock(...)` antes del assert. Si después se agregan tests para `deleteBlock`, ya tiene `em.flush()` interno.

---

### T-PAUSE-03 — `BlockJpaDaoTest` no cubre `findManualByProduct` ni `deleteBlock` (MEDIA · Tests · persistence)

**Ubicación:** `persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJpaDaoTest.java` (todo el archivo, 276 líneas, 14 tests)

**Hechos observados:** Tests existentes cubren `createBlock`, `findById`×2, `getBlocksByProduct`×9 (uno por status), `findPauseBlocksByProduct`×2. Faltan:

- `findManualByProduct` (BlockJpaDao:65-72) — usado por `BlockServiceImpl.findManualByProduct` y `findManualBlockedRangesByProduct`, ambos invocados por `PausesController.buildManageView`.
- `deleteBlock` (BlockJpaDao:75-81) — usado por `BlockServiceImpl.deleteManualBlock`, invocado por `PausesController.deletePause` (POST /products/{productId}/pauses/{blockId}/delete).

**Fuente:** `docs/testing.md` "Required test coverage": cobertura mínima de happy + unhappy. `docs/anti-patterns.md` checklist negativo: "Tests sin paths de error".

**Recomendación:** Agregar `testFindManualByProductReturnsOnlyBlocksWithoutRents`, `testDeleteBlockRemovesRow` (con `em.flush()` antes del assert), `testDeleteBlockWhenIdNotExistsIsNoOp`.

---

### L-PAUSE-04 — `BlockServiceImpl.getBlockedDateRanges` devuelve `List` mutable acumulada (MEDIA · Layering · services)

**Ubicación:** `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java:60-68`

**Hechos observados:**

```
60      public List<BlockedDateRange> getBlockedDateRanges(final Long productId) {
61          final List<BlockedDateRange> ranges = blockDao.getBlocksByProduct(productId).stream()
62                  .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
63                  .collect(Collectors.toList());
64          blockDao.findManualByProduct(productId).stream()
65                  .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
66                  .forEach(ranges::add);
67          return ranges;
68      }
```

`Collectors.toList()` en Java 11 devuelve una `ArrayList` mutable. Luego se hace `forEach(ranges::add)` y se retorna directo. Los callers de `getBlockedDateRanges` (controllers, otros services) reciben una lista mutable y nada los detiene de hacerle `clear()`/`add()`/`remove()`.

**Fuente:** `docs/anti-patterns.md` §"Listas mutables pasadas por referencia entre capas — grupo 10. Violación de OOP/SOLID."

**Recomendación:** Reemplazar el patrón por `Stream.concat(...).collect(Collectors.toUnmodifiableList())` o envolver el resultado en `Collections.unmodifiableList(ranges)`. Mismo patrón aplicable a `findManualBlockedRangesByProduct` (línea 104-108).

---

### L-PAUSE-05 — `BlockServiceImpl.findManualByProduct` y `getBlocksByProduct` son passthroughs puros (MEDIA · Layering · services)

**Ubicación:** `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java:48-50`, `:98-100`

```
48      public List<Block> getBlocksByProduct(final Long productId) {
49          return blockDao.getBlocksByProduct(productId);
50      }

98      public List<Block> findManualByProduct(final Long productId) {
99          return blockDao.findManualByProduct(productId);
100     }
```

`findById` (línea 42-44) y `findPauseBlocksByProduct` (línea 53-56) también son passthroughs.

**Fuente:** `docs/testing.md` "What to test in services": *"If a service method is a passthrough to a DAO, do not write a service test — write the DAO test instead."* — el corolario natural es que esos métodos no deberían existir en el service, sino llamarse directo desde el caller (que en este caso es siempre otro service o el controller, que por contrato no debería tocar DAOs).

**Mitigación:** En este caso `BlockService` es el contrato que ven los controllers (`PausesController`, `ProductAvailabilityController`) — y los controllers NO pueden ver DAOs (regla `docs/guidelines.md` Layer Boundaries). Entonces los passthroughs son necesarios como fachada. La crítica baja a "BAJA" si se acepta esa lectura.

**Recomendación:** Aceptar la fachada pero anotar el `@Transactional(readOnly = true)` per-method (que ya está) y NO agregar tests de service para estos métodos (regla `docs/testing.md`). Mantener tests SÓLO en `BlockJpaDaoTest`.

---

### M-PAUSE-06 — `createManualBlock` no detecta solapamientos con rents/pausas existentes (MEDIA · Business rule · services)

**Ubicación:** `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java:71-81`

```
71      public Block createManualBlock(final LocalDate blockFrom, final LocalDate blockTo,
72                                     final Long productId) {
73          if (blockFrom.isBefore(LocalDate.now())) {
74              throw new InvalidBlockDateException(blockFrom);
75          }
76          final Block block = blockDao.createBlock(blockFrom, blockTo, productId);
77          ...
78      }
```

La única validación de negocio es "fecha no en el pasado". No hay:
- Check de solapamiento con bloques existentes (otras pausas) → un provider puede crear dos pausas idénticas.
- Check de solapamiento con rents en estado `PENDING`/`APPROVED`/`PAYMENT_PENDING`/`PAYMENT_ACCEPTED` → un provider puede "pausar" un día ya reservado, lo que genera datos sin sentido (la reserva sigue activa, pero el calendario va a mostrar pausa).
- Check `blockFrom <= blockTo` (lo hace `@ValidDateRange` en `PauseForm`, pero el contrato del service no lo defiende).

Para reservas: `RentServiceImpl.findActiveRentedRangesByProduct:812` ya devuelve los rangos rentados — la info está disponible, no se consume.

**Fuente:** `docs/domain-and-layering.md` §Services: *"All business logic belongs in services."* + `docs/anti-patterns.md` §"Validación de ownership manual en controllers" (por inversión: no es ownership, pero sí business rule que tiene que vivir en service).

**Recomendación:** Antes de `blockDao.createBlock`, llamar a `rentService.findActiveRentedRangesByProduct(productId)` + `blockDao.findManualByProduct(productId)` y rechazar con una excepción tipo `BlockOverlapException` cuando hay solapamiento. Subir test correspondiente (ver T-PAUSE-01).

---

### V-PAUSE-07 — `pauses/manage.jsp` imprime fechas sin formatear (MEDIA · View · webapp)

**Ubicación:** `webapp/src/main/webapp/WEB-INF/views/pauses/manage.jsp:66-67`

```
66                                          <td><c:out value="${pause.blockFrom}"/></td>
67                                          <td><c:out value="${pause.blockTo}"/></td>
```

`pause.blockFrom`/`blockTo` son `LocalDate`. `<c:out>` invoca `toString()` → `yyyy-MM-dd` (ISO). No respeta locale, no es el formato `dd/MM/yyyy` que el resto del proyecto usa (ver `availability.jsp:101-103` que tampoco formatea — mismo problema — pero esos están dentro del `<a>` y se aceptan como ISO técnico).

**Fuente:** `docs/views-and-jsp.md` antipatterns: *"Modelos del dominio con fechas formateadas como `String` — el formateo es responsabilidad de la vista."*

**Recomendación:** Reemplazar por `<fmt:formatDate value="${pause.blockFrom}" pattern="dd/MM/yyyy"/>` con la conversión vía `fmt:parseDate` previa (o exponer la fecha ya como `java.util.Date` desde el DTO). El plan `reviews/plan_reviewview-temporal-types.md` documenta el patrón canónico.

---

### L-PAUSE-08 — FQCNs en lugar de imports (BAJA · Layering · services)

**Ubicación:** `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java:104-108`, `RentServiceImpl.java:812`

```
104     public List<ar.edu.itba.paw.models.BlockedDateRange> findManualBlockedRangesByProduct(final Long productId) {
105         return blockDao.findManualByProduct(productId).stream()
106                 .map(b -> new ar.edu.itba.paw.models.BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
107                 .collect(java.util.stream.Collectors.toList());
108     }
```

`BlockedDateRange` ya está importado en el mismo archivo (línea 4). El FQCN es ruido — alguien copió un patrón de `RentServiceImpl.findActiveRentedRangesByProduct:812` (que tiene la misma "anomalía"). En el commit log del proyecto este patrón ya aparece corregido en otros refactors (ver `5af13231 refactor: replace FQCN with Product import`).

**Recomendación:** Usar la importación que ya existe; renombrar la línea a `public List<BlockedDateRange> findManualBlockedRangesByProduct` y `.collect(Collectors.toList())`. Aplicar el mismo cleanup a `RentServiceImpl.findActiveRentedRangesByProduct`.

---

### L-PAUSE-09 — `syncDeliverySpots` hace N+1 queries (BAJA · Layering · services)

**Ubicación:** `services/src/main/java/ar/edu/itba/paw/services/ProductDeliverySpotServiceImpl.java:38-52`

Por cada spot a desactivar, `dao.deactivate(spot.getId())` → 1 SELECT + 1 UPDATE. Por cada spot nuevo → 1 INSERT. Para 8 spots reemplazados completamente: 24 queries.

**Mitigación:** El form `tooMany` limita a 8 (ver `messages.properties:2042`). El impacto es acotado.

**Fuente:** `docs/anti-patterns.md` §"N+1 queries — error conceptual grave"; mitigado por el cap de 8 entradas.

**Recomendación:** Si el cap se sube, considerar batch UPDATE (`UPDATE product_delivery_spots SET active=false WHERE id IN (:ids)`) y batch INSERT vía `em.unwrap(Session.class).insert(...)` o JPQL `BULK INSERT`. Hoy aceptable.

---

### C-PAUSE-10 — Plan vs código drift: `resolveEffectivePickupDetails` no existe (BAJA · Cleanliness · webapp)

**Ubicación:** Mission scope cita `resolveEffectivePickupDetails`; `ProductServiceImpl` solo expone `resolveEffectiveAvailability:387-396`. El plan `0_Plans/products/plan_product-pickup-overrides.md` lo describe pero el código aún no lo materializa.

**Recomendación:** Confirmar si el plan está aún en backlog (no implementado) o si el nombre se simplificó a `resolveEffectiveAvailability`. Si lo segundo, actualizar el plan; si lo primero, marcar el plan como pendiente.

---

### L-PAUSE-11 — `BlockDao.getBlocksByProduct` consulta `Rent` y no `Block` (BAJA · Layering · services + persistence)

**Ubicación:** `persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java:48-62`

La query es `SELECT r.block FROM Rent r WHERE r.block.product.id = :productId AND r.status IN :statuses`. Está modelada en términos de `Rent`, no de `Block`. Por la regla "una tabla = un DAO" la query pertenecería a `RentDao` (que ya tiene `findActiveByProduct`, devolviendo `Rent`s; el caller proyecta a `Block` con `r.getBlock()`).

**Riesgo:** Si mañana cambia la lista de `RentStatus` que se considera "ocupando el bloque", hay que sincronizarla manualmente entre `BlockJpaDao.getBlocksByProduct` y otros lugares (Rent queries).

**Recomendación:** Mover la query a `RentDao.findActiveBlocksByProduct(productId)` y borrar `BlockDao.getBlocksByProduct`. El comportamiento queda concentrado en RentDao + RentService.

---

### B-PAUSE-12 — Null-check imposible en `deleteManualBlock` (BAJA · Layering · services)

**Ubicación:** `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java:89`

```
89          if (block.getProduct() == null || !block.getProduct().getId().equals(productId)) {
```

`Block.product` es `@ManyToOne(fetch = FetchType.LAZY, optional = false)` con `@JoinColumn(name = "product_id", nullable = false)` (ver `Block.java:30-32`); la columna en BD es `NOT NULL` (`schema.sql:112`, `V41`/init). El `getProduct() == null` es imposible salvo bug de Hibernate. Cosmético, pero la defensa puede simplificarse.

**Recomendación:** `if (!block.getProduct().getId().equals(productId)) { ... }`. Mantener `Objects.requireNonNull(block.getProduct(), ...)` solo si paranoia obligatoria.

---

## Casos OK — confirmados (S-13 a M-21)

(Ver tabla de Resumen arriba; cubren ownership declarativa, i18n cross-locale, `<c:out>` XSS defense, `<c:url>`, `<html lang>`, `JsonUtils.writeArrayOrEmpty` reuse, endpoint muerto borrado, FQCN/escapes en availability-calendar tag, soft-delete model invariants, plan `plan_blocked-dates-json-cleanup.md` 100% cumplido).

---

## Cross-ref con audits previos

El archivo `0_Plans/audits/2daEntrega/V5/meta/_prev-v5/raw-agent-outputs/vertical-RENTS.md` línea 258 ya identificó **M-RENT-06** sobre `BlockServiceImpl.getBlockedDateRanges` (mismo finding que L-PAUSE-04 acá). El archivo `vertical-PRODUCT-MGMT.md:251` también lo cita. Indica que el finding sobrevivió el ciclo V5 → no se aplicó el fix.

El `_prev-v5/TODO_2daEntrega.prev.md:645` ya documentó la falta de tests de `BlockServiceImpl` (T-PAUSE-01 acá). Reincidente.

Nada de PAUSES/AVAIL/DELIVERY-SPOTS aparece en `audits/1eraEntrega/` (la feature es post-TP1).

---

## Verdict del vertical

Estado general: **bien arquitecturado** — ownership declarativa, i18n completa cross-locale, escapado XSS riguroso, soft-delete bien modelado, JsonUtils dedup aplicado, endpoint muerto borrado. **Tres deudas tangibles**: (1) cobertura de tests del `BlockService` (T-PAUSE-01), (2) `em.flush()` faltante en un test de Hibernate (T-PAUSE-02), (3) falta de detección de overlap en `createManualBlock` (M-PAUSE-06). Las tres son arreglables sin tocar arquitectura.

3 ALTA + 6 MEDIA + 5 BAJA + 12 OK = 26 items totales.
