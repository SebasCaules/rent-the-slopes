# [A6] `ResourceNotFoundException` antes de ownership (info leak potencial) — ALTA

> Auditor: Claudio. Severidad: **ALTA**. Tiempo estimado: 1-2 h.
> Dependencias: plan_3_C-NEW (sin él, los `ForbiddenException` que reemplacen a los `ResourceNotFoundException` redundantes terminan en HTTP 500). Coordina fuertemente con plan_18_M-PATTERN — si M-PATTERN se aplica, este plan se resuelve casi gratis.

---

## 1. ANÁLISIS DE FALLA

`RentRequestController` invoca `rentService.findById(rentId).orElseThrow(() -> new ResourceNotFoundException(...))` **antes** de invocar al método protegido por `@PreAuthorize`. Resultado: aunque el ownership está garantizado por el service, el controller emite un 404 distinguible de un 403, lo que permite **enumeración de IDs**.

Vector concreto:
```
Atacante (no autorizado) hace:
  GET /rents/100   → 404 (no existe)
  GET /rents/101   → 404 (no existe)
  GET /rents/102   → 403 (existe, pero no es suya)  ← LEAK
  GET /rents/103   → 404 (no existe)
```

El atacante deduce que el rent 102 existe — información que el sistema no debería revelar. Esto es **information disclosure** (OWASP A01:2021). PAW_Directives §9 lo cubre con la regla canónica:

> *Para recursos de otro usuario: 403 sin revelar si existe o no. El service tira `ForbiddenException` directo, sin diferenciar 404. Idealmente: el método `findOwnedByX` devuelve `Optional.empty()` para ambos casos (no existe / no es del user) y el controller emite el mismo 403 para ambos.*

Sitios afectados en `RentRequestController`:
- línea 128 (manage GET): `rentService.findById(rentId).orElseThrow(() -> new ResourceNotFoundException("rent not found"))`
- línea 146 (respond): idem (post-acción)
- línea 181 (initiatePayment errors branch): idem
- línea 188 (initiatePayment post-acción): idem
- línea 218 (acceptPayment): idem
- línea 245 (cancel): idem
- línea 288 (cancelPayment): idem

En todos estos casos, el handler hace primero `findById(rentId).orElseThrow(...)` y después invoca el método del service que SÍ aplica `@PreAuthorize`. La doble llamada es:
1. **Redundante**: el service ya sabe si existe.
2. **Insegura**: leakea existencia.
3. **Inconsistente**: si el rent NO existe, el findById tira 404 ANTES de que `@PreAuthorize` evalúe (porque ahí el `RentAccessHandler.canAccess` puede retornar `false` o tirar excepción según implementación).

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java`

Patrón ofensivo (todas las variantes):
```java
@GetMapping("/rents/{rentId}")
public ModelAndView manage(@PathVariable final Long rentId, ...) {
    final Rent rent = rentService.findById(rentId)
            .orElseThrow(() -> new ResourceNotFoundException("rent not found"));   // ← LEAK
    return buildManageModel(rent, authUser.getUser().getId());
}

@PostMapping("/rents/{rentId}/respond")
public ModelAndView respond(@PathVariable final Long rentId,
                            @RequestParam final boolean accepted, ...) {
    if (accepted) {
        rentService.approveRent(rentId);    // ← @PreAuthorize aquí. Si no es provider, tira AccessDeniedException
    } else {
        rentService.rejectRent(rentId);
    }

    final Rent rent = rentService.findById(rentId)
            .orElseThrow(() -> new ResourceNotFoundException("rent not found"));   // ← LEAK redundante
    // ...
}
```

`@PreAuthorize` del service (`RentServiceImpl:38, 66, 77, 88, 101, 116, 127`) tira `org.springframework.security.access.AccessDeniedException` cuando el handler retorna `false`. `GlobalExceptionHandler.handle500:66` la propaga: `if (ex instanceof AccessDeniedException) throw ex;` → Spring Security la mapea a `accessDeniedPage("/error/403")`. Por eso 403 funciona — pero solo cuando el rent existe. Cuando el rent NO existe, el `findById(rentId)` que está fuera del service emite 404 primero. **Asimetría = leak**.

## 3. OBJETIVOS DE INTERVENCIÓN

Hay dos caminos: (A) el rápido y (B) el canónico.

**Camino A — fix mínimo (4-6 cambios puntuales)**:
- Reemplazar el `findById().orElseThrow(ResourceNotFoundException)` por `findById().orElseThrow(ForbiddenException)`.
- O eliminar el findById redundante y dejar que el `@PreAuthorize` del service maneje todo.

**Camino B — refactor canónico PAW (resuelve A6 + M-PATTERN simultáneamente)**:
- Migrar `RentService` al patrón `findOwnedByX(rentId, userId)` que retorna `Rent` ya verificado (o `Optional.empty()` para ambos casos: no existe / no es del user).
- El controller usa el método nuevo y se ahorra el findById redundante.

Recomendación: **camino B** si plan_18_M-PATTERN se va a aplicar de todas formas. Camino A si se quiere fix puntual y dejar M-PATTERN para Sprint 3.

## 4. PASOS DE REFACTORIZACIÓN

### Camino A — fix puntual

#### Paso A.1 — Eliminar el findById redundante en handlers post-acción

Para cada handler que hace ACCIÓN + findById después (e.g., `respond`, `initiatePayment`, `acceptPayment`, `cancel`, `cancelPayment`):

ANTES (`respond`, líneas 133-170):
```java
@PostMapping("/rents/{rentId}/respond")
public ModelAndView respond(@PathVariable final Long rentId,
                            @RequestParam final boolean accepted,
                            final RedirectAttributes redirectAttrs,
                            @AuthenticationPrincipal final AuthUser authUser) {

    if (accepted) {
        rentService.approveRent(rentId);
    } else {
        rentService.rejectRent(rentId);
    }

    final Rent rent = rentService.findById(rentId)
            .orElseThrow(() -> new ResourceNotFoundException("rent not found"));
    // ...
}
```

DESPUÉS (si plan_5_C2 ya hizo `approveRent` retornar `Rent`):
```java
@PostMapping("/rents/{rentId}/respond")
public ModelAndView respond(@PathVariable final Long rentId,
                            @RequestParam final boolean accepted,
                            final RedirectAttributes redirectAttrs) {
    final Rent rent = accepted ? rentService.approveRent(rentId) : rentService.rejectRent(rentId);
    // No hay segundo findById — el service retornó el rent actualizado.
    // ...
}
```

Si plan_5_C2 NO está aplicado, dejar el findById pero NO emitir 404:
```java
final Rent rent = rentService.findById(rentId)
        .orElseThrow(() -> new ForbiddenException("rent not accessible"));
