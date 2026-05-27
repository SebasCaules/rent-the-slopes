# [S1] Quitar `@PreAuthorize` de `RentServiceImpl` (Mixed Authorization Strategy) — CRÍTICA

> Auditor: General Audit V4. Severidad: **CRÍTICA**. Tiempo estimado: 3-4 h.
> Dependencias: ninguna (independiente).

---

## 1. ANÁLISIS DE FALLA

`RentServiceImpl` tiene 9 métodos anotados con `@PreAuthorize("@rentAccessHandler.canAccess...")`. Esto coexiste con:
- **`WebAuthConfig`** que ya protege las URLs `/rents/**` con auth + role.
- **`findOwnedByProvider(rentId, userId)`** y **`findOwnedByRenter(rentId, userId)`** que ya validan ownership a nivel servicio y lanzan `ForbiddenException`.

El resultado: **3 capas de autorización para el mismo recurso**, sin "single source of truth". Si cambia la regla en uno, los otros dos pueden quedar desincronizados. El corrector detecta esto inmediatamente como anti-patrón en cohorte (scout §5.8) y `docs/anti-patterns.md` lo cataloga como ERROR.

**Vector concreto:** un refactor que loosenea `WebAuthConfig` esperando que `@PreAuthorize` siga aplicando puede fallar si `RentAccessHandler` tiene un bug. La defensa en profundidad es deseable, pero solo si está **documentada**, **probada**, y **mantenida**. Acá no lo está.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

[`services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

```java
// Línea 84
@PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #productId.toString(), #renterId.toString())")
@Transactional
public Rent createRent(final Long productId, final Long renterId, ...) {
    // ... lógica de creación de rent + ownership ya verificada por findOwnedByProvider en otros llamantes
}

// Líneas 140, 147, 154, 163, 208 (5 métodos)
@PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId.toString())")
public Rent acceptRent(final Long rentId) {
    return transition(rentId, RentStatus.PENDING, RentStatus.APPROVED);
}

// Líneas 174, 199 (2 métodos del renter)
@PreAuthorize("@rentAccessHandler.canAccessAsRenter(authentication, #rentId.toString())")
public Rent payRent(final Long rentId, final MultipartFile receipt) { ... }

// Línea 237
@PreAuthorize("@rentAccessHandler.canAccessAsParticipant(authentication, #rentId.toString())")
public Rent cancelRent(final Long rentId) { ... }
```

Bean involucrado: `RentAccessHandler` (en `webapp.auth` o equivalente — confirmar localización).

## 3. OBJETIVOS DE INTERVENCIÓN

1. Quitar las 9 anotaciones `@PreAuthorize` de `RentServiceImpl`.
2. Verificar que **`WebAuthConfig`** y **`findOwnedByX`** cubren todos los escenarios que cubría `@rentAccessHandler.canAccess...`.
3. Si hay un caso particular (e.g. validación cross-entity en `createRent` para verificar que el `renterId` matchea el usuario logueado), moverlo al **controller** (frontera web) o al método `findOwnedByX` del service.
4. Mantener `RentAccessHandler` solo si lo usa Spring Security desde URL matchers; sino, borrarlo.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Inventariar las reglas que aplica `RentAccessHandler`

Leer `RentAccessHandler.java` (o equivalente) y extraer:
- `canCreateRent(auth, productId, renterId)` — ¿qué valida exactamente?
- `canAccessAsProvider(auth, rentId)` — ¿es solo "soy el provider de este rent"? → ya cubierto por `findOwnedByProvider`.
- `canAccessAsRenter(auth, rentId)` — ¿ya cubierto por `findOwnedByRenter`?
- `canAccessAsParticipant(auth, rentId)` — provider O renter; nuevo método `findOwnedByParticipant`.

### Paso 4.2 — Reemplazar `@PreAuthorize` por chequeos explícitos donde falten

ANTES (RentServiceImpl.java:140):
```java
@PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId.toString())")
@Transactional
public Rent acceptRent(final Long rentId) {
    return transition(rentId, RentStatus.PENDING, RentStatus.APPROVED);
}
```

DESPUÉS:
```java
@Transactional
public Rent acceptRent(final Long rentId, final Long providerId) {
    findOwnedByProvider(rentId, providerId);   // lanza ForbiddenException si no es owner
    return transition(rentId, RentStatus.PENDING, RentStatus.APPROVED);
}
```

(Hay que actualizar la firma de la interfaz `RentService` y todos los callers para pasar el `providerId`.)

### Paso 4.3 — Actualizar controllers para pasar el `loggedUser.getId()`

ANTES (`RentRequestController.java:96`):
```java
public ModelAndView accept(@PathVariable("rentId") final Long rentId,
                           @AuthenticationPrincipal final AuthUser authUser) {
    final Rent rent = rentService.acceptRent(rentId);   // PreAuthorize valida ownership
    return ...
}
```

DESPUÉS (combinado con fix S2):
```java
public ModelAndView accept(@PathVariable("rentId") final Long rentId,
                           @ModelAttribute("loggedUser") final User loggedUser) {
    final Rent rent = rentService.acceptRent(rentId, loggedUser.getId());
    return ...
}
```

### Paso 4.4 — Eliminar `RentAccessHandler` si queda huérfano

Después de quitar todas las `@PreAuthorize`, grep por uses de `RentAccessHandler` o `rentAccessHandler`:
```bash
grep -rn "RentAccessHandler\|rentAccessHandler" --include="*.java"
```
Si no quedan usos fuera del bean en sí, borrar la clase.

### Paso 4.5 — Crear `findOwnedByParticipant` si no existe

```java
public Rent findOwnedByParticipant(final Long rentId, final Long userId) {
    final Rent rent = rentDao.findById(rentId)
        .orElseThrow(() -> new ResourceNotFoundException("Rent not found: " + rentId));
    final Product product = productService.findById(rent.getProductId())
        .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    if (!product.getProviderId().equals(userId) && !rent.getRenterId().equals(userId)) {
        throw new ForbiddenException("User " + userId + " is not participant of rent " + rentId);
    }
    return rent;
}
```

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# Confirmar que no quedan @PreAuthorize en services
grep -rn "@PreAuthorize" services/src/main/java
# (debe imprimir 0 líneas)

# Confirmar que findOwnedBy* siguen invocándose desde controllers
grep -rn "findOwnedBy" webapp/src/main/java/.../controller

# Build y tests
mvn clean compile
mvn test -pl services
mvn test -pl webapp
```

