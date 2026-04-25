# [A-DASH] `DashboardController` con N+1 queries y lógica masiva — ALTA

> Auditor: Claudio. Severidad: **ALTA**. Tiempo estimado: 3-4 h.
> Dependencias: ninguna directa. Coordina con plan_3_C-NEW (este plan elimina `IllegalStateException` que termina en 500), plan_7_A1 (similar refactor de controller→service), plan_5_C2 (los nuevos métodos del service deben respetar la regla "no verify").

---

## 1. ANÁLISIS DE FALLA

`DashboardController.buildRentDataList` (líneas 71-104) tiene **tres pecados simultáneos**:

1. **N+1 queries**: `userService.findById(...)` se ejecuta DENTRO del `.stream().map(...)`. Si el user tiene 50 rents, son **50 SELECTs adicionales** (uno por rent) para traer al provider o renter. Cuando el dashboard escale a usuarios con cientos de rents, la página tarda segundos. PAW Wiki (`concepts/Performance.md`): *"N+1 queries es error grave recurrente. Devolución TP1 lo descontó en al menos 3 grupos."*

2. **`IllegalStateException` en el controller** (líneas 78, 81): si el provider/renter fue soft-deleted, esta excepción cae al `@ExceptionHandler(Exception.class)` de `GlobalExceptionHandler:65` → **HTTP 500** + `error/500.jsp`. Una página entera de dashboard rota porque un rent referencia un user huérfano. Comportamiento equivocado en dos niveles: (a) la excepción correcta es `ResourceNotFoundException` (semantic 404 — pero acá ni eso, hay que **filtrar** el rent huérfano, no romper la página); (b) la página debería degradar grácilmente.

3. **Lógica de cálculo y orquestación en el controller**: 60 líneas de `buildRentDataList` + `calculateTotalPrice` + `resolveCurrency` son código de **service**. El controller debería ser:
```java
final List<RentData> data = rentService.getRentsAsRenterWithDetails(authUser.getUserId());
mav.addObject("pendingRents", filterByStatus(data, RentStatus.PENDING));
```

PAW_Directives §3 — *Controllers solo orquestan*. Acá se viola flagrantemente.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java` (líneas 71-131)
```java
private List<RentData> buildRentDataList(List<Rent> rents, String role) {
    return rents.stream().map(rent -> {
        final Publication product = rent.getProduct();

        final User otherUser;
        if ("renter".equals(role)) {
            otherUser = userService.findById(product.getProviderId())                  // ← N+1
                    .orElseThrow(() -> new IllegalStateException("Provider not found ..."));
        } else {
            otherUser = userService.findById(rent.getRenterId())                       // ← N+1
                    .orElseThrow(() -> new IllegalStateException("Renter not found ..."));
        }

        final LocalDate startDate = rent.getBlock().getBlockFrom();
        final LocalDate endDate = rent.getBlock().getBlockTo();

        final BigDecimal totalPrice = calculateTotalPrice(rent);                       // ← lógica
        final Currency currency = resolveCurrency(product);                            // ← lógica

        return new RentData(
                rent.getId(),
                rent.getStatus(),
                product.getId(),
                product.getTitle(),
                product.getImages(),
                product.getLocation(),
                otherUser.getName() + " " + otherUser.getSurname(),
                startDate,
                endDate,
                totalPrice,
                currency
        );
    }).collect(Collectors.toList());
}

private Currency resolveCurrency(final Publication product) {
    final Price price = product.getCurrentPrice();
    return price != null ? price.getCurrency() : Currency.ARS;
}

