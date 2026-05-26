# [A6] 10 handlers con `@AuthenticationPrincipal AuthUser` — ALTA

> Severidad: **ALTA**. Tiempo: 30-60 min.

## Problema

`RentRequestController` (8 handlers, líneas 65,87,102,122,138,156,169,176) y `DashboardController` (2 handlers, líneas 41,53) consumen `@AuthenticationPrincipal final AuthUser authUser`. La convención del proyecto, documentada explícitamente en `docs/security.md` §"Accessing the logged-in user from controllers", es usar `@ModelAttribute("loggedUser") final User loggedUser`.

V1 marcó 10 controllers con este patrón. Quedan 2 archivos sin migrar (10 handlers).

## Fix

Cada handler:

ANTES:
```java
@PostMapping(...)
public ModelAndView foo(@PathVariable("id") final Long id,
                        @AuthenticationPrincipal final AuthUser authUser) {
    final Long userId = authUser.getUser().getId();
    // ...
}
```

DESPUÉS:
```java
@PostMapping(...)
public ModelAndView foo(@PathVariable("id") final Long id,
                        @ModelAttribute("loggedUser") final User loggedUser) {
    final Long userId = loggedUser.getId();
    // ...
}
```

Quitar imports de `AuthUser` y `@AuthenticationPrincipal` cuando no queden usos.

## Archivos afectados

- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:65,87,102,122,138,156,169,176`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java:41,53`

## Verificación

```bash
grep -rn "@AuthenticationPrincipal" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/
# (esperado: 0 matches después del fix)
```

## Justificación

- `docs/security.md` §"Accessing the logged-in user from controllers" — convención explícita
- `wiki/concepts/spring-security.md` — patrón `@ModelAttribute("loggedUser")`
- `docs/anti-patterns.md` — uso inconsistente del logged-user es marcado por el corrector
