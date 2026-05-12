## Spring Security & Ownership

Spring Security secures the web layer using the ACL pattern (Roles, Resources, Permissions). Configuration lives in `webapp/src/main/java/.../config/WebAuthConfig.java`. The team uses the modern `SecurityFilterChain` API, **not** the deprecated `WebSecurityConfigurerAdapter`.

### web.xml integration

Two pieces are required:

```xml
<!-- 1. Register WebAuthConfig alongside WebConfig -->
<context-param>
    <param-name>contextConfigLocation</param-name>
    <param-value>
        ar.edu.itba.paw.webapp.config.WebConfig,
        ar.edu.itba.paw.webapp.config.WebAuthConfig,
    </param-value>
</context-param>

<!-- 2. DelegatingFilterProxy intercepts all requests -->
<filter>
    <filter-name>springSecurityFilterChain</filter-name>
    <filter-class>org.springframework.web.filter.DelegatingFilterProxy</filter-class>
</filter>
<filter-mapping>
    <filter-name>springSecurityFilterChain</filter-name>
    <url-pattern>/*</url-pattern>
</filter-mapping>
```

### WebAuthConfig — pattern

- Use `@EnableWebSecurity` + `@Bean SecurityFilterChain filterChain(HttpSecurity http)`.
- Inject `UserDetailsService` (the standard Spring interface) by type — Spring resolves it to the project's implementation in `webapp.auth`.
- **The order of `requestMatchers` matters — first match wins.** All public matchers must be declared **before** `anyRequest().hasRole("USER")` (or the equivalent default rule). Putting a permissive rule like `/**.permitAll()` before a restrictive one is a security bug.
- `accessDeniedPage("/error/403")` routes 403s to `ErrorController.forbidden()`.
- `formLogin` configures `usernameParameter("email")` and `passwordParameter("password")`; the login form posts to `/login`.
- Static assets (`/css/**`, `/js/**`, `/assets/**`, `/images/**`, `/favicon.ico`, `/error/**`, `/.well-known/**`) are `permitAll()`.

### Role naming

