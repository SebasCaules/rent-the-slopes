# Etapa 09 — Onboarding: perfil vacío CON publicaciones (extensión del muro)

> **Extiende la Etapa 07.** El muro de onboarding (Etapa 07) solo obliga a crear el primer pickup spot a los
> usuarios con **perfil a medias** (1 o 2 de los 3 campos legacy). Falta el caso de los usuarios **ya existentes**
> que tienen los **3 campos en NULL** (ni `address` ni `availability_from`/`availability_to`) **pero tienen
> publicaciones**: sus publicaciones quedaron, tras la migración V48, ofreciendo **0 pickup spots** (violan la
> invariante "≥1 spot por publicación") y hoy **navegan sin muro**.
> **Pre-requisito:** Etapas 01–08 completas.
> **Output:** `mvn clean test` verde; el muro también atrapa a estos usuarios y deja sus publicaciones consistentes.

---

## 1. Problema

Tras la migración V48 (seed de pickup spots desde `users`):

| Estado del perfil | ¿Spot seed? | ¿Tiene publicaciones? | Hoy (Etapas 04/06/07) | Debería |
|---|---|---|---|---|
| **Completo** (3 campos) | Sí (1) | — | Normal | Normal |
| **A medias** (1-2 campos) | No | — | **Muro** (Etapa 07) ✅ | Muro ✅ |
| **Vacío** (0 campos) | No | **No** (renter puro) | Sin muro ✅ | Sin muro ✅ (solo gate al publicar) |
| **Vacío** (0 campos) | No | **Sí** | ❌ **Sin muro** (bug) | **Muro** (esta etapa) |

El último caso es el que falta. Son usuarios pre-existentes (sus publicaciones son anteriores al modelo de
spots). Sus publicaciones existen pero **no ofrecen ningún pickup spot** → en el detalle no muestran punto de
retiro y rompen la invariante. Hay que (a) **obligarlos a crear su primer pickup spot al loguearse** y (b) dejar
sus publicaciones consistentes.

> **Por qué no afecta a usuarios nuevos:** un usuario nuevo arranca vacío y **no puede publicar** sin tener
> ≥1 spot (gate `PublishPrerequisite.PICKUP_SPOTS`, Etapa 04). Por lo tanto "vacío + con publicaciones" es un
> estado que **solo** existe para usuarios migrados. Un renter nuevo vacío y sin publicaciones **no** ve muro.

---

## 2. Predicado nuevo del muro

Hoy (Etapa 07):

```
requiresOnboarding(user) = user.hasPartialProfile() AND NOT userHasAnySpot(user.id)
```

Nuevo:

```
requiresOnboarding(user) =
    NOT userHasAnySpot(user.id)
    AND (
        user.hasPartialProfile()                       // 1-2 campos  (Etapa 07, sin cambios)
        OR ( user.hasEmptyProfile() AND productService.userHasAnyProduct(user.id) )   // 0 campos + publica
    )
```

**Orden recomendado para minimizar queries** (cortocircuito):

```java
// 1) Puro, sin query: el perfil completo (3 campos) nunca entra al muro (tiene spot seed).
if (!user.hasPartialProfile() && !user.hasEmptyProfile()) return false;
// 2) Una query: si ya tiene spot, listo.
if (pickupSpotService.userHasAnySpot(userId)) return false;
// 3) A medias sin spot → muro (Etapa 07).
if (user.hasPartialProfile()) return true;
// 4) Vacío sin spot → muro solo si tiene publicaciones (segunda query, solo para este subconjunto).
return productService.userHasAnyProduct(userId);
```

- **Perfil completo:** 0 queries (corta en el paso 1).
- **A medias:** 1 query (`userHasAnySpot`).
- **Vacío:** hasta 2 queries. Incluye al renter nuevo vacío sin publicaciones (paga 2 queries por request
  hasta que publique o se cree un spot — ver §6 optimización opcional).

> `userHasAnySpot` ya existe (Etapa 04). `hasEmptyProfile()` y `userHasAnyProduct` se agregan abajo.

---

## 3. Modelo (`models`)

`User`: agregar el método derivado puro (espeja `hasPartialProfile()`):

```java
/** Los 3 campos legacy en NULL/blank (renter que nunca cargó nada, o migrado sin seed). */
public boolean hasEmptyProfile() {
    return missingProfileFields().size() == ProfileField.values().length;   // == 3
}
```

