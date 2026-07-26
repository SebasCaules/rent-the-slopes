# Feature E — Provider Product Management (Sprint 5)

> Plan de planificación (overseer). **No** se toca código en este documento — solo se describe el qué/por qué/dónde, alternativas, tests y riesgos, anclado a archivos reales del repo.

| Story | Pts | Tamaño | ⚠️ Bloqueante | Mecanismo recomendado |
|---|---|---|---|---|
| **PAW20-222** — Contadores de caracteres en description y review | 2 | **S** | No | Tag/partial JS reusable, límite leído del `@Size` real |
| **PAW20-218** — Alerta de productos sin reservas en 30 días | 8 | **L** | **Sí** (migración V36 si se elige push/cron) | Pull en MyListings (recomendado) ± push opcional |

Contexto transversal verificado:
- `@EnableAsync` + `@EnableScheduling` ya están en `webapp/.../config/WebConfig.java` (líneas 53–54).
- Patrón de cron idempotente **ya existe** en `services/.../RentServiceImpl.sendUpcomingRentReminders()` (`@Scheduled(cron="0 0 8 * * *")`, líneas 337–372): usa flag `reminderSent` en `Rent`, devuelve un summary (`RentReminderSummary`) para poder assertar en test, y envuelve cada envío en `try/catch (RuntimeException) { LOGGER.error(...) }`.
- Patrón de email provider-by-id **ya existe** en `EmailServiceImpl.sendProductPausedByAdmin(Long providerId, String productTitle, Locale locale)` (líneas 901–924): resuelve el `User` adentro del service (`findUserById`), materializa email/nombre, usa template HTML de `services/src/main/resources/email-templates/`, locale del destinatario, `@Async` por método.
- `User.getPreferredLanguage()` existe (`models/.../User.java:186`). `Product.getProvider()` / `getProviderId()` existen.
- Última migración Flyway: **V35** → la próxima es **V36**. Flag de idempotencia (`reminder_sent`) ya tiene precedente en `V11__add_reminder_sent_to_rents.sql` + `schema.sql` + `populator.sql`.

---

## PAW20-222 — Character counters in product descriptions and review textareas

### Análisis

**Qué ya existe (verificado):**
- La vista standalone de review `webapp/.../WEB-INF/views/rent/review.jsp` **YA tiene un contador funcionando**: textarea con `maxlength="500"`, markup `data-char-wrap` / `data-char-input` / `data-char-current` / `data-char-max` y JS en `webapp/.../assets/js/review-form.js` (líneas 7–25) que lee `maxlength`, actualiza el contador y aplica clases `is-near-limit` / `is-at-limit`.
- i18n `reviews.form.charCount.suffix` ya está en `messages.properties` (es: "caracteres"), `messages_en.properties` ("characters") y `messages_fr.properties` ("caractères").
- **PROBLEMA: el límite `500` está hardcodeado** en `review.jsp` (`maxlength="500"` y `<span data-char-max>500</span>`) **y duplica** el `@Size(max = 500)` de `ReviewForm.comment` (`webapp/.../form/ReviewForm.java:15`). Es exactamente el riesgo de desincronización que la consigna marca: si alguien cambia el `@Size`, el contador miente.

**Qué falta:**
- El campo **description** del producto NO tiene contador. Se renderiza vía `webapp/.../WEB-INF/tags/product-details-fields.tag` (línea 40) → `webapp/.../WEB-INF/tags/text-input.tag` con `textarea=true`. El `<form:textarea>` de `text-input.tag` (líneas 49–56 y 127–134) **no emite `maxlength` ni contador**. El límite real es `@Size(max = 1000)` en `PublishProductForm.description` (`webapp/.../form/PublishProductForm.java:44`), heredado por `EditProductForm` (extends). Se usa en publish (`publish/publishProduct.jsp`) y edit (`edit/editProduct.jsp`).
- `title` tiene `@Size(max = 120)` y `brand` `@Size(max = 80)`; la story habla de "descriptions and review textareas", así que el scope es description (1000) + review comment (500). Title/brand quedan fuera salvo que el equipo lo pida (ver ❓).

