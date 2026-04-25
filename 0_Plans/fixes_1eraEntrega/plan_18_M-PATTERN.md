# [M-PATTERN] Ownership por `@PreAuthorize` en lugar de `findOwnedByX` — MEDIA

> Auditor: Claudio. Severidad: **MEDIA** (OPCIONAL — el `@PreAuthorize` actual es funcionalmente correcto). Tiempo estimado: 4-6 h. Si se decide NO aplicar, dejarlo documentado para Sprint 3.
> Dependencias: plan_3_C-NEW (las nuevas tirones de `ForbiddenException` requieren handler para retornar 403). Resuelve junto con plan_13_A6 (info leak).

---

## 1. ANÁLISIS DE FALLA

`RentServiceImpl` usa `@PreAuthorize("@rentAccessHandler.isProvider/isRenter/canAccess(authentication, ...)")` (líneas 38, 66, 77, 88, 101, 116, 127) para enforce ownership. Es **funcionalmente correcto**: si el user no tiene permiso, Spring Security tira `AccessDeniedException` antes de ejecutar el método.

PERO no es el patrón **canónico** PAW. La cátedra documenta (`PAW_Directives.md` §9):

> *Patrón canónico de ownership: el service expone `findOwnedByX(id, userId)` que retorna el objeto YA verificado. El controller hace una sola llamada. No usar `@PreAuthorize` como ownership primario — está OK como segunda capa, pero no como única.*

El corrector puede señalar — aunque probablemente no descontar — la ausencia del patrón. Más importante, el patrón canónico tiene **ventajas reales**:

1. **Resuelve A6 (info leak) gratis**: `findOwnedByX` retorna `Optional.empty()` para ambos casos (no existe / no es del user) — el controller emite el mismo 403 para ambos.
2. **Elimina el doble-fetch del controller**: hoy `RentRequestController.respond` hace `rentService.findById(rentId).orElseThrow(...)` ANTES de `rentService.approveRent(rentId)`. Con `findOwnedByX`, el controller hace una sola llamada y obtiene el `Rent` ya validado.
3. **Es más fácil de testear**: el `findOwnedByX` se mockea directo. El `@PreAuthorize` requiere infrastructura de Spring Security en el test.
4. **Más explícito**: leer el código del controller y ver `findOwnedByProvider(rentId, userId)` deja clarísimo el contrato. Leer `@PreAuthorize` requiere ir al `RentAccessHandler` y armar el puzzle.

`RentAccessHandler.canAccess`, `isProvider`, `isRenter` (`webapp/auth/RentAccessHandler.java:40-65`) ya hacen el lookup `rentService.findById(...)` y la validación de participación. Mover esa lógica al service es trivial.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`RentServiceImpl.java` con `@PreAuthorize` en cada handler:
```java
@Override
@Transactional
@PreAuthorize("@rentAccessHandler.isProvider(authentication, #rentId.toString())")
public void approveRent(final Long rentId) { ... }

@Override
@Transactional
@PreAuthorize("@rentAccessHandler.canAccess(authentication, #rentId.toString())")
public void cancelRent(final Long rentId) { ... }
```

`RentAccessHandler.java` (líneas 40-90):
```java
public boolean canAccess(final Authentication auth, final String rentIdStr) {
    final Long userId = resolveUserId(auth);
    if (userId == null) return false;
    final Optional<Rent> rentOpt = resolveRent(rentIdStr);
    if (rentOpt.isEmpty()) return false;
    return isParticipant(rentOpt.get(), userId);
}

public boolean isProvider(final Authentication auth, final String rentIdStr) {
    final Long userId = resolveUserId(auth);
    if (userId == null) return false;
    final Optional<Rent> rentOpt = resolveRent(rentIdStr);
    if (rentOpt.isEmpty()) return false;
    final Rent rent = rentOpt.get();
    return rent.getProduct() != null && rent.getProduct().getProviderId().equals(userId);
}

public boolean isRenter(final Authentication auth, final String rentIdStr) {
    // ... análogo
}

private Optional<Rent> resolveRent(final String rentIdStr) {
    if (rentIdStr == null) return Optional.empty();
    try {
        return rentService.findById(Long.parseLong(rentIdStr));
    } catch (NumberFormatException e) {
        return Optional.empty();
    }
}
```

Y los controllers que los invocan:
```java
@GetMapping("/rents/{rentId}")
public ModelAndView manage(@PathVariable final Long rentId, ...) {
    final Rent rent = rentService.findById(rentId)
            .orElseThrow(() -> new ResourceNotFoundException("rent not found"));   // ← doble-fetch
    return buildManageModel(rent, authUser.getUser().getId());
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java` — agregar firmas:
  - `Optional<Rent> findOwnedByProvider(Long rentId, Long providerId)`
  - `Optional<Rent> findOwnedByRenter(Long rentId, Long renterId)`
  - `Optional<Rent> findOwnedByParticipant(Long rentId, Long userId)` (renter o provider)
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java` — implementar las 3, eliminar `@PreAuthorize` (o dejarlos como segunda capa).
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java` — usar `findOwnedByX` en cada handler. Eliminar doble-fetch.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java` — opcionalmente simplificar o conservar como helper para `WebAuthConfig.access(...)` matcher.
- (Si plan_5_C2 aplicado) — los handlers de `approveRent/etc.` retornan `Rent` post-update. Coordina con C2.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Extender `RentService` con `findOwnedByX`

Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java`

