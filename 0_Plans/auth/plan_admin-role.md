# Plan — Implementación del rol ADMIN

> **Tipo:** Feature (security / authorization)
> **Carpeta:** `0_Plans/auth/`
> **Fecha:** 2026-05-04
> **Autor:** SEBAS

---

## 0. Contexto y motivación

### Estado actual del código (verificado)

- `webapp/.../auth/UserDetailsService.java:42-45` hardcodea **una sola authority**:
  ```java
  return new AuthUser(user, Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));
  ```
- `webapp/.../config/WebAuthConfig.java:82` cierra la cadena con `.anyRequest().hasRole("USER")`. **No hay matchers de ADMIN ni endpoints `/admin/*`.**
- `models/.../User.java` tiene 17 campos pero **ningún campo de rol**. La tabla `users` (V1) tampoco.
- `spring-security-taglibs` **ya está declarado** en `pom.xml:184` y en `webapp/pom.xml:105` — disponible sin cambios de dependencias.
- `WebAuthConfig` ya tiene `@EnableMethodSecurity`, así que `@PreAuthorize` funciona out-of-the-box.

### Lo que dice la wiki PAW_Obsidian (revisión exhaustiva)

| Fuente | Línea | Mención |
|---|---|---|
| `wiki/concepts/spring-security.md:161` | — | *"En este proyecto, todos los usuarios autenticados son `ROLE_USER` (no hay admin **todavía**)."* — reconocimiento explícito del gap. |
| `wiki/concepts/spring-security.md:158-160` | — | Reglas canónicas: prefijo `ROLE_` obligatorio, `hasRole("USER")` chequea `ROLE_USER`, **authorities es `Collection` → un usuario puede tener múltiples roles**. |
| `wiki/sources/clase-5-spring-security-logging.md:90` | — | Ejemplo canónico de cátedra: `.antMatchers("/admin/**").hasRole("ADMIN")`. |
| `wiki/sources/clase-5-spring-security-logging.md:135-145` | — | Ejemplo canónico: `PawUserDetailsService` que devuelve `ROLE_USER` **y** `ROLE_ADMIN` y nota *"En prod las autoridades se generan dinámicamente desde la DB"*. |
| `wiki/concepts/jsp-views.md:69-81` | — | Patrón correcto en JSP: **NO** `<c:if test="${loggedUser.role=='ADMIN'}">`, **SÍ** `<sec:authorize access="hasRole('ADMIN')">` o `<sec:authorize url="/admin">`. |
| `wiki/analyses/errores-comunes-tp1.md:259-269` | — | Mismo patrón JSP, error grave si se usa magic strings. |
| `wiki/sources/devolucion-tp1-referencia-15-grupos.md:445` | Grupo 13 | Castigo explícito: *"hardcodean reglas de acceso en base a magic strings de role, en lugar de usar la taglib de spring security"*. |
| `wiki/sources/devolucion-tp1-referencia-15-grupos.md:534` | Patrón #2 | *"Validación de ownership / acceso manual en controllers (incluye `validateAdmin()`) — debe ser declarativo en Spring Security"*. |
| `wiki/sources/devolucion-tp1-referencia-15-grupos.md:578-579` | Patrón #16 | "Magic strings para roles en lugar de spring-security-taglibs" — error recurrente penalizado. |

**Conclusión de la auditoría del wiki:** la cátedra exige que (a) los roles se modelen como **set/colección** (no campo único), (b) las authorities se carguen **dinámicamente desde la BD** en `UserDetailsService`, (c) el control de acceso sea **declarativo** vía `WebAuthConfig` + `<sec:authorize>` y nunca con `c:if` sobre un campo `role`, y (d) el ACL viva en **un solo lugar** (preferentemente `WebAuthConfig`, complementado con `@PreAuthorize` solo si aporta).

### Motivación

La cátedra exige el rol ADMIN. El proyecto sólo tiene ROLE_USER hardcodeado. Sin ADMIN no hay forma legítima de moderar el marketplace (suspender publicaciones abusivas, dar de baja usuarios, etc.) ni de demostrar el patrón ACL completo que la cátedra evalúa.

---

## 1. Decisiones de diseño

### 1.1 Modelo de roles: tabla many-to-many (no columna en `users`)

**Elección:** tabla `user_roles(user_id, role)` con PK compuesta. Un usuario puede tener N roles simultáneamente.