**Por qué es presentación pura (no lógica de negocio):** contar caracteres ya escritos y mostrar `N/M` es feedback de UI. El **límite** lo dicta el `@Size` (single source of truth ya validado server-side por Bean Validation). El contador **no decide nada** ni rechaza input (el `@Size` + `maxlength` HTML lo hacen). Por eso vive en JSP/JS/CSS y no requiere test unitario (justificado abajo).

### Alternativas

**A) Soporte `maxlength` opcional en `text-input.tag` + contador genérico en un JS compartido (RECOMENDADA — conservadora).**
- Agregar un atributo opcional `maxlength` (Integer) a `text-input.tag`. Cuando está presente y `textarea=true`, el tag emite `maxlength` en el `<form:textarea>` y el markup del contador (`data-char-wrap`/`data-char-input`/`data-char-current`/`data-char-max` + `<spring:message code="form.charCount" .../>`).
- Extraer la lógica del contador de `review-form.js` a un módulo genérico `assets/js/char-counter.js` que escanea `[data-char-wrap]` en la página (no acoplado a `.review-card-form`). `review-form.js` deja de duplicar el contador y solo conserva el rating/submit; o se incluye `char-counter.js` en ambas vistas.
- En `product-details-fields.tag` se pasa `maxlength` a la invocación de `text-input` para `description`.
- El número de límite se setea **una sola vez** desde el caller del tag, que a su vez debe coincidir con el `@Size`. Para evitar el "número mágico repetido", exponer el límite como **constante** consumible por la vista (ver sub-decisión abajo).
- Tradeoff: toca un tag compartido (`text-input.tag`) usado por muchas vistas, pero el atributo es opcional → no rompe usos existentes. Reutiliza i18n y CSS ya presentes.

**B) Un tag dedicado `<paw:char-counter-textarea>` separado de `text-input.tag`.**
- Más aislado, no toca `text-input.tag`. Pero duplica el markup de label/error/wrapper que `text-input.tag` ya resuelve, y deja dos formas de renderizar un textarea. Tradeoff: más código, inconsistencia de patrón.

**C) Solo agregar `maxlength` + contador inline en cada JSP (publish, edit) sin tag.**
- Rápido pero copia markup y JS-hooks en 2+ lugares; viola DRY y el principio de tag reusable que pide la consigna. Descartada.

**Sub-decisión: cómo evitar que el límite del contador se desincronice del `@Size`.**
- **Opción preferida:** declarar el límite como `public static final int DESCRIPTION_MAX_LENGTH = 1000;` (y `COMMENT_MAX_LENGTH = 500`) en el form, usarlo en el `@Size(max = ...)` **y** exponerlo a la vista (el controller lo agrega al modelo, o se referencia el campo estático). Así el `@Size` y el `maxlength` salen del **mismo símbolo** → imposible desincronizar. (El `@Size(max=...)` requiere constante de compilación → `static final int` funciona como `max`.)
- **Opción mínima aceptable:** dejar el número en el caller del tag pero comentar `// debe coincidir con ReviewForm.COMMENT_MAX_LENGTH`. Más frágil; preferir la anterior.
- El texto del contador se i18n-iza con una key parametrizada `form.charCount={0}/{1} {2}` o se reusa el patrón actual (`current/max` + suffix). Mantener el suffix `reviews.form.charCount.suffix` o generalizarlo a `form.charCount.suffix` (ver i18n abajo).

**Recomendada: A + sub-decisión "constante en el form".**

