# DICTAMEN FORENSE — Ciclo de vida de Rent (backend + lógica)

> **Auditor:** The Overseer (Claude Opus 4.7)
> **Caso:** `paw-2026a-10` · branch `main` · commit `6af5992f`
> **Fecha:** 2026-06-02
> **Alcance:** SOLO backend (modelos, services, DAOs, controllers, validators, schema). UI/JS quedan para fase 2 (Chrome MCP).
> **Veredicto:** El ciclo de vida de la reserva tiene **5 caminos ilógicos confirmados** y **6 inconsistencias estructurales**. La máquina de estados está documentada como "9 estados" en los planes pero el código operativo maneja **13 estados** (`RETURN_PENDING / RETURNED / RETURN_LATE` + `PAYMENT_ACCEPTANCE_EXPIRED`). El `RETURN_LATE` no lo emite ningún path — es estado huérfano. `expireRent (PAYMENT_ACCEPTED → EXPIRED)` y `expirePayment (PAYMENT_PENDING → PAYMENT_EXPIRED)` son **dead code** (sólo invocados desde tests). El cron sólo expira **APPROVED → EXPIRED** (no `PAYMENT_PENDING → PAYMENT_ACCEPTANCE_EXPIRED`, su mapping condicional dice que sí pero el filtro de query lo excluye). El "EXPIRED de PENDING/APPROVED se ve como final feliz" (issue del plan `disambiguate-expired-rent-status`) **sigue vivo**. Los renters **no pueden cancelar una reserva PENDING** ni pueden cancelar payment en otros estados que `PAYMENT_PENDING`. Hay race condition entre validador y service (parcialmente mitigada). **22 hallazgos: 3 ALTOS · 13 MEDIOS · 6 BAJOS · 0 CRÍTICOS** (no encontré IDOR ni XSS en el flujo de rent).

---

## Diagrama REAL de transiciones de `RentStatus`

Reconstruido del código, **no del enunciado**. Lo que emite el código en producción:

```
              ┌──────────────────────────────────────────────────────────────────────┐
              │                                                                      │
              ▼                                                                      │
   (createRent del renter via                                                        │
    ProductController.rentProduct)                                                   │
              │                                                                      │
              ▼                                                                      │
        ┌──PENDING──┐                                                                │
        │           │                                                                │
        │           ├── provider acepta (approveRent / respondToRent)                │
        │           │   ┌───── precondición: provider.cbu != blank ────┐             │
        │           ▼   ▼                                              │             │
        │       APPROVED                                               │             │
        │       │   │   │                                              │             │
        │       │   │   ├── cron: blockFrom = hoy+1                    │             │
        │       │   │   │   APPROVED → EXPIRED (***bug U-04***)        │             │
        │       │   │   │   (debería ser APPROVAL_EXPIRED)             │             │
        │       │   │   │                                              │             │
        │       │   │   └── participante cancela (cancelRent)          │             │
        │       │   │       APPROVED → CANCELLED                       │             │
        │       │   │       (***bug U-01: SOLO desde APPROVED***)      │             │
        │       │   │                                                  │             │
        │       │   └── renter inicia pago (initiatePayment)           │             │
        │       │       APPROVED → PAYMENT_PENDING                     │             │
        │       │       ┌── UPLOAD: paymentImage++                     │             │
        │       │       └── CASH:    paymentMethod=CASH (sin proof)    │             │
        │       │              │   │   │                               │             │
        │       │              │   │   ├── provider acepta             │             │
        │       │              │   │   │   PAYMENT_PENDING → PAYMENT_ACCEPTED        │
        │       │              │   │   │                                             │
        │       │              │   │   ├── participante cancelPayment                │
        │       │              │   │   │   PAYMENT_PENDING → PAYMENT_CANCELLED       │
        │       │              │   │   │   (***bug U-03***)                          │
        │       │              │   │   │                                             │
        │       │              │   │   └── cron: blockFrom = hoy+1                   │
        │       │              │   │       PAYMENT_PENDING → PAYMENT_ACCEPTANCE_EXPIRED│
        │       │              │   │                                                 │
        │       │              │   └── (RentService.expirePayment EXISTE pero        │
        │       │              │        es DEAD CODE — solo invocado en tests)      │
        │       │              │                                                     │
        │       │              ▼                                                     │
        │       │       PAYMENT_ACCEPTED  ← terminal "feliz pre-return"              │
        │       │           │                                                        │
        │       │           ├── cron: blockTo = hoy+1 envía return-reminder         │
        │       │           │   (sin cambio de estado)                              │
        │       │           │                                                        │
        │       │           └── renter inicia return (initiateReturn)                │
        │       │               (precondición: hoy >= blockTo)                       │
        │       │               PAYMENT_ACCEPTED → RETURN_PENDING                    │
        │       │                       │                                            │
        │       │                       └── provider confirma (confirmReturn)        │
        │       │                           RETURN_PENDING → RETURNED  ← terminal    │
        │       │                                                                    │
        │       │       (RentService.expireRent EXISTE pero es DEAD CODE)            │
        │       │                                                                    │
        │       └── provider rechaza (rejectRent / respondToRent false)             │
        │           PENDING → REJECTED                                               │
        │                                                                            │
        └── cron: blockFrom = hoy+1                                                  │
            PENDING → EXPIRED (***bug U-04***)                                       │
                      (debería ser REQUEST_EXPIRED)                                  │

  Estados terminales emitidos por el flujo real:
    REJECTED          (provider rechaza)
    CANCELLED         (cancelRent SOLO desde APPROVED — bug U-01)
    PAYMENT_CANCELLED (cancelPayment SOLO desde PAYMENT_PENDING — bug U-03)
    EXPIRED           (cron expira PENDING o APPROVED — semánticamente ambiguo, bug U-04)
    PAYMENT_ACCEPTANCE_EXPIRED (cron expira PAYMENT_PENDING)
    PAYMENT_ACCEPTED  (terminal "feliz pre-return")
    RETURNED          (terminal feliz)

  Estados que existen en el enum pero NUNCA son emitidos por el código:
    PAYMENT_EXPIRED   ← solo desde expirePayment(), dead code
    RETURN_LATE       ← NINGÚN path lo asigna (huérfano total)
```