**Por qué no una columna `role` en `users`:**
- La wiki dice literalmente "authorities es `Collection` — un usuario puede tener múltiples roles" (`spring-security.md:160`).
- Spring Security ya espera `Collection<GrantedAuthority>`. Convertir un único string a `Collection` funciona pero modela mal el dominio.
- Un ADMIN tiene que poder usar la app como cualquier USER (publicar, alquilar). Si fuera columna única, habría que decidir entre `ROLE_USER` o `ROLE_ADMIN` y duplicar matchers (`hasAnyRole("USER","ADMIN")` en cada lugar). Con tabla many-to-many, el ADMIN simplemente tiene **ambos** roles.
- Es trivial extender a futuros roles (ROLE_MODERATOR, ROLE_SUPPORT) sin migración del modelo.

### 1.2 Convención: todo usuario tiene `ROLE_USER`

Cada `createUser` asigna `ROLE_USER` automáticamente en la misma transacción. `ROLE_ADMIN` es opt-in, sólo asignable explícitamente por otro admin (o por el bootstrap inicial).

### 1.3 Bootstrap del primer admin

No hay UI para "self-promote". El primer admin se crea por **property externa** (`admin.bootstrap.email`) que se chequea en startup: si existe un user con ese email y no tiene `ROLE_ADMIN`, se le asigna. Esto evita hardcodear emails en migraciones SQL y mantiene la convención del proyecto (credenciales/config sensibles en `application.properties`).

Backfill: la migración `V18` asigna `ROLE_USER` a **todos** los usuarios ya existentes en la BD (sino se quedan sin authorities y no podrían loguearse).

### 1.4 Alcance funcional del rol ADMIN (mínimo viable, justificable ante el corrector)

Tres operaciones admin-only que ejercitan el patrón ACL completo:

1. **Listar usuarios** (`GET /admin/users`) — paginado, busca por email/nombre. Demuestra una vista admin-only.
2. **Promover/degradar usuarios** (`POST /admin/users/{id}/promote`, `POST /admin/users/{id}/demote`) — toggle de `ROLE_ADMIN`. Demuestra mutación admin-only.
3. **Forzar baja de producto** (`POST /admin/products/{id}/delete`) — fuerza `ProductStatus.DELETED` saltándose la validación de ownership (que normalmente exige que el provider sea quien borra). Demuestra que un ADMIN puede hacer cosas que un USER común no.

No incluyo dashboard de métricas, edición de reviews, ni baneo de usuarios para mantener el scope acotado al sprint.

### 1.5 Single Source of Truth del ACL

Todo el ACL vive en `WebAuthConfig.filterChain` (`requestMatchers("/admin/**").hasRole("ADMIN")`). **No** se usa `@PreAuthorize` en controllers admin para evitar la duplicación que la cátedra penaliza (`devolucion-tp1.md:72`, "checks de acceso duplicados"). En vistas se usa `<sec:authorize url="/admin">` o `<sec:authorize access="hasRole('ADMIN')">` exclusivamente — nunca `c:if` sobre `loggedUser`.

### 1.6 Layering: `UserRoleService` aparte de `UserService`

Sigue la regla de `docs/domain-and-layering.md`: cada DAO es propiedad de su service. `UserService` no puede inyectar `UserRoleDao` directamente; en su lugar inyecta `UserRoleService`.

`UserDetailsService` (que vive en `webapp.auth`) puede inyectar `UserRoleService` directamente para construir las authorities en el login.

---

## 2. Fase 1 — Schema y migración

### 2.1 Migración nueva: `V18__add_user_roles.sql`

```sql
CREATE TABLE IF NOT EXISTS user_roles (
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role    VARCHAR(32) NOT NULL,
    PRIMARY KEY (user_id, role),
    CONSTRAINT chk_user_roles_role CHECK (role IN ('ROLE_USER', 'ROLE_ADMIN'))
);

CREATE INDEX IF NOT EXISTS idx_user_roles_user ON user_roles(user_id);

-- Backfill: todo usuario existente recibe ROLE_USER (sin esto no podrían loguearse).
INSERT INTO user_roles (user_id, role)
SELECT id, 'ROLE_USER' FROM users
ON CONFLICT (user_id, role) DO NOTHING;
```

> Nota: `ON CONFLICT` es PostgreSQL-only. La migración solo corre en producción/Flyway. El test schema (HSQLDB) usa otro mecanismo — ver 2.2.

### 2.2 Test schema: `persistence/src/test/resources/schema.sql`

Agregar al final:

```sql
CREATE TABLE IF NOT EXISTS user_roles (
    user_id INTEGER NOT NULL,
    role    VARCHAR(32) NOT NULL,
    PRIMARY KEY (user_id, role),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
```

(Sin `CHECK` constraint en HSQLDB — la validación de valores permitidos se hace en el enum a nivel Java; en producción está la `CHECK`.)

### 2.3 Populator: `persistence/src/test/resources/populator.sql`