### Archivos a tocar
- `webapp/.../form/PublishProductForm.java` — extraer `DESCRIPTION_MAX_LENGTH` (= 1000) y usarlo en `@Size(max = DESCRIPTION_MAX_LENGTH)`. (También `TITLE_MAX_LENGTH`/`BRAND_MAX_LENGTH` si el equipo amplía scope.)
- `webapp/.../form/ReviewForm.java` — extraer `COMMENT_MAX_LENGTH` (= 500) y usarlo en `@Size(max = COMMENT_MAX_LENGTH)`.
- `webapp/.../WEB-INF/tags/text-input.tag` — nuevo atributo opcional `maxlength`; emitir `maxlength` + markup del contador cuando `textarea=true` y `maxlength` presente. Ambos branches (`modelAttribute` y default) del `c:choose`.
- `webapp/.../WEB-INF/tags/product-details-fields.tag` — pasar `maxlength` (= límite de description) a la invocación `<paw:text-input path="description" textarea=...>` (línea 40).
- `webapp/.../assets/js/char-counter.js` — **nuevo**: contador genérico que escanea `[data-char-wrap]`. Reusa la lógica de `review-form.js` líneas 7–25.
- `webapp/.../assets/js/review-form.js` — quitar el bloque de contador (líneas 7–25) si se centraliza en `char-counter.js`, o dejarlo y solo migrar el límite. Decisión: centralizar.
- `webapp/.../WEB-INF/views/rent/review.jsp` — reemplazar `maxlength="500"` y `data-char-max>500` hardcodeados por el valor de la constante (vía modelo o EL al campo estático). Incluir `char-counter.js`.
- `webapp/.../WEB-INF/views/publish/publishProduct.jsp` y `edit/editProduct.jsp` — incluir `char-counter.js` (o cargarlo desde el tag/layout).
- CSS: el estilo del contador ya existe para review (`css/reviews.css`: `is-near-limit` etc.). Para description, agregar clases reutilizables en un CSS compartido (p.ej. `css/components.css` o el del form publish) — **sin `<style>` en JSP, sin `!important`**.
- Controllers `PublishProductController` / `EditProductController` / el controller de review — si se elige exponer el límite vía modelo, agregar `mav.addObject("descriptionMaxLength", PublishProductForm.DESCRIPTION_MAX_LENGTH)` etc. (Alternativa: EL a campo estático con `<spring:eval>`; preferir addObject por claridad.)

### Cambios de modelo/schema/migración
- **Ninguno.** Es solo presentación. ✅ No bloqueante.

### i18n (es/en/fr + default)
- Reusar `reviews.form.charCount.suffix` o **generalizar** a `form.charCount.suffix` (recomendado para no acoplar el sufijo a "reviews"). Si se generaliza:
  - default `messages.properties`: `form.charCount.suffix=caracteres`
  - `messages_en.properties`: `form.charCount.suffix=characters`
  - `messages_fr.properties`: `form.charCount.suffix=caractères`
  - `messages_es.properties`: existe (hereda del default; agregar key solo si se quiere override).
- Opcional: una key parametrizada `form.charCount.aria={0} de {1} caracteres` para `aria-live`/`aria-label` accesible (no hardcodear el texto del contador). Traducir en los 3 idiomas + default.
- **OBLIGATORIO los 3 locales + default**, incluido cualquier `aria-label`/`title` nuevo.

### Tests
- **El contador (UI) NO lleva test unitario.** Justificación (consigna + `docs/testing.md`): es presentación pura en JS/JSP; no hay método de service ni DAO con lógica de negocio que testear. No hay value-of-return ni estado persistido que assertar; testear DOM/JS no es parte del stack de testing del proyecto (JUnit5 + Mockito + HSQLDB). Sí se cubre con **verificación manual** (abajo).
- Si se agregan constantes `*_MAX_LENGTH` al form, no hay lógica nueva → no requieren test.

### Riesgos y dependencias
- **Desincronización contador ↔ `@Size`** — mitigado haciendo que ambos salgan de la misma `static final int` del form (single source of truth).
- Tocar `text-input.tag` (compartido) — el atributo nuevo es opcional; verificar regresión en vistas que ya usan `text-input` con textarea (buscar usos).
- `maxlength` HTML recorta en cliente pero el server igual valida con `@Size` (defensa en profundidad; un payload manual sin `maxlength` lo agarra Bean Validation).