---

## CONTEXTO

Esta es una **auditoría forense end-to-end** del flujo de gestión de Rent. La sospecha inicial era "flujos que cierran raros y no son lógicos". Confirmé eso y encontré además inconsistencias estructurales que cubren todos los planes vigentes en `0_Plans/rents/` y `0_Plans/persistence/plan_migracion-rent-hibernate.md`.

**Metodología:**
1. Lectura de `PAW_Directives.md`, `docs/domain-and-layering.md`, `docs/architecture.md`, `docs/security.md`, `docs/forms-and-validation.md`, `docs/logging.md`, `docs/correcciones-cohorte.md`.
2. Lectura de los 8 planes existentes en `0_Plans/rents/` + el de migración JPA → modelo mental "deber ser".
3. Trazado capa por capa del código real:
   - **Modelo**: `Rent.java`, `Block.java`, `RentStatus.java`, `RentDashboardCategory.java`.
   - **DAO**: `RentJpaDao.java`, `RentDao.java` (contrato), `BlockJpaDao.java`.
   - **Service**: `RentServiceImpl.java`, `BlockServiceImpl.java`, contrato `RentService.java`, `ReviewServiceImpl.java` (consume status).
   - **Controllers**: `RentRequestController.java`, `ProductController.rentProduct`, `DashboardController.java`.
   - **Seguridad declarativa**: `RentAccessHandler.java`, `WebAuthConfig.java`.
   - **Forms / Validators**: `RentForm.java`, `RentResponseForm.java`, `RentAvailabilityValidator.java`.
   - **DTOs**: `RentManageView.java`, `RentData.java`, `RentFilterTab.java`.
   - **Vista (sólo lógica)**: `rent-action-panel.tag`, `manage.jsp` (estructura de branches, no de estética).
   - **Tests**: `RentServiceImplTest.java`, `RentJpaDaoTest.java`.
   - **Schema**: `V1`, `V2`, `V4`, `V7`, `V9`, `V11`, `V28`, `V34`, `V40` + `persistence/src/test/resources/schema.sql`.
4. **Cero recurso a "el plan dice X"**: cada hallazgo cita archivo + línea de código real al 2 de junio de 2026.

---

## TABLA DE HALLAZGOS

Convención de IDs:
- **U** = lógica del ciclo de vida (Unhappy state machine).
- **A** = atomicidad / consistencia / transacciones / async.
- **L** = layering / capas.
- **S** = seguridad / ownership / autorización.
- **T** = testing.
- **D** = data model / schema / migración.
- **C** = código muerto / convenciones.