private BigDecimal calculateTotalPrice(final Rent rent) {
    if (rent.getPriceId() == null) return null;
    final Price price = rent.getProduct().getPrices().stream()
            .filter(p -> p.getId().equals(rent.getPriceId()))
            .findFirst()
            .orElse(null);
    if (price == null) return null;
    final long totalDays = ChronoUnit.DAYS.between(
            rent.getBlock().getBlockFrom(), rent.getBlock().getBlockTo());
    return price.getAmount().multiply(new BigDecimal(totalDays));
}
```

`getRentsAsRenter`/`getRentsAsProvider` en `RentDao` actualmente **no traen al user contraparte** — solo el rent + product + block + prices. Por eso el controller necesita el segundo `findById`.

## 3. OBJETIVOS DE INTERVENCIÓN

- **Modificar** `service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java` — agregar `getRentsAsRenterWithCounterparty(Long userId)` y `getRentsAsProviderWithCounterparty(Long userId)` que retornen `List<RentData>` (DTO) con la contraparte ya poblada.
- **Modificar** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java` — implementar los nuevos métodos.
- **Modificar** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java` — agregar `getRentsAsRenterWithProvider(Long renterId)` y `getRentsAsProviderWithRenter(Long providerId)` que hagan JOIN con `users` y devuelvan ambos en una sola query.
- **Modificar** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java` — implementar las nuevas queries.
- **Refactorizar** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java` — eliminar `buildRentDataList`, `calculateTotalPrice`, `resolveCurrency`. Handlers en 5-7 líneas.
- **Mover** `RentData` (`webapp/dto/RentData.java`) a `service-contracts/.../services/dto/RentData.java` o `models/.../dto/RentData.java` para que el service pueda retornarlo.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Mover `RentData` al módulo service-contracts

Mover `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentData.java` a `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentData.java`. Ajustar el package en el archivo:
```java
package ar.edu.itba.paw.services.dto;
```

Buscar todos los imports y cambiarlos:
```bash
grep -rn "ar.edu.itba.paw.webapp.dto.RentData" --include="*.java"
```

### Paso 4.2 — Agregar firmas en `RentService`

Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java`

Agregar al final:
```java
List<RentData> getRentsAsRenterWithCounterparty(Long renterId);
List<RentData> getRentsAsProviderWithCounterparty(Long providerId);
```

(Import: `import ar.edu.itba.paw.services.dto.RentData;`.)

### Paso 4.3 — Agregar query en `RentDao` con JOIN para evitar N+1

Archivo: `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java`

Opción simple: agregar un método que retorne `List<RentWithUser>`. Para no inventar otra clase, retornar una lista de `Map<String, Object>` no es elegante; lo mejor es retornar `List<Object[]>` o crear un row-mapper con un DTO interno.

Mejor opción: agregar **un solo método** que SQL-side trae rent + product + block + provider/renter en un JOIN, y un row mapper que arma el `RentData` directamente.

```java
// persistence-contracts/.../RentDao.java
List<RentWithCounterparty> getRentsAsRenterWithProvider(Long renterId);
List<RentWithCounterparty> getRentsAsProviderWithRenter(Long providerId);
```

Donde `RentWithCounterparty` es un DTO interno (en `models/.../dto`):
```java
package ar.edu.itba.paw.models.dto;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;

public final class RentWithCounterparty {
    private final Rent rent;
    private final User counterparty;

    public RentWithCounterparty(Rent rent, User counterparty) {
        this.rent = rent;
        this.counterparty = counterparty;
    }

    public Rent getRent() { return rent; }
    public User getCounterparty() { return counterparty; }
}
```

### Paso 4.4 — Implementar las queries con JOIN en `RentJdbcDao`

Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java`

Agregar:
```java
@Override
public List<RentWithCounterparty> getRentsAsRenterWithProvider(final Long renterId) {
    return jdbcTemplate.query(
        "SELECT r.*, " +
        "       p.id AS p_id, p.title, p.location, p.condition, p.size, " +
        "       p.brand, p.gender, p.category, p.status, p.provider_id, " +
        "       b.id AS b_id, b.block_from, b.block_to, b.product_id AS b_product_id, " +
        "       u.id AS u_id, u.name, u.surname, u.email, u.password, u.profile_picture_id, " +
        "       u.cbu, u.address, u.availability_time, u.preferred_language " +
        "FROM rents r " +
        "JOIN products p ON p.id = r.product_id " +
        "JOIN blocks   b ON b.id = r.block_id " +
        "JOIN users    u ON u.id = p.provider_id " +
        "WHERE r.renter_id = ?",
        rentWithCounterpartyMapper(),
        renterId);
}