- Role names **must** be prefixed with `ROLE_` in `GrantedAuthority` (e.g., `new SimpleGrantedAuthority("ROLE_USER")`).
- `hasRole("USER")` automatically expects `ROLE_USER` — Spring strips the prefix when evaluating.
- A user can have multiple roles (it's a `Collection<GrantedAuthority>`).

### `UserDetailsService` + `AuthUser` (project pattern)

Located in `ar.edu.itba.paw.webapp.auth`. Implements the standard `org.springframework.security.core.userdetails.UserDetailsService`. Wraps the domain `User` in `AuthUser` (extends Spring's `User` `UserDetails`) so the domain object is recoverable when needed.

Rules:
- Annotate `loadUserByUsername` with `@Transactional(readOnly = true)` — login should not open a write transaction.
- If `user.getPassword() == null/empty`, throw `UsernameNotFoundException` (rejects guest-stub accounts that haven't completed registration).
- **Controllers MUST NOT depend on `AuthUser` directly.** They receive the domain `User` via `@ModelAttribute("loggedUser")` (see below). `AuthUser` is an implementation detail of the `auth` package.

### Accessing the logged-in user from controllers

**Convention: use `@ModelAttribute("loggedUser") final User loggedUser`.** Do NOT use `@AuthenticationPrincipal`, do NOT call `SecurityContextHolder` from controllers, do NOT call it from services.

The user is resolved exactly once by `CurrentUserAdvice`:

```java
@ControllerAdvice(basePackages = "ar.edu.itba.paw.webapp.controller")
public class CurrentUserAdvice {
    private final UserService userService;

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

This makes `loggedUser` available:
- As a method parameter in any controller (`@ModelAttribute("loggedUser") final User loggedUser`).
- As `${loggedUser}` in any JSP.

`basePackages` scopes the advice to controller-handled requests so it does not run in test or service contexts.

**Why this and not `@AuthenticationPrincipal AuthUser`?** Decoupling: controllers see only the domain `User`. If the auth strategy changes, only `CurrentUserAdvice` needs to change.

### `SecurityContextHolder` — strict placement rule

| Layer | Allowed? |
|---|---|
| Controllers | NO — receive the user as `@ModelAttribute` parameter |
| Services | NO — receive `userId` / `User` as method parameter |
| `webapp.auth` package | YES (e.g., the success handler, custom filters) |
| `@ControllerAdvice` (`CurrentUserAdvice`) | YES — single source of truth |

The cátedra penalizes `SecurityContextHolder` usage in services or sprinkled across controllers as inconsistency / layer violation.

### Ownership — service-level pattern

Verifying the role is **not enough**. If a user can access a resource that belongs to another user, that's a security bug even if the role is correct. Ownership checks live in **services**, not controllers.

**Pattern: a `findOwnedByX(resourceId, userId)` method in the service that throws `ResourceNotFoundException` or `ForbiddenException`.**

```java
// In RentServiceImpl
@Override
@Transactional(readOnly = true)
public Rent findOwnedByProvider(final Long rentId, final Long providerId) {
    final Rent rent = rentDao.findById(rentId)
            .orElseThrow(() -> new ResourceNotFoundException("Rent not found: " + rentId));
    final Product product = productService.findById(rent.getProductId())
            .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    if (!product.getProviderId().equals(providerId)) {
        throw new ForbiddenException("User " + providerId + " is not owner of rent " + rentId);
    }
    return rent;
}

// In the controller — one line, no logic
final Rent rent = rentService.findOwnedByProvider(rentId, loggedUser.getId());
```

The controller never branches on ownership. The service throws; the `GlobalExceptionHandler` maps it to 403 / 404.

#### Why services own this check

- The same rule may apply from multiple controllers (or from API endpoints later).
- It uses transactional state — better resolved inside one read-only transaction than across multiple controller calls.
- Keeps controllers thin and the policy in one place.

### Exception convention for ownership

| Exception | Where it lives | HTTP mapping |
|---|---|---|
| `ResourceNotFoundException` | `service-contracts` → `ar.edu.itba.paw.services.exceptions` | 404 |
| `ForbiddenException` | `service-contracts` → `ar.edu.itba.paw.services.exceptions` | 403 |

Both are plain `RuntimeException`s (no `@ResponseStatus` on the exception class — the mapping lives in `GlobalExceptionHandler`). Living in `service-contracts` lets services, DAOs and controllers reference them without violating the dependency direction.

**404 vs 403 disclosure rule:** when a user tries to access another user's resource, return **403** (do **not** leak whether the resource exists by returning 404 in some cases and 403 in others). The cátedra has flagged the inconsistency.

### `<sec:authorize>` in JSPs (vs `c:if + role string`)

```jsp
<%-- WRONG — magic string + duplicates the ACL --%>
<c:if test="${loggedUser.role == 'ADMIN'}">
    <a href="/admin">Panel</a>
</c:if>

<%-- RIGHT — uses the same WebAuthConfig rules --%>
<sec:authorize access="hasRole('ADMIN')">
    <a href="<c:url value='/admin'/>">Panel</a>
</sec:authorize>

<%-- Or by URL — respects the antMatchers / requestMatchers exactly --%>
<sec:authorize url="/admin">
    <a href="<c:url value='/admin'/>">Panel</a>
</sec:authorize>
```

### ACL — single source of truth

All access rules live in **one** place: `WebAuthConfig.filterChain(...)`.

- Do **NOT** mix `requestMatchers` in `WebAuthConfig` with `@PreAuthorize` annotations on controllers/services. Pick one.
- The team standardizes on the matchers in `WebAuthConfig` — only enable `@EnableGlobalMethodSecurity(prePostEnabled = true)` if there is a justified reason to use `@PreAuthorize`, and document why.
- **Do not** put `@PreAuthorize` in services. Authorization belongs at the web boundary.

### `POST /logout` — handled by Spring Security

**Do not** define a controller method for `POST /logout`. Spring Security wires it via `.logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/login"))`. Defining your own endpoint is a cátedra-graded error.

### `accountNonLocked` — use it for soft account lock

If the project ever needs to disable / lock users, use the `UserDetails` flags (`accountNonLocked`, `enabled`, `accountNonExpired`, `credentialsNonExpired`) rather than checking a column manually in every controller. Spring Security blocks login automatically when those flags are false.

### Anti-patterns flagged by the cátedra

- Manual ownership checks in controllers (`if (loggedUser.getId() != resource.getOwnerId())`).
- `if (loggedUser != null)` everywhere instead of letting the matchers in `WebAuthConfig` enforce authentication.
- Mixed `@PreAuthorize` + `requestMatchers` — pick one.
- Custom `POST /logout` endpoint.
- `SecurityContextHolder` in service or sprinkled across controllers.
- Returning 404 for forbidden resources (and 403 for not-found ones).
- `WebSecurity` bean annotated as `@Service` instead of `@Component` (wrong stereotype).