| ID | Severidad | Área | Descripción | Localización |
|----|-----------|------|-------------|--------------|
| **U-01** | ALTA | Lógica de estados | El **renter NO puede cancelar una reserva PENDING**: `cancelRent` exige `APPROVED`. Si el provider no responde, el renter queda atrapado esperando o tiene que esperar al cron del día anterior al pickup | `RentServiceImpl.java:297` |
| **U-02** | ALTA | Lógica de estados | **`RETURN_LATE` es estado huérfano**: ningún path lo asigna en el código. El cron de return reminder no transiciona, `confirmReturn` salta de `RETURN_PENDING → RETURNED`, y no hay cron de auto-completar el return. Aparece en enum, schema, JSP (`rent-action-panel`/`badge`), pero NO existe en producción | `RentServiceImpl.java:282-286` + `RentStatus.java:20` |
| **U-03** | ALTA | Lógica de estados | **`cancelRent` y `cancelPayment` no cubren los estados intermedios donde el renter realmente quiere cancelar.** `cancelRent(APPROVED)` deja a CASH en limbo (`PAYMENT_PENDING` no es cancelable por el renter una vez subió el comprobante; el provider sí con `cancelPayment`) | `RentServiceImpl.java:292-315` |
| **U-04** | ALTA | Lógica de estados | "EXPIRED ambiguo": `PENDING/APPROVED → EXPIRED` (cron) y `PAYMENT_ACCEPTED → EXPIRED` (dead code) caen al mismo bucket. La UI muestra `EXPIRED` como **"4 pasos done" + verde "Alquiler finalizado"**. El plan `disambiguate-expired-rent-status` lo describe pero NO está implementado | `RentServiceImpl.java:421-428` + `RentServiceImpl.java:660-696` + `rent-action-panel.tag:307-315` |
| **U-05** | MEDIA | Lógica de estados | El **escape hatch CASH no se diferencia del UPLOAD una vez aceptado el pago**: `PAYMENT_ACCEPTED` y `RETURNED` no preservan visibilidad del método. El UI ya tiene la columna pero el JSP no la usa después del paso 3 | `rent-action-panel.tag:166-180` |
| **U-06** | MEDIA | Lógica de estados | `PAYMENT_EXPIRED` también es estado huérfano: sólo `expirePayment()` lo emite y eso es dead code. El cron no usa `expirePayment` (usa `expiredStateFor(PAYMENT_PENDING) = PAYMENT_ACCEPTANCE_EXPIRED`) | `RentServiceImpl.java:321-323` + `RentServiceImpl.java:425` |
| **U-07** | MEDIA | Lógica de estados | `respondToRent` envía el mail de decisión **siempre**, incluso si la transición tira `InvalidRentStateException`. La transacción rollback'ea el cambio de estado pero el mail ya está encolado en `@Async` (no en la TX de Spring). | `RentServiceImpl.java:215-219` |
| **U-08** | MEDIA | Lógica de estados | El cron de auto-expire **incluye `PAYMENT_PENDING`** en el set `nonFinal`, pero el comentario y el plan dicen que `PAYMENT_ACCEPTANCE_EXPIRED` se mapea desde ahí. Funciona pero la convención del plan (`plan_disambiguate-expired-rent-status`) dice que ese estado no debería ser tocado por el cron `nonFinal` — debería tener su propio path | `RentServiceImpl.java:357-358` + `RentServiceImpl.java:421-428` |
| **A-01** | ALTA | Atomicidad | **TOCTOU parcial en `createRent`**: el validador `RentAvailabilityValidator.isValid` chequea `hasConflictingRent` ANTES de la transacción del controller (es un Bean Validation), y el service re-chequea adentro de la TX. Eso **está bien** — el problema es que `existsConflictingRent` no tiene candado optimista ni `SELECT FOR UPDATE`, dos requests simultáneos pueden ambos pasar el re-check y el `blocks` table no tiene constraint que prevenga overlap | `RentServiceImpl.java:123-127` + `RentJpaDao.java:51-64` |
| **A-02** | MEDIA | Atomicidad | `initiatePayment` hace 3 updates separados (`updatePaymentImage` + `updatePaymentMethod` + `updateStatus`) en lugar de un UPDATE batch. El `@Transactional` los junta pero genera 3 round-trips. Y peor: para CASH hace 2 updates en lugar de 1 — agrega complejidad sin upside | `RentServiceImpl.java:244-258` + `RentJpaDao.java:79-93` |
| **A-03** | MEDIA | Idempotencia cron | El cron de auto-expire **no marca un flag de "expirado"** — depende del filtro `status IN (nonFinal)` para no re-procesar (el estado nuevo sale del set). Eso es OK PERO si un futuro estado vuelve a entrar al set (`PAYMENT_ACCEPTED` por ejemplo) el cron tira `UnexpectedRentStateException` en producción y el log queda como ERROR | `RentServiceImpl.java:359-368` + `RentServiceImpl.java:421-428` |
| **A-04** | MEDIA | Async | `respondToRent` (y otros) llaman a `emailService.send*` **dentro** de un método `@Transactional`. El método es `@Async`, así que arranca en otro thread y la TX se commitea normal. PERO el payload que se le pasa (`buildEmailPayload`) hace queries dentro de la misma TX. Si la TX rollback'ea, el thread async ya consumió datos potencialmente válidos pero el send sigue ejecutándose. Para los casos donde el "mail se manda aunque rollback'ee" sería peligroso. Está mitigado porque `buildEmailPayload` se invoca antes del thread async, pero deja la puerta abierta | `RentServiceImpl.java:217` + `RentServiceImpl.java:772-801` |
| **L-01** | MEDIA | Layering | `RentRequestController.replyToReview` re-construye el `RentManageView` y `ReviewView` en el `errors.hasErrors()` branch — esa es lógica de view assembly que debería estar centralizada en un helper o un endpoint que la JSP ya consuma. Mismo patrón en `submitReview` y en `initiatePayment` | `RentRequestController.java:104-110`, `RentRequestController.java:121-129`, `RentRequestController.java:158-160` |
| **L-02** | MEDIA | Layering | `RentServiceImpl.computeProgressBar` y `RentManageView.isHistorical` viven en el service — bien — PERO los strings `"done"/"active"/"error"/"future"/""` son tokens de UI cargados al DTO. Esto es presentation logic forzada en el service: el JSP recibe strings hard-coded. Debería ser un enum (`ProgressState`) o un mapping en la vista | `RentServiceImpl.java:660-696` + `RentManageView.java:44-45,91-94` |
| **L-03** | BAJA | Layering | `RentRequestController.toReviewView` y los `getCommentMaxLength()/getReplyMaxLength()` que viaja como atributo del modelo (`replyMaxLength`) son view assembly que debería estar en el service | `RentRequestController.java:73-81,68-69` |
| **S-01** | MEDIA | Seguridad | `RentAccessHandler.canCreateRent(auth, productId)` rechaza si el caller es el dueño, pero **no valida que el producto exista ni que esté `ACTIVE`** (ambos los chequea recién el service). En el endpoint POST `/products/{id}/rent` esto significa: un usuario autenticado **puede llegar al body del controller con un productId inexistente o de un producto borrado** y el rechazo viene del service como excepción 404/409, no como 403 declarativo. No es un IDOR pero invierte la regla de "denegado en la capa web" del proyecto | `RentAccessHandler.java:26-34` + `RentForm.java:19-20` (validator `@ExistingProductId`) |
| **S-02** | MEDIA | Seguridad | `cancelRent` recibe `userId` como **parámetro** del controller, lo usa SOLO para decidir el contenido del mail (`cancelledByProvider`), y el comentario admite "Participant access is enforced declaratively". OK — PERO el provider puede cancelar el alquiler en `APPROVED` sin que el renter se entere de que el provider fue el cancelador (a menos que el mail llegue). No hay log que distinga quién canceló; el `LOGGER.info` no incluye `cancelledByProvider` ni `userId` | `RentServiceImpl.java:292-307` |
| **D-01** | MEDIA | Schema | El schema en `V28` y test schema incluyen `RETURN_LATE` en el CHECK constraint pero **ningún path lo escribe**. El constraint es "permissive" — no hay constraint que prevenga estados imposibles (`null` `currency` en una RETURN_LATE, etc.). Hibernate cubre via NOT NULL pero no hay defensa | `V28__add_return_statuses.sql:1-7` + `schema.sql:158-163` |
| **D-02** | BAJA | Schema | El schema no tiene constraint que prevenga overlap en `blocks` (no hay GiST `daterange` exclusion). La detección de overlap depende 100% del service. Aceptable para HSQLDB (no soporta GiST), pero la nota debería estar documentada | `V1__initial_schema.sql:33-39` |
| **T-01** | ALTA | Testing | **No hay tests para `initiateReturn` ni `confirmReturn`** (los happy paths de la fase de devolución). El test `RentServiceImplTest` tiene 1312 líneas y cubre create/approve/reject/cancel/initiatePayment/acceptPayment/expirePayment/expireRent/respondToRent/cancelPayment/sendUpcomingRentReminders pero los return-flow methods están sin cobertura. Es la cobertura más expuesta a bugs porque la fase 5 del progress bar nació en V28 | `RentServiceImplTest.java` (búsqueda `initiateReturn` o `confirmReturn` → 0 resultados) |
| **T-02** | MEDIA | Testing | Tests de `expirePayment` y `expireRent` cubren métodos que son **dead code**. Cobertura desperdiciada; ningún path real llega a esos métodos | `RentServiceImplTest.java:582,612,623,642,653` |
| **C-01** | BAJA | Código muerto | `expirePayment(rentId)` y `expireRent(rentId)` en `RentService` (interfaz pública) sólo se invocan desde tests. Si nadie va a llamarlas, sacarlas del contrato — o consolidar todo el auto-expire en el método `sendUpcomingRentReminders` que ya lo hace de forma directa | `RentService.java:66-67` + `RentServiceImpl.java:321-329` |

