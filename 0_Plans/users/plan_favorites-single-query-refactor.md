---
title: Refactor — `FavoriteServiceImpl.getFavorites` en 1 query JPQL
created: 2026-05-13
status: PLAN — todavía no aplicado
scope: cambiar el contrato del `FavoriteDao` para devolver `Product` directo y eliminar la segunda query del service
dependencias: [[plan_migracion-favorite-hibernate]] aplicado
---

# Refactor — `getFavorites` con 1 sola query

Una vez aplicada la migración de Favorite a JPA ([[plan_migracion-favorite-hibernate]]), el `FavoriteServiceImpl.getFavorites(userId, page)` sigue haciendo **2 viajes a la BD**:

1. `favoriteDao.findProductIdsByUser(userId, page, size)` → devuelve `Page<Long>` con los IDs paginados.
2. `productService.findByIds(idPage.getContent())` → trae los `Product` enteros por esos IDs.

Con `User.favorites` ya modelada como `@ManyToMany`, se puede navegar la relación en una sola JPQL y devolver `Page<Product>` directo. Este plan reescribe el DAO y el service para usar una sola query.

---

## 1. Estado actual (post-migración Favorite a JPA)

```java
// FavoriteServiceImpl.getFavorites
final Page<Long> idPage = favoriteDao.findProductIdsByUser(userId, page, FAVORITES_PAGE_SIZE);
if (idPage.getContent().isEmpty()) {
    return new Page<>(Collections.emptyList(), idPage.getPageNumber(), idPage.getPageSize(), idPage.getTotalCount());
}
final List<Product> products = productService.findByIds(idPage.getContent());
return new Page<>(products, idPage.getPageNumber(), idPage.getPageSize(), idPage.getTotalCount());
```

Costo: 1 query nativa para IDs paginados + 1 JPQL para hidratar `Product`. Para una página de 12 productos → 2 round-trips a la BD por cada listado de favoritos.

---

## 2. Estado objetivo

```java
// FavoriteServiceImpl.getFavorites
return favoriteDao.findFavoritesByUser(userId, page, FAVORITES_PAGE_SIZE);
```

Una sola query JPQL en el DAO con patrón 1+1 (wiki §6): native query para los IDs paginados + JPQL `FROM Product p WHERE p.id IN :ids ORDER BY p.id ASC` para traer las entidades. El service queda como passthrough.

---

## 3. Cambios a aplicar

### 3.1 `persistence-contracts/.../FavoriteDao.java` — nuevo método

Agregar al interface:

```java
Page<Product> findFavoritesByUser(Long userId, int pageNumber, int pageSize);
```

Decidir si **reemplaza** o **convive con** `findProductIdsByUser(Long, int, int)`:

- Si el `Set<Long> findProductIdsByUser(Long)` (sin paginación) sigue siendo útil para el catálogo (highlighting de favoritos), **mantenerlo**.
- Si la única forma de uso del paginado era a través del service, **borrar** `findProductIdsByUser(Long, int, int)` y dejar solo el nuevo.

Verificar con `grep -rn "findProductIdsByUser" services/ webapp/` antes de borrar.

### 3.2 `persistence/.../FavoriteJpaDao.java` — implementar el nuevo método

```java
@Override
public Page<Product> findFavoritesByUser(final Long userId, final int pageNumber, final int pageSize) {
    final Long total = em.createQuery(
            "SELECT COUNT(p) FROM User u JOIN u.favorites p WHERE u.id = :uid", Long.class)
            .setParameter("uid", userId)
            .getSingleResult();
    final long totalCount = total != null ? total : 0L;

    if (totalCount == 0L) {
        return new Page<>(Collections.emptyList(), pageNumber, pageSize, totalCount);
    }

    // Patrón 1+1 (wiki §6): native para IDs paginados, JPQL para hidratar.
    @SuppressWarnings("unchecked")
    final List<Number> rawIds = em.createNativeQuery(
            "SELECT product_id FROM user_favorites " +
            "WHERE user_id = :uid ORDER BY product_id ASC")
            .setParameter("uid", userId)
            .setFirstResult(Math.max(0, (pageNumber - 1) * pageSize))
            .setMaxResults(pageSize)
            .getResultList();

    if (rawIds.isEmpty()) {
        return new Page<>(Collections.emptyList(), pageNumber, pageSize, totalCount);
    }

    final List<Long> ids = rawIds.stream().map(Number::longValue).collect(Collectors.toList());

    // Query 2: entidades Product en el mismo orden.
    final List<Product> content = em.createQuery(
            "FROM Product p WHERE p.id IN :ids ORDER BY p.id ASC", Product.class)
            .setParameter("ids", ids)
            .getResultList();

    return new Page<>(content, pageNumber, pageSize, totalCount);
}
```

Notas:
- Mismo `ORDER BY product_id ASC` en ambas queries (regla wiki §6).
- Sigue siendo 1+1 queries, **pero la diferencia importante** es que ahora el service deja de orquestar dos servicios distintos (`favoriteDao` + `productService`) — todo el conocimiento de cómo cargar favoritos vive en el DAO.

### 3.3 `services/.../FavoriteServiceImpl.java` — passthrough

```java
@Transactional(readOnly = true)
@Override
public Page<Product> getFavorites(final Long userId, final int pageNumber) {
    final int page = pageNumber >= 1 ? pageNumber : 1;
    return favoriteDao.findFavoritesByUser(userId, page, FAVORITES_PAGE_SIZE);
}
```

Quitar la dependencia de `ProductService` del constructor si ya no se usa para nada más (chequear los otros métodos del service primero).

> Por `docs/testing.md`: un método de service que es passthrough al DAO **no se testea**. El test correspondiente (`testGetFavoritesWhenNoFavoritesReturnsEmptyPage`, `testGetFavoritesReturnsPage`, etc. en `FavoriteServiceImplTest`) se borra; la cobertura pasa al test del DAO.

### 3.4 Tests

**Persistencia (`FavoriteJpaDaoTest`):** agregar los 8 escenarios de paginación de `docs/testing.md` (Pagination Tests) para `findFavoritesByUser`, assertando metadata + contenido exacto de `Product`.

**Service (`FavoriteServiceImplTest`):** borrar los tests del `getFavorites` (el método queda passthrough). Si `removeFavorite`, `addFavorite`, `isFavorite`, `findFavoriteStatus` ya están cubiertos, no agregar nada nuevo.

---

## 4. Verificación

```bash
mvn test -pl persistence -Dtest=FavoriteJpaDaoTest   # tests viejos + 8 nuevos de paginación
mvn test -pl services -Dtest=FavoriteServiceImplTest # menos tests, ninguno roto
mvn test                                              # toda la batería verde
```

Smoke en la UI:
1. `/favorites` lista paginada con productos.
2. Cambiar de página preserva favoritos y orden.
3. Marcar/desmarcar funciona igual que antes.

---

## 5. Archivos tocados (referencia)

```
persistence-contracts/.../FavoriteDao.java                              -- + findFavoritesByUser(...), eventual remove de findProductIdsByUser paginado
persistence/.../FavoriteJpaDao.java                                     -- impl nueva
services/.../FavoriteServiceImpl.java                                   -- getFavorites pasa a passthrough
services/test/.../FavoriteServiceImplTest.java                          -- borrar tests de getFavorites
persistence/test/.../FavoriteJpaDaoTest.java                            -- agregar 8 escenarios de paginación para findFavoritesByUser
```
