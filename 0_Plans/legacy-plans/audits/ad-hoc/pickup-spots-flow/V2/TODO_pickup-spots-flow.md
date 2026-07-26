# DICTAMEN FORENSE V2 — Flujo "New Pickup Spots" — Edge Cases & Flujos End-to-End

> **Auditor:** El Auditor (forensic-audit, V2 — pasada de edge cases, 6 agentes adversariales)
> **Branch:** `product-views-locations` · **Commit:** `6deca336` **+ working tree sin commitear** (rediseño del muro: `setup.jsp` reescrito, `onboarding.css` nuevo, `colors.css` +tokens, 10 i18n keys/bundle)
> **Scope:** mismo flujo de pickup spots que V1, ahora **trazando cada flujo end-to-end y enumerando edge cases** (concurrencia, estados nulos/vacíos, soft-delete, migración, reserva con spots cambiantes, entrada límite/maliciosa).
> **Relación con V1:** V1 cubrió convenciones (0 crít/alto). **V2 profundiza y encuentra lo que V1 no enumeró.** No repite los 18 findings de V1.
> **Fecha:** 2026-06-05 · **Build:** `mvn clean test` verde (services + persistence).

---

## 🏁 Veredicto ejecutivo

V2 confirma que la **mecánica núcleo es correcta** (la reconciliación `syncOfferedSpots` es correcta en los 9 casos del diff; IDOR cubierto; reactivación soft-delete sin violar PK; i18n completa en 3 bundles; el rediseño del muro está limpio). Pero al trazar los flujos end-to-end aparecen **bugs de consistencia que V1 no vio**, sobre todo en la **interacción reserva ↔ spots** y en el **guard de borrado con productos DELETED**.

| Severidad | Cantidad |
|---|---|
| 🔴 CRÍTICA | **0** |
| 🟠 ALTA | **1** (S-01 CSRF — heredado global) |
| 🟡 MEDIA | **11** |
| ⚪ BAJA | **12** |
| ℹ️ Confirmaciones / edge cases OK | **~40** |

### Los 4 que más importan
1. **A-02 (MEDIA)** — un producto migrado con **0 spots sigue `ACTIVE` y reservable** por cualquier renter. El muro solo ataja al **dueño**; `createRent` no tiene guard de spots. Un renter reserva sin punto de retiro.
2. **A-03 (MEDIA)** — el **manage de la reserva no muestra ningún punto de retiro**: `providerAvailability` quedó `null` permanente y degrada el panel del provider al mensaje engañoso *"el proveedor no configuró horario ni dirección"* **aunque sí tenga spots configurados**. Los spots solo viven en el detalle del producto. + dead code end-to-end.
3. **A-01 (MEDIA)** — el guard del último spot (`countProductsOfferingOnlySpot`) **no excluye productos `DELETED`** → bloquea borrar un spot cuyo único oferente es una publicación ya eliminada (falso positivo). **Confirmado por 2 agentes independientes.**
4. **F-01 (MEDIA)** — la **garantía de unicidad de pickup spots se perdió** en la migración: `docs/forms-and-validation.md` todavía documenta `@UniqueDeliverySpots` como "sole guarantee", pero **no existe** para el modelo nuevo. Se pueden crear N spots idénticos. **Confirmado por 2 agentes.**

### Sobre el foco original (muro "usuario sin spot con publicaciones")
El predicado del muro está **bien implementado** para los casos que el plan 09 contempló (verificado rama por rama, otra vez). Lo nuevo de V2:
- **A-05 (MEDIA):** el interceptor evalúa `hasPartialProfile/hasEmptyProfile` sobre el **snapshot stale de `AuthUser`** (congelado al login) mientras consulta spots en la BD viva — fuente mixta. (El lado bueno: por esto el muro desaparece sin re-login tras crear el spot.)
- **A-06 (MEDIA, honesto):** el predicado corta en "perfil completo" asumiendo "⟺ tiene spot seed", invariante solo cierto **en el instante de la migración**. **Importante:** investigué la explotabilidad a fondo — el **guard del último spot previene en la práctica** el estado roto (un usuario con publicaciones no puede borrar su único spot). Recomiendo reordenar `userHasAnySpot` como primer chequeo, como **hardening barato**, no porque haya hoy corrupción reproducible.
- **S-02 (MEDIA):** un **admin** que cae en el predicado queda **encerrado fuera de `/admin/**`** (no allowlisted).

> **Nota de método (contradicción cross-agente resuelta):** un agente afirmó que `countProductsOfferingOnlySpot` "cuenta solo no-DELETED → 0"; otros dos **leyeron la query** y confirmaron que **NO filtra status** (cuenta DELETED). Resolví a favor de la lectura directa (A-01). Esto, lejos de habilitar el escape del muro, hace el guard **más** protector, lo que **reduce** la reachability de A-06. Por eso A-06 queda como hardening, no como bug activo.

---

## 🧪 Build (Apéndice B)

`mvn clean test` → **BUILD SUCCESS**. Suites `services` + `persistence` verdes. Ningún test cubre los edge cases nuevos (A-01 guard/DELETED, F-01 unicidad, reactivación anti-duplicación) — ver T-01.

