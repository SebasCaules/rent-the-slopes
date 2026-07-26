# Feature C — Pickup & Return Experience (Sprint 5)

> Plan de planificación (overseer). **No se tocó código fuente.** Único output: este `.md`.
> Marketplace de alquiler de equipo de nieve · Spring MVC + JSP/JSTL · Maven multi-módulo · JDBC→JPA/Hibernate.

## Resumen ejecutivo

| Story | Pts | Qué pide | Estado en el repo HOY | Esfuerzo | Bloqueante |
|---|---|---|---|---|---|
| **PAW20-208** | 5 | Provider define **meeting point** (lugar de retiro/devolución) "for each reservation" | Existe pickup **por profile** (`User.address`) + plan **por publicación** (`plan_product-pickup-overrides.md`, NO implementado). Per-reservation NO existe. | M–L | ⚠️ schema (depende de decisión per-publicación vs per-reserva) |
| **PAW20-209** | 3 | Provider define **horarios** de pickup/return (schedules) | Existe availability **por profile** (`User.availabilityFrom/To`) + override por publicación planificado. Per-reservation NO existe. | M | ⚠️ schema (igual que 208) |
| **PAW20-210** | 3 | Renter **ve** pickup location + schedule en detalle de reserva | `rent/manage.jsp` ya muestra `providerAddress` + `providerAvailability` (del profile). Falta: que muestre lo definido por 208/209. | S | — (depende de 208/209) |
| **PAW20-233** | 3 | Recordatorio por mail antes del **PICKUP** | **YA IMPLEMENTADO**: cron `sendUpcomingRentReminders` 24h antes de `block.blockFrom` (= pickup). Idempotente con `reminder_sent`. | S (verificar/ajustar) | — |
| **PAW20-234** | 3 | Recordatorio por mail antes del **RETURN** | NO implementado (el cron solo mira `blockFrom`). `blockTo` = fecha de devolución. | M | ⚠️ schema (flag idempotente `return_reminder_sent`) |
| **PAW20-235** | 5 | Renter **contacta al provider** desde el detalle de reserva | `rent/manage.jsp` ya muestra email del provider (chip copiable) + dirección + availability. Falta CTA explícito de "contactar". | S–M | — (a menos que se elija mensajería in-app) |
| ~~PAW20-232~~ | 3 | **DUPLICADO IDÉNTICO de 233.** No se planifica. Ver ❓ pregunta abajo. | — | — | — |

### ⚠️ Bloqueantes consolidados
1. **PAW20-208/209 — schema nuevo** dependiente de una decisión de diseño no resuelta (per-publicación vs per-reserva). Próxima migración libre: **V36** (la última es `V35__admin_invite_token.sql`; el `plan_product-pickup-overrides.md` *reclama* V36 pero NO está implementado → **coordinar número**). Cualquier columna/tabla nueva exige también `persistence/src/test/resources/schema.sql` (parity HSQLDB).
2. **PAW20-234 — schema nuevo**: columna `return_reminder_sent BOOLEAN NOT NULL DEFAULT FALSE` en `rents` (idempotencia del cron). Migración V37 (o la que toque tras 208/209).

### ❓ Preguntas clave para el equipo
- **PAW20-232:** es idéntico a 233 (pickup reminder). ¿Se descarta como duplicado, o el ticket debía decir "return date" y entonces se solapa con 234? Si era "return", 232≡234 y queda una sola story de return-reminder.
- **PAW20-208/209 vs `plan_product-pickup-overrides.md`:** las stories dicen "for each reservation". ¿El meeting point/schedule es **por publicación** (lo que ya cubre ese plan, reutilizable) o **por reserva individual** (nuevo, mucho más costoso)? Recomendación abajo: per-publicación.
- **PAW20-235:** ¿"contactar" = mostrar datos de contacto / `mailto:` (lo más conservador, casi hecho) o sistema de mensajería in-app (gran scope, no pedido explícitamente)?

---

## Hallazgos de exploración (código real verificado)