### Verificación manual
1. Publish: escribir en description; el contador muestra `N/1000` y vira a near-limit cerca de 1000; `maxlength` impide pasar de 1000.
2. Edit: mismo comportamiento, description pre-poblada muestra el conteo correcto al cargar.
3. Review (`/rents/{id}/review`): contador sigue funcionando, ahora mostrando el límite desde la constante (no el `500` hardcodeado).
4. Cambiar temporalmente la constante en el form → el `maxlength` y el `/N` reflejan el nuevo valor sin tocar JSP/JS (prueba de no-desincronización).
5. i18n: con locale en/fr/es el sufijo se traduce.

### Estimación: **S** (2 pts).

---

## PAW20-218 — Alerts for products without reservations in the last 30 days

### Análisis

**La regla "sin reservas en los últimos 30 días" es LÓGICA DE NEGOCIO** → vive en el **service**, nunca en controller/JSP. El `30` es `private static final int STALE_PRODUCT_DAYS = 30;` en el service (no magic number).

**Qué ya existe (verificado):**
- `ProductService.getProductsByProvider(userId, statuses, categories, query, pageNumber)` y `MyListingsController` (`/my-listings`) ya listan los productos del provider con paginación (`webapp/.../controller/MyListingsController.java:54`). La vista es `my-listings/products.jsp`, que renderiza cada producto con `<paw:product-card>` (línea 199).
- `RentDao`/`RentJpaDao` ya tiene queries agregadas por producto (p.ej. `countByStatusForProduct`, `sumRevenueByProduct`, `findByProduct`) → patrón claro para agregar una query "última reserva por producto" / "sin reservas en N días".
- `Block` tiene `blockFrom`/`blockTo`/`product`; `Rent` tiene `block` + `product` + `status`. La "reserva" relevante para el provider es probablemente una `Rent` no cancelada (ver ❓ sobre qué cuenta como "reserva": ¿toda Rent? ¿solo confirmadas `PAYMENT_ACCEPTED`? ¿por `createdAt` de la rent o por `block.blockFrom`?).
- **`Rent` no tiene timestamp `createdAt` mapeado visible** (la tabla `rents` en `schema.sql` no lo muestra). Esto importa: "sin reservas en los últimos 30 días" necesita una **dimensión temporal**. Opciones: (a) `block.blockFrom` (cuándo empieza el alquiler) o (b) un `created_at` de la rent. Verificar/decidir (❓). Si se usa "no hay ninguna rent activa/futura cuyo block toque la ventana", se evita depender de un timestamp inexistente. **Recomendación de definición**: "producto ACTIVE del provider que NO tiene ninguna Rent (en estados no cancelados) con actividad en los últimos 30 días" — donde "actividad" se ancla en una fecha que sí existe (`block.blockFrom`/`blockTo`) o en un `created_at` si se agrega.
- Email provider-by-id + cron idempotente: patrones ya presentes (ver "Contexto transversal").

**Por qué SQL/JPQL agregada (no N+1):** hay que detectar, entre los productos del provider, cuáles no tienen reservas recientes. Resolver con **una** query con `LEFT JOIN` / `NOT EXISTS` (productos del provider sin rent reciente), nunca iterando `findByProduct` por producto (N+1, error grave).

### Alternativas (pull vs push)

**A) PULL — Badge/sección en MyListings (RECOMENDADA, conservadora, sin cron).**
- El service expone, para el provider, el set de IDs de productos "stale" (sin reservas en 30 días) en **una** query agregada. El controller `/my-listings` agrega ese set al modelo; `product-card.tag` (o un wrapper en `products.jsp`) muestra un badge "Sin reservas hace 30+ días — mejorá precio o fotos" en las cards correspondientes, y/o un banner/contador arriba.
- Pros: cero infraestructura nueva, cero migración, cero riesgo de mails infinitos, idempotente por naturaleza (se calcula on-demand), el provider lo ve cuando entra. Ownership trivial (ya filtra por `loggedUser.getId()`).
- Contras: el provider tiene que entrar a verlo (no proactivo).
- Tradeoff: máxima seguridad de entrega/corrección, menor "alerta proactiva".