---

## 🌳 Árbol — flujos trazados

```
FLUJO publicar/editar/replicar
  PublishProductController / EditProductController / ReplicateProductController / BaseProductFormController  ✅ IDOR OK
  PublishProductForm + NewPickupSpotFormEntry + HasPickupSpotSelection                                       ⚠️ F-01 unicidad, F-02 sin @Size
  validators AtLeastOnePickupSpot / ValidNewPickupSpotEntries / ValidPickupSpotTimeRange                     ✅ null-safe, inline-incompleto no cuenta
  ProductServiceImpl.{createProduct,updateProduct,replicate,assignPickupSpots}                               ⚠️ A-08 orden, A-09 autoflush
  ProductPickupSpotServiceImpl.syncOfferedSpots                                                              ✅ diff correcto 9/9 · ⚠️ A-04 sin lock
FLUJO catálogo /profile (add/edit/remove spot) + guard último spot + soft-delete
  ProfileController add/edit/delete                                                                          ✅ IDOR OK · ⚠️ A-07 403vs404
  PickupSpotServiceImpl.removeSpot + countProductsOfferingOnlySpot                                           🟡 A-01 no excluye DELETED
  PickupSpotJpaDao / ProductPickupSpotJpaDao                                                                 ✅ reactivación por PK · ⚠️ C-02 enum/name
FLUJO muro de onboarding (foco)
  PickupSpotOnboardingPolicy (predicado)                                                                     🟡 A-06 frágil · ⚠️ C-04 2 queries
  PickupSpotOnboardingInterceptor                                                                            🟡 A-05 stale snapshot, S-02 admin · ⚠️ S-03 startsWith
  PickupSpotSetupController + setup.jsp (REDISEÑADO) + onboarding.css (NUEVO)                                ✅ XSS/c:out/c:url/i18n/lang limpio
  V48/V49/V50 + backfill                                                                                     🟡 B-01 DELETED en V49 · ⚠️ C-03 btrim/isBlank
FLUJO reserva ↔ spots
  RentServiceImpl.createRent                                                                                 🟡 A-02 producto 0-spots reservable
  RentServiceImpl.buildRentManageView (providerAvailability=null)                                            🟡 A-03 manage sin punto de retiro + dead code
  detail.jsp / product-details-fields.tag / ProductController.renderProductDetail                            ✅ 0/1/N gracefully · ⚠️ V-01 rebind
SEGURIDAD transversal
  WebAuthConfig (CSRF disabled)                                                                              🟠 S-01 spot POSTs sin CSRF (delete terminal)
  i18n messages{,_en,_fr}                                                                                    ✅ 3 bundles completos, 0 gaps
```

---

## 📋 Tabla de hallazgos (deduplicada)