- **Una `Rent` tiene exactamente un `Block`** (`Rent.block` → `Block.blockFrom`/`blockTo`, `models/.../Block.java`). Por lo tanto: **pickup date = `block.blockFrom`** y **return date = `block.blockTo`**. Esto es la clave de 233/234.
- **El cron de recordatorios YA existe y es robusto:** `RentServiceImpl.sendUpcomingRentReminders()` (`services/.../RentServiceImpl.java:337-372`) está anotado `@Scheduled(cron = "0 0 8 * * *")`, corre dos pasos (auto-expirar no-firmes + recordar firmes), es idempotente vía `reminder_sent` y devuelve `RentReminderSummary` (testeable sin `verify`). `@EnableScheduling` ya está en `WebConfig.java:54`.
- **El mail de reminder ya respeta el locale del destinatario:** `EmailServiceImpl.sendRentReminder` (`:531`) envía a renter y provider con `payload.getRenterLocale()`/`getProviderLocale()`, `@Async` + `try/catch(RuntimeException)` + `LOGGER.error`. Los `User` se materializan en `buildEmailPayload` (`RentServiceImpl:675`, dentro de la tx de lectura) y se pasan al payload → **no hay acceso lazy en el thread async** (cumple la regla TP2).
- **Template + i18n del start-reminder ya existen:** `services/.../email-templates/rent-reminder.html` + keys `email.rent-reminder.*` (es/en/fr, `messages.properties:935-941`).
- **`rent/manage.jsp` ya expone contacto del provider:** email en chip copiable (`product-attribute is-copyable`, líneas 797-819), `providerAddress` (línea 812), `providerAvailability` (vía `rent-action-panel.tag`). DTO: `RentManageView` con `providerEmail`, `providerAddress`, `providerCbu`, `providerAvailability`.
- **`User` NO tiene campo `phone`.** Contacto = email (+ dirección + horarios).
- **El pickup override por publicación NO está en el código:** no hay columnas `pickup_address`/`availability_from/to` en `products`, no hay V36, no hay `resolveEffectivePickupDetails`. El plan existe pero está sin ejecutar.
- **`@Scheduled` único en el proyecto:** `RentServiceImpl:339`. Cualquier nuevo cron es marca `⚠️ a consultar`.

---

## PAW20-208 (5 pts) — Provider quiere definir un **meeting point** de pickup y return para cada reserva

### Análisis
La story dice "for each reservation", pero el modelo del proyecto y el plan ya escrito empujan hacia **per-publicación**. Lo que YA existe:
- `User.address` (profile) — pickup default, obligatorio antes de publicar (`PublishPrerequisite.ADDRESS`), mostrado al renter en `rent/manage.jsp` post-reserva.
- `plan_product-pickup-overrides.md` — override **por publicación** de `pickup_address` (null = heredar del profile), con `ProductService.resolveEffectivePickupDetails`. **NO implementado.**

**Tensión central (per-publicación vs per-reserva):**
- *Per-publicación*: el meeting point es del producto; todas las reservas de ese producto comparten lugar. Es el modelo natural de un marketplace de alquiler (el equipo se retira siempre del mismo lado). Reutiliza el plan existente casi al 100%.
- *Per-reserva*: cada reserva podría tener su propio punto de encuentro. Más flexible pero: (a) requiere columna en `rents`/tabla nueva, (b) ¿quién y cuándo lo setea? El provider tendría que editar cada reserva → nuevo flujo/endpoint/vista. (c) Choca con que hoy el provider no "edita" reservas, solo aprueba/rechaza/acepta pago.

### Alternativas
- **A (RECOMENDADA, conservadora) — Per-publicación, reutilizar `plan_product-pickup-overrides.md`.** El meeting point es `products.pickup_address` (override del profile). 208 ≈ ejecutar Phase 1–5 de ese plan acotado al *address*. 210 lo muestra vía la resolución de fallback ya diseñada. **Tradeoff:** no es literalmente "per reservation", pero es lo que el dominio soporta sin reinventar el flujo del provider. *Anotar la divergencia con la story y validarla con el equipo.*
- **B — Per-reserva real.** Nueva columna `rents.meeting_point VARCHAR(200)` (nullable, default = resolver del producto/profile) + endpoint `POST /rents/{id}/meeting-point` para que el provider lo fije al aprobar, + sección editable en `manage.jsp` lado provider. **Tradeoff:** scope L, nuevo flujo de edición de reserva, más superficie de ownership/validación. Solo si el equipo confirma que "for each reservation" es literal.
- **C — Híbrido:** per-publicación como default + posibilidad de override per-reserva al aprobar. Máxima flexibilidad, máximo costo. Descartar salvo pedido explícito.

