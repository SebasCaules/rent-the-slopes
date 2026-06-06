# DICTAMEN FORENSE — Flujo "New Pickup Spots" + Muro de Onboarding

> **Auditor:** El Auditor (forensic-audit, 6 agentes verticales en paralelo)
> **Branch:** `product-views-locations`
> **Commit:** `6deca336` ("Implement plan 08 and 09")
> **Base de comparación:** `main` (diff de la branch)
> **Fecha:** 2026-06-05
> **Scope:** SOLO el flujo nuevo de pickup spots (refactor `refactor-pickup-catalog/`, etapas 01–09) + el chequeo de onboarding "usuario sin pickup spot pero con publicaciones anteriores" (plan 09). Ad-hoc, V1.

---

## 🏁 Veredicto ejecutivo

**Estado general: APTO PARA ENTREGA.** El flujo de pickup spots es de **calidad alta** y evita explícitamente las trampas que el corrector PAW castiga (Hibernate EAGER/N+1, `Mockito.verify`, lógica en controller, IDOR, XSS, ownership en service). **No hay hallazgos CRÍTICOS ni ALTOS.**

| Severidad | Cantidad |
|---|---|
| 🔴 CRÍTICA | **0** |
| 🟠 ALTA | **0** |
| 🟡 MEDIA | **5** |
| ⚪ BAJA | **13** (de las cuales ~9 son confirmaciones de que algo está bien resuelto) |
| **TOTAL accionable** | **5 MEDIA + ~4 BAJA reales** |

### Sobre el foco del usuario — "cómo chequear usuario sin pickup spot pero con publicaciones anteriores"

**El chequeo está correctamente implementado, rama por rama, igual al plan 09.** El predicado vive en una sola fuente (`PickupSpotOnboardingPolicy`):

```
requiresOnboarding(user):
  if (user == null)                                   → false   (anónimo, sin muro)
  if (!hasPartialProfile && !hasEmptyProfile)         → false   (perfil completo: tiene spot seed; 0 queries)
  if (pickupSpotService.userHasAnySpot(userId))       → false   (ya tiene spot; 1 query)
  if (user.hasPartialProfile())                       → true    (1-2 campos sin spot — Etapa 07)
  return productService.userHasAnyProduct(userId)     →         (0 campos sin spot → MURO solo si tiene publicaciones — Etapa 09)
```

Verificado sin off-by-one:
- `hasEmptyProfile()` = los 3 campos legacy en NULL/blank (`missingProfileFields().size() == ProfileField.values().length`).
- `hasPartialProfile()` = falta 1 o 2 (no 0, no 3).
- El **backfill** (`createFirstPickupSpotWithBackfill`, `@Transactional`) crea el primer spot **y lo asigna a TODAS las publicaciones no-DELETED** del usuario migrado → la invariante "≥1 spot por publicación" queda satisfecha. Sin esto, el muro no arreglaría nada.
- `existsByProviderNotDeleted` es un `COUNT(p) ... status != DELETED` (no carga entidades), con 3 tests (no-deleted→true, only-deleted→false, sin productos→false).
- **No hay lockout, no hay redirect loop, no es escapable** (logout + assets + locale switch + setup GET/POST allowlisted; el muro tapa el catálogo/home a propósito).

> El único riesgo asociado al muro es **latente y documental** (S-01): el comentario de la allowlist afirma una alineación con `permitAll()` que es falsa — si alguien lo "corrige" literalmente, abriría agujeros. No es un bug hoy.

---

## 🧪 Estado de build (Apéndice B)

`mvn clean test` → **BUILD SUCCESS** (exit 0). Suites de `persistence` y `services` verdes (la branch reporta ~394 persistencia + ~398 services). El stack trace que aparece en el log es una excepción **esperada y logueada** (WARN de `EmailServiceImpl`/test de unhappy path), no un fallo.

---

## 🌳 Árbol del flujo auditado

