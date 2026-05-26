# [S5] Catálogo no filtra por `provider.enabled` — productos de deactivated quedan visibles — CRÍTICA

> Auditor: General Audit V2. Severidad: **CRÍTICA**. Tiempo estimado: 1-2 h.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

V24 introdujo deactivation de usuarios (`users.enabled = false`). El plan `moderation/plan_admin-moderation-and-reports.md` describe la promesa funcional "deactivated providers' products hidden from catalog and detail". Esto **no se cumple**:

- `/catalog` muestra productos de providers desactivados.
- `/products/{id}` accesible públicamente para productos de providers desactivados.
- Reviews públicas siguen visibles.
- Stats no tienen gate (relacionado con A12).

Verificación: `ProductJpaDao.java:250-280` (`buildWhereClause`) filtra solo `WHERE p.status = ?`. No hay JOIN ni WHERE sobre `users.enabled`.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:250-280` (query nativa del catálogo):
```java
final StringBuilder where = new StringBuilder(" WHERE p.status = ?");
// location, category, gender, condition, currency, query
// pero NO hay JOIN users + WHERE u.enabled
```

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:163-167` (`findByIds`):
```java
em.createQuery("FROM Product p WHERE p.id IN :ids AND p.status != :deleted", Product.class)
```
También sin filtro por provider.enabled.

## 3. OBJETIVOS DE INTERVENCIÓN

1. Catálogo público (`searchCatalog` / `findByCriteria`) JOIN `users` y filtra `u.enabled = TRUE`.
2. Vista detalle pública (`findById` cuando lo usa `ProductController.productDetail`) filtra provider.enabled.
3. Provider y ADMIN pueden ver sus propios productos / cualquier producto respectivamente. La regla solo aplica a "consumidor público no-admin".
4. Estadísticas / management views del provider mantienen acceso a sus propios productos sin gate.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Catálogo: agregar filtro en `ProductJpaDao.findByCriteria*`

ANTES:
```java
final StringBuilder where = new StringBuilder(" WHERE p.status = ?");
```

DESPUÉS:
```java
final StringBuilder where = new StringBuilder(
        " WHERE p.status = ? AND EXISTS (" +
        "   SELECT 1 FROM users u WHERE u.id = p.provider_id AND u.enabled = TRUE" +
        " )");
```

(O usar JOIN explícito si la query lo permite; `EXISTS` evita duplicación si hay otros JOINs.)

### Paso 4.2 — `findById` para vista pública

Crear un método nuevo:
```java
@Override
public Optional<Product> findVisibleById(final Long id) {
    return em.createQuery(
            "FROM Product p WHERE p.id = :id " +
            "AND p.status != :deleted " +
            "AND p.provider.enabled = TRUE", Product.class)
        .setParameter("id", id)
        .setParameter("deleted", ProductStatus.DELETED)
        .getResultList().stream().findFirst();
}
```

Mantener `findById(id)` sin filtros para uso por provider, admin, y otras paths internas.

### Paso 4.3 — `ProductService` route público vs interno

`service-contracts/.../ProductService.java`:
```java
/** Used by public catalog and detail page. Hides DELETED + deactivated providers. */
Optional<Product> findVisibleById(Long id);

/** Used by provider/admin paths. No visibility filter. */
Optional<Product> findById(Long id);
```

`ProductServiceImpl`:
- `findVisibleById` delega a `productDao.findVisibleById`.
- `findById` queda igual.

### Paso 4.4 — Controllers

`ProductController.productDetail` (vista pública):
```java
final Product product = productService.findVisibleById(id)
        .orElseThrow(() -> new ResourceNotFoundException("Product " + id));
```

`EditProductController`, `PausesController`, `AdminController.adminForce*` siguen usando `findById` (con ownership check propio).

### Paso 4.5 — Migration de catálogo (si aplica)

No hace falta migration de DB porque `users.enabled` ya existe (V24).

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# 1. El JOIN/EXISTS está en el catálogo
grep -A 5 "buildWhereClause\|p.status = " persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java | grep -i "enabled"
# (esperado: matches)

# 2. ProductService tiene findVisibleById
grep -n "findVisibleById" service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java
# (esperado: declarado e implementado)

# 3. ProductController usa findVisibleById
grep -n "findById\|findVisibleById" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java
# (esperado: findVisibleById)

# 4. Tests pasan
mvn test
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Admin desactiva provider P. Catálogo público (`/catalog`). | ✅ productos de P listados | ❌ productos de P ocultos |
| 2 | `GET /products/{id}` donde provider está deactivated | ✅ detalle visible | ❌ 404 |
| 3 | Provider P (deactivated) intenta login | (depende de S9) | (n/a — bloqueado por enabled=false) |
| 4 | ADMIN navega a `/admin/products` | ✅ ve productos de P | ✅ sigue viendo (admin bypassa) |
| 5 | Provider con cuenta activa ve sus productos en `/my-listings` | ✅ | ✅ |

### 5.3 Tests a agregar

```java
// ProductJpaDaoTest
@Test
public void testFindByCriteriaWhenProviderIsDeactivatedExcludesProduct() { ... }

@Test
public void testFindByCriteriaWhenProviderIsEnabledIncludesProduct() { ... }

@Test
public void testFindVisibleByIdWhenProviderIsDeactivatedReturnsEmpty() { ... }

@Test
public void testFindVisibleByIdWhenProviderIsEnabledReturnsProduct() { ... }
```

`populator.sql` necesita: un user enabled=false con productos ACTIVE.

## 6. RIESGOS Y EDGE CASES

- **Cache / search index:** si hay alguna cache de catálogo, hay que invalidar al deactivar un user.
- **Reviews antiguas:** las reviews escritas antes de la deactivation siguen siendo visibles en el detalle del producto. Decisión: si el producto deja de ser visible, las reviews también dejan de mostrarse. OK por consistencia.
- **Favorites:** un user con un producto favorito que ahora es invisible, ¿qué ve? Recomendación: en `FavoritesController.list` también filtrar por provider.enabled (o mostrar con tag "no disponible").

## 7. DEFINICIÓN DE HECHO

- [ ] `ProductJpaDao.findByCriteria*` filtra provider.enabled.
- [ ] `ProductJpaDao.findVisibleById` implementado.
- [ ] `ProductService.findVisibleById` en contrato + impl.
- [ ] `ProductController.productDetail` usa `findVisibleById`.
- [ ] 4 tests nuevos pasan.
- [ ] Pruebas manuales 1-5 pasan.
- [ ] `mvn test` verde.
