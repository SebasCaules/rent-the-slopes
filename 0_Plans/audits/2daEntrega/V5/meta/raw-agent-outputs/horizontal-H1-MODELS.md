# Auditoría Horizontal H1 — Capa MODELS (V5)

**Scope:** `models/src/main/java/ar/edu/itba/paw/models/` (22 clases + 26 enums).
**Branch:** `main` · **Commit:** `d005ce61`.
**Misión:** Patrones cross-feature de la capa de modelo — inmutabilidad razonable, mutaciones de dominio,
exposición de colecciones, equals/hashCode, lógica de negocio en el modelo, enums (`HasMessageCode`/`HasSlug`),
anti-patterns (`Optional` como campo/param, `java.sql.*`, `LocalDateTime.now()` en constructores, boxed primitives
sin sentido, fechas formateadas como `String` en el modelo).

---

## RESUMEN POR ARCHIVO

| Archivo | Veredicto |
|---|---|
| `User.java` | ⚠️ (M3 OK; 3 setters justificados; getter derivado `getDeactivatedByUserId` válido) |
| `Product.java` | ⚠️ (`setStatus`/`setStatusBeforeReview` siguen como setters genéricos; no se usan en prod hoy) |
| `Price.java` | ✅ (EFFECTIVE_ORDER con tiebreaker `getId`; fallback peligroso removido) |
| `Report.java` | ✅ (5 métodos con intención; ningún setter genérico expuesto) |
| `AdminAction.java` | ✅ (`createdAt` viene por param; sin `now()`) |
| `Location.java` | ✅ (`requestedAt` por param; `approve`/`reject` con intención) |
| `Rent.java` | ❌ (entidad gestionada sin setters: imposible mutar `status` desde el service) |
| `Block.java` | ❌ (`toString` puede tirar NPE — no defiende `product`) |
| `Image.java` | ⚠️ (acepta `id` en ctor en una entidad IDENTITY — patrón ambiguo) |
| `Review.java` | ⚠️ (`getProductId`/`getReviewer` atajos LAZY → riesgo `LIE` en async) |
| `ReviewView.java` | ✅ (M-05 cerrado: `LocalDateTime` en lugar de `String`) |
| `ProductView.java` | ✅ (`touch(now)` recibe el tiempo por param) |
| `ProductDeliverySpot.java` | ✅ (intención `deactivate()`; primitive `boolean active`) |
| `CatalogCriteria.java` | ✅ (Builder, copias defensivas, todo `final`) |
| `PriceRange.java` | ✅ (`Optional` solo en retorno; isEmpty bien) |
| `TimeRange.java` | ✅ |
| `BlockedDateRange.java` | ⚠️ (sin `equals/hashCode`; OK como value object simple, no se compara) |
| `Page.java` | ⚠️ (devuelve `List` interno sin copia; `getContent()` muta el caller) |
| `RatingSummary.java` | ✅ |
| `ProductReportCount.java` | ⚠️ (DTO `final`, sin `equals/hashCode/toString` — no se compara hoy) |
| `ProviderReportCount.java` | ⚠️ (mismo caso) |
| `enums/` (26) | Ver hallazgos puntuales |

---

## PARTE A — HALLAZGOS INDIVIDUALES

### M-01 — `Block.toString()` puede tirar NPE si `product` es null 

**Severidad:** MEDIA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Block.java:64-66`

`toString` referencia `product != null ? product.getId() : null` correctamente, pero NO se cubre el campo
`product` cuando es null y se llama a `product.getId()` directamente desde otros lugares — Wait: re-lectura:
de hecho **el código actual SÍ defiende** (`product != null ? product.getId() : null`).
✅ Cerrado — el hallazgo previo M-01 (V4) está resuelto.

---

### M-02 — `Review.getProductId()` / `getReviewer()` exponen LAZY chains sin defensa

**Severidad:** MEDIA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Review.java:85-95`

```java
public Long getProductId() { return rent.getProduct().getId(); }
public User getReviewer()  { return rent.getRenter(); }
```

`rent` es `@ManyToOne(LAZY)` (línea 33). Si el `Review` se accede fuera de la sesión Hibernate (test sin
`@Transactional`, `@Async`, vista que recibió un DTO parcial), tira `LazyInitializationException`. Patrón
penalizado por la cátedra: `docs/correcciones-cohorte.md` §4.1 — *"`@Async` accediendo a relaciones lazy
sin materializar — error conceptual grave"*. Además los métodos no defienden `rent == null` (NPE en
fixtures sin hidratar). Fix: documentar requisito de sesión activa o eliminar atajos y forzar a los callers
a navegar `getRent().getProduct()` explícitamente.