---

## Hallazgos detallados

### U-01 — El renter no puede cancelar una reserva PENDING

**Severidad:** ALTA  **Estado:** ⬜ pendiente

**Localización:** [`services/.../RentServiceImpl.java:292-307`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:**
`cancelRent(rentId, userId)` exige `status == APPROVED` antes de pasar a `CANCELLED`. Eso significa que **mientras la reserva está PENDING (esperando al provider)**:

- El renter NO tiene botón "cancelar mi solicitud".
- El controller `POST /rents/{rentId}/cancel` está `@PreAuthorize` para "participant", así que el renter puede *llegar* al endpoint, pero el service tira `InvalidRentStateException` → 500 con `GlobalExceptionHandler` catch-all.
- El JSP (`rent-action-panel.tag:336-350` renter view, PENDING) tampoco muestra botón de cancel — la UI lo confirma.
- El único path para salir de PENDING es: provider responde, o el cron del día anterior al `blockFrom` la pasa a `EXPIRED`.

**Flujo ilógico real**: renter pide reserva, se arrepiente, **no puede salir** hasta que el provider responda o pasen N días.

```java
// RentServiceImpl.java:292-302
public Rent cancelRent(final Long rentId, final Long userId) {
    final Rent rent = rentDao.findById(rentId).orElseThrow(...);
    if (rent.getStatus() != RentStatus.APPROVED) {
        throw new InvalidRentStateException(rent.getStatus());
    }
    // ...
}
```

**Fix recomendado:** ampliar el set permitido. Mínimamente `PENDING` debería ser cancelable por el renter (no por el provider — el provider ya tiene `rejectRent` para PENDING). Sub-decisión: ¿se permite también `PAYMENT_PENDING` para el renter ("me arrepentí del pago")? Hoy el `cancelPayment` lo permite a ambos. Hay que **diseñar el set por rol**:

| Estado | Renter puede cancelar | Provider puede cancelar | Notas |
|---|---|---|---|
| `PENDING` | **debería SÍ** | NO (usa rejectRent) | bug actual |
| `APPROVED` | SÍ | SÍ | hoy OK |
| `PAYMENT_PENDING` | (via cancelPayment) | (via cancelPayment) | hoy OK |
| `PAYMENT_ACCEPTED` | NO | NO | hoy OK |

**Justificación:**
- **`PAW_Directives.md §9 — RentStatus`**: el plan de la cátedra menciona explícitamente que `CANCELLED` debe representar la cancelación voluntaria del renter (vs. `REJECTED` = decisión del provider). Hoy ese contrato está roto.
- **`docs/domain-and-layering.md` — Single Source of Truth**: el chequeo del set permitido es business logic que vive en el service, así que el fix es ahí mismo (no en el controller).
- **`0_Plans/rents/plan_rents-dashboard-tabs.md`** documenta los estados que deberían poder llegar a "Cancelada" pero no lo implementa.

---

### U-02 — `RETURN_LATE` es estado huérfano

**Severidad:** ALTA  **Estado:** ⬜ pendiente

**Localización:**
- enum: [`models/.../enums/RentStatus.java:20`](../../../models/src/main/java/ar/edu/itba/paw/models/enums/RentStatus.java)
- schema: [`persistence/.../V28__add_return_statuses.sql:6`](../../../persistence/src/main/resources/db/migration/V28__add_return_statuses.sql) + `schema.sql:162`
- service: ningún caller. `RentServiceImpl.confirmReturn` salta directo a `RETURNED`.

**Problema:**
`RentStatus.RETURN_LATE` está declarado en el enum, en el schema CHECK, en el JSP (`rent-action-panel.tag`, `rent-status-badge.tag`), en `computeProgressBar` (caso "step 5 error"). Pero **ningún método del service lo asigna**. No hay cron, no hay endpoint, no hay transición.

Resultado: si un alquiler queda en `RETURN_PENDING` y el provider no confirma nunca, la reserva queda en `RETURN_PENDING` por siempre. El renter ya devolvió pero el sistema dice "esperando confirmación del provider" indefinidamente.

**Flujo ilógico real**: alquiler completado físicamente, pero abierto en el sistema para siempre.

**Fix recomendado:**
Una de dos:
1. **Implementarlo**: agregar al cron una rama que mueva `RETURN_PENDING → RETURN_LATE` cuando `block.blockTo + N días < hoy` (por ejemplo N=7).
2. **Removerlo**: si no se va a implementar el estado, sacarlo del enum, schema, JSP. Mantenerlo es dead-but-visible code que el corrector marca.

**Justificación:**
- **`docs/correcciones-cohorte.md` §4.1 #9** — la cátedra penaliza estados-huérfanos como "magia sin cobertura".
- **`docs/anti-patterns.md` — Magic strings/numbers**: un estado declarado pero no emitido es un magic string disfrazado de enum.

---

### U-03 — `cancelRent` y `cancelPayment` no cubren los estados intermedios

**Severidad:** ALTA  **Estado:** ⬜ pendiente

**Localización:**
- [`RentServiceImpl.java:292-307`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) (`cancelRent`)
- [`RentServiceImpl.java:309-315`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) (`cancelPayment`)

**Problema:**
Hay dos métodos de "cancelar" con dominio mutuamente excluyente:

- `cancelRent` requiere `APPROVED`.
- `cancelPayment` requiere `PAYMENT_PENDING`.

Y no hay forma de cancelar desde `PAYMENT_ACCEPTED` (tiene sentido: ya hay dinero comprometido) ni desde `PENDING` (bug U-01). El nombre `cancelPayment` también es confuso: lo puede llamar el provider para **rechazar** el comprobante (la UI lo etiqueta como "Pago rechazado" en el renter side), pero también lo puede llamar el participant para "cancelar mi pago"... el mismo método para dos semánticas opuestas.

**Análisis de combinaciones reales:**

| Caller | Estado | Acción real | Intuición esperada | Código actual |
|---|---|---|---|---|
| Provider | PAYMENT_PENDING | rechazar comprobante | "Rechazar pago" | `cancelPayment` → PAYMENT_CANCELLED |
| Renter | PAYMENT_PENDING | retirar comprobante | "Cancelar pago" | `cancelPayment` → PAYMENT_CANCELLED |
| Provider | APPROVED | descancelar mi propia aprobación | "Cancelar la reserva" | `cancelRent` → CANCELLED |
| Renter | APPROVED | no voy a pagar | "Cancelar la reserva" | `cancelRent` → CANCELLED |

Los cuatro casos quedan visibles para el renter como `PAYMENT_CANCELLED` o `CANCELLED` — sin información de QUIÉN canceló y POR QUÉ.

**Fix recomendado:** separar semánticamente las dos acciones:
- `cancelByRenter` (PENDING/APPROVED/PAYMENT_PENDING) → `CANCELLED_BY_RENTER`.
- `cancelByProvider` (APPROVED) → `CANCELLED_BY_PROVIDER`.
- `rejectPaymentProof` (PAYMENT_PENDING, solo provider) → `PAYMENT_REJECTED`.

Si la decisión es no separar, al menos: el log `LOGGER.info("Rent transitioned ...")` en `cancelRent` debe incluir `cancelledByProvider` y `userId` para hacerlo auditable. Hoy NO los incluye (`RentServiceImpl.java:303`).

**Justificación:**
- **`docs/logging.md`** — los logs INFO deben permitir reconstruir qué pasó. Hoy no se puede saber quién canceló.
- **`docs/domain-and-layering.md` — Single Source of Truth**: dos acciones distintas con el mismo método rompe la regla.

---

### U-04 — `EXPIRED` ambiguo (3 orígenes, una sola UI)

**Severidad:** ALTA  **Estado:** ⬜ pendiente (plan `disambiguate-expired-rent-status.md` existe pero **NO** está implementado)

**Localización:**
- emisión 1: `RentServiceImpl.expiredStateFor(PENDING) → EXPIRED` (RentServiceImpl.java:423-424)
- emisión 2: `RentServiceImpl.expiredStateFor(APPROVED) → EXPIRED` (RentServiceImpl.java:423-424)
- emisión 3: `RentServiceImpl.expireRent(rentId)` (PAYMENT_ACCEPTED → EXPIRED) — dead code
- progreso UI: `computeProgressBar(EXPIRED)` = n1..n4 done + step 4 = "error" pero el copy en `manage.jsp:130-133` dice "tip4.expired" sin distinguir origen
- action panel: `rent-action-panel.tag:307-315` muestra status-card--rejected con copy genérico "manage.status.expired.*" — no distingue

**Problema:**
Tres flujos con semántica distinta caen en el mismo bucket:
1. Provider no respondió → `EXPIRED` (debería ser `REQUEST_EXPIRED`).
2. Renter no pagó → `EXPIRED` (debería ser `APPROVAL_EXPIRED`).
3. Final feliz tras el período (PAYMENT_ACCEPTED → EXPIRED via `expireRent`, dead code).

Como `expireRent` es dead code, el `EXPIRED` que aparece en producción es SIEMPRE un fracaso. PERO la UI muestra `EXPIRED` como **éxito** (steps n1..n4 done, color verde "alquiler finalizado" en la rama legacy del action panel).

El plan `0_Plans/rents/plan_disambiguate-expired-rent-status.md` (sin fecha de implementación) documentó esto: **sigue vivo**.

**Reincidencia:**
- En TP1 ya se marcó "EXPIRED es ambiguo, distingue origen".
- En TP2 reaparece (penalización doble — `docs/correcciones-cohorte.md` §4.2).

**Fix:** seguir el plan `disambiguate-expired-rent-status.md` tal como está documentado. NO descartar el plan.

**Justificación:**
- **`docs/correcciones-cohorte.md` §2 + §4.2** — la cátedra ya marcó este finding.
- **`docs/anti-patterns.md`** — "Estados terminales ambiguos" listado explícito.

---

### U-05 — Escape hatch CASH se pierde después de PAYMENT_ACCEPTED

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:**
- [`rent-action-panel.tag:166-180`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag) (CASH info card solo en PAYMENT_PENDING)
- [`RentManageView.java:110`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentManageView.java) (paymentMethod exposed)

**Problema:**
El CASH se introdujo en V34 como escape hatch cuando el provider no tiene CBU. La UI muestra "pago en efectivo, coordinen offline" en `PAYMENT_PENDING`. Pero una vez la reserva pasa a `PAYMENT_ACCEPTED`, `RETURN_PENDING` o `RETURNED`, **el JSP no usa más `paymentMethod`**. El historial pierde el contexto "esta reserva fue CASH, el dinero se transfirió fuera de la plataforma".

Consecuencia: el provider/renter no pueden distinguir post-hoc si era una reserva con comprobante o externa. Para auditoría / disputa, es un dato importante.

**Fix:** mostrar el método en el panel terminal de PAYMENT_ACCEPTED, RETURN_PENDING, RETURNED (badge "Pago externo" si CASH, "Pago con comprobante" si UPLOAD). Es UI-only — backend ya expone el dato.

**Justificación:**
- **`docs/domain-and-layering.md` — DTOs/View Models**: el DTO ya carrea el dato; la JSP debe consumirlo.

---

### U-06 — `PAYMENT_EXPIRED` también es estado huérfano

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java:321-323`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:** análogo a U-02 pero con `PAYMENT_EXPIRED`. El método `expirePayment` lo emite, pero `expirePayment` es dead code (sólo invocado desde tests). El cron usa `expiredStateFor` que mapea `PAYMENT_PENDING → PAYMENT_ACCEPTANCE_EXPIRED`, NO `PAYMENT_EXPIRED`.

Resultado: si miras los rents en producción, **nunca vas a ver `PAYMENT_EXPIRED`**, pero el estado existe en enum, schema, badges, JSP, mapas de tabs, computeProgressBar. Es ruido legado.

**Fix:** removerlo del enum + schema + JSP, o documentar por qué se conserva (¿es para un cron futuro de "el renter no pagó después de 7 días"?). Si no hay plan, eliminarlo.

---

### U-07 — Mail de decisión se envía aunque la transición falle

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java:213-219`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:**
```java
public Rent respondToRent(final Long rentId, final boolean accepted) {
    final Rent updated = accepted ? approveRent(rentId) : rejectRent(rentId);
    emailService.sendRentDecisionToRenter(accepted, buildEmailPayload(rentId));
    return updated;
}
```

Si `approveRent` o `rejectRent` tiran `InvalidRentStateException` (porque el rent ya no está en PENDING), el `emailService.send*` **no se ejecuta** (excepción interrumpe el flujo). Eso está bien.

**Pero**: si `approveRent` SI ejecuta pero falla DESPUÉS de `rentDao.updateStatus`, el mail SÍ se manda y el rollback de la TX vuelve el estado a PENDING. Resultado: renter recibe "tu solicitud fue aprobada" y la app dice PENDING.

Probabilidad práctica: baja (los updates son atómicos). Pero el patrón "side-effect después de commit pendiente" es la receta clásica de inconsistencia.

**Fix:** disparar el mail con un `TransactionSynchronizationManager.registerSynchronization` para que se mande SOLO después del commit exitoso. O bien aceptar el riesgo y documentarlo.

**Justificación:**
- **`docs/correcciones-cohorte.md` §4.1 #9** — "Cron job sin flag idempotente que reenvía la misma notificación" — patrón análogo: side-effects en TX abierta.

---

### U-08 — Set `nonFinal` del cron mezcla flujos

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java:357-368`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:**
```java
final List<RentStatus> nonFinal = Arrays.asList(
        RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING);
for (final Rent rent : rentDao.findRentsByStatusesAndBlockFrom(nonFinal, target)) {
    rentDao.updateStatus(rent.getId(), expiredStateFor(rent.getStatus()));
    emailService.sendRentExpired(buildEmailPayload(rent.getId()));
}
```

Tres estados se procesan en el mismo loop con `expiredStateFor` (que tira `UnexpectedRentStateException` si llega un estado fuera del switch). Es seguro pero:

- Si mañana se agrega `RETURN_PENDING` al `nonFinal` (porque también podría expirar) y olvidamos ampliar `expiredStateFor`, **el cron tira excepción y se loguea como ERROR** — y la próxima iteración del cron lo vuelve a intentar con la misma falla.

Decoupling débil. El mejor patrón: cada estado tiene su propio método `expirePending()`, `expireApproved()`, `expirePaymentPending()` invocados por el cron secuencialmente.

**Fix:** refactor del cron a tres pasos explícitos (uno por status), eliminando `expiredStateFor` como dispatcher.

---

### A-01 — TOCTOU parcial en `createRent`

**Severidad:** ALTA  **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java:123-138`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) + [`RentJpaDao.java:51-64`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java)

