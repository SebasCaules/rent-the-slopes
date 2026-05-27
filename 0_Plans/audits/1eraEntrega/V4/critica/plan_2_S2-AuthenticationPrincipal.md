# [S2] Reemplazar `@AuthenticationPrincipal AuthUser` por `@ModelAttribute("loggedUser")` × 10 — CRÍTICA

> Auditor: General Audit V4. Severidad: **CRÍTICA**. Tiempo estimado: 1-2 h.
> Dependencias: se hace en el mismo PR que [`plan_1_S1`](plan_1_S1-PreAuthorize-RentService.md) (ambos tocan las mismas firmas).

---

## 1. ANÁLISIS DE FALLA

`RentRequestController` (8 métodos) y `DashboardController` (2 métodos) usan `@AuthenticationPrincipal final AuthUser authUser` y luego `authUser.getUser().getId()` para obtener el `userId`. Esto:

1. **Acopla el controller a `AuthUser`**, que es detalle de implementación de `webapp.auth`.
2. **Bypassa `CurrentUserAdvice`**, que es la fuente única de verdad del usuario logueado (resuelto vía `UserService.findByEmail`).
3. **2 hops** (`authUser.getUser().getId()`) vs **1 hop** (`loggedUser.getId()`).
4. Convención inconsistente con los otros 23 controllers del proyecto que sí usan `@ModelAttribute("loggedUser")`.

`docs/security.md` es explícito: *"Controllers MUST NOT depend on `AuthUser` directly. They receive the domain `User` via `@ModelAttribute("loggedUser")`."* + *"Do NOT use `@AuthenticationPrincipal`."*

## 2. CONTEXTO DEL CÓDIGO ACTUAL

[`RentRequestController.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java) — 8 firmas (líneas 65, 87, 102, 122, 138, 156, 169, 176):

```java
public ModelAndView manage(@PathVariable("rentId") final Long rentId,
                           @RequestParam(required = false) final String reviewSent,
                           @AuthenticationPrincipal final AuthUser authUser) {
    final Long userId = authUser.getUser().getId();
    // ...
}
```

[`DashboardController.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java) — 2 firmas (líneas 41, 53):

```java
public ModelAndView myRents(@AuthenticationPrincipal final AuthUser authUser,
                            @RequestParam(...) final String filterParam,
                            @RequestParam(...) final int pageNumber) {
    return buildView(..., authUser.getUserId(), ...);
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

1. Cambiar 10 firmas en 2 controllers para usar `@ModelAttribute("loggedUser") final User loggedUser`.
2. Cambiar las llamadas `authUser.getUser().getId()` → `loggedUser.getId()`.
3. Eliminar imports de `@AuthenticationPrincipal` y `AuthUser` donde quedaron huérfanos.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Refactorizar `RentRequestController.java`

Para cada uno de los 8 métodos:

ANTES:
```java
@RequestMapping(value = "/rents/{rentId}", method = RequestMethod.GET)
public ModelAndView manage(@PathVariable("rentId") final Long rentId,
                           @RequestParam(required = false) final String reviewSent,
                           @AuthenticationPrincipal final AuthUser authUser) {
    final Long userId = authUser.getUser().getId();
    // ...
}
```

DESPUÉS:
```java
@RequestMapping(value = "/rents/{rentId}", method = RequestMethod.GET)
public ModelAndView manage(@PathVariable("rentId") final Long rentId,
                           @RequestParam(required = false) final String reviewSent,
                           @ModelAttribute("loggedUser") final User loggedUser) {
    final Long userId = loggedUser.getId();
    // ...
}
```

Cambios necesarios:
- Imports: agregar `ar.edu.itba.paw.models.User` y `org.springframework.web.bind.annotation.ModelAttribute`. Eliminar `org.springframework.security.core.annotation.AuthenticationPrincipal` y `ar.edu.itba.paw.webapp.auth.AuthUser`.

### Paso 4.2 — Refactorizar `DashboardController.java` igual

### Paso 4.3 — Confirmar que `CurrentUserAdvice` cubre los endpoints

`@ControllerAdvice(basePackages = "ar.edu.itba.paw.webapp.controller")` ya cubre ambos controllers. No requiere cambios.

### Paso 4.4 — Sincronizar con fix S1

Si se aplica el fix S1 (quitar `@PreAuthorize` y pasar `userId` a `acceptRent/etc`), entonces:
```java
public ModelAndView accept(@PathVariable("rentId") final Long rentId,
                           @ModelAttribute("loggedUser") final User loggedUser) {
    final Rent rent = rentService.acceptRent(rentId, loggedUser.getId());
    return new ModelAndView("redirect:/rents/" + rentId);
}
```

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# 0 ocurrencias de @AuthenticationPrincipal en controllers
grep -rn "@AuthenticationPrincipal" webapp/src/main/java/.../controller
# (esperado: vacío)

# 0 imports de AuthUser en controllers
grep -rn "import.*AuthUser" webapp/src/main/java/.../controller
# (esperado: vacío)

# loggedUser usado en los 10 endpoints refactorizados
grep -rn "@ModelAttribute.*loggedUser" webapp/src/main/java/.../controller/RentRequestController.java webapp/src/main/java/.../controller/DashboardController.java
# (esperado: 10 líneas)

mvn clean compile
mvn test -pl webapp
```

### 5.2 Pruebas manuales

| # | Acción | Resultado esperado |
|---|--------|--------------------|
| 1 | Loguearse y entrar a `/rents/{id}` propio | 200 OK, view normal |
| 2 | Loguearse y entrar a `/rents/{id}` ajeno | 403 Forbidden (cubierto por findOwnedByX del S1) |
| 3 | Loguearse y abrir `/dashboard/my-rents` | 200 OK, lista filtrada por loggedUser.id |
| 4 | Anonymous → `/rents/123` | 302 redirect a /login (cubierto por WebAuthConfig) |

## 6. RIESGOS Y EDGE CASES

- **Tests de controller que hoy mockean `AuthUser`** rompen. Reescribir setup para inyectar `User` vía `mav.addObject("loggedUser", user)` o usar `MockMvc` con `@WithMockUser`.
- **`AuthUser` queda con menos consumers** después de este fix. Verificar si sigue siendo necesario (sí, lo usa Spring Security internamente vía `UserDetailsService`).
- **`@ModelAttribute("loggedUser")`** puede ser `null` para usuarios anónimos. Verificar que las rutas refactorizadas estén protegidas por `WebAuthConfig` (lo están — todas requieren `ROLE_USER` o `ROLE_ADMIN`).

## 7. DEFINICIÓN DE HECHO

- [ ] 0 ocurrencias de `@AuthenticationPrincipal` en `webapp/src/main/java/.../controller/`.
- [ ] 10 endpoints usan `@ModelAttribute("loggedUser") final User loggedUser`.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test -pl webapp` pasa.
- [ ] Smoke test manual: pruebas 1-4 pasan.
- [ ] PR combinado con S1.