```
models/
  PickupSpot.java                          ✅  @ManyToOne LAZY, active, getUserId() sin disparar query
  ProductPickupSpot.java                   ✅  entidad puente, @ManyToOne LAZY ×2, @IdClass
  ProductPickupSpotId.java                 ✅  Serializable + no-arg ctor + equals/hashCode
  Product.java (slice)                     ✅  @Transient pickupSpots null-safe; availability eliminada
  User.java (slice)                        ✅  hasEmptyProfile/hasPartialProfile/missingProfileFields puros
  enums/ProfileField.java                  ✅  HasMessageCode
  enums/PublishPrerequisite.java           ✅  PICKUP_SPOTS + CBU (sin ADDRESS/AVAILABILITY huérfanos)
persistence/
  db/migration/V48__recreate_delivery_spots_per_user.sql   ✅  drop+recreate + seed
  db/migration/V49__create_delivery_spots_per_product.sql  ✅  puente + backfill JOIN
  db/migration/V50__drop_product_availability_columns.sql  ✅  sin huérfanos
  test/resources/schema.sql                ⚠️  B-01: faltan 2 FK-indexes (parity)
  test/resources/populator.sql             ⚠️  B-02: sin fixture "solo DELETED" (no confirmado)
  PickupSpotJpaDao.java                    ✅  una tabla = un DAO
  ProductPickupSpotJpaDao.java             ⚠️  A-03: subquery correlacionada (perf, acotada)
  ProductJpaDao.java (slice)               ✅  existsByProviderNotDeleted COUNT>0
  test/PickupSpotJpaDaoTest.java           ⚠️  T-01: asserts con literales SQL
  test/ProductPickupSpotJpaDaoTest.java    ✅  em.flush antes del assert
  test/ProductJpaDaoTest.java (slice)      ✅  3 casos existsByProviderNotDeleted
service-contracts/
  PickupSpotService / ProductPickupSpotService / ProductService (slice)  ✅
  dto/NewPickupSpotDto.java · exceptions/PickupSpotInUseException.java    ✅
services/
  PickupSpotServiceImpl.java               ✅  inyecta solo su DAO (+@Lazy peer); guard último spot
  ProductPickupSpotServiceImpl.java        ✅  valida ownership de spots en syncOfferedSpots
  ProductServiceImpl.java (slice)          ✅  createFirstPickupSpotWithBackfill @Transactional
  UserServiceImpl.java (slice)             ⚠️  A-01: getMissingPublishPrerequisites sin readOnly
  RentServiceImpl.java (slice)             ✅  resolveEffectiveAvailability eliminado sin huérfanos
  test/PickupSpotServiceImplTest.java      ✅  fakes stateful, sin verify
  test/ProductPickupSpotServiceImplTest.java ✅  happy + sad (Forbidden/NotFound)
  test/ProductServiceImplTest.java (slice) ⚠️  A-02: backfill no observa side-effect
webapp/
  onboarding/PickupSpotOnboardingPolicy.java       ✅  single source of truth del predicado
  interceptor/PickupSpotOnboardingInterceptor.java ⚠️  S-01 (comentario), S-02 (startsWith)
  controller/PickupSpotSetupController.java         ⚠️  C-03 (@RequestMapping vs @GetMapping)
  controller/ProfileController.java (slice)         ⚠️  V-01 (redirect en error), C-04 (trim)
  controller/{Publish,Edit,Replicate,Product,Base}…  ✅  sin lógica de negocio; @PreAuthorize
  controller/GlobalExceptionHandler.java (slice)    ⚠️  C-02 (409 → error/400)
  auth/PickupSpotAccessHandler.java                 ⚠️  C-01 (materializa catálogo)
  config/WebConfig.java (slice)                     ✅  @ComponentScan incluye onboarding; orden interceptors
  form/* + validation/* (pickup)                    ✅  validators no inyectan DAOs; cross-field OK
  views/profile/index.jsp                           ✅  <c:out> en description; sin XSS
  views/profile/pickup-spot-setup.jsp               ✅  muro: lang dinámico, logout alcanzable
  views/products/detail.jsp + tags/product-details-fields.tag  ⚠️  V-03 (newSpots input sin c:out)
  views/publish/publishProduct.jsp                  ✅
  css/profile.css · css/publish.css                 ⚠️  V-02 (tokens dark-mode), V-04 (rgba)
  assets/js/time-wheel.js                            ✅  sin console.log / clipboard
  i18n/messages{,_en,_fr}.properties                 ✅  3 bundles sincronizados (incl. francés)
```