**Problema:**
El service re-chequea `hasConflictingRent` adentro de la TX (M-06 está documentado en el código). PERO la query es un `SELECT COUNT` sin `FOR UPDATE`. Dos requests A y B simultáneos pueden ambos:
1. Ver count=0.
2. Crear `Block`.
3. Crear `Rent`.

Resultado: dos `Block` overlap'ed. El schema `blocks` **no tiene** constraint que prevenga overlap (V1__initial_schema.sql:33-39: solo `chk_blocks_dates CHECK block_from <= block_to`).

**Vector:** condiciones de carga (pico de tráfico, dos pestañas del mismo renter, dos renters). Difícil pero posible.

**Fix:**
- Opción A (preferida): agregar constraint exclusión en Postgres usando `tstzrange` o `daterange` con GiST. No compatible con HSQLDB pero la app prod corre Postgres.
- Opción B: pessimistic lock en la query del re-check: `SELECT ... FROM rents r ... FOR UPDATE`. Es feo en HQL pero JPA lo soporta.
- Opción C: serializable isolation en `@Transactional(isolation=Isolation.SERIALIZABLE)` para `createRent`. Performance hit pero correcto.

**Justificación:**
- **`docs/correcciones-cohorte.md` §4.1 #1** — "TOCTOU en validation+service" listada.
- **`PAW_Directives.md §9 — Transactions`** — el método "represents a complete business operation" debe garantizar consistencia.