```

(`ForbiddenException` ya está mapeada a 403 por plan_3_C-NEW.)

#### Paso A.2 — Eliminar el findById en `manage` (GET inicial)

Para `manage` (línea 122-131), el `findById` es lo único que se hace antes de `buildManageModel`. Acá la opción es:

**Opción A.2.a** — usar `@PreAuthorize` también en el GET (vía service): wrap el manage en una llamada de service que verifique acceso.
**Opción A.2.b** — leverage el matcher de Spring Security en `WebAuthConfig:77-79`:
```java
.requestMatchers("/rents/{rentId}", "/rents/{rentId}/**")
    .access((supplier, ctx) -> new AuthorizationDecision(
        rentAccessHandler.canAccess(supplier.get(), ctx.getVariables().get("rentId"))))
```

Este matcher YA cubre el GET `/rents/{rentId}`. Si el `RentAccessHandler.canAccess` retorna `false` (no es participante o no existe), Spring Security emite 403 ANTES de invocar al controller. El controller NO necesita el findById defensivo.

DESPUÉS:
```java
@GetMapping("/rents/{rentId}")
public ModelAndView manage(@PathVariable final Long rentId,
                           @AuthenticationPrincipal final AuthUser authUser) {
    // Spring Security ya validó canAccess vía WebAuthConfig matcher.
    // Si llegamos acá, el viewer ES participante.
    final Rent rent = rentService.findById(rentId)
            .orElseThrow(() -> new ForbiddenException("rent not accessible"));
    return buildManageModel(rent, authUser.getUser().getId());
}
```

(El `findById` queda como defensa: si por alguna razón llega un rent inexistente que el matcher consideró "accesible", retorna 403 — no leakea 404.)

**Opción óptima**: revisar `RentAccessHandler.canAccess` — si retorna `false` para rents inexistentes, no hay forma de llegar al controller con un rent que no existe. El `findById` se vuelve `.get()`. Conservador: dejar el `.orElseThrow(ForbiddenException)` por defensa en profundidad.

### Camino B — Refactor canónico (resuelve también M-PATTERN)

Ver plan_18_M-PATTERN para la versión completa. Resumen:

#### Paso B.1 — Agregar `findOwnedByX` a `RentService`

```java
// service-contracts/.../RentService.java
public interface RentService {
    // ...
    Optional<Rent> findOwnedByProvider(Long rentId, Long providerId);
    Optional<Rent> findOwnedByRenter(Long rentId, Long renterId);
    Optional<Rent> findOwnedByParticipant(Long rentId, Long userId); // renter o provider
}
```

#### Paso B.2 — Implementar en `RentServiceImpl`

```java
// services/.../RentServiceImpl.java
@Override
@Transactional(readOnly = true)
public Optional<Rent> findOwnedByParticipant(final Long rentId, final Long userId) {
    return rentDao.findById(rentId)
        .filter(r -> isRenterOrProvider(r, userId));
}