**B) PUSH — Email periódico vía `@Scheduled` (proactivo). ⚠️ a consultar.**
- Un cron diario/semanal selecciona productos stale por provider y manda un email resumen al provider (locale del destinatario).
- **REQUIERE idempotencia obligatoria** (sin flag → mails infinitos = error grave TP2, caso real grupo 2 corrector B). Mecanismo: flag por producto `stale_alert_sent BOOLEAN` (migración **V36** + `schema.sql` test + `populator.sql`) que se marca en la **misma transacción** que el envío y se resetea cuando el producto deja de ser stale (recibe una reserva) — o ventana temporal (`stale_alert_sent_at` y no reenviar dentro de X días). El precedente exacto es `reminder_sent` en `Rent` (`V11`, `RentServiceImpl` líneas 360–364: `markReminderSent` en el mismo loop del envío).
- El cron debe: locale del destinatario (`provider.getPreferredLanguage()`), `@Async` en el método de envío del `EmailService`, `try/catch (RuntimeException) { LOGGER.error(...) }`, **materializar** todo dato del provider/producto antes de cualquier salto a thread async (no acceder a lazy en el thread async). El `EmailService` resuelve el provider por id (patrón `sendProductPausedByAdmin`) y usa un template HTML en `services/.../email-templates/` — **no** referencia nada de `webapp/WEB-INF/`.
- El método `@Scheduled` debe **devolver un summary** (p.ej. `int alertsSent` o un DTO) para poder assertarlo en test (no `void`), igual que `sendUpcomingRentReminders` devuelve `RentReminderSummary`.
- Pros: proactivo. Contras: migración (bloqueante), riesgo de idempotencia, más superficie de test.

**C) AMBOS — pull (badge) + push (cron idempotente).**
- Badge en MyListings + email proactivo. Máxima cobertura de la story ("alerts"), pero suma el costo/riesgo del cron. Se puede entregar A primero y sumar B después.

**Recomendada: A (pull) como base segura.** Si el equipo quiere la alerta proactiva, sumar B con la migración V36 + idempotencia (marcado ⚠️). Decisión final del equipo (ver ❓).

### Archivos a tocar

**Común (pull y push):**
- `persistence-contracts/.../RentDao.java` — nuevo método agregado, p.ej. `Set<Long> findProductIdsWithRecentRents(Collection<Long> productIds, LocalDate since)` **o** `findProductIdsWithoutRentsSince(...)`. (Anclar la fecha en una columna existente — ver ❓ timestamp.)
- `persistence/.../RentJpaDao.java` — impl con JPQL/native agregada (`NOT EXISTS` / `LEFT JOIN ... GROUP BY`), paréntesis explícitos en cualquier `AND/OR`.
- `service-contracts/.../ProductService.java` — nuevo método, p.ej. `Set<Long> findStaleProductIds(Long providerId)` (o `List<Product>` ya marcados). Lógica del `30` adentro. Con ownership: opera sobre los productos del provider (filtra por providerId), no expone productos ajenos.
- `services/.../ProductServiceImpl.java` — `private static final int STALE_PRODUCT_DAYS = 30;`; calcula `since = LocalDate.now().minusDays(STALE_PRODUCT_DAYS)`; delega a `RentService`/`RentDao` la query agregada (respetando que ProductService depende de RentService, no de RentDao directo — confirmar `docs/domain-and-layering.md`: un service inyecta solo su DAO; para datos de otro dominio depende del **service** dueño → ProductServiceImpl debe pedirle a un **RentService**, no a `RentDao`). Verificar si `RentService` ya se puede inyectar sin ciclo; si hay ciclo Product↔Rent, resolver pasando `providerId`/IDs como parámetros (patrón ya usado en el repo, ver plan `statistics/plan_08`).
- `@Transactional(readOnly = true)` en el método de lectura del service.

**Solo PULL (A):**
- `webapp/.../controller/MyListingsController.java` — pedir `staleProductIds` al service y `mav.addObject("staleProductIds", ...)`.
- `webapp/.../WEB-INF/views/my-listings/products.jsp` y/o `webapp/.../WEB-INF/tags/product-card.tag` — badge condicional `<c:if test="${staleProductIds.contains(publication.id)}">` con `<paw:product-badge>` o un chip; texto i18n; ícono. Considerar también un contador en `page-header`. `<c:out>` para cualquier texto, `<c:url>` para links.