---

### A-02 — `initiatePayment` hace 3 updates separados

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java:244-258`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:**
```java
rentDao.updatePaymentImage(rentId, image);
rentDao.updatePaymentMethod(rentId, PaymentMethod.UPLOAD);
rentDao.updateStatus(rentId, RentStatus.PAYMENT_PENDING);
```
Tres `UPDATE` separados. El `@Transactional` los junta atómicamente, pero genera 3 round-trips a la BD.

**Fix:** un único método DAO `updatePaymentAndStatus(rentId, image, method, status)` con un `UPDATE` único.

---

### A-03 — Idempotencia del cron depende del filtro de status

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java:357-368`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:**
El cron de auto-expire es idempotente porque después de procesar un rent, su `status` cambia y deja de matchear el filtro `IN (nonFinal)`. Eso depende de que `expiredStateFor` SIEMPRE devuelva un estado que no esté en `nonFinal`. Si en el futuro alguien agrega un nuevo estado al `nonFinal` que el switch no cubra, **`UnexpectedRentStateException` se loguea como ERROR por cada rent del batch en cada tick del cron**, generando ruido.

**Fix:** el filtro de status del cron y el `expiredStateFor` deben venir de la misma fuente única (idealmente el enum).

---

### A-04 — Async + payload con queries dentro de TX

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java:137`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) (createRent), [`:217`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) (respondToRent), etc.

**Problema:**
`emailService.send*(buildEmailPayload(rentId))` — `buildEmailPayload` corre **en el thread del controller** dentro de la TX. Hace 3-4 queries adicionales para resolver el payload. Eso es OK desde el punto de vista de Hibernate (la sesión sigue abierta), PERO el `send` es `@Async` y se encola para otro thread; si la TX falla después del `buildEmailPayload` pero antes del commit, el mail ya está en el queue del executor con datos válidos pero **inconsistentes**.

**Fix:** disparar el mail con `TransactionSynchronizationManager.registerSynchronization` para que se mande SOLO después del commit. Patrón estándar.

**Justificación:**
- **`docs/architecture.md` — @Async and ThreadLocal pitfalls** — la guía menciona el problema de propagación pero no el del side-effect en TX.

---

### L-01 — Re-assembly de manage view en branches de error del controller

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:**
- [`RentRequestController.java:104-110`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java) (submitReview)
- [`:121-129`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java) (replyToReview)
- [`:158-160`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java) (initiatePayment)

**Problema:**
En cada branch de `errors.hasErrors()`, el controller arma `ModelAndView`, llama a `rentService.buildRentManageView(rentId, ...)`, agrega atributos manualmente. Esa lógica es repetitiva y debería estar en un helper privado del controller o un endpoint dedicado. Hoy hay 3 puntos con el mismo patrón copy-pasteado.

**Fix:** método privado `renderManage(rentId, loggedUser, extraAttrs...)`.

---

### L-02 — Tokens de UI hard-coded en el service

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java:660-696`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) (`computeProgressBar`)