| ID | Sev | Área | Archivo:línea | Una línea | Agentes |
|---|---|---|---|---|---|
| **S-01** | 🟠 ALTA | Seguridad | `WebAuthConfig.java:142` | CSRF deshabilitado global → POST de spot (incl. **delete terminal**) CSRF-vulnerables | F |
| **A-01** | 🟡 MEDIA | Persistencia | `ProductPickupSpotJpaDao.java:77-86` | `countProductsOfferingOnlySpot` **no excluye DELETED** → bloquea borrar spot cuyo único oferente es un producto borrado | B, E |
| **A-02** | 🟡 MEDIA | Consistencia | `RentServiceImpl.java:createRent` | Producto migrado con **0 spots** queda ACTIVE y **reservable** por terceros (muro solo ataja al dueño) | D |
| **A-03** | 🟡 MEDIA | Consistencia | `RentServiceImpl.java:624-626` + `rent-action-panel.tag:590` | `providerAvailability=null` permanente → manage muestra "no configuró horario" aunque haya spots; pickup nunca se ve en la reserva | D |
| **F-01** | 🟡 MEDIA | Validación | `PublishProductForm.java` + `ProfileController.java:177` | Unicidad de pickup spots **perdida**; `@UniqueDeliverySpots` documentado pero inexistente → duplicados idénticos | A, B |
| **F-02** | 🟡 MEDIA | Validación | `PublishProductForm.java:89-91` | `newSpots` sin `@Size` máximo → 10.000 inline crean 10.000 spots (DoS de escritura) | F |
| **A-04** | 🟡 MEDIA ⚠️ | Concurrencia | `ProductPickupSpotServiceImpl.java:56-80` | `syncOfferedSpots` **sin lock pesimista** → ediciones concurrentes del mismo producto chocan en PK (→500); asimétrico con `createRent` | E |
| **A-05** | 🟡 MEDIA | Robustez | `PickupSpotOnboardingInterceptor.java:60` | Interceptor evalúa perfil sobre snapshot **stale** de `AuthUser`, no datos frescos (mezcla stale + live) | C |
| **S-02** | 🟡 MEDIA | Seguridad | `PickupSpotOnboardingInterceptor.java:31` | **Admin** que cae en el predicado queda **encerrado fuera de `/admin/**`** (no allowlisted) | C |
| **B-01** | 🟡 MEDIA | Migración | `V49__create_delivery_spots_per_product.sql:18-21` | V49 backfillea links a publicaciones **DELETED** (JOIN sin filtro status); diverge del backfill Java | C |
| **T-01** | 🟡 MEDIA | Tests | `ProductPickupSpotJpaDaoTest.java` | Sin tests de: guard con DELETED, unicidad, reactivación anti-duplicación, cascada inconsistente | B, E |
| **A-06** | 🟡 MEDIA | Robustez | `PickupSpotOnboardingPolicy.java:41` | Predicado corta en "perfil completo" asumiendo seed (invariante solo migración); reordenar `userHasAnySpot` primero | C |
| **A-07** | ⚪ BAJA | Seguridad | `PickupSpotServiceImpl.java:80-88` | `requireOwnedBy` sin filtro `active` vs handler con filtro → 403 (no 404/no-op) sobre spot propio inactivo | B |
| **A-08** | ⚪ BAJA | Atomicidad | `ProductServiceImpl.java:439-449` | `assignPickupSpots` crea inline **antes** de validar `selectedSpotIds` (rollback lo cubre hoy; orden frágil) | A |
| **A-09** | ⚪ BAJA | Robustez | `ProductServiceImpl.java:444-449` | `syncOfferedSpots` depende del **autoflush** JPA para ver los inline recién creados (frágil ante FlushMode=COMMIT) | A |
| **C-01** | ⚪ BAJA | Layering | `PublishProductForm.java:191` | Descripción inline **no trimeada** antes de persistir (asimetría con el path de catálogo; agrava F-01) | A |
| **C-02** | ⚪ BAJA | Calidad | `ProductJpaDao.java:90,109,287` | `ProductStatus` bindeado inconsistente enum-vs-`.name()` en el mismo DAO | E |
| **C-03** | ⚪ BAJA | Migración | `V48:24` vs `User.java:264` | Mismatch `btrim(address)<>''` (SQL) vs `isBlank()` (Java) en whitespace Unicode; hoy enmascarado | C |
| **C-04** | ⚪ BAJA | Perf | `PickupSpotOnboardingPolicy.java:45,53` | 2 queries/request para todo renter de perfil vacío (sin cache) | C |
| **V-01** | ⚪ BAJA | Vista | `ProductController.java:123-130` | `renderProductDetail` (rebind por error de validación) no llama `addPickupInfo` → detalle re-render sin sección de spots | D |
| **A-10** | ⚪ BAJA ⚠️ | Modelo | `V49:11-12` + `PickupSpot.java:34` | Columnas horario nullable → spot con `null` renderiza `"null – null"` (no alcanzable por forms hoy) | D |
| **A-11** | ⚪ BAJA | Logging | `PickupSpotServiceImpl.java:61-72` | `removeSpot` no idempotente sobre spot ya inactivo: log INFO "removed" miente | B |
| **F-03** | ⚪ BAJA | Validación | `AtLeastOnePickupSpotValidator.java` + `ProductPickupSpotServiceImpl.java:52` | `selectedSpotIds` con id foráneo/inactivo → **404** crudo en vez de error de validación amigable | F |
| **S-03** | ⚪ BAJA | Seguridad | `PickupSpotOnboardingInterceptor.java:77` | `startsWith("/logout"/SETUP_PATH)` laxo (re-confirma V1 S-02; sin explotabilidad hoy) | C, F |

---

## 🔬 Detalle — 🟠 ALTA

### S-01 — CSRF deshabilitado globalmente; los POST de spot (incl. delete terminal) quedan sin protección

**Archivo:** `webapp/.../config/WebAuthConfig.java:142` → `.csrf(AbstractHttpConfigurer::disable)`

**Escenario:** un sitio atacante hace que la víctima logueada envíe `POST /profile/pickup-spots/{id}/delete` (o `/edit`, `/profile/pickup-spots` add, `/profile/pickup-spots/setup`). Los forms son `<form method="post">` planos sin token (comentario explícito en `profile/index.jsp:394`: *"Plain `<form>` (CSRF disabled)"*).

**Problema:** `@PreAuthorize isOwner` **no** protege contra CSRF (la víctima ES el owner; la request sale de su navegador con su cookie). El flujo de spots hereda el CSRF-off global e incluye una **acción terminal** (borrar spot). Es un finding pre-existente del proyecto (ver `admin-panel-and-deactivation-audit`), pero el flujo nuevo lo extiende a un delete destructivo.

**Fix:** re-habilitar CSRF (`CookieCsrfTokenRepository.withHttpOnlyFalse()` o el default de sesión) + `<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>` en todos los forms POST del flujo. Si el equipo mantiene CSRF off como decisión global, dejarlo documentado como riesgo aceptado — pero el delete de spot no debería ser una de las superficies sin protección.
**Justificación:** OWASP CSRF; `docs/security.md` (barrera declarativa). **Nota de severidad honesta:** es global/heredado, no introducido por este flujo; lo marco ALTA porque el corrector lo penaliza y agrega un delete terminal.

---

## 🔬 Detalle — 🟡 MEDIA (las que mueven la aguja)

