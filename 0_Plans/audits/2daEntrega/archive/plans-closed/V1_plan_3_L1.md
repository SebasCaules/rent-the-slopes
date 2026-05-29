# [L1] Migrar 10 usos de `@AuthenticationPrincipal AuthUser` a `@ModelAttribute("loggedUser") User` — ALTA

> Auditor: General Audit V1. Severidad: **ALTA**. Tiempo estimado: 1-2 h (refactor mecánico).
> Tipo: PATRÓN cross-feature (2 archivos, 10 puntos).

---

## 1. ANÁLISIS DE FALLA

El equipo fijó en `docs/security.md` el patrón canónico:
> *"Convention: use `@ModelAttribute("loggedUser") final User loggedUser`. Do NOT use `@AuthenticationPrincipal`, do NOT call `SecurityContextHolder` from controllers, do NOT call it from services."*

Y además:
> *"Controllers MUST NOT depend on `AuthUser` directly. They receive the domain `User` exposed via `@ModelAttribute("loggedUser")`."*

`AuthUser` es un detalle de implementación del paquete `webapp.auth` — un wrapper de Spring Security `User`. La convención es desacoplar controllers de ese wrapper. La razón documentada: *"Decoupling: controllers see only the domain `User`. If the auth strategy changes, only `CurrentUserAdvice` needs to change."*

**Estado actual:** `RentRequestController` y `DashboardController` violan el patrón sistemáticamente. El resto del proyecto cumple. Inconsistencia + acoplamiento forzado a `webapp.auth` desde fuera de su capa.

Validado con `grep -rn "@AuthenticationPrincipal" webapp/src/main/java/` → 10 hits, todos en esos dos archivos.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

### `RentRequestController.java` (8 puntos)

Patrón repetido (ejemplo línea 65):
```java
@RequestMapping("/products/{id}/rent")
public ModelAndView showRentForm(
        @PathVariable("id") final Long productId,
        @AuthenticationPrincipal final AuthUser authUser) {
    final User user = authUser.getUser();
    // ... lógica que usa `user.getId()`, `user.getEmail()`, etc.
}
```

Idéntico en líneas 87, 102, 122, 138, 156, 169, 176.

### `DashboardController.java` (2 puntos)

```java
@RequestMapping("/dashboard/my-rents")
public ModelAndView myRents(
        @AuthenticationPrincipal final AuthUser authUser, ...) {
    final User user = authUser.getUser();
    // ...
}
```

Líneas 41, 53.

### Lo que YA hace el resto del proyecto (referencia correcta)

`MyListingsController`, `ProfileController`, `FavoritesController`, `EditProductController`, `PublishProductController`, `ReportController`, `AdminController`, etc. usan:

```java
@RequestMapping("/...")
public ModelAndView ...(@ModelAttribute("loggedUser") final User loggedUser, ...) {
    // loggedUser ya es User, no AuthUser
}
```

`CurrentUserAdvice` (en `webapp.controller` o `webapp.auth`, verificar) hace el bridge UNA vez:
```java
@ControllerAdvice(basePackages = "ar.edu.itba.paw.webapp.controller")
public class CurrentUserAdvice {
    @ModelAttribute("loggedUser")
    public User loggedUser() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return null;
        }
        return userService.findByEmail(auth.getName()).orElse(null);
    }
}
```

## 3. OBJETIVOS

1. Reemplazar todos los `@AuthenticationPrincipal final AuthUser authUser` por `@ModelAttribute("loggedUser") final User loggedUser`.
2. Eliminar el `import AuthUser` de los dos controllers.
3. Reemplazar `authUser.getUser().getId()` por `loggedUser.getId()` (idem `getEmail`, `getPreferredLanguage`, etc.).
4. Manejar `loggedUser == null` para endpoints que pueden ser hit por anónimos (si los hay en estos 10 puntos — verificar cada uno).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — `RentRequestController.java`

Por cada uno de los 8 métodos:

ANTES:
```java
@RequestMapping("/products/{id}/rent")
public ModelAndView showRentForm(
        @PathVariable("id") final Long productId,
        @AuthenticationPrincipal final AuthUser authUser) {
    final User user = authUser.getUser();
    // ... user.getId()
}
```

DESPUÉS:
```java
@RequestMapping("/products/{id}/rent")
public ModelAndView showRentForm(
        @PathVariable("id") final Long productId,
        @ModelAttribute("loggedUser") final User loggedUser) {
    if (loggedUser == null) {
        throw new ResourceNotFoundException("Not authenticated");
        // O alternativamente: el matcher en WebAuthConfig ya garantiza authenticated,
        // por lo que loggedUser nunca será null para este endpoint.
    }
    // ... loggedUser.getId()
}
```

(Si el endpoint requiere auth — verificar en WebAuthConfig que `/products/*/rent` esté detrás de `authenticated()`. Si lo está, `loggedUser` no puede ser null y no hace falta el if.)

Aplicar a los 8 endpoints. Eliminar `import ar.edu.itba.paw.webapp.auth.AuthUser` del top del archivo.

### Paso 4.2 — `DashboardController.java`

Idéntico para los 2 endpoints (líneas 41, 53). Eliminar `import AuthUser`.

### Paso 4.3 — `computeReviewableRentIds` en DashboardController (también L7)

Aprovechar para refactorizar la lógica de `filter + collect + set-diff` al service (`docs/domain-and-layering.md`: business logic en service). No es parte de L1 estrictamente pero conviene.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos
```bash
# 1. No más @AuthenticationPrincipal
grep -rn "@AuthenticationPrincipal" webapp/src/main/java/
# Debería estar vacío.

# 2. No más import de AuthUser fuera de webapp.auth
grep -rn "import ar.edu.itba.paw.webapp.auth.AuthUser" webapp/src/main/java/ | grep -v webapp/auth
# Debería estar vacío.

# 3. Build
mvn clean compile

# 4. Tests
mvn test
```

### 5.2 Pruebas manuales
| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | GET `/products/5/rent` logueado | OK | OK |
| 2 | POST `/products/5/rent` con form válido | OK | OK |
| 3 | GET `/dashboard/my-rents` | OK | OK |
| 4 | GET `/dashboard/my-products-rents` | OK | OK |
| 5 | POST `/rents/10/respond?accepted=true` | OK | OK |
| 6 | POST `/rents/10/cancel` | OK | OK |
| 7 | Acceso anónimo a `/products/5/rent` | Redirect a login | Redirect a login (mismo comportamiento, `WebAuthConfig` matcher) |

### 5.3 Tests a agregar
Los tests existentes de `RentRequestController` y `DashboardController` deben actualizar mocks de `@AuthenticationPrincipal AuthUser` a `@ModelAttribute("loggedUser") User`. Si hay tests de MockMvc, cambiar `.with(user(...))` por `.flashAttr("loggedUser", testUser)` o similar.

## 6. RIESGOS

- **`@ModelAttribute` resuelve `null`** si el usuario no está autenticado y el endpoint no está protegido por matcher. Para los 10 endpoints de este patch, verificar que `WebAuthConfig` los tenga detrás de `authenticated()`. Si no, agregar matcher antes de mergear.
- **Cambio en la firma del método** puede romper tests de MockMvc — actualizarlos.
- **CurrentUserAdvice** llama `userService.findByEmail` por cada request — confirmar que no se vuelve hot path después de este cambio (no debería, era igual antes).

## 7. DEFINICIÓN DE HECHO

- [ ] `grep -rn "@AuthenticationPrincipal" webapp/src/main/java/` → vacío
- [ ] `grep -rn "import ar.edu.itba.paw.webapp.auth.AuthUser" webapp/src/main/java/ | grep -v webapp/auth` → vacío
- [ ] `mvn clean compile` pasa
- [ ] `mvn test` pasa
- [ ] Tests manuales (5.2) pasan en browser
- [ ] El path L7 (`computeReviewableRentIds` al service) idealmente se cierra en el mismo PR (bonus)