### Archivos a tocar (Alternativa A)
- **Model:** `models/.../Product.java` — `@Column(name="pickup_address", length=200) private String pickupAddress;` + getter (sin lógica de fallback en el getter).
- **Persistence:** `persistence-contracts/.../ProductDao.java` (params en `createProduct`/`updateProduct`), `persistence/.../ProductJpaDao.java` (constructor + JPQL `UPDATE`).
- **Service:** `service-contracts/.../ProductService.java` (params en create/update/replicate + nuevo `resolveEffectivePickupDetails`), `services/.../ProductServiceImpl.java` (forward + regla de fallback — **única fuente de verdad de la regla de negocio**), nuevo DTO `service-contracts/.../dto/PickupDetails.java` (data carrier).
- **Forms/validación:** `webapp/.../form/PublishProductForm.java` (+`EditProductForm`/replicate) — `@Size(max=200) private String pickupAddress = "";` (blank = heredar), `BaseProductFormController.buildFormFromProduct` (prefill).
- **Vistas:** `publish/publishProduct.jsp`, `edit/editProduct.jsp`, `replicate/replicateProduct.jsp` — sección "pickup details for this listing".
- **Controllers:** `PublishProductController`, `EditProductController`, `ReplicateProductController` — pasar `pickupAddress` normalizado (null-if-blank).

### Modelo / schema / migración → ⚠️ BLOQUEANTE
- **Nueva** `persistence/src/main/resources/db/migration/V36__product_pickup_overrides.sql`:
  ```sql
  ALTER TABLE products ADD COLUMN pickup_address VARCHAR(200);
  -- availability_from/to TIME se agregan en PAW20-209 (mismo plan; ver nota de coordinación)
  ```
- **Editar** `persistence/src/test/resources/schema.sql` — misma columna nullable en `products` (parity HSQLDB, requerido por `hbm2ddl.auto=validate`).
- **`populator.sql`** — al menos un producto con `pickup_address` no-null (camino override) y uno con NULL (camino heredar). Las filas existentes quedan válidas (nullable).
- ⚠️ **Coordinar número de migración** con `plan_product-pickup-overrides.md` (reclama V36 pero no ejecutado) — fusionar ambos en una sola V36 o partir address (V36) / availability (V36 mismo) para no duplicar.

### i18n (es/en/fr + default)
- `product.pickup.section.title`, `product.pickup.address.label`, `product.pickup.address.hint` ("dejar en blanco para usar tu dirección de perfil"), `product.pickup.profileDefault` (muestra el default actual). Sin strings hardcodeados; `aria-label`/`title` también con `<spring:message>`.

### Tests (docs/testing.md)
- **Persistence** (`ProductJpaDaoTest`): `createProduct` y `updateProduct` deben assertar `pickup_address` con `JdbcTestUtils.countRowsInTableWhere` (todas las columnas persistidas, valor exacto), + caso con override NULL. `em.flush()` antes del assert.
- **Service** (`ProductServiceImplTest`): `resolveEffectivePickupDetails` → override presente devuelve override; override null devuelve default del provider. **Sin `Mockito.verify`/`spy`**, assertar valor de retorno.

### Riesgos
- Divergencia con la literalidad de la story ("for each reservation"). **Validar con el equipo antes de implementar.**
- Solape directo con `plan_product-pickup-overrides.md`: ejecutar ese plan, no duplicar.

---

## PAW20-209 (3 pts) — Provider quiere definir **horarios** (schedules) de pickup y return

### Análisis
Mismo patrón que 208 pero para horarios. Hoy: `User.availabilityFrom/To` (`LocalTime`, profile), obligatorio antes de publicar, mostrado en `manage.jsp` (`providerAvailability`, formateado en `RentServiceImpl.buildRentManageView:541` con `MANAGE_TIME_FMT = "hh:mm a"`). El `plan_product-pickup-overrides.md` ya diseña el override por publicación de `availability_from/to` + un **time-picker 12h AM/PM compartido** (tag reusable profile + producto).

**Matiz "pickup AND return schedules":** la story sugiere DOS franjas horarias (una para retirar, otra para devolver). Hoy hay UNA sola franja de availability. ❓ ¿Una franja única alcanza, o se requieren dos rangos distintos (pickup vs return)? Si son dos, el schema y el form duplican (`pickup_from/to` + `return_from/to`).