### A-01 — `countProductsOfferingOnlySpot` no excluye productos `DELETED` (falso positivo del guard) · confirmado ×2

**Archivo:** `persistence/.../ProductPickupSpotJpaDao.java:77-86`

```sql
SELECT COUNT(pp) FROM ProductPickupSpot pp
WHERE pp.pickupSpot.id = :spotId AND pp.active = true AND pp.pickupSpot.active = true
AND (SELECT COUNT(pp2) FROM ProductPickupSpot pp2
     WHERE pp2.product.id = pp.product.id AND pp2.active = true AND pp2.pickupSpot.active = true) = 1
```

**Escenario:** el producto X (único oferente solo del spot S) se borra (soft-delete: `status=DELETED`). El borrado de producto **no** sincroniza la puente (no hay `syncOfferedSpots(..., [])` en el flujo de delete), así que la fila `(X, S, active=true)` sobrevive. El usuario va a /profile y quiere borrar S.

**Comportamiento actual:** la query **no filtra `pp.product.status`** → cuenta el link del producto DELETED → `countProductsOfferingOnlySpot(S) = 1` → `removeSpot` lanza `PickupSpotInUseException` → **el usuario no puede borrar un spot "en uso" por una publicación que ya no existe.** Rompe la convención transversal del DAO (`existsByProviderNotDeleted`, `findByIds`, catálogo: todos filtran `status != DELETED`).

**Fix:** filtrar DELETED en ambos niveles de la query (bindear el **enum** `ProductStatus.DELETED`, ver C-02):
```sql
... AND pp.product.status <> :deleted
... WHERE pp2.product.id = pp.product.id AND pp2.active = true
        AND pp2.pickupSpot.active = true AND pp2.product.status <> :deleted) = 1
```
Alternativa: desactivar las filas de la puente al borrar el producto. Agregar test DAO con fixture de producto DELETED (T-01).
**Justificación:** `docs/pagination-and-search.md` (visibilidad solo no-DELETED); `docs/domain-and-layering.md` (Single Source of Truth — la definición de "publicación" debe ser una sola). El populator nunca ejercita producto DELETED en la puente → pasa todos los tests actuales.

### A-02 — Producto migrado con 0 spots queda ACTIVE y reservable por terceros

**Archivo:** `services/.../RentServiceImpl.java` (`createRent`) · `V49__...sql:18-21`

**Escenario:** la migración solo sembró spot a usuarios con perfil **completo**. Los productos de usuarios parciales/vacíos quedaron ofreciendo **0 spots** y siguen `ACTIVE`. El muro ataja al **dueño** cuando navega — pero un **renter distinto** entra al detalle y reserva.

**Comportamiento actual:** `createRent` valida status ACTIVE, provider habilitado y solapamiento de fechas — **nunca** chequea que el producto ofrezca ≥1 spot. El catálogo no filtra por presencia de spot. Se crea una reserva sin ningún punto de retiro definido.

**Fix:** guard de dominio en `createRent` (`ConflictException` si `productPickupSpotService.findOfferedByProductId(id).isEmpty()`), y/o excluir del catálogo/detalle público los productos sin spots activos. (Hasta que el dueño re-loguee y el backfill arregle sus productos, hay una ventana de exposición.)
**Justificación:** `docs/domain-and-layering.md` (un producto reservable debe tener punto de retiro resoluble; la decisión vive en el service, no asumir que el muro la garantiza porque solo aplica al dueño).

### A-03 — La reserva no muestra punto de retiro; `providerAvailability=null` permanente + dead code

**Archivo:** `services/.../RentServiceImpl.java:624-626` (`final String providerAvailability = null;`) · `WEB-INF/tags/rent-action-panel.tag:590-614`

**Comportamiento actual:** `buildRentManageView` hardcodea `providerAvailability = null` (comentario: *"wired in Etapa 06; for now no aggregate availability string is shown"*). El tag, ante `${empty providerAvailability}`, renderiza *"El proveedor no configuró horario ni dirección de entrega. Coordinalo por email."* — **aunque el producto ofrezca spots con horario perfectamente configurados**. Los spots solo se ven en el detalle del producto; el `product-card` del manage no los muestra. Además, `Rent` no congela el spot, así que si el provider lo borra después, la reserva pierde el dato sin aviso.

**Problema:** regresión funcional + mensaje engañoso + **dead code end-to-end** (`providerAvailability` viaja por el DTO, 5 call-sites en `manage.jsp`, una rama JSP comentada *"should not be reached"*, y una key i18n huérfana). El horario real está en `hydratedProduct.getPickupSpots()` — ya cargado en `buildRentManageView` — pero nunca se enhebra.

**Fix:** enhebrar los spots ofrecidos (con su horario) al manage desde `hydratedProduct.getPickupSpots()`, o eliminar la rama de fallback engañosa + el campo `providerAvailability` muerto. Idealmente congelar un snapshot del punto de retiro en la reserva.
**Justificación:** `docs/domain-and-layering.md` (el dato existe en el modelo cargado; mostrar "no configurado" es incorrecto); `docs/anti-patterns.md` (dead code commiteado).