> Sigue siendo lógica derivada de los propios campos del `User` (sin deps), como `hasPartialProfile()`.

---

## 4. Persistencia (`persistence` + `persistence-contracts`)

`ProductDao` (dueño de la tabla `products`): agregar una **existencia eficiente** por proveedor, excluyendo
`DELETED` (una publicación pausada/activa/under_review todavía necesita spots):

```java
/** Si el proveedor tiene al menos una publicación no-DELETED. Para el muro de onboarding. */
boolean existsByProviderNotDeleted(Long providerId);
```

Implementación JPA: `SELECT COUNT(p.id) > 0 ... WHERE provider = :id AND status <> DELETED` (o
`SELECT CASE WHEN EXISTS (...) ...`). **No** cargar entidades — solo el boolean.

**Tests (`ProductJpaDaoTest`):**
- proveedor con publicación ACTIVE → `true`.
- proveedor con solo publicaciones DELETED → `false`.
- proveedor sin publicaciones → `false`.
- (usar IDs del `populator.sql`; agregar fixtures si hace falta un proveedor "solo DELETED").

---

## 5. Servicio (`services` + `service-contracts`)

### 5.1 `ProductService.userHasAnyProduct`

```java
/** Si el usuario tiene al menos una publicación no-DELETED (para el muro de onboarding). */
boolean userHasAnyProduct(Long providerId);
```