@Override
public List<RentWithCounterparty> getRentsAsProviderWithRenter(final Long providerId) {
    return jdbcTemplate.query(
        "SELECT r.*, " +
        "       p.id AS p_id, p.title, p.location, p.condition, p.size, " +
        "       p.brand, p.gender, p.category, p.status, p.provider_id, " +
        "       b.id AS b_id, b.block_from, b.block_to, b.product_id AS b_product_id, " +
        "       u.id AS u_id, u.name, u.surname, u.email, u.password, u.profile_picture_id, " +
        "       u.cbu, u.address, u.availability_time, u.preferred_language " +
        "FROM rents r " +
        "JOIN products p ON p.id = r.product_id " +
        "JOIN blocks   b ON b.id = r.block_id " +
        "JOIN users    u ON u.id = r.renter_id " +
        "WHERE p.provider_id = ?",
        rentWithCounterpartyMapper(),
        providerId);
}

private RowMapper<RentWithCounterparty> rentWithCounterpartyMapper() {
    return (rs, rowNum) -> {
        // Reusar los row mappers existentes de Publication, Block, User si se factorizan;
        // sino, construir inline:
        final Block block = new Block(
            rs.getLong("b_id"),
            rs.getDate("block_from").toLocalDate(),
            rs.getDate("block_to").toLocalDate(),
            rs.getLong("b_product_id"));
        // Publication minimal con sólo lo necesario para el dashboard (id, title, images, location):
        // (los prices y los images NO se traen en este JOIN para no explotar; si la JSP los necesita, traer aparte)
        final Publication product = new Publication(/* ... según constructor ... */);
        final Rent rent = new Rent(/* ... id, productId, blockId, renterId, status, paymentImageId, priceId,
                                     product, block ... */);
        final User counterparty = new User(
            rs.getLong("u_id"),
            rs.getString("name"),
            rs.getString("surname"),
            rs.getString("email"),
            rs.getString("password"),
            rs.getObject("profile_picture_id", Long.class));
        return new RentWithCounterparty(rent, counterparty);
    };
}
```

(Verificar nombres de columnas exactos contra `V1__initial_schema.sql`. Adaptar el row mapper al constructor real de `Rent`, `Publication`, `Block`, `User`.)

**Nota sobre el JOIN**: el `Publication` que retorna no tiene `prices` ni `images`. El controller del dashboard **no las necesita** (sólo title/location/firstImage). Si la JSP `dashboard/rents-list.jsp` necesita más campos, ajustar el row mapper o agregar un segundo SELECT IN para traer las imágenes en batch (1 query extra constante, no N+1).

### Paso 4.5 — Implementar `getRentsAsXWithCounterparty` en `RentServiceImpl`

```java
@Override
@Transactional(readOnly = true)
public List<RentData> getRentsAsRenterWithCounterparty(final Long renterId) {
    return rentDao.getRentsAsRenterWithProvider(renterId).stream()
        .map(this::toRentData)
        .collect(Collectors.toList());
}

@Override
@Transactional(readOnly = true)
public List<RentData> getRentsAsProviderWithCounterparty(final Long providerId) {
    return rentDao.getRentsAsProviderWithRenter(providerId).stream()
        .map(this::toRentData)
        .collect(Collectors.toList());
}

private RentData toRentData(final RentWithCounterparty pair) {
    final Rent rent = pair.getRent();
    final User other = pair.getCounterparty();
    final Publication product = rent.getProduct();
    final BigDecimal totalPrice = computeTotalPrice(rent);
    final Currency currency = product.getCurrentPrice() != null
        ? product.getCurrentPrice().getCurrency()
        : Currency.ARS;
    return new RentData(
        rent.getId(), rent.getStatus(),
        product.getId(), product.getTitle(), product.getImages(), product.getLocation(),
        other.getName() + " " + other.getSurname(),
        rent.getBlock().getBlockFrom(), rent.getBlock().getBlockTo(),
        totalPrice, currency);
}