---

## 📋 Tabla de hallazgos

| ID | Sev | Área | Archivo:línea | Descripción |
|---|---|---|---|---|
| **B-01** | 🟡 MEDIA | Schema | `persistence/src/test/resources/schema.sql` | Faltan los FK-indexes `idx_uds_user_id` / `idx_dspp_spot` que crean V48/V49 — drift de paridad HSQLDB↔Flyway |
| **A-01** | 🟡 MEDIA | Tx | `services/.../UserServiceImpl.java:221` | `getMissingPublishPrerequisites` lee de BD sin `@Transactional(readOnly = true)` (único read del archivo sin anotar) |
| **S-01** | 🟡 MEDIA | Seguridad (muro) | `webapp/.../interceptor/PickupSpotOnboardingInterceptor.java:30` | El comentario afirma "Kept aligned with permitAll() of WebAuthConfig" — **falso y peligroso**: el muro tapa rutas públicas a propósito; "alinear" abriría el muro |
| **V-01** | 🟡 MEDIA | Forms/PRG | `webapp/.../controller/ProfileController.java:190` | `editPickupSpot` hace `redirect:` en error de validación → se pierde el `BindingResult`; el usuario solo ve un flag genérico |
| **V-02** | 🟡 MEDIA | CSS/Dark mode | `css/profile.css:504,523,547` · `css/publish.css:1305,1339,1351` | Tokens `var(--text-muted)` / `var(--border-color)` **no existen** → cae al HEX fallback → horario/bordes de spots rotos en dark mode |
| **A-02** | ⚪ BAJA | Tests | `services/.../ProductServiceImplTest.java:496` | Test de backfill "con publicaciones" no observa el side-effect (límite del no-verify; rama sí cubierta) |
| **A-03** | ⚪ BAJA | Perf | `persistence/.../ProductPickupSpotJpaDao.java:77` | `countProductsOfferingOnlySpot` con subquery correlacionada (cuadrática en teoría, acotada en práctica) |
| **S-02** | ⚪ BAJA | Seguridad (muro) | `webapp/.../interceptor/PickupSpotOnboardingInterceptor.java:75` | Allowlist por `startsWith(SETUP_PATH)` / `startsWith("/logout")` admite prefijos parciales (`/logout-x`) — laxo de más |
| **C-01** | ⚪ BAJA | Auth/perf | `webapp/.../auth/PickupSpotAccessHandler.java:34` | `isOwner` materializa todo el catálogo activo para un `contains` en vez de consulta puntual (diverge de `ProductAccessHandler`) |
| **C-02** | ⚪ BAJA | ExceptionHandler | `webapp/.../GlobalExceptionHandler.java:121` | `PickupSpotInUseException` → status 409 pero renderiza la vista `error/400` (convención del proyecto, fallback casi-muerto) |
| **C-03** | ⚪ BAJA | Estilo | `webapp/.../PickupSpotSetupController.java:44,63` | `@RequestMapping(method=...)` en vez de `@GetMapping`/`@PostMapping` (verbo declarado — NO es el finding TP1, solo consistencia) |
| **C-04** | ⚪ BAJA | Layering | `webapp/.../ProfileController.java:177` | `.trim()` de `description` en el controller (consistente con el patrón publish/edit del proyecto) |
| **C-05** | ⚪ BAJA | ExceptionHandler | `webapp/.../ProfileController.java:211` | `PickupSpotInUseException` manejada en 2 lugares (try/catch local + handler global) — decisión deliberada documentada |
| **V-03** | ⚪ BAJA | JSP/XSS | `webapp/.../tags/product-details-fields.tag:258` | Filas `newSpots[i]` con `<input>` plano y `value="${ns.availabilityFrom}"` sin `<c:out>` (LocalTime = valor controlado; description re-renderizada debería ir por `<c:out>`) |
| **V-04** | ⚪ BAJA | CSS | `css/profile.css:27,283` | `rgba(6,182,212,…)` cyan hardcodeado en `box-shadow` de foco (no token; ⚠️ selector posiblemente compartido) |
| **T-01** | ⚪ BAJA | Tests | `persistence/.../PickupSpotJpaDaoTest.java` | `create`/`update` asertan las horas con literales SQL `'11:00:00'` en vez de reusar las constantes `NEW_FROM`/`NEW_TO` |
| **B-02** | ⚪ BAJA ⚠️ | Fixtures | `persistence/src/test/resources/populator.sql:91` | No hay fixture "usuario con spots SOLO inactivos" (no confirmado si algún read test lo necesita) |
| **T-02** | ⚪ INFO | Tests | `services/.../PickupSpotServiceImplTest.java:46` | `testAddSpotPersistsActiveSpot` sin bloque `// 1. Arrange` (cosmético) |