### 5.2 Pruebas manuales

| # | Acción | Resultado esperado |
|---|--------|--------------------|
| 1 | Provider A acepta rent de Provider B → POST /rents/{B-rent-id}/accept | 403 Forbidden + página /error/403 |
| 2 | Renter A paga rent de Renter B → POST /rents/{B-rent-id}/pay | 403 Forbidden |
| 3 | Provider A cancela su propio rent → POST /rents/{A-rent-id}/cancel | 200 OK + transición de estado |
| 4 | Anonymous user → POST /rents/123/accept | 302 redirect a /login |

### 5.3 Tests a agregar (services)

```java
@Test
public void testAcceptRentWhenUserIsNotProviderThrowsForbidden() {
    // 1. Arrange
    final Long rentId = 42L;
    final Long providerId = 99L;
    final Long attackerId = 100L;
    Mockito.when(rentDao.findById(rentId)).thenReturn(Optional.of(rentOwnedBy(providerId)));
    Mockito.when(productService.findById(...)).thenReturn(Optional.of(productOwnedBy(providerId)));

    // 2. Exercise + 3. Assert
    Assertions.assertThrows(ForbiddenException.class,
        () -> rentService.acceptRent(rentId, attackerId));
}
```

## 6. RIESGOS Y EDGE CASES

- **Rotura en controllers que llaman a esos 9 métodos:** todos necesitan actualizar firma. Hay tests de controller (mínimos) — confirmar que pasen.
- **Tests existentes de `RentServiceImplTest`:** los que mockean `@rentAccessHandler` van a romper. Ajustar.
- **Compatibilidad con S2:** el fix S2 (reemplazar `@AuthenticationPrincipal` por `@ModelAttribute`) se hace en el **mismo PR** porque ambos tocan las mismas firmas.
- **Defensa en profundidad perdida:** si `WebAuthConfig` se rompe accidentalmente (matcher mal ordenado), perdemos una capa. **Mitigación**: tests de integración `@WebMvcTest` con `@WithAnonymousUser`/`@WithMockUser` que verifican 401/403.

## 7. DEFINICIÓN DE HECHO

- [ ] Cero `@PreAuthorize` en `services/src/main/java/`.
- [ ] Cada uno de los 9 métodos invoca `findOwnedByX(rentId, userId)` al inicio.
- [ ] `RentAccessHandler` borrado o documentado por qué se conserva.
- [ ] Tests de service pasan (incluyendo 9 nuevos tests `testXWhenUserIsNotOwnerThrowsForbidden`).
- [ ] `mvn clean compile` y `mvn test` pasan.
- [ ] Smoke test manual: pruebas 1-4 de §5.2 pasan.
- [ ] Documentar en CHANGELOG `0_Plans/audits/1eraEntrega/V4/CHANGELOG.md`.