### Alternativas
- **A (RECOMENDADA) — Una franja de availability por publicación (override del profile).** Reutiliza el plan existente: `products.availability_from/to TIME` (null = heredar). Cubre "horario de intercambio" como una sola ventana. **Tradeoff:** no separa pickup de return; pero es lo que ya existe end-to-end y lo más simple. *Anotar la pregunta.*
- **B — Dos franjas separadas (pickup + return).** `products.pickup_from/to` + `products.return_from/to` (4 columnas TIME). Form con dos `availability-range-picker`. **Tradeoff:** doble schema, doble UI, doble validación cross-field. Solo si el equipo confirma que se necesitan horarios distintos.

### Archivos a tocar (Alternativa A)
- Igual que 208 + `availabilityFrom/availabilityTo` (`LocalTime`) en `Product`, `ProductDao`, `ProductJpaDao`, `ProductService`, forms.
- **Form compartido** `webapp/.../form/AvailabilityRangeForm.java` + contrato `HasAvailabilityRange` + validador `@AvailabilityRange(required)` (per el plan existente — extraer de `UpdateAvailabilityForm`, sin `@NotNull` field-level en la base).
- **Tag** `WEB-INF/tags/availability-range-picker.tag` (12h AM/PM, sin drum) — reusado en `profile/index.jsp` y en los 3 forms de producto.
- **Service:** `resolveEffectivePickupDetails` devuelve también `availabilityFrom/To` efectivos (override o profile, por campo).

### Modelo / schema / migración → ⚠️ BLOQUEANTE
- En la **misma V36** (coordinar con 208 y `plan_product-pickup-overrides.md`):
  ```sql
  ALTER TABLE products ADD COLUMN availability_from TIME;
  ALTER TABLE products ADD COLUMN availability_to   TIME;
  ```
- `schema.sql` de test + `populator.sql` (un producto con override de horario, uno heredando).

### i18n (es/en/fr)
- `product.pickup.availability.label`, `product.pickup.availability.hint`, `validation.availability.required`, `validation.availability.incomplete` (reusar `validation.availability.range.invalid` existente).

### Tests
- Persistence: `availability_from/to` en los asserts de create/update (valor exacto, `em.flush()`).
- Service: `resolveEffectivePickupDetails` para horarios (override/heredar por campo). Validador (incomplete/required/range) vía test de form o tabla de verdad documentada.

### Riesgos
- Ídem 208 (solape con plan existente; literalidad "for each reservation").
- ❓ una franja vs dos (pickup/return).

---

## PAW20-210 (3 pts) — Renter quiere **ver** pickup location + schedule en el detalle de reserva

### Análisis
**Depende de 208 y 209.** `rent/manage.jsp` YA muestra `providerAddress` + `providerAvailability` (hoy tomados del **profile** en `RentServiceImpl.buildRentManageView:569,575`). El único cambio es: que esos valores reflejen el **meeting point/schedule efectivo** (override de la publicación si existe, si no el profile). La regla de "qué valor gana" vive en `ProductService.resolveEffectivePickupDetails` (single source of truth), no en el JSP ni en el controller.

### Alternativas
- **A (RECOMENDADA) — Cambiar la fuente en `buildRentManageView`, sin tocar la estructura del JSP.** Reemplazar `provider.getAddress()`/`provider.getAvailabilityFrom()/To()` por `productService.resolveEffectivePickupDetails(product)`. Mantener el formateo (`MANAGE_TIME_FMT`) en el view-builder. `RentManageView` y `manage.jsp` no cambian estructuralmente — los strings ya existentes (`providerAddress`, `providerAvailability`) ahora cargan el valor efectivo. **Tradeoff:** mínimo; reusa todo.
- **B — Sección nueva "Punto de encuentro" separada de los datos del provider.** Si el equipo quiere distinguir visualmente "datos del provider" de "lugar/horario de intercambio", agregar una `<paw:form-section>` propia con icono mapa + reloj. Más claro UX, un poco más de JSP/i18n. Combinable con A.

### Archivos a tocar
- `services/.../RentServiceImpl.java` `buildRentManageView` (~:541-575) — usar `resolveEffectivePickupDetails`.
- (Opcional B) `rent/manage.jsp` — sección dedicada; nuevas keys i18n.
- `RentManageView` — sin cambios estructurales (A) o + un par de getters (B).