---

## 🔬 Detalle de hallazgos

### 🟡 MEDIA

#### B-01 — `schema.sql` de test no replica los FK-indexes de V48/V49

**Archivo:** `persistence/src/test/resources/schema.sql` (tras crear `user_delivery_spots` y `delivery_spots_per_product`)

V48 crea `CREATE INDEX idx_uds_user_id ON user_delivery_spots (user_id)` y V49 `CREATE INDEX idx_dspp_spot ON delivery_spots_per_product (delivery_spot_id)`. El `schema.sql` de HSQLDB no los replica. El propio archivo ya sentó el precedente "V44 parity" mirroreando FK-indexes de prod, así que omitir estos dos rompe esa convención. No hace fallar tests (los índices son puro rendimiento), por eso MEDIA, pero es exactamente el tipo de divergencia que el corrector marca como "schema de test no espeja a Flyway".

**Fix:** agregar al `schema.sql` (junto al bloque "V44 parity"):
```sql
CREATE INDEX idx_uds_user_id ON user_delivery_spots (user_id);
CREATE INDEX idx_dspp_spot   ON delivery_spots_per_product (delivery_spot_id);
```
**Justificación:** `docs/setup.md` §Database (paridad Flyway↔schema.sql); `docs/testing.md` §"Schema parity".

---

#### A-01 — `getMissingPublishPrerequisites` lee de BD sin `@Transactional(readOnly = true)`

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:221`

```java
@Override
public Set<PublishPrerequisite> getMissingPublishPrerequisites(final User user) {
    if (user == null) { return EnumSet.allOf(PublishPrerequisite.class); }
    final Set<PublishPrerequisite> missing = EnumSet.noneOf(PublishPrerequisite.class);
    if (!pickupSpotService.userHasAnySpot(user.getId())) {   // ← hits the DB
        missing.add(PublishPrerequisite.PICKUP_SPOTS);
    }
    ...
}
```

Es el **único** método de `UserServiceImpl` que lee de BD sin la anotación; todos sus pares la llevan. No es un bug de correctness hoy (el inner service abre su propia tx readOnly y `getCbu()` es un scalar ya cargado), pero rompe la convención "reads → readOnly" del proyecto.

**Fix:** anotar el método con `@Transactional(readOnly = true)`.
**Justificación:** `docs/architecture.md` §"Transaction management"; `docs/correcciones-cohorte.md` §4.

---

#### S-01 — El comentario de la allowlist del muro afirma una alineación falsa (riesgo latente)

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PickupSpotOnboardingInterceptor.java:30-34`

```java
// Kept aligned with the permitAll() matchers in WebAuthConfig
private static final String[] ALLOWLIST_PREFIXES = {
        SETUP_PATH, "/logout", "/css/", "/js/", "/assets/", "/images/",
        "/error/", "/.well-known/"
};
```