### F-01 — Unicidad de pickup spots perdida en la migración (validador documentado pero inexistente) · confirmado ×2

**Archivo:** `webapp/.../form/PublishProductForm.java` (sin `@Unique…`) · `ProfileController.java:177` (`addPickupSpot` sin guard) · `ProductServiceImpl.java:442-448` (`assignPickupSpots` crea cada inline sin dedup)

**Escenario:** el usuario publica con dos filas inline de igual descripción ("Centro" / "centro " trimmed-lowercased iguales), o una inline que ya existe en su catálogo, o agrega N veces el mismo spot desde el perfil.

**Comportamiento actual:** **no existe** `@UniqueDeliverySpots`/`@UniquePickupSpot` en el repo (grep global = 0) — la anotación pertenecía al modelo viejo `delivery_spots` que este branch reemplazó. `addSpot` inserta directo sin chequear. La BD no tiene UNIQUE (insert-always soft-delete por diseño). Resultado: **catálogo poblado de duplicados idénticos** (el selector de publish muestra N checkboxes iguales). `syncOfferedSpots` dedup los IDs ofrecidos por publicación, así que el producto no rompe — pero el catálogo del usuario queda contaminado.

**Problema:** `docs/forms-and-validation.md` §"Current validators inventory" todavía documenta `@UniqueDeliverySpots` como *"Sole guarantee against two equal active spots — the DB has no UNIQUE"*. Esa garantía **se perdió**; el doc apunta a código inexistente.

**Fix:** crear `@UniquePickupSpotEntries` (class-level sobre `HasPickupSpotSelection`, rechaza dos `newSpots` con misma descripción trim+lowercase) + un validador/guard que rechace una inline cuya descripción ya exista activa en el catálogo del owner (inyectando `PickupSpotService`); mismo guard en `ProfileController.addPickupSpot` y `editPickupSpot` (excluyendo el propio id). Actualizar `docs/forms-and-validation.md`.
**Justificación:** `docs/forms-and-validation.md` §"Current validators inventory"; `docs/domain-and-layering.md` (la unicidad quedó sin dueño).

### F-02 — `newSpots` sin `@Size` máximo → DoS de escritura

**Archivo:** `webapp/.../form/PublishProductForm.java:89-91`

**Escenario:** POST a `/publish` con 10.000 entradas inline completas. `@ValidNewPickupSpotEntries` las valida pero **no hay `@Size(max=N)`**; cada una pasa por `addSpot` en loop → 10.000 filas en `user_delivery_spots` + 10.000 en la puente, en una tx. Spring además auto-grow-ea la lista en el binding.

**Problema:** infla el catálogo y la puente sin techo; N inserts secuenciales en una request. El resto de campos variables del form (title 120, brand 80, description 1000) sí tienen `@Size` — `newSpots` es la excepción.
**Fix:** `@Size(max = MAX_INLINE_SPOTS)` (p.ej. 20) con clave i18n en los 3 bundles; idealmente techo total `selectedSpotIds.size() + completos(newSpots)`.
**Justificación:** `docs/forms-and-validation.md` / `docs/pagination-and-search.md` (validar límites, no 500/DoS).

### A-04 — `syncOfferedSpots` sin lock pesimista → ediciones concurrentes chocan en PK ⚠️

**Archivo:** `services/.../ProductPickupSpotServiceImpl.java:56-80`

**Escenario:** dos requests concurrentes editan el **mismo** producto (dos pestañas / doble submit). Ambas leen `existing`/`active` (SELECT sin lock), ambas evalúan "spot S sin fila → insert", T1 commitea `INSERT (X,S)`, T2 hace `INSERT (X,S)` → **PK violation** → 500. Hay ventana de carrera entre el SELECT y el INSERT.

**Problema:** asimétrico con `createRent`, que **sí** usa `PESSIMISTIC_WRITE` (`findByIdForUpdate`) precisamente para serializar mutaciones concurrentes del mismo producto (`fix-rents-audit-v5-findings.md`, M-R7). Impacto acotado (solo el owner edita; peor caso 500, no corrupción — la PK protege), pero un doble submit produciendo 500 es observable.
**Fix:** tomar el lock pesimista del producto al inicio de `syncOfferedSpots` (reusar `getProductByIdForUpdate`), dentro de la tx ya existente de create/update.
**Justificación:** patrón ya establecido en `createRent`; la asimetría es el gap.

### A-05 — El interceptor evalúa el perfil sobre el snapshot stale de `AuthUser`

**Archivo:** `webapp/.../interceptor/PickupSpotOnboardingInterceptor.java:60-61` (+ `AuthUser` guarda `final User user` congelado al login)