private boolean isRenterOrProvider(final Rent r, final Long userId) {
    return userId.equals(r.getRenterId())
        || (r.getProduct() != null && userId.equals(r.getProduct().getProviderId()));
}
```

(Análogos para `findOwnedByProvider` / `findOwnedByRenter` filtrando por uno solo.)

#### Paso B.3 — Cambiar handlers para usar el nuevo patrón

```java
@GetMapping("/rents/{rentId}")
public ModelAndView manage(@PathVariable final Long rentId,
                           @AuthenticationPrincipal final AuthUser authUser) {
    final Rent rent = rentService.findOwnedByParticipant(rentId, authUser.getUser().getId())
        .orElseThrow(() -> new ForbiddenException("rent not accessible"));
    return buildManageModel(rent, authUser.getUser().getId());
}
```

Mismo patrón para todos los handlers. El `@PreAuthorize` de los métodos `approveRent`, etc. se vuelve redundante (puede dejarse como segunda capa o quitarse — recomendación: quitarse para simplificar, ya que `findOwnedByX` cubre la misma garantía).

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero ResourceNotFoundException con mensaje "rent not found" en RentRequestController
grep -n "ResourceNotFoundException.*rent" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java
# Esperado: 0 matches

# B. (Camino B) RentService expone findOwnedByX
grep -n "findOwnedByProvider\|findOwnedByRenter\|findOwnedByParticipant" service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java
# Esperado: 1+ match (camino B); 0 (camino A)

# C. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | User A logueado. `GET /rents/{idDeUserB}` | **404** | **403** |
| 2 | User A logueado. `GET /rents/9999999` (no existe) | 404 | **403** (mismo que el caso 1) |
| 3 | User A logueado. `GET /rents/{idPropio}` | 200 | 200 |
| 4 | Anónimo. `GET /rents/{cualquierId}` | redirige a /login | redirige a /login |
| 5 | User A. `POST /rents/{idDeUserB}/respond` | 403 (vía AccessDeniedException) | 403 (igual o vía ForbiddenException) |

**Punto crítico**: items 1 y 2 deben dar **el MISMO código** post-fix. Si dan distinto, el leak persiste.

### 5.3 Tests a agregar

Test sobre el handler:
```java
@Test
public void testManageWhenRentBelongsToOtherUserThenForbidden() throws Exception {
    mockMvc.perform(get("/rents/100").with(user("[OTHER_USER_EMAIL]")))
        .andExpect(status().isForbidden());
}

@Test
public void testManageWhenRentDoesNotExistThenForbidden() throws Exception {
    mockMvc.perform(get("/rents/999999").with(user("[USER_EMAIL]")))
        .andExpect(status().isForbidden());   // NO 404
}
```

(Requiere setup MockMvc + Spring Security testing — si no existe, agregar como tarea Sprint 2.)

## 6. RIESGOS Y EDGE CASES

- **WebAuthConfig matcher.** `WebAuthConfig:77-79` ya cubre `/rents/{rentId}/**` con `rentAccessHandler.canAccess`. Verificar el comportamiento de `canAccess` cuando el rent no existe — debería retornar `false` (no `true`, no `null`), generando 403. Si retorna `true` (asumiendo que el security matcher solo bloquea el access, no la existencia), el `findById` defensivo del controller se vuelve necesario.
- **`AccessDeniedException` vs `ForbiddenException`.** Spring Security tira `AccessDeniedException` cuando un `@PreAuthorize` retorna `false`. Esa excepción la atrapa Spring Security mismo y emite 403 (vía `accessDeniedPage("/error/403")`). Nuestro `ForbiddenException` (con plan_3_C-NEW) emite 403 vía el `GlobalExceptionHandler`. Ambos generan 403 — no hay conflicto.
- **404 legítimo.** Hay endpoints donde 404 ES la respuesta correcta (e.g., `GET /products/{id}` cuando el producto no existe — recurso público). NO eliminar `ResourceNotFoundException` de esos. Solo donde el recurso es privado y leakea ownership.
- **Coordinación con plan_3_C-NEW.** Si `ForbiddenException` no tiene `@ResponseStatus(403)` ni handler, este plan empeora la situación: en lugar de 404 leakeado, da 500. Aplicar C-NEW PRIMERO.
- **Coordinación con plan_5_C2.** Si C2 hace que `approveRent` retorne `Rent`, los handlers no necesitan el findById post-acción. Resolver A6 se vuelve trivial.
- **Coordinación con plan_18_M-PATTERN.** Camino B = M-PATTERN. Aplicar en el mismo PR.

## 7. DEFINICIÓN DE HECHO

- [ ] `GET /rents/{idAjeno}` y `GET /rents/{idInexistente}` devuelven el **mismo** código (403).
- [ ] No hay `findById(rentId).orElseThrow(ResourceNotFoundException)` en los handlers de `RentRequestController` para rents privados.
- [ ] (Camino B) `RentService` expone `findOwnedByParticipant` (o equivalente).
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: enumeración de IDs ya no distingue 404 vs 403.