El comentario **es falso**: `WebAuthConfig.permitAll()` incluye `/`, `/catalog/**`, `/products/{id}`, `/login`, `/register`, etc., que **NO** están (ni deben estar) en esta allowlist — el muro tapa el browsing público a propósito para un usuario "a medias". El riesgo es de **desincronización**: un futuro mantenedor que "alinee" la allowlist con `permitAll()` (como sugiere el comentario y el plan 07 §2) **abriría agujeros en el muro** (dejaría pasar `/catalog`, `/`, `/products/{id}`). No es un bug hoy; el código es correcto.

**Fix:** corregir el comentario:
```java
// Paths reachable WHILE walled — strictly the setup screen, logout, static assets and
// error pages. This is intentionally a MUCH smaller set than WebAuthConfig.permitAll():
// public browsing (/, /catalog, /products/{id}) IS walled for a pending user.
```
**Justificación:** `docs/domain-and-layering.md` §"Single Source of Truth"; plan 07 §"Desviaciones" (la allowlist final ya divergió a propósito del plan).

---

#### V-01 — `editPickupSpot` hace `redirect:` en error de validación → pierde el `BindingResult`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java:190-196`

```java
if (errors.hasErrors()) {
    ra.addFlashAttribute("pickupSpotEditError", true);
    return new ModelAndView("redirect:/profile");
}
```

`docs/forms-and-validation.md` dice explícitamente: "On validation errors → return the form view (NOT redirect — a redirect drops the model, including the errors)". Acá el redirect descarta el `BindingResult`: el usuario solo ve un flag booleano genérico, nunca el `<form:errors>` del campo que falló (p. ej. descripción >200 chars). Es una **limitación de diseño** (el catálogo tiene N spots con un solo `modelAttribute`), reconocida en un comentario.

**Fix:** dadas las restricciones, hay dos caminos: (a) renderizar la vista de profile reabriendo inline el form del spot con error (cumple la regla); (b) **documentar la excepción** en `docs/forms-and-validation.md` para que el corrector no lo lea como reincidencia de "redirect en error de validación". Recomendado: al menos (b).
**Justificación:** `docs/forms-and-validation.md` §"Controller-side rules for forms" (punto 2).

---

#### V-02 — Tokens CSS inexistentes rompen el dark mode de los pickup spots

**Archivos:** `css/profile.css:504,523,547` · `css/publish.css:1305,1339,1351`

```css
.pickup-spot-list__item     { border: 1px solid var(--border-color, #e0e0e0); }
.pickup-spot-list__schedule { color: var(--text-muted, #6c757d); }
```

`--text-muted` y `--border-color` **no están definidos** en `colors.css` (verificado). Como el token no existe, `var(...)` cae **siempre** al fallback HEX → en dark mode el horario y los bordes quedan en gris claro fijo sobre fondo Nordic-Navy, sin invertirse. Los tokens canónicos correctos sí tienen override dark: `--color-text-muted` y `--color-border`.

**Fix:** reemplazar en las 6 líneas:
```css
var(--text-muted, #6c757d)   →  var(--color-text-muted)
var(--border-color, #e0e0e0) →  var(--color-border)
```
**Justificación:** `docs/design-system.md` §2.3, §7, §12 ("Hardcodear HEX en CSS" / "olvidar override dark → componente roto en dark").

---

### ⚪ BAJA (resumen — detalle en la tabla)