Agregar al final (antes del closing `}`):
```java
/**
 * Returns the rent if the given user is the provider of its product. Empty otherwise
 * (rent does not exist OR user is not the provider). Indistinguishability is intentional:
 * the controller emits the same 403 for both cases — no info leak.
 */
Optional<Rent> findOwnedByProvider(Long rentId, Long providerId);

/**
 * Same as findOwnedByProvider but checks renter ownership.
 */
Optional<Rent> findOwnedByRenter(Long rentId, Long renterId);

/**
 * Same but accepts both participants (renter OR provider).
 */
Optional<Rent> findOwnedByParticipant(Long rentId, Long userId);
```

### Paso 4.2 — Implementar en `RentServiceImpl`

Agregar al final de la clase:
```java
@Override
@Transactional(readOnly = true)
public Optional<Rent> findOwnedByProvider(final Long rentId, final Long providerId) {
    return rentDao.findById(rentId)
        .filter(r -> r.getProduct() != null && providerId.equals(r.getProduct().getProviderId()));
}

@Override
@Transactional(readOnly = true)
public Optional<Rent> findOwnedByRenter(final Long rentId, final Long renterId) {
    return rentDao.findById(rentId)
        .filter(r -> renterId.equals(r.getRenterId()));
}

@Override
@Transactional(readOnly = true)
public Optional<Rent> findOwnedByParticipant(final Long rentId, final Long userId) {
    return rentDao.findById(rentId)
        .filter(r -> isParticipant(r, userId));
}

private boolean isParticipant(final Rent r, final Long userId) {
    return userId.equals(r.getRenterId())
        || (r.getProduct() != null && userId.equals(r.getProduct().getProviderId()));
}
```

### Paso 4.3 — Reescribir handlers en `RentRequestController`

Patrón objetivo:
```java
@GetMapping("/rents/{rentId}")
public ModelAndView manage(@PathVariable final Long rentId,
                           @AuthenticationPrincipal final AuthUser authUser) {
    final Rent rent = rentService.findOwnedByParticipant(rentId, authUser.getUser().getId())
        .orElseThrow(() -> new ForbiddenException("rent not accessible"));
    return buildManageModel(rent, authUser.getUser().getId());
}

@PostMapping("/rents/{rentId}/respond")
public ModelAndView respond(@PathVariable final Long rentId,
                            @RequestParam final boolean accepted,
                            final RedirectAttributes redirectAttrs,
                            @AuthenticationPrincipal final AuthUser authUser) {
    // Ownership check explícito ANTES de mutar
    rentService.findOwnedByProvider(rentId, authUser.getUser().getId())
        .orElseThrow(() -> new ForbiddenException("rent not accessible"));

    final Rent updated = accepted ? rentService.approveRent(rentId) : rentService.rejectRent(rentId);
    // ... rest
}
```

(Si `approveRent` retorna `void`, hacer un `findById` después; si retorna `Rent` por plan_5_C2, usar directo.)

Aplicar el mismo patrón a `initiatePayment` (con `findOwnedByRenter`), `acceptPayment` (`findOwnedByProvider`), `cancelRent` y `cancelPayment` (`findOwnedByParticipant`).

### Paso 4.4 — Eliminar (o conservar como segunda capa) `@PreAuthorize`

**Opción A (limpia)**: eliminar las anotaciones `@PreAuthorize` de los métodos del service. El ownership ya se valida en el controller via `findOwnedByX`. La triple validación (controller → service @PreAuthorize → DAO) es excesiva.

```java
// ANTES (RentServiceImpl)
@Override
@Transactional
@PreAuthorize("@rentAccessHandler.isProvider(authentication, #rentId.toString())")
public Rent approveRent(final Long rentId) { ... }

// DESPUÉS
@Override
@Transactional
public Rent approveRent(final Long rentId) { ... }
```

**Opción B (defensa en profundidad)**: dejar `@PreAuthorize` como segunda capa. Si el equipo no confía en que todos los callers usen `findOwnedByX`, vale la pena. Costo: 1 query extra por ejecución (`@PreAuthorize` invoca `RentAccessHandler` que hace `findById`).

Recomendación: **Opción A** — el patrón canónico es claro, y las queries duplicadas escalan mal.

### Paso 4.5 — Simplificar `RentAccessHandler`

Si Opción A elegida, `RentAccessHandler.isProvider/isRenter/canAccess` ya no se invocan desde `@PreAuthorize`. Pero el `WebAuthConfig:77-79` sigue usándolo:
```java
.requestMatchers("/rents/{rentId}", "/rents/{rentId}/**")
    .access((supplier, ctx) -> new AuthorizationDecision(
        rentAccessHandler.canAccess(supplier.get(), ctx.getVariables().get("rentId"))))
```