### Modelo / schema → ninguno propio (hereda de 208/209).

### i18n (es/en/fr)
- Solo si se hace la sección dedicada (B): `manage.pickup.section`, `manage.pickup.location`, `manage.pickup.schedule`.

### Tests
- Service (`RentServiceImplTest.toManageView`/`buildRentManageView`): el valor efectivo refleja el override cuando está seteado, el profile cuando es null. Sin `verify`.

### Riesgos
- Acoplamiento de orden: **no se puede entregar 210 sin 208/209**. Si 208/209 se difieren, 210 se queda con el comportamiento actual (profile).

---

## PAW20-233 (3 pts) — Recordatorio por mail antes del **PICKUP**

### Análisis — ⚠️ YA IMPLEMENTADO
Pickup date = `block.blockFrom`. El cron `RentServiceImpl.sendUpcomingRentReminders()` (`:337`) ya manda recordatorio 24h antes de `blockFrom` a renter y provider (`emailService.sendRentReminder`, `:362`), idempotente con `reminder_sent`, locale del destinatario, `@Async`, materialización previa de `User`. Template + i18n es/en/fr existen. **Esta story está cubierta por `plan_rent-reminder-cron.md` ya ejecutado.**

### Alternativas
- **A (RECOMENDADA) — Verificar y cerrar.** Confirmar que el copy del mail habla de "retiro/pickup" (hoy `email.rent-reminder.intro.*` dice "te recordamos que tu reserva comienza mañana. Coordiná con el proveedor el retiro" — ya es pickup). Marcar la story como done con evidencia.
- **B — Renombrar semántica** si se separa de 234 (ver abajo): pasar de "rent-reminder" genérico a "pickup-reminder" explícito para no confundir con el return reminder. Solo si se quiere claridad de naming.

### Archivos a tocar
- Ninguno funcional (A). Si B: ajustar keys/template a naming "pickup".

### Tests
- Ya existen: `RentJpaDaoTest.testFindRentsByStatusAndBlockFrom*`, `RentServiceImplTest` (`sendUpcomingRentReminders`, `:1027+`). No agregar nada salvo gap.

### Riesgos / dependencias
- ❓ relación con 232 (duplicado) — ver pregunta. Si 232 era "return", se descarta 232 y 233 queda como única story de pickup.

---

## PAW20-234 (3 pts) — Recordatorio por mail antes del **RETURN**

### Análisis
Return date = `block.blockTo`. **NO implementado**: el cron solo filtra por `blockFrom`. Es una **extensión directa** del patrón de `plan_rent-reminder-cron.md`: misma estructura, pero apuntando a `blockTo = hoy + 1` y con un flag idempotente **separado** (`return_reminder_sent`), porque una reserva ya tuvo su pickup-reminder (`reminder_sent = TRUE`) y aún debe recibir el return-reminder.

⚠️ **Cron idempotente (regla dura TP2):** sin un flag separado, el cron mandaría el return-reminder infinitas veces (o nunca, si reusara `reminder_sent`). El flag se marca en la **misma transacción** que el envío y se filtra en la próxima corrida.

### Alternativas
- **A (RECOMENDADA) — Extender el cron existente + nuevo flag `return_reminder_sent`.** Agregar un Paso 3 a `sendUpcomingRentReminders` (o un método hermano `sendUpcomingReturnReminders` con su propio `@Scheduled`). Filtro: `status = PAYMENT_ACCEPTED` (o estados activos hasta `RETURN_PENDING`), `block.blockTo = hoy+1`, `return_reminder_sent = false`. Nuevo `emailService.sendReturnReminder(payload)` + template `return-reminder.html`. **Tradeoff:** segundo flag en `rents` (schema), pero es la forma correcta y idempotente.
- **B — Un solo flag con "tipo de reminder"** (columna `last_reminder_kind`). Más compacto pero más frágil (estado mutable ambiguo). Descartar.
- **C — Reusar `sendRentReminder` con un parámetro "kind"** en vez de un método nuevo. Reduce duplicación de template/i18n. Tradeoff: el método `@Async` gana branching; aceptable si se mantiene simple.

### Decisión de cron → ⚠️ A CONSULTAR
- ¿Un solo `@Scheduled` que hace pickup + return (un método, dos pasos) o dos `@Scheduled` separados? Recomendación: **mismo método** `sendUpcomingRentReminders` con un paso adicional para return, para no multiplicar jobs ni `RentReminderSummary`. Extender `RentReminderSummary` con `returnRemindersSent`.