Agregar al final (respetando los IDs ya definidos):

```sql
-- Default ROLE_USER for all existing test users (mirror del backfill de prod).
INSERT INTO user_roles (user_id, role) VALUES
    (1, 'ROLE_USER'),
    (2, 'ROLE_USER'),
    (3, 'ROLE_USER'),
    (4, 'ROLE_USER'),
    (5, 'ROLE_USER'),
    (6, 'ROLE_USER'),
    (7, 'ROLE_USER'),
    (8, 'ROLE_USER'),
    (9, 'ROLE_USER'),
    (10, 'ROLE_USER'),
    (11, 'ROLE_USER');

-- Un admin de fixture (PROVIDER_1 también es admin) para tests de UserDetailsService y AdminController.
INSERT INTO user_roles (user_id, role) VALUES (1, 'ROLE_ADMIN');
```

---

## 3. Fase 2 — Modelo y enum

### 3.1 Enum `UserRole` en `models/.../enums/UserRole.java`

```java
package ar.edu.itba.paw.models.enums;

public enum UserRole implements HasDisplayName {
    USER,
    ADMIN;

    /** Nombre completo con prefijo, tal como Spring Security lo espera. */
    public String getAuthority() {
        return "ROLE_" + name();
    }

    /** Reverso de getAuthority: parsea "ROLE_USER" → USER. Usado por el RowMapper. */
    public static UserRole fromAuthority(final String authority) {
        if (authority == null || !authority.startsWith("ROLE_")) {
            throw new IllegalArgumentException("Invalid role string: " + authority);
        }
        return UserRole.valueOf(authority.substring("ROLE_".length()));
    }

    @Override
    public String getDisplayName() {
        return switch (this) {
            case USER -> "Usuario";
            case ADMIN -> "Administrador";
        };
    }
}
```

> Persistimos el string completo (`ROLE_USER`/`ROLE_ADMIN`) en BD — coincide exactamente con lo que `SimpleGrantedAuthority` necesita y evita transformaciones en el DAO.

### 3.2 `User` model: **NO se modifica**

Decisión: no agregamos `Set<UserRole>` al `User`. Los roles se consultan vía `UserRoleService`. Razones:
- Evita un JOIN obligatorio en cada `findByEmail`/`findById` (que ya está en hot path del login).
- Mantiene `User` desacoplado de la decisión "¿cargo eager?". Quien necesita roles los pide explícitamente.
- Consistente con cómo se manejan otras relaciones (ej. favorites).

---

## 4. Fase 3 — Persistence layer

### 4.1 `persistence-contracts/.../UserRoleDao.java`

```java
public interface UserRoleDao {
    /** Devuelve los roles del usuario. Nunca null; lista vacía si no tiene ninguno. */
    Set<UserRole> findRolesByUserId(long userId);

    /** Devuelve los ids de todos los usuarios que tienen el rol indicado. */
    List<Long> findUserIdsByRole(UserRole role);

    /** Idempotente — no falla si la fila ya existe. Devuelve true si insertó. */
    boolean addRole(long userId, UserRole role);

    /** Devuelve true si eliminó (false si no había nada). */
    boolean removeRole(long userId, UserRole role);

    boolean hasRole(long userId, UserRole role);
}
```

### 4.2 `persistence/.../UserRoleJdbcDao.java`

Patrón canónico del proyecto: `JdbcTemplate` + `RowMapper` privado estático. `addRole` con `ON CONFLICT DO NOTHING` (postgres) — para HSQLDB el test inserta y captura el `DataIntegrityViolation` o usa `MERGE` con sintaxis compatible. Pragmático: hacer un `SELECT 1 WHERE EXISTS` antes y devolver false si ya está, sino `INSERT`. Es atómico bajo `@Transactional` del service.

```java
@Repository
public class UserRoleJdbcDao implements UserRoleDao {

    private static final RowMapper<UserRole> ROLE_MAPPER =
        (rs, n) -> UserRole.fromAuthority(rs.getString("role"));

    private final JdbcTemplate jdbcTemplate;

    @Autowired
    public UserRoleJdbcDao(final DataSource ds) {
        this.jdbcTemplate = new JdbcTemplate(ds);
    }

    @Override
    public Set<UserRole> findRolesByUserId(final long userId) {
        final List<UserRole> roles = jdbcTemplate.query(
            "SELECT role FROM user_roles WHERE user_id = ?",
            ROLE_MAPPER, userId);
        return new HashSet<>(roles);
    }

    @Override
    public List<Long> findUserIdsByRole(final UserRole role) {
        return jdbcTemplate.queryForList(
            "SELECT user_id FROM user_roles WHERE role = ?",
            Long.class, role.getAuthority());
    }

    @Override
    public boolean addRole(final long userId, final UserRole role) {
        if (hasRole(userId, role)) return false;
        jdbcTemplate.update(
            "INSERT INTO user_roles (user_id, role) VALUES (?, ?)",
            userId, role.getAuthority());
        return true;
    }

    @Override
    public boolean removeRole(final long userId, final UserRole role) {
        return jdbcTemplate.update(
            "DELETE FROM user_roles WHERE user_id = ? AND role = ?",
            userId, role.getAuthority()) > 0;
    }

    @Override
    public boolean hasRole(final long userId, final UserRole role) {
        final Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM user_roles WHERE user_id = ? AND role = ?",
            Integer.class, userId, role.getAuthority());
        return count != null && count > 0;
    }
}
```