private BigDecimal computeTotalPrice(final Rent rent) {
    if (rent.getPriceId() == null) return null;
    final Price price = rent.getProduct().getPrices().stream()
        .filter(p -> p.getId().equals(rent.getPriceId()))
        .findFirst().orElse(null);
    if (price == null) return null;
    final long totalDays = ChronoUnit.DAYS.between(
        rent.getBlock().getBlockFrom(), rent.getBlock().getBlockTo());
    return price.getAmount().multiply(BigDecimal.valueOf(totalDays));
}
```

### Paso 4.6 — Reescribir `DashboardController`

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java`

REEMPLAZAR el archivo entero por:
```java
package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.dto.RentData;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class DashboardController {

    private final RentService rentService;

    @Autowired
    public DashboardController(final RentService rentService) {
        this.rentService = rentService;
    }

    @RequestMapping("/dashboard/my-rents")
    public ModelAndView myRents(@AuthenticationPrincipal final AuthUser authUser) {
        final List<RentData> rents = rentService.getRentsAsRenterWithCounterparty(authUser.getUserId());
        return buildDashboardView(rents, "renter", "Mis reservas",
                "No tienes ninguna reserva activa.");
    }

    @RequestMapping("/dashboard/my-products-rents")
    public ModelAndView myProductRents(@AuthenticationPrincipal final AuthUser authUser) {
        final List<RentData> rents = rentService.getRentsAsProviderWithCounterparty(authUser.getUserId());
        return buildDashboardView(rents, "provider", "Reservas recibidas",
                "Todavía no has recibido ninguna reserva.");
    }

    private ModelAndView buildDashboardView(final List<RentData> rents, final String role,
                                            final String pageTitle, final String emptyMessage) {
        final ModelAndView mav = new ModelAndView("dashboard/rents-list");
        mav.addObject("pendingRents", filterByStatus(rents, RentStatus.PENDING));
        mav.addObject("activeRents",  filterByStatus(rents, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING));
        mav.addObject("closedRents",  filterExcluding(rents, RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING));
        mav.addObject("pageTitle", pageTitle);
        mav.addObject("emptyMessage", emptyMessage);
        mav.addObject("role", role);
        return mav;
    }

    private List<RentData> filterByStatus(final List<RentData> list, final RentStatus... statuses) {
        final EnumSet<RentStatus> set = EnumSet.copyOf(Arrays.asList(statuses));
        return list.stream().filter(r -> set.contains(r.getRentStatus())).collect(Collectors.toList());
    }

    private List<RentData> filterExcluding(final List<RentData> list, final RentStatus... statuses) {
        final EnumSet<RentStatus> set = EnumSet.copyOf(Arrays.asList(statuses));
        return list.stream().filter(r -> !set.contains(r.getRentStatus())).collect(Collectors.toList());
    }
}
```

Cambios:
- `userService` ya no es dependencia.
- `buildRentDataList`, `calculateTotalPrice`, `resolveCurrency` eliminados (movidos al service).
- No hay más `IllegalStateException`.
- Cada handler ≤ 4 líneas.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. DashboardController es chico
wc -l webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java
# Esperado: ≤ 70 líneas (antes: 132)

# B. No hay IllegalStateException
grep -n "IllegalStateException" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java
# Esperado: 0 matches

# C. RentService expone los métodos nuevos
grep -n "getRentsAsRenterWithCounterparty\|getRentsAsProviderWithCounterparty" service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java
# Esperado: 2 matches

# D. RentJdbcDao tiene JOIN con users
grep -n "JOIN users" persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java
# Esperado: 2 matches (una por método)