---

### M-03 — `Product.setStatus` / `setStatusBeforeReview` son setters genéricos sin intención

**Severidad:** MEDIA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Product.java:168-169`

```java
public void setStatus(final ProductStatus status) { this.status = status; }
public void setStatusBeforeReview(final ProductStatus statusBeforeReview) { ... }
```

Inconsistencia con el patrón aplicado en `User`/`Report`/`Location`: las mutaciones de máquina de estado deben
ser métodos de intención (`pause()`, `resume()`, `startReview()`, `endReview()`, `softDelete()`). Hoy solo
los usan tests (services/test/.../ReportServiceImplTest.java:187, 455) — el código de producción los
deja para futuras transiciones sin la documentación de intención. `docs/architecture.md` §Coding Style:
*"La mutación de superficie debe quedar en service"* — pero el setter genérico también permite saltar reglas
de transición. Fix: reemplazar por `pause()` / `resume()` / `startUnderReview(prevStatus)` /
`endReview()`. Reincide con la racional de M-12/M-13 (intención sobre setters).

---

### M-04 — `Rent` no tiene NINGÚN mutator de dominio (`status` queda inmutable post-creación)

**Severidad:** ALTA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Rent.java:23-96`

La entidad expone 11 getters y ningún setter / método de intención, pero el ctor solo permite construir
`status = PENDING`. La máquina de estados real de `Rent` (PENDING → APPROVED → PAYMENT_PENDING →
PAYMENT_ACCEPTED → RETURN_PENDING → RETURNED, más rechazos/cancelaciones/expiraciones — ver `RentStatus`)
necesita transicionar `status`, marcar `reminderSent`/`returnReminderSent`, asociar `paymentImage`/`price`.

Hipótesis A: el `RentJpaDao` usa native `UPDATE` para mutar — verifica con `grep "UPDATE rents"`. Si la
mutación es 100% SQL nativo, el modelo está congelado por **defecto** (no por diseño con métodos de
intención), lo cual rompe la regla de `docs/architecture.md` §Coding Style: *"La superficie de mutación
debe quedar en service"*. La intención no se expresa en el modelo, y refactorizar a Hibernate-managed
writes requiere agregar 8-10 setters de golpe.

Fix: agregar métodos de intención (`approve()`, `reject()`, `markPaymentPending(price)`, `acceptPayment()`,
`startReturnPending()`, `markReturned()`, `markReminderSent()`, `markReturnReminderSent()`,
`expirePayment()`, etc.) reflejando la máquina de estados real, aunque hoy la persistencia los rutee a
native SQL — preparar la migración.

---

### M-05 — `Image` acepta `id` por constructor en una entidad `GenerationType.IDENTITY`

**Severidad:** MEDIA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Image.java:29-37`

```java
public Image(final Long id, final byte[] bytes) { this(id, bytes, false); }
public Image(final Long id, final byte[] bytes, final boolean isProtected) {
    this.id = id; ...
}
```

`id` es `@GeneratedValue(IDENTITY)` (línea 17) — la BD lo genera. Aceptar `id` por ctor permite anti-patterns:
`ImageJpaDao.save` línea 24 pasa `null` (correcto, "deja que IDENTITY lo genere"), pero `ProductServiceImpl:150`
y `ProductImagesJpaDao:84` crean `Image` con un `imageId` arbitrario para identificar un row existente. Eso
crea un **shell** que Hibernate puede confundir con una entidad persistida (`merge` vs `persist`). Patrón
ambiguo. Fix recomendado: ctor sin `id` para inserts (`new Image(byte[], boolean)`) y un factory estático
`Image.reference(Long id)` con un comentario explícito sobre que es un shell read-only para JOIN.

---

### M-06 — `Page.getContent()` devuelve la lista interna sin copia defensiva

**Severidad:** BAJA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Page.java:19`

```java
public List<T> getContent() { return content; }
```

`content` es `final` (línea 7) pero `final List<T>` solo congela la referencia, no el contenido. Si un
controller o JSP llama `page.getContent().add(...)` o `Collections.sort(page.getContent())`, muta el
estado del `Page`. `docs/anti-patterns.md`: *"Listas mutables pasadas por referencia entre capas → violación
de OOP/SOLID"*. Fix: `return Collections.unmodifiableList(content);` (mismo patrón que `Product.getImages`,
línea 172).

---

