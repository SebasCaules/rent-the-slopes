# [L2] `getEffectivePriceAt(today)` invocado desde JSP — ALTA

> Auditor: Claude Opus 4.7 (Forensic V3). Severidad: **ALTA**. Tiempo estimado: 2 h.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

Cuatro JSPs (`detail.jsp`, `catalog.jsp`, `favorites.jsp`, `my-listings/products.jsp`) invocan `${publication.getEffectivePriceAt(today)}` para mostrar el precio actual. Aunque `today` viene de `CurrentUserAdvice` (correcto), la llamada **dispara lógica de negocio** (filtrado por rango de fechas + tie-break especiales > default + orden por `insertedAt`).

CLAUDE.md §Views: *"Views must NOT decide which price applies; resolve conflicts between domain entities; apply fallback rules."*

Adicionalmente, en `catalog.jsp` el método se invoca **dentro del bucle** de productos. Para una página con 50 publicaciones, el motor JSTL ejecuta 50 reflejos de `Product.getEffectivePriceAt(LocalDate)` por render — funcional pero ineficiente.

---

## 2. CONTEXTO DEL CÓDIGO ACTUAL

### Archivo: `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:73`

```jsp
<c:set var="currentPrice" value="${publication.getEffectivePriceAt(today)}" />
```

### Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:208`

```jsp
<paw:product-card publication="${publication}"
                  price="${publication.getEffectivePriceAt(today)}"
                  ... />
```

### Archivo: `webapp/src/main/webapp/WEB-INF/views/favorites/favorites.jsp:66`

```jsp
<paw:product-card publication="${item}"
                  price="${item.getEffectivePriceAt(today)}"
                  ... />
```

### Archivo: `webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp:82`

```jsp
<paw:product-card publication="${publication}"
                  price="${publication.getEffectivePriceAt(today)}"
                  ... />
```

### Lógica que la JSP dispara (`models/.../Product.java:73-88`):

```java
public Price getEffectivePriceAt(final LocalDate date) {
    return findEffectivePriceAt(prices, date);
}

public static Price findEffectivePriceAt(final List<Price> prices, final LocalDate date) {
    if (prices == null || prices.isEmpty()) return null;
    return prices.stream()
            .filter(p -> !date.isBefore(p.getPriceFrom())
                      && (p.getPriceTo() == null || !date.isAfter(p.getPriceTo())))
            .max(Comparator.comparing(Price::isSpecial).thenComparing(Price::getInsertedAt))
            .orElse(prices.get(prices.size() - 1));
}
```

---

## 3. OBJETIVOS DE INTERVENCIÓN

1. El controller pre-computa el precio efectivo y lo agrega al modelo.
2. Para listados (`catalog`, `favorites`, `my-listings`), pre-computar un `Map<Long productId, Price>` para evitar reflexión repetida.
3. La JSP solo lee del modelo.

---

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Helper en `ProductService`

**Archivo:** `service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java`

```java
/**
 * Returns the effective price of each product for a given date, computed at the service level
 * so views never invoke business logic.
 */
Map<Long, Price> getEffectivePricesAt(Collection<Product> products, LocalDate date);
```

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java`

```java
@Override
@Transactional(readOnly = true)
public Map<Long, Price> getEffectivePricesAt(final Collection<Product> products, final LocalDate date) {
    return products.stream().collect(Collectors.toMap(
            Product::getId,
            p -> p.getEffectivePriceAt(date),
            (a, b) -> a));
}
```

(Si los `Product`s vienen sin sus `prices` cargadas — N+1 risk —, primero cargar batch con `priceService.findByProductIds(...)` y armar el map manualmente.)

### Paso 4.2 — Update controllers

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java`

Después de obtener la página de productos:

```java
final Page<Product> page = productService.searchCatalog(criteria, pageNumber);
final Map<Long, Price> effectivePrices = productService.getEffectivePricesAt(page.getContent(), LocalDate.now());
mav.addObject("page", page);
mav.addObject("effectivePrices", effectivePrices);
```

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java` (detail)

```java
final Product product = productService.findById(id).orElseThrow(...);
final Price currentPrice = product.getEffectivePriceAt(LocalDate.now());
mav.addObject("currentPrice", currentPrice);
```

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java`

