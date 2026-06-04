# Fix — Hallazgos del audit V5 vertical RENTS

## Context

La auditoría `0_Plans/audits/2daEntrega/V5/meta/raw-agent-outputs/vertical-RENTS.md` levantó 21 hallazgos sobre el slice de reservas. Se verificó cada uno contra el código actual (rama `main`, 2026-06-03): **todos confirmados**. Este plan ataca el subconjunto de **mayor valor / menor riesgo** acordado con el usuario, más la decisión explícita de implementar el job de estado `RETURN_LATE`.

Dos correcciones respecto a lo que sugería el audit, surgidas de la verificación:
- **L-R18** (mover orquestación del dashboard al service) queda **fuera de scope**: `ReviewServiceImpl` ya depende de `RentService`, así que inyectar `ReviewService` en `RentServiceImpl` crearía una **dependencia circular**. El fix real (un `DashboardService` fachada) es desproporcionado para esta tanda. Deuda documentada.
- **T-R16 "cancelRent provider vs renter"** queda fuera: `cancelledByProvider` es un boolean local que solo viaja al mail; sin cambiar la firma no se puede assertar sin `Mockito.verify` (prohibido por la cátedra).

### Decisiones del usuario
- **Alcance:** "Alto + quick wins" → M-R7, V-R12, L-R4, C-R19, V-R13/V-R15, C-R2, T-R17.
- **C-R1 (rangos de 1 día):** *NO tocar* — mínimo 2 días es intencional.
- **C-R9/C-R10:** *Implementar el job faltante* `RETURN_PENDING → RETURN_LATE` (con mail). `expireRent` se deja intacto (pertenece al plan vivo `disambiguate-expired-rent-status`).

---

## Workstream 1 — M-R7: cerrar el TOCTOU de `createRent` (Alto)

**Problema:** `RentServiceImpl.createRent` (`services/.../RentServiceImpl.java:101-140`) re-chequea `hasConflictingRent` dentro de la tx, pero bajo READ_COMMITTED dos requests concurrentes para el mismo producto leen ambos "sin conflicto" antes de insertar → doble reserva.

**Approach:** lock pesimista sobre la **fila del producto** al inicio de la tx. Portable a HSQLDB y PostgreSQL (Hibernate emite `SELECT ... FOR UPDATE`). Respeta ownership de tablas: el lock se adquiere vía `ProductDao`.

1. `persistence-contracts/.../ProductDao.java` — `Optional<Product> findByIdForUpdate(Long productId);`.
2. `persistence/.../ProductJpaDao.java` — `em.find(Product.class, id, LockModeType.PESSIMISTIC_WRITE)`.
3. `service-contracts/.../ProductService.java` — `Product getProductByIdForUpdate(Long productId);`.
4. `services/.../ProductServiceImpl.java` — delegar + `orElseThrow(ResourceNotFoundException)`, `@Transactional`.
5. `services/.../RentServiceImpl.java:107` — usar `getProductByIdForUpdate` en lugar de `getProductById` (sin query extra; lock antes de `hasConflictingRent`).
6. Tests: actualizar stubs de `getProductById` → `getProductByIdForUpdate` en los ~5 tests de `createRent`.

---

## Workstream 2 — C-R10/C-R9: job `RETURN_PENDING → RETURN_LATE` (Medio)

**Semántica:** reserva en `RETURN_PENDING` cuya `block.blockTo` ya pasó → `RETURN_LATE` + mail a ambas partes. Idempotente por construcción (la transición saca la fila del filtro; sin flag → **sin migración**).

1. `RentDao` + `RentJpaDao` — `List<Rent> findRentsByStatusAndBlockToBefore(RentStatus status, LocalDate date)`.
2. `EmailService` — `Boolean sendReturnLate(RentEmailPayload payload);`.
3. `EmailServiceImpl` — copia de `sendReturnReminder`: `@Async`, locale del destinatario, try/catch + LOGGER.error, retorna `Boolean`.
4. `RentServiceImpl.sendUpcomingRentReminders` — Paso 4 con patrón "build payload → transition → async".
5. `RentReminderSummary` — campo `returnLate` (+ getter, + constructor).
6. i18n `email.returnLate.*` en es/en/fr (espejo de `email.returnReminder.*`).
7. Test `testSendUpcomingRentRemindersWhenOverdueReturnPendingExistsReturnsOneReturnLate` (assert sobre summary, sin verify).

> **Borde:** `RETURN_LATE` desde `PAYMENT_ACCEPTED` solapa con `expireRent`; esa desambiguación es del plan `disambiguate-expired-rent-status`. Acá solo `RETURN_PENDING→RETURN_LATE`.

---

## Workstream 3 — Tests T-R17 (Medio)

1. `testSendUpcomingRentRemindersIsIdempotentAcrossRuns` — `.thenReturn(list).thenReturn(empty)`; assert run1=1, run2=0.
2. Matriz de transiciones inválidas — `@ParameterizedTest` + `@MethodSource` asertando `InvalidRentStateException`.

---

## Workstream 4 — Quick wins (Medio/Bajo)

| ID | Archivo | Cambio |
|---|---|---|
| V-R12 | `webapp/.../tags/rent-action-panel.tag` | `fn:escapeXml(...)` en los ~16 `data-*` con i18n crudo (líneas 65-70, 125-126, 201, 238-241, 276, 404-405, 471-472, 545). |
| L-R4 | `webapp/.../webapp/dto/RentData.java` | Borrar (dead code, cero referencias). |
| C-R19 | `service-contracts/.../dto/RentData.java:70` | Quitar fallback `Currency.ARS` (columna `nullable=false`). |
| C-R2 | `webapp/.../form/RentForm.java` | `@FutureOrPresentDate` en `endDate`. |
| V-R13 | `webapp/.../i18n/messages*.properties` | `ChoiceFormat` en `dashboard.counter.filtered` y `manage.step1.panel.summary` (es/en/fr). |
| V-R15 | `webapp/.../views/rent/manage.jsp:866` | Sufijo `"d"` → clave i18n (es/en/fr). |

---

## Fuera de scope (deuda)
L-R18 (ciclo Rent↔Review), L-R3 (aplanar RentManageView), M-R6 (L1 cache), L-R20, M-R21, C-R1, V-R14, T-R16.

---

## Verification
1. `mvn clean test` verde desde root.
2. `mvn test -pl services` — overlap test pasa.
3. Test RETURN_LATE verde + log `returnLate=N`; verificación manual con `mvn jetty:run`.
4. `/xss` limpio sobre `rent-action-panel.tag`.
5. `/i18n` sin faltantes/hardcodes en es/en/fr.
6. `/gp` sin findings graves.