**Solo PUSH (B) — además de lo común:**
- `persistence/src/main/resources/db/migration/V36__add_stale_alert_to_products.sql` — `ALTER TABLE products ADD COLUMN stale_alert_sent BOOLEAN NOT NULL DEFAULT FALSE;` (o `stale_alert_sent_at TIMESTAMP NULL`). **⚠️ BLOQUEANTE.**
- `persistence/src/test/resources/schema.sql` — misma columna (paridad HSQLDB ↔ PostgreSQL).
- `persistence/src/test/resources/populator.sql` — columna en filas existentes de `products` para que sigan válidas.
- `models/.../Product.java` — campo + getter/setter de la flag (entidad JPA).
- `persistence-contracts`/`persistence` — `ProductDao` método para resetear/marcar la flag; `findStaleProductsNotYetAlerted(...)` para el cron.
- `service-contracts/.../EmailService.java` + `services/.../EmailServiceImpl.java` — `void sendProductStaleAlert(Long providerId, ... , Locale locale)` `@Async`, patrón `sendProductPausedByAdmin`. Reset de la flag cuando llega una reserva (en `RentServiceImpl.createRent`, marcar el producto como no-alertado).
- `services/src/main/resources/email-templates/product-stale-alert.html` — **nuevo** template (en services, no webapp).
- `services/.../<algún>ServiceImpl` — método `@Scheduled` (cron) que selecciona stale-not-yet-alerted, envía y marca la flag en la **misma transacción**, devuelve summary. Decidir frecuencia (❓: diario/semanal). `@EnableScheduling` ya está.

### Cambios de modelo/schema/migración
- **PULL (A): ninguno.** ✅ No bloqueante.
- **PUSH (B): migración V36 + schema.sql test + populator.sql + campo en `Product`.** **⚠️ BLOQUEANTE** — coordinar antes de implementar; alinear con el patrón `reminder_sent` (V11).

### i18n (es/en/fr + default)
- Badge/sección (pull): `myListings.stale.badge` ("Sin reservas hace 30+ días"), `myListings.stale.hint` ("Mejorá el precio o las fotos"), `myListings.stale.count={0, plural, ...}` (ICU). + `aria-label`.
- Email (push): `email.product-stale.subject`, `.title`, `.greeting` ({0}=nombre), `.body` ({0}=título producto, {1}=días), `.next-steps`, `.cta`, `email.footer.copyright` (ya existe).
- **OBLIGATORIO los 3 idiomas + default**, incluido el texto del mail. `messages_es.properties` puede heredar del default.

### Tests

**Service tests (Mockito, sin `verify`/`spy`) — `docs/testing.md`:**
- La **regla de los 30 días / selección de stale** SÍ es lógica de negocio → testear. Diseñar el método del service para que **retorne valor** (`Set<Long>` de IDs stale o `List<Product>`), no `void`, para poder assertar el retorno.
  - Happy: provider con N productos, mock del DAO/RentService devuelve "estos tienen rents recientes" → el service retorna exactamente los que NO. Assert sobre el set retornado exacto.
  - Borde: ninguno stale (todos con reservas recientes) → retorna vacío.
  - Borde: todos stale → retorna todos.
  - Verificar que `since` se calcula con `STALE_PRODUCT_DAYS` (a través del comportamiento observable, no `verify`).
- **PUSH:** el método `@Scheduled` debe devolver summary (`int`/DTO) para assertar `alertsSent`. Test con mocks de DAO + EmailService: dado un set de productos stale-not-alerted, el summary refleja la cantidad; idempotencia: si la flag ya está marcada, no se reenvía (assert sobre el summary, no sobre `verify`). Email: locale del destinatario via `provider.getPreferredLanguage()` (assert sobre datos del payload retornable si se refactoriza, o sobre el summary).