# E. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Login + abrir `/dashboard/my-rents` con 50 rents | ~50 SELECTs adicionales (logback en DEBUG muestra) | 1-2 SELECTs (con JOIN) |
| 2 | Idem `/dashboard/my-products-rents` | 50 SELECTs | 1-2 SELECTs |
| 3 | Login + abrir dashboard cuando un provider fue eliminado (raro) | HTTP 500 | dashboard renderiza sin el rent huérfano (o filtra) |
| 4 | Render visual del dashboard (cards, columnas, etc.) | OK | OK idéntico |
| 5 | Conteo de queries (con `logback.xml` en DEBUG temporalmente) | N+1 visible | bounded |

### 5.3 Tests a agregar / modificar

```java
@Test
public void testGetRentsAsRenterWithCounterpartyReturnsHydrated() {
    // 1. Arrange — mock rentDao para retornar 2 rents con counterparty distinta cada uno
    // 2. Exercise
    final List<RentData> result = rentService.getRentsAsRenterWithCounterparty(42L);
    // 3. Assert
    Assertions.assertEquals(2, result.size());
    Assertions.assertNotNull(result.get(0).getOtherUserName());
}

@Test
public void testGetRentsAsRenterWithCounterpartyWhenNoRentsThenEmpty() {
    // ...
}
```

Test de DAO (integración):
```java
@Test
public void testGetRentsAsRenterWithProviderJoinsCorrectly() {
    // 1. Arrange — insertar un rent en HSQLDB con user/product/block conocidos
    // 2. Exercise
    final List<RentWithCounterparty> result = rentDao.getRentsAsRenterWithProvider(renterId);
    // 3. Assert
    Assertions.assertEquals(1, result.size());
    Assertions.assertEquals(providerId, result.get(0).getCounterparty().getId());
}
```

## 6. RIESGOS Y EDGE CASES

- **JOIN con users en HSQLDB.** Verificar que el schema HSQLDB (`persistence/src/test/resources/schema.sql`) tenga la tabla `users` con todas las columnas que el JOIN selecciona. Coordina con plan_22_M-DB.
- **Publication parcial.** El JOIN trae solo campos básicos de Publication. Si la JSP necesita `prices` o `images`, agregar segundo SELECT batch (`WHERE product_id IN (...)`) — sigue siendo bounded (1-3 queries totales).
- **Rent huérfano.** Si un user fue soft-deleted (status DELETED), el JOIN INNER lo excluye. El rent del huérfano queda fuera del dashboard — comportamiento defendible (mejor que pintar la página rota). Si la cátedra exige mostrar rents con "user eliminado", cambiar a LEFT JOIN y manejar el null counterparty.
- **`RentData` migrado de webapp a service-contracts.** Buscar todos los imports y actualizar. JSPs que referencian `${rent.xxx}` no cambian (es la misma clase, distinto package).
- **`UserService` ya no inyectado.** Borrar la inyección de `DashboardController`. Si algún test inyectaba `UserService` para tests de Dashboard, también borrar.
- **Coordinación con plan_5_C2.** Los métodos nuevos del service no usan `void`, retornan `List<RentData>` — compatible con la regla "no verify".
- **Coordinación con plan_3_C-NEW.** Este plan elimina la fuente de 500 (`IllegalStateException`). C-NEW arregla el handler general.
- **Coordinación con plan_7_A1.** Mismo patrón "service compone DTO listo para la vista". Si A1 ya creó `RentManageView`, agrupar la lógica análoga.

## 7. DEFINICIÓN DE HECHO

- [ ] `DashboardController` tiene ≤ 70 líneas y NO inyecta `UserService`.
- [ ] `RentService` expone `getRentsAsRenterWithCounterparty` y `getRentsAsProviderWithCounterparty`.
- [ ] `RentJdbcDao` tiene 2 nuevas queries con `JOIN users` que evitan N+1.
- [ ] `RentData` movida a `services.dto` package.
- [ ] No hay `IllegalStateException` en `DashboardController`.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Tests nuevos para `getRentsAsXWithCounterparty` existen y pasan.
- [ ] Manual: dashboard con 50 rents tarda < 200ms (antes ~2s).
- [ ] Manual: dashboard renderiza idéntico visualmente.
