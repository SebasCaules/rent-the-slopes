# Plan: Refactor `Review` — reemplazar `productId` + `reviewer` + `rentId` por `Rent rent`

## Contexto

`Review` guarda tres campos redundantes (`product_id`, `reviewer_id`, `rent_id`) cuando `rent_id` solo ya es suficiente: el producto y el reviewer son accesibles vía la asociación `Rent`. Este refactor elimina esa redundancia reemplazando los tres campos por un único `@ManyToOne Rent rent`, usando `em.getReference(Rent.class, rentId)` en el DAO para obtener el proxy. Las **firmas** de DAOs y servicios no cambian.

---

## Archivos a cambiar

### 1. `models/src/main/java/ar/edu/itba/paw/models/Review.java`

**Eliminar campos:**
- `@Column(name = "product_id") private Long productId`
- `@Column(name = "rent_id") private Long rentId`
- `@ManyToOne @JoinColumn(name = "reviewer_id") private User reviewer`

**Agregar campo:**
```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "rent_id", nullable = false, unique = true)
private Rent rent;
```

**Nuevo constructor** (elimina `productId`, `rentId`, `User reviewer`; recibe `Rent rent`):
```java
public Review(final Long id, final Rent rent, final int rating,
              final String comment, final LocalDateTime createdAt) { ... }
```

**Mantener getters delegantes** para no romper llamadores externos:
```java
public Rent getRent()        { return rent; }
public Long getRentId()      { return rent.getId(); }
public Long getProductId()   { return rent.getProduct().getId(); }
public User getReviewer()    { return rent.getRenter(); }
```

---

### 2. `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java`

**Método `save()`** — firma sin cambios; internamente:
- Eliminar `em.getReference(User.class, reviewerId)` y el uso de `productId`
- Agregar `final Rent rent = em.getReference(Rent.class, rentId);`
- Cambiar llamada al constructor: `new Review(null, rent, rating, comment, LocalDateTime.now())`

**Queries JPQL** — actualizar rutas de campo:

| JPQL viejo | JPQL nuevo |
|---|---|
| `WHERE r.productId = :productId` | `WHERE r.rent.product.id = :productId` |
| `WHERE r.rentId = :rentId` | `WHERE r.rent.id = :rentId` |
| `AVG(r.rating) … WHERE r.productId = :productId` | `WHERE r.rent.product.id = :productId` |
| `WHERE rv.rentId = r.id` (subquery en `isEligibleForReview`) | `WHERE rv.rent.id = r.id` |
| `JOIN FETCH r.reviewer` | `JOIN FETCH r.rent rent2 JOIN FETCH rent2.renter JOIN FETCH rent2.product` |

---

### 3. `services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java`

El test construye objetos `Review` directamente con el constructor viejo. Actualizar el helper `buildReview()` (y cualquier `new Review(...)` inline) para usar el nuevo constructor:
- Construir un objeto `Rent` de test que ya tenga `renter` y `product`, y pasarlo a `new Review(id, rent, rating, comment, now)`.
- Las llamadas `review.getRentId()` / `review.getReviewer()` / `review.getProductId()` siguen funcionando vía los getters delegantes — **ninguna otra línea de assertion cambia**.

---

### 4. Schema de DB (migración Flyway + schema de tests)

**Nueva migración Flyway** (próximo número de versión):
```sql
ALTER TABLE reviews DROP COLUMN product_id;
ALTER TABLE reviews DROP COLUMN reviewer_id;
```

**`persistence/src/test/resources/schema.sql`** — quitar `product_id` y `reviewer_id` del bloque `CREATE TABLE reviews` (mantener `rent_id` como columna FK, que el `@JoinColumn` mapea).

---

## Archivos que NO cambian

- Interfaz `ReviewDao` — firmas sin cambios
- Interfaz `ReviewService` — firmas sin cambios
- `ReviewServiceImpl` — `r.getReviewer()` / `r.getProductId()` siguen funcionando vía getters delegantes
- `RentRequestController` — `toReviewView()` llama `r.getReviewer()` → sigue funcionando
- `ReviewJpaDaoTest` — assertions sobre `review.getRentId()`, `review.getProductId()`, `review.getRating()` funcionan vía getters delegantes (sesión abierta bajo `@Transactional`)
- `ProductController`, `DashboardController`, `ReviewForm`, `ReviewView`

---

## Verificación

1. `mvn clean package` — sin errores de compilación.
2. `mvn test -pl persistence` — `ReviewJpaDaoTest` pasa (todos los paths JPQL actualizados).
3. `mvn test -pl services` — `ReviewServiceImplTest` pasa (nuevo constructor usado en helpers).
4. Iniciar Jetty (`cd webapp && mvn jetty:run`) y verificar manualmente:
   - La página de detalle de producto muestra reseñas (ratings + nombre del reviewer).
   - La página de detalle de renta muestra elegibilidad de reseña y reseña existente.
   - Enviar una nueva reseña funciona end-to-end.