**DAO tests (HSQLDB + populator) — la query agregada "sin reservas en N días":**
- Cubrir con datos de `populator.sql` (read tests, sin inserts en Arrange). Casos:
  - Producto con rent reciente (block dentro de la ventana) → NO aparece como stale.
  - Producto sin ninguna rent → aparece como stale.
  - Producto con rent solo vieja (fuera de la ventana) → aparece como stale.
  - Producto con rent cancelada reciente → según definición (❓): si las canceladas no cuentan, aparece como stale.
- `em.flush()` antes del assert si el test escribe (write tests con `JdbcTemplate` directo para preconditions, no via DAO under test). Para reads, todo en populator. Usar `PAGE_SIZE` solo si hay paginación. Assert exacto del set/colección retornada (no `size()` + `contains`).
- Si se elige PUSH, agregar fixtures en populator para `stale_alert_sent` y test de `findStaleProductsNotYetAlerted`.

**El badge (UI) no lleva test unitario** (presentación; cubierto por verificación manual).

### Riesgos y dependencias
- **Definición de "reserva"** (❓): ¿toda Rent no cancelada? ¿solo `PAYMENT_ACCEPTED`? ¿la dimensión temporal es `block.blockFrom` o un `created_at` que hoy no parece existir en `rents`? Decidirlo cambia la query y los fixtures. Riesgo de medir mal "stale" si se usa una fecha equivocada.
- **N+1** — la query DEBE ser agregada (`NOT EXISTS`/`LEFT JOIN`), no loop por producto.
- **Capas** — ProductServiceImpl no debe inyectar `RentDao` directo; debe ir por `RentService` (o recibir IDs por parámetro si hay ciclo Product↔Rent). Confirmar que no se introduce ciclo de beans.
- **PUSH/cron** — idempotencia obligatoria (flag en misma transacción que el envío); `@Async` + try/catch + `LOGGER.error`; **no** acceder a relaciones lazy en el thread async (materializar provider/producto antes); EmailService no referencia templates de webapp; locale del destinatario.
- **Migración V36** (solo push) — paridad schema.sql/populator; bloqueante.

### Verificación manual
**PULL:**
1. Provider con un producto ACTIVE sin reservas recientes entra a `/my-listings` → ve el badge/banner "sin reservas hace 30+ días".
2. Crear una reserva reciente sobre ese producto → recargar `/my-listings` → el badge desaparece.
3. Provider B no ve los productos/alertas de provider A (ownership).
4. i18n del badge en es/en/fr.

**PUSH (si se implementa):**
5. Forzar el cron (o esperar el tick) → el provider recibe un mail en su `preferredLanguage`; la flag queda marcada.
6. Correr el cron de nuevo → **no** se reenvía (idempotencia).
7. El producto recibe una reserva → la flag se resetea → próxima corrida puede volver a alertar si vuelve a quedar stale.
8. Apagar SMTP/forzar error → el error se loguea (`LOGGER.error`) y no rompe el batch.

### Estimación: **L** (8 pts). PULL solo ≈ M; PUSH suma la migración + cron + email + tests → L.

---

## ❓ Preguntas para el equipo
1. **¿Pull, push, o ambos para PAW20-218?** Recomendado: arrancar PULL (sin migración, sin riesgo de mails infinitos). Push solo si se quiere alerta proactiva (suma V36 + idempotencia + cron).
2. **Si push: ¿cada cuánto corre el cron?** (diario a las 8 como el reminder, o semanal). ¿Reset de la flag al recibir reserva, o ventana temporal `stale_alert_sent_at`?
3. **¿Qué cuenta como "reserva" para "stale"?** ¿Toda Rent no cancelada o solo `PAYMENT_ACCEPTED`? ¿La fecha es `block.blockFrom`/`blockTo` (existen) o necesitamos un `created_at` en `rents` (hoy no parece haberlo → sería otra migración)?
4. **PAW20-222: ¿el contador aplica también a `title` (120) y `brand` (80)?** La story dice "descriptions and review textareas"; por defecto cubro description (1000) + review comment (500). Confirmar scope.
5. **¿Generalizar la key `reviews.form.charCount.suffix` a `form.charCount.suffix`** (reusable por description) o duplicar una key nueva para producto?