Mantener `RentAccessHandler.canAccess` para este caso (filter chain). Eliminar `isProvider`/`isRenter` si nadie más las usa:
```bash
grep -rn "rentAccessHandler\.isProvider\|rentAccessHandler\.isRenter" --include="*.java"
```

Si no hay matches después de plan_18, eliminar los métodos.

### Paso 4.6 — Tests existentes

Los tests de `RentServiceImpl` (en `RentServiceImplTest.java`) hoy NO cubren `@PreAuthorize` (Mockito no procesa la anotación). Con la nueva firma, los tests existentes siguen pasando.

Agregar tests nuevos para `findOwnedByX`:
```java
@Test
public void testFindOwnedByProviderWhenUserIsProviderThenReturnsRent() {
    // 1. Arrange
    final Publication product = ...;  // con providerId = 42L
    final Rent rent = new Rent(1L, product.getId(), product, 5L, block, 99L /*renterId*/, RentStatus.PENDING, null, null);
    Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));
    // 2. Exercise
    final Optional<Rent> result = rentService.findOwnedByProvider(1L, 42L);
    // 3. Assert
    Assertions.assertTrue(result.isPresent());
}

@Test
public void testFindOwnedByProviderWhenUserIsNotProviderThenEmpty() {
    // similar setup, providerId=42L
    // 2. Exercise
    final Optional<Rent> result = rentService.findOwnedByProvider(1L, 999L);
    // 3. Assert
    Assertions.assertFalse(result.isPresent());
}

@Test
public void testFindOwnedByProviderWhenRentDoesNotExistThenEmpty() {
    // 1. Arrange
    Mockito.when(rentDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());
    // 2. Exercise
    final Optional<Rent> result = rentService.findOwnedByProvider(999L, 42L);
    // 3. Assert
    Assertions.assertFalse(result.isPresent());  // ← Mismo retorno que el caso "no es provider": no leak
}
```

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. RentService expone findOwnedByX
grep -n "findOwnedByProvider\|findOwnedByRenter\|findOwnedByParticipant" service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java
# Esperado: 3 matches

# B. (Opción A) Cero @PreAuthorize en handlers
grep -c "@PreAuthorize" services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java
# Esperado: 1 (canCreateRent) o 0 según opción

# C. Controllers usan findOwnedByX
grep -rn "findOwnedBy" webapp/src/main/java/
# Esperado: 5+ matches en RentRequestController

# D. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | User A accede `/rents/{idDeUserB}` | 404 (leak) | 403 |
| 2 | User A accede `/rents/9999999` (no existe) | 404 | 403 (mismo que caso 1, sin leak) |
| 3 | User A accede `/rents/{idPropio}` | 200 | 200 |
| 4 | User A POST `/rents/{idDeUserB}/respond` | 403 | 403 |
| 5 | User A POST `/rents/{idPropio}/respond` (siendo renter, no provider) | 403 (vía isProvider) | 403 (vía findOwnedByProvider returns empty) |
| 6 | User A (provider) POST `/rents/{idPropio}/respond` | OK | OK |

### 5.3 Tests a agregar

Ver Paso 4.6.

## 6. RIESGOS Y EDGE CASES

- **Doble-fetch innecesario.** Si el controller llama `findOwnedByProvider` y luego `approveRent`, son 2 queries. Si `approveRent` retorna `Rent` (plan_5_C2), el controller puede usar el retorno directamente — pero la primera llamada de validación se mantiene. Aceptable: 2 queries chicos.
- **`canCreateRent`.** Distinto patrón (no es ownership, es "puede crear"). Mantener `@PreAuthorize` o mover a un guard del controller. Decisión arquitectónica.
- **`WebAuthConfig.requestMatchers("/rents/{rentId}/**")`.** Sigue usando `RentAccessHandler.canAccess`. NO eliminar ese helper. La validación a nivel filter chain queda como primera capa (Spring Security 403), y el `findOwnedByX` del service es la segunda — el doble check es defensa en profundidad real.
- **Coordinación con plan_3_C-NEW.** Los `ForbiddenException` que tira el `.orElseThrow(...)` necesitan handler para 403. Aplicar C-NEW PRIMERO.
- **Coordinación con plan_5_C2.** Si C2 hace `approveRent` retornar `Rent`, la combinación es óptima.
- **Coordinación con plan_13_A6.** A6 se resuelve directamente con este plan (no leakea 404 vs 403).
- **Coordinación con plan_7_A1.** Ortogonal — A1 mueve lógica al service, este plan agrega ownership pattern.

## 7. DEFINICIÓN DE HECHO

- [ ] `RentService` expone `findOwnedByProvider`, `findOwnedByRenter`, `findOwnedByParticipant`.
- [ ] `RentServiceImpl` implementa los 3 con `@Transactional(readOnly = true)`.
- [ ] (Opción A) `@PreAuthorize` removidos de `approveRent`, `rejectRent`, etc.
- [ ] `RentRequestController` invoca `findOwnedByX` en cada handler.
- [ ] No hay doble-fetch en controllers (un solo `findById`).
- [ ] Tests nuevos para `findOwnedByX` cubren happy + ownership-fail + not-found.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: enumeración de IDs no distingue 404 vs 403 (mismo código).