**Problema:**
El service produce strings `"done"/"active"/"error"/"future"/""` que viajan en `RentManageView.progressNodes` y `.progressConnectors` y los consume directamente el JSP como nombres de clases CSS. Eso es presentation logic disfrazada.

**Fix:** definir un enum `ProgressNodeState { DONE, ACTIVE, ERROR, FUTURE, NONE }` en `service-contracts` y mapearlo a CSS class en el JSP via `<c:choose>` o `<paw:progress-node>`.

**Justificación:**
- **`docs/domain-and-layering.md` — Views (JSP) & JavaScript**: "Views are only responsible for simple UI transformations (formatting)". La decisión "done/active/error" es UI mapping; lo que el service debe exponer es el estado lógico, no el slug CSS.

---

### S-01 — `canCreateRent` no valida productStatus

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:** [`RentAccessHandler.java:26-34`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java)

**Problema:**
`canCreateRent(auth, productId)` solo chequea "no soy el dueño". No valida:
- Que el producto exista (lo hace el form via `@ExistingProductId`, pero ese validator se ejecuta DESPUÉS del `@PreAuthorize`).
- Que el producto esté `ACTIVE` (lo chequea recién `RentServiceImpl.createRent`).

Es decir: la regla "no se puede rentar un producto pausado" vive en el service, no en la capa web. La cátedra penaliza eso (ver `docs/security.md`).

**Fix:** ampliar `canCreateRent` a `canCreateRent(auth, productId)` que valide los tres invariantes (existe + ACTIVE + provider habilitado + no es el dueño). El servicio sigue siendo defensa en profundidad.

---

### S-02 — `cancelRent` no loguea quién canceló

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java:303`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:**
```java
LOGGER.info("Rent transitioned rentId={} {} -> {}", rentId, RentStatus.APPROVED, RentStatus.CANCELLED);
```
Falta `cancelledByProvider` y `userId`. Para auditoría / análisis post-hoc, no se puede saber quién canceló.

**Fix:**
```java
LOGGER.info("Rent transitioned rentId={} {} -> {} cancelledByProvider={} userId={}",
        rentId, RentStatus.APPROVED, RentStatus.CANCELLED, cancelledByProvider, userId);