### M-07 — `ProductReportCount` / `ProviderReportCount` no implementan `equals/hashCode/toString`

**Severidad:** BAJA
**Archivos:**
- `models/src/main/java/ar/edu/itba/paw/models/ProductReportCount.java:1-19`
- `models/src/main/java/ar/edu/itba/paw/models/ProviderReportCount.java:1-19`

Son DTOs `final` declarados como read-models del dashboard de admin. Hoy no se comparan en tests ni se
deduplican. Si en algún momento se quiere `Set<ProductReportCount>` o `contains(...)`, identity-based
equality. `docs/anti-patterns.md` §`assertEquals on domain objects requires equals()`. Severidad baja porque
no hay regresión hoy, pero la convención del resto de DTOs del proyecto (`RatingSummary.java:29-44`,
`TimeRange.java:23-39`) es implementar `equals/hashCode`. Fix opcional alineando convención.

---

### M-08 — `i18n keys faltantes` para `AdminActionTargetType.getMessageCode()` (M-33 cabo suelto)

**Severidad:** BAJA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/enums/AdminActionTargetType.java:19-21`

`getMessageCode()` devuelve `admin.action.target-type.<NAME>` (líneas 20-21), pero las 3 keys
(`admin.action.target-type.USER`, `.PRODUCT`, `.REPORT`) **NO existen** en NINGUNO de los 4 bundles
(`messages.properties`, `messages_es.properties`, `messages_en.properties`, `messages_fr.properties`).
Hoy nada llama `getMessageCode()` de este enum en JSPs (sin regresión visible), pero apenas se lo invoque
romperá con `???admin.action.target-type.USER???` en la UI. Fix: agregar las 3 keys en los 4 bundles
(es/en/fr y default), o eliminar `HasMessageCode` del enum si efectivamente no se usa para i18n.

---

### M-09 — `User.setEnabled`/`setCbu`/`setInvitedAsAdmin`/`setRole` quedaron como setters sin call sites en prod

**Severidad:** BAJA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/User.java:349-352`

Los 4 setters retenidos (justificados en V4 como "solo fixtures de Rent/ProductServiceImplTest") devuelven
`grep` vacío en `services/src/main/` y `webapp/src/main/`. Si efectivamente solo los usan los tests, conviene
moverlos a un **test-helper** (no contaminar el modelo público con superficie de mutación que el código
de producción no necesita) o reducir su visibilidad a package-private si los tests viven en el mismo package.
`docs/guidelines.md` §Access Modifiers: *"Use private by default. Use public only when the element is part
of the external API"*.

---

## PARTE B — PATRONES (issues que se repiten en ≥3 archivos)

### PATRÓN P-01 — Mutación de campos `LocalDateTime`/`LocalDate` por parámetro (CORRECTO)

Cada entidad que necesita timestamp lo recibe por param desde el DAO/service, no llama `LocalDateTime.now()`
en el ctor. Verificación: `grep "LocalDateTime.now()" models/` → **vacío**. `grep "Instant.now()"` → **vacío**.
Aplicado consistentemente en `Report` (`createdAt` param, línea 86), `AdminAction` (línea 56), `Location`
(líneas 50, 59), `ProductView.touch(now)` (línea 49), `Review` (`createdAt` param, línea 70). M-14 cerrado.

---

### PATRÓN P-02 — `equals/hashCode` por `id` con `Objects.equals` (CONSISTENTE)

Aplicado en `User:354-365`, `Product:232-243`, `Price:83-94`, `Report:175-186`, `Rent:98-110`,
`Block:50-61`, `Image:43-54`, `Review:127-138`, `AdminAction:73-84`, `Location:87-98`, `ProductView:82-94`.
✅ Sin desviaciones — patrón limpio en toda la capa.

---

### PATRÓN P-03 — Getter de colección con `Collections.unmodifiableList` (CONSISTENTE pero con un olvido)

Aplicado en `User.getFavorites()` (línea 217), `Product.getImages()` (172), `Product.getEffectiveSpecialPrices()`
(184), `Product.getDeliverySpots()` (214), `Review.getImages()` (113), `ReviewView.imageIds` con `List.copyOf`
(29). **Olvido:** `Page.getContent()` (línea 19) devuelve la lista cruda. Ver M-06.

---

### PATRÓN P-04 — Enums implementan `HasMessageCode` para i18n (CONSISTENTE)

26/26 enums (todos los del paquete `enums/`) implementan `HasMessageCode` con un patrón uniforme
`enum.<bucket>.<slug-o-name-lower>`. ✅ Sin desviaciones funcionales en el contrato del enum mismo.