---

## 5. Fase 4 — Service layer

### 5.1 `service-contracts/.../UserRoleService.java`

```java
public interface UserRoleService {
    Set<UserRole> findRolesByUserId(long userId);

    /** Asigna ROLE_USER. Idempotente. Llamado por UserService.createUser. */
    void assignDefaultRole(long userId);

    /** Promueve a admin. Idempotente. Solo invocable desde controllers admin. */
    void promoteToAdmin(long userId);

    /** Quita ROLE_ADMIN. Si el actor intenta degradarse a sí mismo, debe lanzar
     *  ForbiddenException — la verificación va en el service, NO en el controller. */
    void demoteFromAdmin(long actingUserId, long targetUserId);

    boolean isAdmin(long userId);

    List<Long> findAdminUserIds();
}
```

### 5.2 `services/.../UserRoleServiceImpl.java`

Reglas de negocio:
- `promoteToAdmin`: idempotente. Logea `INFO`.
- `demoteFromAdmin`: si `actingUserId == targetUserId` → `ForbiddenException` (un admin no puede auto-degradarse, evita locking-out accidental). Logea `WARN` cuando rechaza.
- Si tras un `demote` no quedaría ningún admin en el sistema → `ForbiddenException` ("cannot remove last admin"). Logea `WARN`.
- Todos los métodos mutadores `@Transactional`; los read-only `@Transactional(readOnly = true)`.

### 5.3 Cambio en `UserServiceImpl.createUser`

Inyectar `UserRoleService` y agregar al final del método:

```java
final User created = userDao.createUser(name, surname, email, hashedPassword, profilePictureId);
userRoleService.assignDefaultRole(created.getId());
LOGGER.info("User created id={} email={}", created.getId(), created.getEmail());
return created;
```

Está dentro del mismo `@Transactional` ⇒ atómico. Si falla la asignación de rol, se rollbackea la creación del user.

### 5.4 Bootstrap del primer admin

Nueva clase `services/.../AdminBootstrap.java`:

```java
@Service
public class AdminBootstrap {
    private static final Logger LOGGER = LoggerFactory.getLogger(AdminBootstrap.class);
    private final UserService userService;
    private final UserRoleService userRoleService;
    private final String bootstrapEmail;

    @Autowired
    public AdminBootstrap(final UserService userService,
                          final UserRoleService userRoleService,
                          @Value("${admin.bootstrap.email:}") final String bootstrapEmail) {
        this.userService = userService;
        this.userRoleService = userRoleService;
        this.bootstrapEmail = bootstrapEmail;
    }

    @PostConstruct
    public void run() {
        if (bootstrapEmail == null || bootstrapEmail.isBlank()) {
            LOGGER.info("Admin bootstrap skipped (admin.bootstrap.email not configured)");
            return;
        }
        userService.findByEmail(bootstrapEmail).ifPresentOrElse(
            user -> {
                userRoleService.promoteToAdmin(user.getId());
                LOGGER.info("Admin bootstrap promoted userId={} email={}", user.getId(), bootstrapEmail);
            },
            () -> LOGGER.warn("Admin bootstrap email not found in users table: {}", bootstrapEmail)
        );
    }
}
```

Y en `application.properties` (junto al resto):

```properties
admin.bootstrap.email=
```

(Vacío por default — cada deployer lo setea con el email del fundador.)

---

## 6. Fase 5 — Spring Security wiring

### 6.1 `UserDetailsService` — cargar authorities desde BD