### Archivos a tocar (Alternativa A)
- **Model:** `models/.../Rent.java` — `@Column(name="return_reminder_sent", nullable=false) private boolean returnReminderSent;` + getter, init `false` en constructor (igual que `reminderSent`).
- **Persistence:** `persistence-contracts/.../RentDao.java` — `List<Rent> findRentsByStatusAndBlockTo(RentStatus status, LocalDate blockTo, boolean returnReminderSent)` + `void markReturnReminderSent(Long rentId)`. `persistence/.../RentJpaDao.java` — JPQL análogo a `findRentsByStatusAndBlockFrom`/`markReminderSent` (`:94-112`).
- **Service contract:** `EmailService.java` — `void sendReturnReminder(RentEmailPayload payload)`. `RentReminderSummary` — campo `returnRemindersSent`.
- **Service impl:** `EmailServiceImpl.java` — `sendReturnReminder` clonando `sendRentReminder` (`:531`): `@Async`, locale del destinatario, materialización previa de `User` (ya viene materializado en el payload), `try/catch(RuntimeException)` + `LOGGER.error`. `RentServiceImpl.sendUpcomingRentReminders` — Paso 3: loop sobre `findRentsByStatusAndBlockTo(..., hoy+1, false)`, enviar + `markReturnReminderSent` + contar.
- **Template:** `services/.../email-templates/return-reminder.html` (clonar `rent-reminder.html`, copy de devolución).
- ⚠️ **No acceder a relaciones lazy en el método `@Async`:** el payload ya trae `renter`/`provider` materializados desde `buildEmailPayload` (tx de lectura). Mantener ese patrón — no pasar la entidad `Rent` cruda al async.

### Modelo / schema / migración → ⚠️ BLOQUEANTE
- **Nueva** `V40__add_return_reminder_sent_to_rents.sql` (V38 = `add_review_reply` ya commiteado; V39 reservado por la feature G en otra rama; este worktree usa **V40**):
  ```sql
  ALTER TABLE rents ADD COLUMN return_reminder_sent BOOLEAN NOT NULL DEFAULT FALSE;
  ```
- **Editar** `persistence/src/test/resources/schema.sql` — misma columna en `rents` (parity, `hbm2ddl.auto=validate`).
- **`populator.sql`** — filas existentes válidas por el DEFAULT; reusar la reserva `PAYMENT_ACCEPTED` rent #13 (block 6: `2026-06-01→2026-06-07`) para el match positivo, y marcar rent #11 (block 2: `2025-03-01→2025-03-07`, `PAYMENT_ACCEPTED`) con `return_reminder_sent=TRUE` para el caso "ya enviado".

### Status filtering decision — solo `PAYMENT_ACCEPTED`
- `RETURN_PENDING` solo se alcanza cuando `LocalDate.now() >= block.blockTo` (`initiateReturn` lo exige). A "mañana = blockTo" la reserva todavía es `PAYMENT_ACCEPTED`. → un único status (mismo patrón que el pickup-reminder, sin sobre-ingeniería).
- `RETURN_LATE` aplica cuando ya pasó el blockTo y el renter no inició devolución; ya está "tarde", no tiene sentido recordarle un retorno futuro.

### i18n (es/en/fr + default) — incluye cuerpo del mail
- `email.return-reminder.subject` (ej. "Recordatorio: tu devolución es mañana - {0}" / "Reminder: your return is due tomorrow - {0}" / "Rappel : votre retour est prévu demain - {0}").
- `email.return-reminder.preheader`, `.title`, `.intro.renter`, `.intro.provider`, `.cta`, `.footer`. Reusar tokens compartidos `email.label.*`.

### Tests (docs/testing.md)
- **Persistence** (`RentJpaDaoTest`): `findRentsByStatusAndBlockTo` (matching → devuelve; `return_reminder_sent=true` → vacío) con IDs exactos desde `populator.sql`; `markReturnReminderSent` → assert con `JdbcTestUtils.countRowsInTableWhere(... "return_reminder_sent = TRUE")`, `em.flush()` antes.
- **Service** (`RentServiceImplTest`): extender los tests de `sendUpcomingRentReminders` para assertar `RentReminderSummary.returnRemindersSent` (preferir firma con retorno, ya existe — **no `verify`**). Mockear `rentDao.findRentsByStatusAndBlockTo` y assertar el contador del summary.