**Comportamiento actual:** `user.hasPartialProfile()/hasEmptyProfile()` leen los **campos del snapshot de login**, mientras `pickupSpotService.userHasAnySpot(user.getId())` consulta la **BD viva**. Fuente mixta. El resto de la app usa `CurrentUserAdvice` (re-`findById` fresco) como single source of truth; el interceptor lo bypasea.
- **Lado bueno:** por esto el muro desaparece **sin re-login** tras crear el spot (`userHasAnySpot` es live) — edge case #10 OK.
- **Lado malo:** decisiones incoherentes dentro de la misma sesión; raíz mecánica que agrava A-06.
**Fix:** resolver el `User` fresco en el interceptor (re-`findById`, como `CurrentUserAdvice`) antes de evaluar el predicado. Con A-06 (poner `userHasAnySpot` primero) la dependencia de campos stale casi desaparece.
**Justificación:** `docs/architecture.md` (`CurrentUserAdvice` = single source of truth del usuario logueado).

### S-02 — Admin que cae en el predicado queda encerrado fuera de `/admin/**`

**Archivo:** `webapp/.../interceptor/PickupSpotOnboardingInterceptor.java:31-34` (allowlist sin `/admin/`)

**Escenario:** un ADMIN entra en el predicado (admin promovido desde user a-medias; o admin-invite stub con perfil vacío que además tiene/publica productos). El interceptor corre para **todo** principal sin mirar rol → el admin murado que va a `/admin/...` recibe `302 → /profile/pickup-spots/setup`.

**Problema:** una regla de **provider** (completar punto de retiro) bloquea el **panel admin**. No es lockout total (puede crear el spot y salir), pero invierte el privilegio y acopla "completar perfil de provider" con "acceder al panel admin".
**Fix:** excluir ADMIN del predicado (`if (user.getRole() == ADMIN) return false;`) — el muro es regla de provider; o allowlistear `/admin/`.
**Justificación:** `docs/security.md` separa autorización (web layer) de reglas de completar-perfil; el muro es lo segundo. ⚠️ Frecuencia real depende de cuántos admins caen en el predicado — el path es alcanzable por diseño.

### B-01 — V49 backfillea links a publicaciones DELETED (diverge del backfill Java)

**Archivo:** `persistence/.../db/migration/V49__create_delivery_spots_per_product.sql:18-21`

**Comportamiento actual:** el INSERT hace `JOIN products p ... user_delivery_spots s ON s.user_id = p.provider_id` **sin `WHERE p.status != 'DELETED'`** → toda publicación del provider sembrado recibe link, **incluidas DELETED**. El backfill Java equivalente (`createFirstPickupSpotWithBackfill` → `findByProvider`) **sí** excluye DELETED.

**Problema:** filas muertas + **divergencia de contrato** (misma regla "backfill a las publicaciones", dos definiciones de "publicación"). Si una pub DELETED se reactiva post-migración, ya tiene link sembrado por V49 (estado distinto al del servicio).
**Fix:** forward-only — **no editar** V48/V49 aplicadas (regla I-01); documentar la divergencia con comentario en V49 y, si se quiere consistencia, una migración nueva `DELETE FROM delivery_spots_per_product dspp USING products p WHERE dspp.product_id=p.id AND p.status='DELETED'`. Para futuras migraciones, alinear el WHERE con la definición Java.
**Justificación:** `docs/domain-and-layering.md` (Single Source of Truth de "publicación").

### T-01 — Gaps de cobertura en los casos límite más delicados

**Archivo:** `ProductPickupSpotJpaDaoTest.java`, `PickupSpotServiceImplTest.java`

Faltan: (1) guard `countProductsOfferingOnlySpot` con producto **DELETED** (el falso positivo de A-01 no lo agarra ningún test — no hay fixture DELETED en la puente); (2) **unicidad** de spots (no hay validador → no hay test); (3) **reactivación anti-duplicación**: `testSetActiveReactivatesExistingRow` asserta `active=TRUE → 1` pero **no** que el total de filas para esa PK sea exactamente 1 (un INSERT por bug pasaría el test). **Lado positivo:** los write tests del DAO sí usan `em.flush()` antes del assert, y los tests de service usan fakes con asserts de retorno (sin `Mockito.verify`).
**Fix:** agregar el assert de total-de-filas en la reactivación; tras A-01, fixture DELETED + test que assertee `count = 0`; test de unicidad junto con F-01.
**Justificación:** `docs/testing.md` (cobertura de unhappy/edge paths; asserts de todas las columnas).

### A-06 — Predicado del muro frágil: corta en "perfil completo" asumiendo seed (hardening, honesto)

**Archivo:** `webapp/.../onboarding/PickupSpotOnboardingPolicy.java:36-54`

**Comportamiento actual:** `if (!hasPartialProfile() && !hasEmptyProfile()) return false;` (`:41`) corta para perfil completo **antes** de consultar `userHasAnySpot`, asumiendo "perfil completo ⟺ tiene spot seed". Ese invariante solo fue cierto en el instante de V48; perfil y spots evolucionan independientemente.