```java
@Component
public class UserDetailsService implements org.springframework.security.core.userdetails.UserDetailsService {

    private final UserService userService;
    private final UserRoleService userRoleService;

    @Autowired
    public UserDetailsService(final UserService userService, final UserRoleService userRoleService) {
        this.userService = userService;
        this.userRoleService = userRoleService;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(final String email) {
        final User user = userService.findByEmail(email)
            .orElseThrow(() -> new UsernameNotFoundException("No user with email: " + email));

        if (user.getPassword() == null || user.getPassword().isEmpty()) {
            throw new UsernameNotFoundException("User has no password set: " + email);
        }

        final Set<UserRole> roles = userRoleService.findRolesByUserId(user.getId());
        final List<GrantedAuthority> authorities = roles.stream()
            .map(r -> new SimpleGrantedAuthority(r.getAuthority()))
            .collect(Collectors.toList());

        // Defensive: si por algún bug un usuario no tiene roles, no le damos acceso a nada.
        // No le inyectamos ROLE_USER silenciosamente — eso esconde bugs en createUser/backfill.
        if (authorities.isEmpty()) {
            throw new UsernameNotFoundException("User has no roles assigned: " + email);
        }

        return new AuthUser(user, authorities);
    }
}
```

### 6.2 `WebAuthConfig` — agregar matcher de admin

En `filterChain`, **antes** de `.anyRequest().hasRole("USER")`, insertar:

```java
.requestMatchers("/admin/**").hasRole("ADMIN")
```

Posición: justo después de los matchers públicos y antes del catch-all. Recordar la regla de `spring-security.md:115` — first match wins.

> No se agrega `@PreAuthorize` en `AdminController` — el matcher de URL ya cubre todo. Single source of truth.

### 6.3 `AuthUser` — sin cambios

`AuthUser` ya recibe `Collection<? extends GrantedAuthority>` y se las pasa al super. El refactor del UserDetailsService basta.

---

## 7. Fase 6 — Controllers y vistas admin

### 7.1 Form objects

`webapp/.../form/AdminUserSearchForm.java`:
```java
public class AdminUserSearchForm {
    private String query;        // busca en email | name | surname (LIKE %query%)
    private Integer page;        // GET — validar manualmente, defaultear a 1
    // getters + setters
}
```

> Es un form GET — la cátedra dice "validar query params a mano" en GETs (`spring-security.md` y `Sprint 2 — Indicaciones`). No usar `@Valid`.

### 7.2 `AdminController`

```java
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserService userService;
    private final UserRoleService userRoleService;
    private final ProductService productService;

    @Autowired public AdminController(...) { ... }

    @GetMapping
    public ModelAndView index() {
        return new ModelAndView("redirect:/admin/users");
    }

    @GetMapping("/users")
    public ModelAndView listUsers(@RequestParam(required = false) final String query,
                                  @RequestParam(required = false, defaultValue = "1") final int page) {
        final int normalizedPage = Math.max(1, page);
        final Page<User> users = userService.searchPaginated(query, normalizedPage, 20);  // método nuevo
        final Set<Long> adminIds = new HashSet<>(userRoleService.findAdminUserIds());

        final ModelAndView mav = new ModelAndView("admin/users");
        mav.addObject("usersPage", users);
        mav.addObject("adminUserIds", adminIds);
        mav.addObject("query", query);
        return mav;
    }

    @PostMapping("/users/{userId}/promote")
    public ModelAndView promote(@PathVariable final long userId) {
        userRoleService.promoteToAdmin(userId);
        return new ModelAndView("redirect:/admin/users");
    }

    @PostMapping("/users/{userId}/demote")
    public ModelAndView demote(@PathVariable final long userId,
                               @ModelAttribute("loggedUser") final User loggedUser) {
        userRoleService.demoteFromAdmin(loggedUser.getId(), userId);
        return new ModelAndView("redirect:/admin/users");
    }

    @PostMapping("/products/{productId}/delete")
    public ModelAndView deleteProduct(@PathVariable final long productId) {
        productService.adminForceDelete(productId);  // método nuevo en ProductService
        return new ModelAndView("redirect:/admin/users");
    }
}
```

### 7.3 Cambio en `ProductService` / `ProductServiceImpl`

Nuevo método `adminForceDelete(productId)`:
- Es lo mismo que `updateStatus(productId, providerId, DELETED)` pero **sin** chequeo de ownership.
- Logea `INFO` con prefijo `Admin force-delete product id={}`.
- Anotado con un comentario explicando *por qué* no chequea ownership: la única forma de llegar acá es vía un endpoint protegido por `hasRole("ADMIN")`.

> Importante: el chequeo `hasRole("ADMIN")` lo hace Spring Security en el filter chain antes de que entre al controller. El service NO necesita re-chequear (single source of truth). Si en el futuro quisiéramos llamar `adminForceDelete` desde otro lugar, ahí habría que revisar.

### 7.4 Cambio en `UserService` — método de búsqueda