### Riesgos / dependencias
- Idempotencia: flag separado obligatorio (sin él, mails infinitos — error grave TP2).
- `@Async` + lazy: usar el payload materializado, nunca la entidad cruda.
- Time zone: `LocalDate.now()` usa la zona de la JVM — mismo riesgo ya documentado en `plan_rent-reminder-cron.md`.

---

## PAW20-235 (5 pts) — Renter quiere **contactar al provider** desde el detalle de reserva

### Análisis
`rent/manage.jsp` lado renter YA muestra: nombre del provider, **email en chip copiable** (líneas 797-819), dirección (812) y availability. El acceso a la reserva por id ya pasa por ownership en el service: `RentRequestController` (`:52`) → `rentService.buildRentManageView(rentId, userId)`; y para acciones, `findOwnedByRenter`/`findOwnedByParticipant` tiran `ForbiddenException`/`ResourceNotFoundException`. **No hay checks de ownership en el controller** (correcto).

La story pide "contact the provider to coordinate last-minute changes". Hoy el renter puede copiar el email, pero no hay un CTA explícito de "contactar". `User` **no tiene teléfono**.

### Alternativas
- **A (RECOMENDADA, conservadora) — CTA `mailto:` + reforzar el bloque de contacto.** Agregar un botón "Contactar al proveedor" que abra `mailto:${providerEmail}?subject=...` con asunto pre-poblado (i18n, datos de la reserva). Reusa lo existente, cero schema, cero backend. **Tradeoff:** depende del cliente de mail del usuario; no queda registro in-app. Es lo que el dominio ya soporta y lo que la story literalmente pide ("contact... to coordinate").
- **B — Mensajería in-app (tabla `messages`, hilo por reserva, vista de chat).** Cumple "contact" sin salir de la app, queda historial. **Tradeoff:** scope **L** (tabla nueva + DAO + service + controller + vista + notificaciones por mail + ownership por hilo). **La story NO pide un sistema de mensajería completo** — no inventarlo salvo pedido explícito.
- **C — Formulario "enviar mensaje al provider" que dispara un mail** (`POST /rents/{id}/contact`, valida ownership con `findOwnedByRenter`, manda un mail al provider con el texto del renter vía `EmailService`). Punto medio: queda dentro de la app, manda mail, sin tabla de hilos. **Tradeoff:** M; nuevo endpoint + form + validación + 1 método de `EmailService` + template + i18n. Razonable si el equipo quiere algo más que `mailto:`.

### Archivos a tocar
- **A:** solo `rent/manage.jsp` (CTA `mailto:` con `<c:out>`/`<spring:message>`) + i18n (`manage.contact.cta`, `manage.contact.subject`). `RentManageView` ya tiene `providerEmail`. Cero backend.
- **C (si se elige):** `RentRequestController` (`POST /rents/{rentId}/contact`, `@Valid` form + `BindingResult`, ownership vía `rentService.findOwnedByRenter`), nuevo `webapp/.../form/ContactProviderForm.java`, `EmailService.sendProviderContactMessage(...)` + impl `@Async` + template + i18n es/en/fr.

### Modelo / schema → ninguno (A y C). Solo B requeriría tabla nueva (⚠️ BLOQUEANTE) — no recomendado.

### i18n (es/en/fr)
- A: `manage.contact.cta` ("Contactar al proveedor"), `manage.contact.subject` (asunto del mailto con `{0}` = título del producto).
- C: + `email.provider-contact.*` (subject/title/intro/footer) + labels del form + validación.

### Tests
- A: sin tests (solo vista). 
- C: Service test de `EmailService` solo si tiene lógica (si es passthrough, no testear — `docs/testing.md`). Ownership ya cubierto por `findOwnedByRenter`. Si se agrega lógica de negocio (rate-limit, estados permitidos), testear esa rama. **Sin `verify`.**

### Riesgos / dependencias
- Ownership: el acceso a la reserva ya está protegido por el service — **no agregar checks en el controller**.
- No expandir a mensajería full sin confirmación (scope creep).

---

## Riesgos y dependencias (global)