Passthrough al DAO (`existsByProviderNotDeleted`). Por la regla de la cátedra ("si el service solo llama al DAO,
no se testea"), **no** lleva test de servicio; lo cubre el test del DAO.

### 5.2 Backfill: dejar las publicaciones consistentes al crear el primer spot

Crear el primer spot **no** lo asigna solo a las publicaciones existentes: sin esto, las publicaciones del
usuario seguirían ofreciendo 0 spots tras pasar el muro (el muro no arreglaría nada). Por eso, al crear el spot
desde la pantalla de setup, hay que **asignarlo a todas las publicaciones no-DELETED del usuario que hoy ofrecen
0 spots activos**.

Método nuevo, **una sola transacción**, orquestado en `ProductService` (ya inyecta `PickupSpotService` +
`ProductPickupSpotService` desde la Etapa 04):

```java
/**
 * Onboarding del primer pickup spot para un usuario migrado: crea el spot en su catálogo y lo
 * ofrece en TODAS sus publicaciones no-DELETED que hoy no ofrecen ningún spot activo (backfill),
 * dejando la invariante "≥1 spot" satisfecha. Devuelve el spot creado.
 */
PickupSpot createFirstPickupSpotWithBackfill(Long userId, String description,
                                             LocalTime from, LocalTime to);
```

Impl (`@Transactional`):
1. `spot = pickupSpotService.addSpot(userId, description, from, to)`.
2. Para cada publicación no-DELETED del usuario con 0 spots activos ofrecidos →
   `productPickupSpotService.syncOfferedSpots(productId, userId, List.of(spot.getId()))`.
   - Obtener esas publicaciones con una query acotada (reusar/extender `findByProvider`; filtrar las que ya
     tienen spots para no re-tocarlas — evita N+1 innecesario).
3. Log `INFO` con `userId`, `spotId`, count de publicaciones backfilleadas (sin PII).

> **Decisión (recomendada): SÍ backfillear.** Alternativa "no backfill" (solo crear el spot y que el usuario
> reasigne cada publicación a mano) deja la invariante rota y es peor UX. Ver §"Decisiones".

**Tests (`ProductServiceImplTest`, con mocks de `PickupSpotService` + `ProductPickupSpotService`):**
- happy path: usuario con 2 publicaciones sin spots → se crea el spot y se asignan ambas (assert sobre el
  retorno / sobre las llamadas observables vía fakes, **sin `Mockito.verify`** — usar fakes que registren estado).
- usuario con 1 publicación que YA tiene un spot + 1 sin spot → solo se backfillea la sin spot.
- usuario sin publicaciones → se crea el spot y no se backfillea nada.

---

## 6. Webapp — predicado y wiring

### 6.1 Interceptor (`PickupSpotOnboardingInterceptor`)

- Inyectar `ProductService` además de `PickupSpotService` (un interceptor es cliente válido de services).
- Reemplazar `requiresOnboarding` por el predicado de §2 (con el orden de cortocircuito).

### 6.2 Pantalla de setup (`PickupSpotSetupController`)

- Mismo predicado nuevo en su guard (`requiresOnboarding`) — mantener alineado con el interceptor (hoy ya se
  duplica; ver nota de refactor abajo).
- **Prefill:** sin cambios. Para el caso vacío, las 3 columnas son NULL → el form queda en blanco y
  `missingProfileFields()` devuelve los 3 (la alerta los lista). El caso a medias sigue precargando lo que haya
  (Etapa 07). Ya funciona tal cual.
- **POST:** cambiar `pickupSpotService.addSpot(...)` por
  `productService.createFirstPickupSpotWithBackfill(...)` para que, además de crear el spot, deje consistentes
  las publicaciones existentes. PRG igual que hoy.

> **Nota de refactor (opcional pero recomendado):** el predicado vive duplicado en el interceptor y en el
> controller desde la Etapa 07. Al tocarlo de nuevo, conviene extraerlo a **un solo lugar** para que no
> diverjan. Opciones: (a) un método del interceptor reutilizado, (b) un pequeño componente
> `OnboardingPolicy` en `webapp` que ambos consuman. Mantener `SecurityContextHolder` fuera (usar el `User` que
> ya llega por `AuthUser`/`@ModelAttribute`).

### 6.3 Optimización opcional (costo de queries para renters vacíos)

Un renter nuevo (vacío, sin spot, sin publicaciones) pagaría 2 queries por request. Como, dentro de una sesión,
no puede pasar a "requiere onboarding" sin crear un spot (y crear publicaciones exige spot), se puede cachear en
sesión un flag `pickupOnboardingCleared=true` la primera vez que el predicado da `false`, y saltear los chequeos
mientras el flag esté. Se limpia al crear el primer spot (o no hace falta: si creó spot, el paso 2 corta igual).
**No** es obligatorio para el feature; documentarlo como mejora si el volumen lo justifica.

---

## 7. i18n (es / en / fr) — opcional

La pantalla de setup ya tiene sus textos (Etapa 07). Opcional: una variante del intro para el caso "tenés
publicaciones sin punto de retiro" (más explicativa que el genérico "tu perfil quedó a medias"). Si se agrega:
`onboarding.pickupSpot.intro.hasProducts` y elegir en el controller cuál pasar según
`user.hasEmptyProfile() && userHasAnyProduct`. Si no, reusar el intro existente.

---

## 8. Decisiones

| Tema | Decisión recomendada | Alternativa |
|---|---|---|
| ¿Backfillear el spot a las publicaciones existentes? | **Sí** — única forma de dejar la invariante OK | No backfill (deja pubs rotas; descartada) |
| "Tiene publicaciones" = | **no-DELETED** (PAUSED/ACTIVE/UNDER_REVIEW cuentan) | Solo ACTIVE (dejaría pausadas rotas) |
| Disparo del muro | Igual que Etapa 07: en **cualquier** request (interceptor) redirige a setup | Solo en `/profile` (más débil; descartada) |
| Caso "a medias" (1-2 campos) | **Sin cambios** respecto de la Etapa 07 (se sigue obligando, con prefill) | — |
| Costo de queries en renters vacíos | Aceptar (chico/transitorio) | Flag en sesión (§6.3) |

---

## 9. Tests (resumen)

- **`ProductJpaDaoTest`:** `existsByProviderNotDeleted` (3 casos, §4).
- **`ProductServiceImplTest`:** `createFirstPickupSpotWithBackfill` (3 casos, §5.2) con fakes, sin `verify`.
- `userHasAnyProduct` no se testea a nivel servicio (passthrough).
- `webapp` (interceptor/controller) no se testea (convención del proyecto).
- `User.hasEmptyProfile()` es puro y trivial; sin test (no hay tests en `models`).

---

## Verificación / smoke

```bash
mvn clean test
cd webapp && mvn jetty:run
```

1. Usuario **vacío con publicaciones** loguea → redirigido a `/profile/pickup-spots/setup`, no puede navegar.
2. Crea su primer spot → el spot se asigna a sus publicaciones existentes (que ofrecían 0) → el muro desaparece
   y el detalle de esas publicaciones ya muestra el punto de retiro.
3. Usuario **vacío sin publicaciones** (renter puro) → **no** ve muro; navega libre.
4. Usuario **a medias** → muro con campos precargados (Etapa 07, sin cambios).
5. Usuario **completo** (con spot seed) → nunca ve el muro.

> **Relación con la Etapa 07:** no la reemplaza, la **extiende** (agrega la rama "vacío + publicaciones" al
> predicado y el backfill al crear el primer spot). La pantalla y el prefill de la Etapa 07 se reusan tal cual.

---

## Desviaciones de implementación (lo que cambió respecto a este plan)

> **Estado: IMPLEMENTADA ✅** — `mvn clean test` verde (persistencia 394 + services 398). Diferencias reales
> vs. lo planeado:

1. **Predicado extraído a `PickupSpotOnboardingPolicy`** (`webapp/onboarding/`, `@Component`) — se tomó la
   opción (b) del §6.2. Tanto `PickupSpotOnboardingInterceptor` como `PickupSpotSetupController` delegan en
   `policy.requiresOnboarding(user)`; ya no duplican el predicado (eliminada la duplicación que arrastraba la
   Etapa 07). El interceptor dejó de inyectar `PickupSpotService` (ahora inyecta la policy); el setup controller
   pasó a inyectar `ProductService` + la policy.
2. **Backfill: se asigna el spot a TODAS las publicaciones no-DELETED**, sin chequear por-publicación "tiene 0
   spots". Es correcto y más barato: el predicado garantiza `!userHasAnySpot` antes de llegar, así que el usuario
   no tiene spots en catálogo y **ninguna** de sus publicaciones puede ofrecer spots → no hace falta el filtro
   por-publicación (se evita el N+1 que mencionaba el plan). `createFirstPickupSpotWithBackfill` itera
   `productDao.findByProvider(userId)` (que ya excluye DELETED) y hace `syncOfferedSpots(productId, userId,
   [spotId])` por cada una.
3. **Tests de servicio del backfill: se asserta el valor de retorno** (el `PickupSpot` creado), siguiendo el
   patrón del proyecto ("exact-arg stubs prueban la delegación; se asserta el retorno") y la regla de la cátedra
   (sin `Mockito.verify`/fakes que registren llamadas). Dos casos: con publicaciones y sin publicaciones. El
   `syncOfferedSpots` por-publicación lo cubre `ProductPickupSpotServiceImplTest`; `userHasAnyProduct` es
   passthrough → sin test de servicio (lo cubre `ProductJpaDaoTest`).
4. **`existsByProviderNotDeleted`** (nombre final del método DAO/JPQL `status != DELETED`). Tests en
   `ProductJpaDaoTest` con fixtures del populator: proveedor 1 (tiene no-DELETED → true), proveedor 11 (solo el
   producto 28 DELETED → false), renter 2 (sin publicaciones → false).
5. **Optimización opcional (flag en sesión) NO implementada** — se dejó como estaba planteada (opcional). El
   costo de 2 queries/request para renters vacíos se acepta.
6. **i18n:** se reusó el intro existente de la Etapa 07 (no se agregó la variante `...intro.hasProducts`).
7. **Fix de wiring (`WebConfig` `@ComponentScan`):** al levantar con `mvn jetty:run` el contexto fallaba con
   `NoSuchBeanDefinitionException: ... PickupSpotOnboardingPolicy` → `PickupSpotSetupController` no se podía
   construir. Causa: `PickupSpotOnboardingPolicy` vive en el paquete **nuevo** `ar.edu.itba.paw.webapp.onboarding`,
   que no estaba en el `@ComponentScan` de `WebConfig` (la clase tenía `@Component`, pero su paquete no se
   escaneaba, así que Spring nunca registró el bean). `mvn clean test` no lo detectó porque no levanta el contexto
   web. **Fix:** agregar `"ar.edu.itba.paw.webapp.onboarding"` a la lista de `@ComponentScan` en `WebConfig`.
   Regla general: **todo paquete nuevo bajo `webapp/` con beans (`@Component`/`@Service`/etc.) debe agregarse al
   `@ComponentScan`** — el scan no es recursivo sobre `ar.edu.itba.paw.webapp`, enumera paquetes explícitos.

> **UI relacionada (fuera del alcance original de este plan):** en `/profile` el botón "Agregar punto de retiro"
> dejó de abrir un modal y ahora despliega una **tarjeta inline** idéntica a la de publish/editar (descripción +
> time-wheels). Documentado en [`08-fix-pickup-spot-frontend.md`](08-fix-pickup-spot-frontend.md) §"Fix 08.2".