Análogo a CatalogController.

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java`

Análogo.

### Paso 4.3 — Update JSPs

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:73`

**ANTES:**

```jsp
<c:set var="currentPrice" value="${publication.getEffectivePriceAt(today)}" />
```

**DESPUÉS:**

```jsp
<c:set var="currentPrice" value="${currentPrice}" />
<%-- o directamente usar ${currentPrice} en línea --%>
```

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:208`

**ANTES:**

```jsp
<paw:product-card publication="${publication}"
                  price="${publication.getEffectivePriceAt(today)}" ... />
```

**DESPUÉS:**

```jsp
<paw:product-card publication="${publication}"
                  price="${effectivePrices[publication.id]}" ... />
```

Idéntico para `favorites.jsp:66` (con `item.id`) y `my-listings/products.jsp:82`.

### Paso 4.4 — (opcional) Documentar `Product.getEffectivePriceAt`

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Product.java`

Agregar JavaDoc al método para que quede claro que debe ser invocado **desde el service**, no desde la vista:

```java
/**
 * Pure helper for computing the effective price at a given date.
 * Should be invoked from the service layer (see {@code ProductService.getEffectivePricesAt}),
 * never directly from JSPs / views.
 */
public Price getEffectivePriceAt(final LocalDate date) { /* ... */ }
```

---

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# Las JSPs no deben llamar más al método
grep -rn 'getEffectivePriceAt' webapp/src/main/webapp/WEB-INF/
# 0 matches

# El service sí
grep -n 'getEffectivePricesAt\|getEffectivePriceAt' services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java
# 2+ matches

mvn clean compile && mvn test
```

### 5.2 Pruebas manuales

| # | Acción | Esperado |
|---|--------|----------|
| 1 | Abrir `/catalog` con 10+ productos | precios correctos en todas las cards |
| 2 | Abrir `/products/{id}` con un producto que tiene un special price activo HOY | el precio mostrado es el special, no el default |
| 3 | Abrir `/favorites` (logueado) | precios correctos |
| 4 | Abrir `/my-listings` (logueado como provider) | precios correctos en mis publicaciones |

### 5.3 Tests a agregar

```java
// services/src/test/java/.../ProductServiceImplTest.java
@Test
public void testGetEffectivePricesAtWhenMixOfSpecialAndDefaultReturnsCorrectMap() {
    // 1. Arrange
    final Product p1 = aProductWith(defaultPrice(100), specialPrice(80, today));
    final Product p2 = aProductWith(defaultPrice(50));   // sin special
    final List<Product> products = List.of(p1, p2);

    // 2. Exercise
    final Map<Long, Price> result = productService.getEffectivePricesAt(products, LocalDate.now());

    // 3. Assert
    Assertions.assertEquals(80, result.get(p1.getId()).getAmount().intValue());
    Assertions.assertEquals(50, result.get(p2.getId()).getAmount().intValue());
}
```

---

## 6. RIESGOS Y EDGE CASES

- **Productos sin precios**: `getEffectivePriceAt` retorna `null`. El JSP debe manejar `null` (`<c:if test="${not empty currentPrice}">`).  CLAUDE.md §Domain Invariants dice "Every Product always has a current Price" — el form lo enforce en publicación, así que no debería ocurrir. Pero defensive es OK.
- **`today` del CurrentUserAdvice**: si después de este fix nadie usa `today` en las JSPs, considerar removerlo del advice. Pero hay otros usos (rangos de calendarios, etc.) — no tocar sin verificar.

---

## 7. DEFINICIÓN DE HECHO

- [ ] `ProductService.getEffectivePricesAt(...)` declarado e implementado.
- [ ] 4 controllers (Catalog, Product, Favorites, MyListings) pasan el resultado al modelo.
- [ ] 4 JSPs no llaman más a `getEffectivePriceAt` directamente.
- [ ] Smoke tests manuales 1-4 pasan.
- [ ] `mvn clean compile && mvn test` verde.