1. **Orden 210 → 208/209:** 210 no entrega valor sin 208/209. Planificar 208+209 juntos (misma V36, mismo form/picker compartido) y 210 inmediatamente después.
2. **Solape con `plan_product-pickup-overrides.md`:** 208/209 ≈ ejecutar ese plan. **No duplicar** — reusar `resolveEffectivePickupDetails`, el form `AvailabilityRangeForm`, el tag `availability-range-picker`. Coordinar el número de migración (V36).
3. **233 ya hecho:** no re-implementar; verificar y cerrar.
4. **234 — idempotencia:** flag `return_reminder_sent` separado, marcado en la misma tx del envío. Sin esto → mails infinitos (error grave TP2).
5. **@Async + lazy (234 y cualquier mail nuevo):** usar el payload con `User` ya materializado (patrón de `buildEmailPayload`). Nunca tocar relaciones lazy en el thread async.
6. **Locale del destinatario:** todo mail nuevo usa `recipient.getPreferredLanguage()` (vía `RentEmailPayload.getRenter/ProviderLocale()`), nunca `LocaleContextHolder`.
7. **Schema parity:** toda columna nueva en `db/migration/V36+` debe replicarse en `persistence/src/test/resources/schema.sql` y respetar invariantes de `populator.sql`.
8. **Crons nuevos = ⚠️ a consultar** con la cátedra/equipo (`@Scheduled` único en el repo hoy).

## Pasos de verificación manual (localhost — nunca la URL deployada)
1. **Build/tests:** `mvn clean package`; `mvn test -pl persistence -Dtest=RentJpaDaoTest,ProductJpaDaoTest`; `mvn test -pl services -Dtest=RentServiceImplTest,ProductServiceImplTest`.
2. **Schema parity:** `cd webapp && mvn jetty:run` arranca con `hbm2ddl.auto=validate` sin error (columnas nuevas en HSQLDB y JPA coinciden).
3. **208/209/210:** publicar con pickup/horario propios → reservar desde otra cuenta → `rent/manage` del renter muestra el meeting point/horario de la publicación; publicar SIN override → muestra el del profile.
4. **234:** crear reserva `PAYMENT_ACCEPTED` con `blockTo = mañana`; disparar el cron (temporalmente `fixedDelay` o endpoint admin, **revertir antes de commitear**); verificar mail de devolución a renter y provider (look & feel igual al resto, idioma del destinatario) y `return_reminder_sent = TRUE` en DB; cancelar otra antes del cron → no se envía.
5. **235:** desde el detalle de reserva (renter), el CTA "Contactar al proveedor" abre el cliente de mail con asunto pre-poblado (A); o envía el mensaje y llega al provider (C).
6. **Pre-cierre:** correr `/good-practice`, `/i18n`, `/xss` — sin lógica de negocio en controller/JSP, `<c:out>`/`<c:url>`/`<spring:message>` completos, es/en/fr sincronizados, sin `Mockito.verify`.

## Estimación
- **PAW20-208 + 209:** M–L combinados (mejor entregarlos juntos; reusan el plan de pickup-overrides).
- **PAW20-210:** S (cambiar la fuente en `buildRentManageView`; opcional sección dedicada).
- **PAW20-233:** S (verificar/cerrar — ya implementado).
- **PAW20-234:** M (model + schema + DAO + service + email + template + i18n + tests).
- **PAW20-235:** S (alternativa A `mailto:`) / M (alternativa C mail server-side).

## ❓ Preguntas para el equipo (consolidado)
1. **PAW20-232:** ¿se descarta como duplicado de 233, o debía decir "return date" y se fusiona con 234?
2. **PAW20-208/209:** ¿meeting point/schedule **por publicación** (recomendado, reusa el plan existente) o **por reserva individual** (literal a la story, scope L)?
3. **PAW20-209:** ¿una sola franja de horario alcanza, o se necesitan dos rangos separados (pickup vs return)?
4. **PAW20-235:** ¿"contactar" = `mailto:`/datos de contacto (conservador) o mensaje server-side/mensajería in-app?
5. **PAW20-234:** ¿extender el cron existente (un método, paso extra) o un `@Scheduled` separado para return? (`@Scheduled` nuevo = a consultar con la cátedra.)
6. **Migración V36:** ¿se ejecuta primero `plan_product-pickup-overrides.md` y este plan lo reusa, o se fusionan ambos en una sola entrega de Sprint 5?