`UserService.searchPaginated(String query, int page, int pageSize)` — paginado, busca por LIKE en `email`/`name`/`surname`. Reusa el patrón de `ProductService.searchCatalog`. Escapar caracteres especiales de LIKE (`%` y `_`) — esto sale en `devolucion-tp1-referencia-15-grupos.md` como error recurrente (G2, G9, G11).

### 7.5 Vistas

Nuevo directorio `webapp/src/main/webapp/WEB-INF/views/admin/`:

- `admin/users.jsp` — tabla con email, nombre, badge "Admin" si tiene ROLE_ADMIN, botón Promover/Degradar (form POST + CSRF). Buscador arriba.

> JSP: usar `<c:out>` en TODO texto que venga de la BD (email, nombre, surname). XSS es error grave del corrector.

> **NO** usar tags JSP nuevas todavía. Reutilizar las existentes (`navbar`, `pagination`, `text-input`, `button`, `confirm-modal` para el botón demote). Si sale algo reusable, extraer a tag al final del sprint.

### 7.6 i18n

Agregar a `messages_es.properties` y `messages_en.properties`:

```properties
navbar.admin=Admin
admin.users.title=Gestión de usuarios
admin.users.search.placeholder=Buscar por email o nombre
admin.users.column.email=Email
admin.users.column.name=Nombre
admin.users.column.role=Rol
admin.users.column.actions=Acciones
admin.users.action.promote=Promover a admin
admin.users.action.demote=Quitar admin
admin.users.action.deleteProduct=Eliminar producto
admin.users.role.user=Usuario
admin.users.role.admin=Administrador
admin.users.demote.confirmTitle=Quitar permisos de admin
admin.users.demote.confirmMessage=¿Confirmás quitar el rol de administrador a este usuario?
admin.error.cannotDemoteSelf=No podés quitarte el rol de admin a vos mismo.
admin.error.cannotRemoveLastAdmin=No podés quitar al último administrador del sistema.
```

Y la traducción correspondiente en EN. Verificar con `/i18n` skill al final.

---

## 8. Fase 7 — Navbar y `<sec:authorize>`

### 8.1 `webapp/src/main/webapp/WEB-INF/tags/navbar.tag`

Agregar el taglib al inicio:

```jsp
<%@ taglib prefix="sec" uri="http://www.springframework.org/security/tags" %>
```

Dentro del menú dropdown de profile (entre "Favoritos" y el `<hr>` previo al logout), insertar:

```jsp
<sec:authorize access="hasRole('ADMIN')">
    <li>
        <c:url var="adminUrl" value="/admin/users"/>
        <a class="dropdown-item navbar-profile-menu__item" href="${adminUrl}">
            <i class="bi bi-shield-lock"></i>
            <span><spring:message code="navbar.admin"/></span>
        </a>
    </li>
</sec:authorize>
```