**Reachability (investigada a fondo — honesto):** para llegar a "perfil completo + 0 spots + publicaciones rotas" el usuario tendría que borrar su único spot teniendo publicaciones — pero el **guard del último spot lo impide** (el spot es sole offerer de sus productos → `PickupSpotInUseException`). Además, post-refactor **ningún usuario puede setear los 3 campos legacy por UI** (la UI de address/availability se eliminó), así que "perfil completo" = solo usuarios migrados con seed. Conclusión: el estado roto **no es reproducible hoy**; el guard lo previene. Por eso esto es **hardening**, no bug activo (un agente lo marcó ALTA asumiendo un subcaso que contradecía la lectura real de la query — ver "Nota de método" arriba).
**Fix (hardening barato, 3 líneas):** poner `userHasAnySpot` como primer chequeo del predicado:
```java
if (user == null) return false;
if (pickupSpotService.userHasAnySpot(user.getId())) return false;   // realidad primero
if (user.hasPartialProfile()) return true;
return productService.userHasAnyProduct(user.getId());
```
Elimina la dependencia del invariante migración-time y de los campos stale (A-05). Costo: 1 query extra en el caso feliz (ver C-04).
**Justificación:** `docs/domain-and-layering.md` (Single Source of Truth — mirar la realidad `userHasAnySpot`, no un proxy stale).

---

## 🔬 Detalle — ⚪ BAJA (resumen)

- **A-07** — `requireOwnedBy` (`findById`, sin filtro `active`) vs `PickupSpotAccessHandler.isOwner` (`findActiveByUserId`): operar sobre un spot **propio ya inactivo** da **403** (no 404/no-op). No es IDOR (es del usuario), pero la semántica HTTP es incorrecta. Fix: criterio único de "activo".
- **A-08** — `assignPickupSpots` crea los inline **antes** de validar `selectedSpotIds` contra el catálogo. Hoy correcto (misma `@Transactional` → rollback total), pero invierte "validar→mutar"; un huérfano aparecería si alguien cambia la propagación. Fix: validar membresía antes del loop de `addSpot`.
- **A-09** — `syncOfferedSpots` re-consulta `findActiveByUserId` y depende del **autoflush** (FlushMode.AUTO) para ver el inline recién `persist`-eado; con FlushMode.COMMIT se auto-rechazaría. Fix: marcar los ids recién creados como "trusted" en vez de re-consultar.
- **C-01** — la descripción inline **no se trimea** (`ProfileController.addPickupSpot` sí). Asimetría entre las dos puertas al mismo catálogo; agrava F-01.
- **C-02** — `ProductStatus` bindeado a veces como enum, a veces `.name()` en el mismo `ProductJpaDao`. Elegir enum (relevante al fixear A-01).
- **C-03** — V48 usa `btrim(address)<>''` (recorta solo ASCII), `User.isBlank()` recorta todo Unicode whitespace. Un `address=" "` divergiría (seed sí / muro lo ve vacío); hoy enmascarado por el orden del predicado. Fix: alinear o comentar.
- **C-04** — el predicado paga **2 queries/request** para todo renter de perfil vacío (con A-06 sube a 2 también para perfil completo). Fix opcional: flag en sesión, invalidado al crear spot/publicar.
- **V-01** — `renderProductDetail` (rebind tras error de validación del `rentForm`) no llama `addPickupInfo` → el detalle re-render sin la sección "Puntos de retiro". Fix: centralizar el armado del modelo de detalle.
- **A-10** — ⚠️ columnas `availability_from/to` nullable + modelo sin `nullable=false` → un spot con horario null renderiza `"null – null"` vía MessageFormat. No alcanzable por forms (`@NotNull` + `isComplete()` + seed filtra null), latente para inserción manual/migración futura.
- **A-11** — `removeSpot` sobre un spot ya inactivo corre la cascada idempotente y loguea INFO "removed" como si fuera baja real (log miente). Benigno; bloqueado aguas arriba por A-07. Fix: early-return/WARN si ya inactivo.
- **F-03** — `selectedSpotIds` con id numérico válido pero **ajeno/inactivo** pasa `@AtLeastOnePickupSpot` y muere como **404** (`ResourceNotFoundException`) en vez de error de validación en el form. No es agujero (no se ofrece el spot ajeno), es UX. Fix: `@ValidSelectedSpotIds` que ate el error a `selectedSpotIds`.
- **S-03** — `startsWith(SETUP_PATH)` / `startsWith("/logout")` admiten prefijos parciales (re-confirma V1 S-02; sin ruta colisionable hoy). Fix: igualdad exacta para los no-slash.

---

## ✅ Edge cases verificados OK (no romper en refactors)

**Reconciliación `syncOfferedSpots` — los 9 casos del diff son CORRECTOS** (matriz trazada): inserta sin fila, reactiva fila inactiva (via `findAllSpotIdsByProductId` ⊇ inactivas), desactiva no-deseados, dedup por `LinkedHashSet`, valida ownership (`allowed` del catálogo del owner) **antes** de escribir, usa `em.getReference` (no carga entidades). La PK compuesta nunca se viola en ejecución secuencial (solo concurrente → A-04).

**Selección/forms:** publish con 0 seleccionados + 0 inline → rechazado; inline incompleto **no** cuenta como spot (`isComplete()`); grupos `PublishGroup/EditGroup extends Default` → los validadores corren en publish/edit/replicate; binding null-safe; `@ValidPickupSpotTimeRange` (from=to/from>to/null) correcto; `@Size(max=200)` en description.