- **A-02** — El test de backfill "con publicaciones" asserta solo `result.getId()`; el side-effect (sync por publicación) no es observable con mocks puros sin `verify`. La rama está cubierta. Opcional: usar un fake stateful (ya usado en `PickupSpotServiceImplTest`).
- **A-03** — `countProductsOfferingOnlySpot` usa subquery correlacionada (cuadrática en teoría, acotada por los pocos productos que ofrecen un spot puntual). Refactor a `GROUP BY/HAVING` solo si el volumen crece. Los paréntesis del WHERE están correctos.
- **S-02** — `startsWith(SETUP_PATH)` / `startsWith("/logout")` admiten prefijos parciales (`/logout-everywhere`). Impacto nulo hoy (no hay tales rutas), pero defensa-en-profundidad: separar prefijos exactos (`Set.of(SETUP_PATH, "/logout", "/favicon.ico")`) de prefijos-directorio (`/css/`, `/assets/`, …).
- **C-01** — `PickupSpotAccessHandler.isOwner` trae todo el catálogo activo y hace `anyMatch`. Catálogo chico (<10), impacto despreciable, pero diverge del patrón puntual de `ProductAccessHandler`. Opcional: exponer `pickupSpotService.isOwner(userId, spotId)`.
- **C-02** — `PickupSpotInUseException` → status 409 pero vista `error/400`. Es la convención del proyecto (mismo patrón que `ConflictException`) y un fallback casi-muerto (el flujo de profile la captura antes). El mensaje vive en la JSP (no hardcodeado en el handler → cumple §i18n).
- **C-03** — `@RequestMapping(method=RequestMethod.GET/POST)` en `PickupSpotSetupController` en vez de `@GetMapping`/`@PostMapping`. **El verbo está declarado** → NO es el finding TP1 (ese era `@RequestMapping` SIN `method=`). Solo consistencia de estilo.
- **C-04** — `.trim()` de `description` en `ProfileController` (consistente con `title`/`brand` en publish/edit). Trivial.
- **C-05** — `PickupSpotInUseException` manejada en try/catch local (flash) + handler global. Deliberado y documentado (espeja `AccountReactivateController`).
- **V-03** — Filas `newSpots[i]` con `<input>` plano y `value="${ns.availabilityFrom}"` sin `<c:out>`. `LocalTime` es valor controlado (no XSS), pero la `description` re-renderizada en error debería ir por `<c:out>`/`fn:escapeXml`.
- **V-04** — `rgba(6,182,212,…)` cyan hardcodeado en `box-shadow` de foco. ⚠️ No confirmado si el selector es exclusivo de pickup-spot o de foco compartido en profile.
- **T-01** — `PickupSpotJpaDaoTest` `create`/`update` asertan horas con literales SQL en vez de reusar `NEW_FROM`/`NEW_TO`.
- **B-02** — ⚠️ No hay fixture "usuario con spots solo inactivos" en `populator.sql` (todos los spots son del provider 1). No confirmado si algún read test lo necesita.
- **T-02** — INFO: `testAddSpotPersistsActiveSpot` sin `// 1. Arrange` (cosmético).

---

## ✅ Verificaciones clave que dieron LIMPIO (lo que NO hay que tocar)

> Registradas para que no se "rompan" en un refactor posterior — varias son trampas TP2 explícitamente evitadas.