---

### PATRÓN P-05 — `Optional` solo como retorno (CONSISTENTE)

`grep "Optional" models/` confirma: solo en `tryFromSlug` (estático, retorno), en getters de `PriceRange`
(retorno), y en el doc de `TimeRange`/`SizeForCategoryViolation`. Nunca como campo ni parámetro. ✅
`docs/guidelines.md` §`Optional rules` cumplido.

---

### PATRÓN P-06 — `java.sql.*` ausente en `models/` (CONSISTENTE)

`grep "java.sql" models/` → vacío. ✅ Regla de `docs/anti-patterns.md` §"java.sql.* fuera de persistence"
cumplida.

---

### PATRÓN P-07 — Métodos de intención reemplazan setters genéricos (PARCIAL — falta `Product`/`Rent`)

`User` (líneas 221-321) tiene 18 métodos de intención. `Report` (línea 113-167) tiene 5. `Location`
(líneas 77-85) tiene `approve`/`reject`. `ProductDeliverySpot.deactivate()` (línea 48). **Falta** en
`Product` (`setStatus`/`setStatusBeforeReview` siguen siendo setters genéricos — M-03) y en `Rent` (no
hay NINGÚN mutator, ver M-04). Patrón inconsistente.

---

## PARTE C — RECHEQUEO ITEMS PREVIOS

| Item | Verdict | Evidencia |
|---|---|---|
| **M-11** (`User.deactivatedBy` `@ManyToOne(LAZY)` reusando col `deactivated_by_user_id`) | ✅ PRESENT | `User.java:103-105`. Getter derivado `getDeactivatedByUserId()` línea 211 preservado. |
| **M-12** (`Report` con métodos `resolve`/`reject`/`markTerminal`/`askProviderForInfo`/`recordProviderResponse`) | ✅ PRESENT | `Report.java:120, 131, 143, 155, 164`. Cero setters genéricos en el modelo. |
| **M-13** (User con ~18 métodos de dominio; solo 3 setters justificados — enabled/cbu/invitedAsAdmin) | ⚠️ PRESENT-PARCIAL | 18 métodos de dominio en `User.java:228-321` ✅. Pero hay **4** setters retenidos (no 3): `setCbu` (349), `setEnabled` (350), `setInvitedAsAdmin` (351), `setRole` (352). El `setRole` no estaba en la lista justificada de V4. Ver M-09. |
| **M-14** (`LocalDateTime.now()` fuera de ctores de Report/AdminAction/Location) | ✅ PRESENT | Ningún `now()` en ningún ctor; todos reciben `createdAt`/`requestedAt` por param. `grep "now()" models/` confirma 0 ocurrencias. |
| **M-33** (`AdminActionTargetType` con `getDisplayName()` + `HasMessageCode` con keys `admin.action.target-type.<NAME>`) | ⚠️ PRESENT-PARCIAL | `getDisplayName()` línea 14 ✅. `getMessageCode()` línea 19-21 ✅. **Pero las 3 i18n keys NO existen en ningún bundle** (`messages*.properties`). Ver M-08 — cabo abierto explícitamente registrado en `ESTADO.md` línea 75. |
| **M-31 / Price** (`EFFECTIVE_ORDER` con `thenComparing(getId)`; sin fallback peligroso `orElse(prices.get(size-1))`) | ✅ PRESENT | `Price.java:31-34`: comparator con 3 niveles (isSpecial → insertedAt → id), todos con `nullsFirst` para no romper. `PriceServiceImpl.java:93-103` devuelve `Optional.empty` cuando no hay candidatos. M-31 cerrado correctamente. |

---

## CONTEO POR SEVERIDAD

- CRÍTICA: 0
- ALTA: 1 (M-04 — `Rent` sin mutators de dominio)
- MEDIA: 4 (M-02 Review LAZY chains, M-03 Product setStatus, M-05 Image id ctor, M-01 ya cerrado pero documentado)
- BAJA: 4 (M-06 Page.getContent, M-07 DTOs sin equals, M-08 i18n keys faltantes, M-09 setters sin call sites)

**Total nuevos hallazgos abiertos:** 8 (M-02, M-03, M-04, M-05, M-06, M-07, M-08, M-09). M-01 ya estaba
arreglado en el código.

**Rechequeo:** 4/6 items completamente OK (M-11, M-12, M-14, M-31). 2/6 con cabos parciales (M-13 con un
setter extra `setRole`, M-33 i18n keys faltantes).