> **NO** poner `<c:if test="${loggedUser.role == 'ADMIN'}">` — magic string, error que la cátedra penaliza explícitamente (Grupo 13 + sección errores recurrentes #16).

### 8.2 Tag `auth-navbar.tag` (si aplica)

Revisar si hay otro entrypoint para admin (en versiones reducidas del navbar). Si existe, agregar el mismo bloque `<sec:authorize>`.

---

## 9. Fase 8 — Tests

### 9.1 Persistence: `UserRoleJdbcDaoTest`

Cubrir las 5 operaciones según las reglas de `docs/testing.md`. Usar fixtures de `populator.sql` (donde user 1 ya es admin tras la fase 2.3).

| Test | Setup | Acción | Assert |
|---|---|---|---|
| `testFindRolesByUserIdWhenAdmin` | populator (user 1 = admin+user) | `findRolesByUserId(1L)` | `Set.of(USER, ADMIN)` exact |
| `testFindRolesByUserIdWhenOnlyUser` | populator (user 2) | `findRolesByUserId(2L)` | `Set.of(USER)` exact |
| `testFindRolesByUserIdWhenNoRoles` | non-existent id | `findRolesByUserId(9999L)` | `Collections.emptySet()` |
| `testAddRoleWhenNew` | user 2, sin admin | `addRole(2L, ADMIN)` | true + `countRowsInTableWhere(...)` == 1 |
| `testAddRoleWhenAlreadyExists` | user 1, ya admin | `addRole(1L, ADMIN)` | false + count == 1 |
| `testRemoveRoleWhenExists` | user 1, admin | `removeRole(1L, ADMIN)` | true + count == 0 |
| `testRemoveRoleWhenNotExists` | user 2, no admin | `removeRole(2L, ADMIN)` | false |
| `testHasRoleWhenExists` | user 1 | `hasRole(1L, ADMIN)` | true |
| `testHasRoleWhenNotExists` | user 2 | `hasRole(2L, ADMIN)` | false |
| `testFindUserIdsByRoleAdmin` | populator | `findUserIdsByRole(ADMIN)` | `[1L]` exact ordered |
| `testFindUserIdsByRoleUser` | populator | `findUserIdsByRole(USER)` | exact ordered list of all 11 ids |

Constantes: `private static final String USER_ROLES_TABLE = "user_roles";`. Helper `sqlString(...)` para condiciones SQL.

### 9.2 Service: `UserRoleServiceImplTest` (Mockito)

| Test | Mock setup | Assert |
|---|---|---|
| `testPromoteToAdminWhenNotAdmin` | `dao.addRole(1L, ADMIN)` returns true | (sin excepción — método void, refactorear si hace falta a `boolean`) |
| `testPromoteToAdminWhenAlreadyAdmin` | `dao.addRole` returns false | idem (idempotente) |
| `testDemoteFromAdminWhenSameUser` | actor==target | `assertThrows(ForbiddenException.class, ...)` |
| `testDemoteFromAdminWhenLastAdmin` | `dao.findUserIdsByRole(ADMIN)` returns single id | `assertThrows(ForbiddenException.class, ...)` |
| `testDemoteFromAdminWhenOtherAdminExists` | findUserIdsByRole devuelve 2 ids | sin excepción |
| `testIsAdminTrue` | `dao.hasRole(1L, ADMIN)` returns true | true |
| `testIsAdminFalse` | mock returns false | false |
| `testAssignDefaultRole` | `dao.addRole(1L, USER)` | sin excepción |

> Recordar: **prohibido `Mockito.verify`** (regla del proyecto). Refactorear los métodos void a `boolean` (devolviendo si hubo cambio efectivo) si necesitamos assertar el comportamiento más allá de "no tiró".

### 9.3 Service: `UserServiceImplTest` — tests existentes

Hay que actualizar el setup de `testCreateUser` para incluir el mock de `UserRoleService.assignDefaultRole(...)`. Sino fallan los tests existentes por NPE.

### 9.4 (Opcional) `AdminControllerTest`

Tests con `@WebMvcTest` y `MockMvc` para validar:
- `GET /admin/users` con anonymous → 401/302 a /login
- `GET /admin/users` con USER no admin → 403
- `GET /admin/users` con ADMIN → 200
- `POST /admin/users/{id}/promote` con CSRF y ADMIN → redirect

> Si `MockMvc` con seguridad complica el setup, omitir y depender del manual smoke test post-deploy.

---

## 10. Fase 9 — Bootstrap operativo

1. Levantar la app con `application.properties` que tenga `admin.bootstrap.email=tu-email@itba.edu.ar`.
2. Registrarse en `/register` con ese email (si todavía no existe).
3. Reiniciar la app → `AdminBootstrap.@PostConstruct` corre y agrega `ROLE_ADMIN` al user.
4. Loguearse → ver entrada "Admin" en el dropdown del navbar.
5. Ir a `/admin/users`, promover otros admins desde la UI.
6. Una vez creados los admins productivos, **vaciar** `admin.bootstrap.email` para no re-promover en cada deploy.

> Alternativa para demo: dejar `admin.bootstrap.email` apuntando a un user fijo del seed para que la cátedra pueda loguearse como admin sin más pasos.

---

## 11. Checklist pre-entrega

### Modelo y persistencia
- [ ] `UserRole` enum con `getAuthority()` y `fromAuthority()`
- [ ] Migration `V18__add_user_roles.sql` aplicada
- [ ] `persistence/src/test/resources/schema.sql` actualizado (tabla `user_roles`)
- [ ] `populator.sql` con seed de roles (todos USER, user 1 también ADMIN)
- [ ] `UserRoleDao` + `UserRoleJdbcDao` con `RowMapper` static final

### Servicios
- [ ] `UserRoleService` + `UserRoleServiceImpl` con `@Transactional` correcto
- [ ] `UserServiceImpl.createUser` asigna `ROLE_USER` en la misma tx
- [ ] `AdminBootstrap` con `@PostConstruct` y `@Value("${admin.bootstrap.email:}")`
- [ ] `ProductService.adminForceDelete(productId)` sin chequeo de ownership
- [ ] Logging según `docs/logging.md` (INFO en mutaciones, WARN en rechazos)

### Seguridad
- [ ] `UserDetailsService.loadUserByUsername` carga authorities desde `UserRoleService`
- [ ] `WebAuthConfig.filterChain` tiene `requestMatchers("/admin/**").hasRole("ADMIN")` ANTES de `anyRequest().hasRole("USER")`
- [ ] **Cero** `@PreAuthorize` duplicando el chequeo de URL
- [ ] **Cero** `loggedUser.role == 'ADMIN'` en JSPs (grep para confirmar)

### Vistas
- [ ] `admin/users.jsp` creado, con `<c:out>` en todo texto de usuario
- [ ] Navbar muestra entrada Admin sólo con `<sec:authorize access="hasRole('ADMIN')">`
- [ ] Forms POST de promote/demote/delete tienen `${_csrf}` token
- [ ] Modal de confirmación para demote (reusando `confirm-modal.tag`)
- [ ] i18n en `messages_es.properties` y `messages_en.properties` con todas las keys nuevas

### Tests
- [ ] `UserRoleJdbcDaoTest` con las 11 cobertura mínima
- [ ] `UserRoleServiceImplTest` (Mockito, sin verify)
- [ ] `UserServiceImplTest` actualizado con mock de `UserRoleService.assignDefaultRole`
- [ ] `mvn test` pasa limpio

### Smoke test post-deploy
- [ ] Anonymous → `/admin/users` → redirect a `/login`
- [ ] USER común → `/admin/users` → 403
- [ ] ADMIN → `/admin/users` → 200, ve listado
- [ ] ADMIN promueve a otro user → ese user al re-loguear ve la entrada Admin en el navbar
- [ ] ADMIN intenta auto-degradarse → error 403/mensaje claro
- [ ] Único ADMIN intenta degradar al único otro ADMIN → permitido
- [ ] Único ADMIN intenta degradarse a sí mismo siendo el único → bloqueado
- [ ] ADMIN fuerza delete de producto que no es suyo → producto pasa a `DELETED`

### Auditorías PAW (correr antes de la entrega)
- [ ] `/xss` — pasada limpia sobre `admin/users.jsp` y navbar
- [ ] `/ownership` — confirmar que `adminForceDelete` está justificada (sin ownership, pero protegida por URL matcher)
- [ ] `/gp` — best practices sobre archivos modificados
- [ ] `/i18n` — sin keys huérfanas ni hardcodeados nuevos
- [ ] `/wiki` — actualizar `wiki/concepts/spring-security.md` (eliminar línea "no hay admin todavía") y agregar entrada en `wiki/log.md`

---

## 12. Riesgos y open questions

| Riesgo | Mitigación |
|---|---|
| `ON CONFLICT` no funciona en HSQLDB → backfill rompe el test schema | Test schema no usa el INSERT de backfill — el populator inserta datos limpios. Solo en prod aplica `ON CONFLICT`. |
| Tests existentes de `UserServiceImplTest` rompen | Documentado en 9.3: agregar mock de `UserRoleService` en el setup. |
| `AuthUser` con `verified=false` no puede loguearse | Sin cambios — la lógica de `verified` ya está en `AuthUser` ctor. Roles son ortogonales a verificación. |
| Promover a admin a un user no verificado | Permitido por diseño — el ADMIN puede actuar incluso si su email no está verificado. Si la cátedra lo objeta, agregar guard en `promoteToAdmin`. |
| `<sec:authorize>` no encuentra la taglib en runtime | Ya está en `pom.xml`. Verificar al primer deploy. |
| Sesión cacheada con authorities viejas tras promote/demote | Aceptable como limitación del MVP. El usuario afectado debe re-loguearse para que cambien sus authorities. Documentar en el flujo. |

---

## 13. Estimación de esfuerzo

| Fase | Tiempo estimado |
|---|---|
| 2 — Schema + populator | 30 min |
| 3 — Models | 15 min |
| 4 — Persistence (DAO + tests) | 1h |
| 5 — Service (impls + bootstrap) | 1h |
| 6 — Spring Security wiring | 30 min |
| 7 — Controllers + vistas + i18n | 2h |
| 8 — Navbar + sec:authorize | 15 min |
| 9 — Tests + ajustes | 1h |
| **Total** | **~6h** |

---

## 14. Dónde NO tocar

- `docs/architecture.md`, `docs/setup.md`, `docs/forms-and-validation.md` — no requieren cambios.
- `User.java` — explícitamente sin cambios (ver 3.2).
- Cualquier controller que no sea el nuevo `AdminController` — el ACL admin se aplica solo en endpoints `/admin/**`.
- `ProductController`, `EditProductController` — el delete normal sigue siendo del provider; no hay que duplicar lógica.

---

**FIN DEL PLAN.** Antes de implementar: revisar este plan con el equipo (en particular el alcance funcional del rol ADMIN — fase 1.4), validar que los emails de bootstrap están definidos, y confirmar que no hay otra tarea de mayor prioridad en el sprint actual.