1. **Hibernate / N+1:** `@ManyToOne` LAZY por defecto en ambos lados de la puente y en `PickupSpot.user`. Los spots se hidratan **solo en métodos de producto único** (detail/form), NUNCA en el catálogo paginado → **paginar productos no dispara N queries de spots**. FK mapeadas como entidad (no `Long xId`). Sin `.size()` sobre colección lazy. `existsByProviderNotDeleted` es `COUNT>0` sin materializar.
2. **Reactivación soft-delete sin duplicado:** la PK compuesta `(product_id, delivery_spot_id)` impide físicamente el duplicado; `setActive` togglea la fila existente. **Sin UNIQUE** en la puente (correcto — la unicidad de activos la garantiza el validador).
3. **Layering:** `ProductServiceImpl` inyecta `PickupSpotService` + `ProductPickupSpotService` (NO los DAOs). Cada service de spot inyecta solo su DAO. El ciclo `PickupSpotService ↔ ProductPickupSpotService` se rompe con `@Lazy` documentado. **Una tabla = un DAO** (verificado: ningún DAO escribe la tabla del otro).
4. **Transacciones:** todos los writes con `@Transactional`; reads con `readOnly` (salvo A-01). El backfill es **una sola tx atómica**.
5. **Tests sin `verify`:** CERO `Mockito.verify`/`spy`/`doAnswer`/`AtomicReference` en los 4+ test files del slice (el error conceptual grave reincidente del Grupo 10 está evitado). Happy + sad paths (`PickupSpotInUseException`, `ForbiddenException`, `ResourceNotFoundException`). Persistencia con `em.flush()` antes del assert y `JdbcTestUtils.countRowsInTableWhere`.
6. **IDOR / Ownership (declarativo):** editar/borrar spot → `@PreAuthorize("@pickupSpotAccessHandler.isOwner(...)")` + revalidación en service. Asignar spots a producto → `syncOfferedSpots` valida `selectedSpotIds` contra el catálogo activo del dueño (ids foráneos → `ResourceNotFoundException`, no se dropean en silencio). Replicate enhebra spots por el mismo camino → **no se copian spots de un tercero**. El service NO decide ownership (solo queries booleanas).
7. **El muro:** predicado en single source of truth (`PickupSpotOnboardingPolicy`), `SecurityContextHolder` encapsulado en `AuthenticationFacade`, `@ComponentScan` incluye `webapp.onboarding`, sin lockout/loop, anónimo→`true`. Backfill deja la invariante "≥1 spot" satisfecha.
8. **Vistas/i18n:** sin scriptlets, sin `style=` inline, sin `!important`; `<c:out>`/`fn:escapeXml` en todo dato de usuario; `<c:url>` en assets/links; `<spring:message>` en textos + aria-label; `lang` del locale activo. **i18n completa en los 3 bundles (incluido francés).**
9. **`resolveEffectiveAvailability` eliminado** sin callers huérfanos (grep global: 0). `products.availability_from/to` dropeadas (V50) sin huérfanos en código/schema/populator.

---

## 📎 Apéndice A — Hallazgos identificados que se decidió NO elevar

Ninguno se ocultó. Las ~9 "confirmaciones BAJA" de los agentes (mapeo JPA correcto, `@IdClass` válido, reactivación sin duplicado, tests cumpliendo el checklist, etc.) se consolidaron en la sección "Verificaciones LIMPIO" en lugar de inflarlas como hallazgos.

## 📎 Apéndice B — Build

`mvn clean test` → **BUILD SUCCESS (exit 0)**. Sin tests rojos. El stack trace del log es una excepción esperada/logueada de un test de unhappy path (`EmailServiceImpl` WARN), no un fallo.

## 📎 Apéndice C — Fuentes citadas

- `docs/setup.md` · `docs/architecture.md` · `docs/domain-and-layering.md` · `docs/security.md` · `docs/testing.md` · `docs/forms-and-validation.md` · `docs/views-and-jsp.md` · `docs/logging.md` · `docs/guidelines.md` · `docs/design-system.md` · `docs/correcciones-cohorte.md` (§2.1, §4) · `docs/hibernate-migration.md`
- Planes: `0_Plans/products/product-availability-and-delivery/refactor-pickup-catalog/{00-index,07,09}.md`

---

## 🎯 Top fixes a resolver primero

| # | ID | Acción | Esfuerzo |
|---|---|---|---|
| 1 | **V-02** | Cambiar 6 referencias a tokens dark-mode canónicos (`--color-text-muted`/`--color-border`) | ~5 min |
| 2 | **S-01** | Corregir el comentario engañoso de la allowlist del muro (riesgo latente de seguridad) | ~2 min |
| 3 | **A-01** | Agregar `@Transactional(readOnly = true)` a `getMissingPublishPrerequisites` | ~1 min |
| 4 | **B-01** | Agregar los 2 FK-indexes faltantes al `schema.sql` de test | ~2 min |
| 5 | **V-01** | Documentar la excepción de `redirect:` en `editPickupSpot` (o renderizar la vista con errores) | ~10 min |

> **No se crearon planes individuales en `critica/` ni `alta/`**: no hay hallazgos de esa severidad. Las 5 MEDIA son fixes de minutos, detallados arriba con su código exacto.