**Seguridad:** IDOR en edit/delete cubierto (`@PreAuthorize isOwner` en todos los `#id`); `selectedSpotIds` ajeno rechazado en `syncOfferedSpots` (única barrera, suficiente); soft-deleted propio → 403 sin leak 404; setup wall requiere auth; **sin mass-assignment** (forms no exponen `setId/setUserId/setActive`).

**Muro:** predicado correcto para perfil completo (0 queries) / a-medias 1-2 campos / vacío con publicaciones ACTIVE/PAUSED/UNDER_REVIEW (muro) / solo DELETED (no muro) / renter puro (no muro); backfill atómico (`@Transactional`); guard `requiresOnboarding` en el POST de setup cierra multi-tab/POST directo; muro desaparece sin re-login; `@ComponentScan` incluye `onboarding`; orden de interceptors persiste `?lang`.

**Vista (rediseño):** `setup.jsp` + `onboarding.css` (507 líneas) limpios — **0 `!important`, 0 hex/rgba hardcodeado** (usa tokens + `color-mix`), tokens dark-mode definidos en `colors.css` (light + dark), XSS via `<c:out>`/`fn:escapeXml`, `<c:url>`, `lang` dinámico, logout alcanzable, sin scriptlets.

**Rent/detalle:** detalle renderiza 0/1/N spots gracefully (`<c:if not empty>` + `<c:forEach>` + `<c:out>`, sin `get(0)`); lectura filtra `link.active AND spot.active`; **sin N+1** (spots solo en flujos de producto único, 1 query; catálogo no los hidrata); mails nunca dependieron de availability.

**i18n:** las 44 claves del flujo (pickup/onboarding/profile.field/validación) presentes y **traducidas** en los **3 bundles** (es/en/fr). 0 gaps. `GlobalExceptionHandler` sin strings hardcodeados al usuario.

---

## 📎 Apéndice A — Delta V1 → V2 y decisiones de no-elevación

- **V1** (18 findings, 0 crít/alto) cubrió convenciones; sigue válido. Sus 5 MEDIA (tokens dark-mode, comentario allowlist, `@Transactional readOnly`, FK indexes, redirect en validación) **no** fueron re-auditados acá salvo donde el rediseño los tocó (los tokens dark-mode del muro ahora están OK en `onboarding.css`/`colors.css`).
- **No elevé a ALTA** el escape del muro (A-06) pese a que un agente lo propuso: la lectura directa de la query (A-01) muestra que el guard del último spot previene el estado roto, y la UI de los campos legacy fue eliminada. Lo reporté honestamente como hardening (MEDIA) con la reachability explicada.
- **Contradicción cross-agente resuelta:** "guard cuenta solo no-DELETED" (asunción) vs "guard no filtra status" (lectura). A favor de la lectura (A-01, ×2 agentes).

## 📎 Apéndice B — Build
`mvn clean test` → **BUILD SUCCESS** (services + persistence verdes). Ningún test cubre A-01/F-01/reactivación-anti-dup (T-01).

## 📎 Apéndice C — Fuentes
`docs/security.md` · `docs/domain-and-layering.md` · `docs/forms-and-validation.md` · `docs/pagination-and-search.md` · `docs/architecture.md` · `docs/testing.md` · `docs/views-and-jsp.md` · `docs/design-system.md` · `docs/anti-patterns.md` · `docs/correcciones-cohorte.md` · `docs/hibernate-migration.md` · `docs/logging.md` · `0_Plans/rents/fix-rents-audit-v5-findings.md` (patrón lock pesimista) · planes `refactor-pickup-catalog/{00-index,07,09}.md`.

---

## 🎯 Orden de fix recomendado

| # | ID | Acción | Esfuerzo |
|---|---|---|---|
| 1 | **A-02** | Guard de spots en `createRent` (rechazar reservar producto con 0 spots) + opcional excluir del catálogo | ~30 min |
| 2 | **A-03** | Enhebrar `hydratedProduct.getPickupSpots()` al manage (o quitar el fallback engañoso + dead code `providerAvailability`) | ~45 min |
| 3 | **A-01** | Filtrar `status != DELETED` en `countProductsOfferingOnlySpot` (+ test T-01) | ~20 min |
| 4 | **F-01** | `@UniquePickupSpotEntries` + dedup contra catálogo del owner; actualizar doc | ~1 h |
| 5 | **F-02** | `@Size(max)` en `newSpots` + i18n 3 bundles | ~15 min |
| 6 | **A-06+A-05** | Reordenar predicado (`userHasAnySpot` primero) + resolver `User` fresco en el interceptor | ~20 min |
| 7 | **S-02** | Excluir ADMIN del predicado del muro (o allowlistear `/admin/`) | ~10 min |
| 8 | **A-04** | Lock pesimista en `syncOfferedSpots` (reusar `getProductByIdForUpdate`) | ~20 min |
| 9 | **S-01** | (Decisión de equipo) re-habilitar CSRF — cambio global, no solo del flujo | ~1-2 h |

> Planes individuales para las ALTA/MEDIA de mayor valor en `alta/` y `media-baja/`.