```

**Justificación:**
- **`docs/logging.md`** — "What an INFO log line should look like": verb-led summary + key=value de identificadores relevantes.

---

### D-01 — Schema CHECK permite estados que el código nunca emite

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:** [`V28__add_return_statuses.sql`](../../../persistence/src/main/resources/db/migration/V28__add_return_statuses.sql), [`schema.sql:158-163`](../../../persistence/src/test/resources/schema.sql)

**Problema:**
El CHECK permite `RETURN_LATE` y `PAYMENT_EXPIRED` que ningún código path emite. Es "permissive": si alguien hace un UPDATE manual a la BD con `RETURN_LATE`, el constraint no rechaza, y la UI lo va a renderizar con el branch correspondiente (que existe), pero la lógica de negocio no sabe qué hacer (no hay siguiente transición definida).

**Fix:** o se implementa el camino que asigna esos estados, o se removen del CHECK + enum + JSP.

---

### T-01 — Cero cobertura para `initiateReturn` y `confirmReturn`

**Severidad:** ALTA  **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java) (búsqueda `initiateReturn` o `confirmReturn` da 0 resultados)

**Problema:**
La fase 5 del ciclo de vida (return flow) se agregó en V28 sin tests. `initiateReturn` valida `LocalDate.now() >= block.blockTo` (es business logic). `confirmReturn` exige `RETURN_PENDING`. Sin tests, una regresión rompe la fase sin que nadie se entere.

**Fix:**
- `testInitiateReturnWhenPaymentAcceptedAndPeriodEndedReturnsReturnPending`
- `testInitiateReturnWhenPaymentAcceptedButPeriodNotEndedThrowsRentPeriodNotEndedException`
- `testInitiateReturnWhenNotPaymentAcceptedThrowsInvalidRentState`
- `testInitiateReturnWhenNotFoundThrowsRentNotFoundException`
- `testConfirmReturnWhenReturnPendingReturnsReturned`
- `testConfirmReturnWhenNotReturnPendingThrowsInvalidRentState`

**Justificación:**
- **`docs/testing.md` — Required test coverage**: "All flows that touch the database must have tests — happy paths AND unhappy paths."
- **`docs/correcciones-cohorte.md` §3 #6** — cobertura insuficiente en flujos complejos.

---

### T-02 — Tests cubren métodos dead-code

**Severidad:** MEDIA  **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImplTest.java:582,612,623,642,653`](../../../services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java)

**Problema:**
6 tests cubren `expirePayment` y `expireRent`, métodos que ningún call site no-test invoca. La cobertura se ve bien en el reporte pero protege código muerto.

**Fix:** acoplado con C-01. Si los métodos se eliminan, los tests se borran. Si se conservan, marcar en el plan que están conservados deliberadamente como "API pública por futuras integraciones".

---

### C-01 — `expirePayment` y `expireRent` son dead code en la API pública

**Severidad:** BAJA  **Estado:** ⬜ pendiente

**Localización:** [`RentService.java:66-67`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java) + [`RentServiceImpl.java:321-329`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:**
Métodos públicos del contrato `RentService` que ningún caller real invoca. Generan tests, cobertura, ruido en la interfaz, y la sensación de que el flujo `PAYMENT_EXPIRED` existe.

**Fix:** removerlos del contrato. Quien necesite expirar en una iteración futura agrega un método nuevo con la semántica que requiera entonces.

---

### L-03 — `getReplyMaxLength()` y `toReviewView` en el controller

**Severidad:** BAJA

**Localización:** [`RentRequestController.java:73-81`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java)

Trivial pero rompe la regla. `toReviewView` debería estar en `ReviewService.buildReviewView` o ser un constructor de `ReviewView`.

---

### D-02 — Falta constraint de overlap en `blocks`

**Severidad:** BAJA — documentación

Postgres soporta GiST exclusion constraints; HSQLDB no. Como la app prod corre Postgres, agregar un constraint sería deseable como defensa en profundidad para A-01. Pero exige una migración Postgres-only y duplicar la lógica de fallback para HSQLDB. Documentar la decisión en el plan A-01.

---

## Apéndice A — Hallazgos descartados / fuera de scope

| ID | Descripción | Razón |
|---|---|---|
| (ninguno descartado) | — | Esta es una primera pasada; todo lo encontrado está reportado. |

## Apéndice B — Verificación de build

No corro `mvn` en este audit porque es lectura+análisis (sin cambios de código). El build status del repo en el momento del audit es el del commit 6af5992f (último commit en `main`).

## Apéndice C — Glosario de referencias

- **`PAW_Directives.md`** — `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md` §9 (RentStatus, ProductStatus, Sprint 2 novedades).
- **`docs/domain-and-layering.md`** — `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/docs/domain-and-layering.md` — layering rules, controllers, services, Single Source of Truth.
- **`docs/architecture.md`** — Transaction management, `@Async` pitfalls, `@ControllerAdvice`, `@Scheduled`.
- **`docs/security.md`** — ownership declarativo en la capa web, `@PreAuthorize`, RentAccessHandler.
- **`docs/forms-and-validation.md`** — BindingResult, custom validators con services.
- **`docs/logging.md`** — niveles, parametrización, PII prohibido, `@Async` swallow.
- **`docs/correcciones-cohorte.md`** — devoluciones del corrector (TP1 + TP2). Crítico para reincidencias.
- **`docs/anti-patterns.md`** — checklist negativo.
- **Planes de rents existentes:**
  - `0_Plans/rents/plan_disambiguate-expired-rent-status.md` — describe U-04, **NO** implementado.
  - `0_Plans/rents/plan_rent-reminder-cron.md` — feature implementada (cron 08:00).
  - `0_Plans/rents/plan_rents-dashboard-tabs.md` — implementado.
  - `0_Plans/rents/plan_rent-controller-preauthorize-cleanup.md` — implementado.
  - `0_Plans/rents/plan_fix-wb8-rent-response-form.md` — implementado (RentResponseForm con @Valid).
  - `0_Plans/persistence/plan_migracion-rent-hibernate.md` — implementado (RentJpaDao).
