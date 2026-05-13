---
title: Migración FavoriteJdbcDao → FavoriteJpaDao (Hibernate)
created: 2026-05-12
updated: 2026-05-13
status: PLAN — todavía no aplicado
scope: relación @ManyToMany User → Product + DAO JPA + test renombrado
relacionado: [[plan_migracion-block-hibernate]]
---

# Migración Favorite → JPA / Hibernate

Migración del DAO de favoritos a JPA usando Hibernate como proveedor. A diferencia del piloto `Block` ([[plan_migracion-block-hibernate]]), acá la entidad central no es el favorito (no hay clase `Favorite`): la tabla `user_favorites` es una **tabla de relación pura** entre `users` y `products`, así que se modela como `@ManyToMany` **del lado del `User`** apuntando a `Product`.

Toda la infraestructura JPA (EMF, JpaTransactionManager, `hbm2ddl=validate`, dependencias) ya está configurada (migración de `Block`). Todos los IDs de schema y modelos ya están alineados a `BIGINT` ↔ `Long` (migración previa "userDao" que widenizó `users.id` + cascada de FKs entrantes y dejó `User.id` como `Long` en el modelo). Este plan solo agrega: relación `@ManyToMany` en `User`, `FavoriteJpaDao`, borra `FavoriteJdbcDao` y renombra el test.

---

## 1. Estado actual

| Pieza | Estado |
|---|---|
| Tabla `user_favorites` | `(user_id BIGINT, product_id BIGINT)` PK compuesta, FKs con `ON DELETE CASCADE`. Coincide con `User.id` Long y `Product.id` Long — no requiere migración. |
| `FavoriteDao` (interface) | `addFavorite`, `removeFavorite`, `isFavorite`, `findProductIdsByUser(Long)`, `findProductIdsByUser(Long, int, int)`. Devuelve `Set<Long>` / `Page<Long>` de **IDs**, no entidades `Product`. |
| `FavoriteJdbcDao` | `JdbcTemplate` con SELECT/INSERT/DELETE crudos. Existe-then-insert para evitar duplicados. |
| `User` (entidad JPA) | `id` y `profilePictureId` ya en `Long`. **Sin** la relación `@ManyToMany` con `Product`. |
| `Product` (entidad JPA) | Ya migrado. `id` es `Long` y columna `products.id` es `BIGINT`. |
| `FavoriteServiceImpl` | Inyecta `FavoriteDao` por interface — no cambia con la migración. |
| `FavoriteJdbcDaoTest` | 14 tests verdes contra HSQLDB. Usa fixtures de `populator.sql`. |

---

## 2. Estado objetivo

| Capa | Cambio |
|---|---|
| Schema (Flyway + `schema.sql`) | **Sin cambios.** Ya está todo `BIGINT`. |
| `User.java` | Nuevo campo `@ManyToMany(fetch = LAZY) @JoinTable(name="user_favorites", joinColumns=@JoinColumn("user_id"), inverseJoinColumns=@JoinColumn("product_id")) private List<Product> favorites = new ArrayList<>();` + getter público. Resto de `User` intacto. |
| `FavoriteJpaDao` | `@Repository` con `@PersistenceContext EntityManager`. Implementa los 5 métodos del DAO. Writes vía native query sobre `user_favorites` (no se carga la colección de `User`). Reads via JPQL navegando `u.favorites`. Paginación con patrón 1+1 (wiki §6). |
| `FavoriteJdbcDao` | **Borrado** (regla de migración: quitar el `@Repository` viejo para que Spring no encuentre dos beans para el mismo DAO). |
| `FavoriteJdbcDaoTest` | Renombrado a `FavoriteJpaDaoTest`. Los tests no cambian — siguen inyectando `FavoriteDao` por interface y assertando con `JdbcTestUtils.countRowsInTableWhere`. |
| `populator.sql` | **Sin cambios.** |

---

## 3. Cambios a aplicar

### 3.1 `models/.../User.java` — agregar relación `@ManyToMany`

```java
import javax.persistence.FetchType;
import javax.persistence.JoinColumn;
import javax.persistence.JoinTable;
import javax.persistence.ManyToMany;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "users")
public class User {

    // … campos existentes …

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "user_favorites",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "product_id")
    )
    private List<Product> favorites = new ArrayList<>();

    public List<Product> getFavorites() {
        return favorites == null ? Collections.emptyList() : Collections.unmodifiableList(favorites);
    }

    // … resto …
}
```

Decisiones:

- **Lado del `User`** porque el dominio es "los favoritos de un usuario". `Product` no necesita exponer "quiénes me marcaron favorito" — sería data sensible y no se usa en la app.
- **`fetch = LAZY`** obligatorio por la regla del proyecto (wiki §2). Nunca se carga la lista entera al hidratar un `User`.
- **`List<Product>`** y no `Set<Product>`: alinea con el estilo del resto del codebase (colecciones JPA como `List` con `new ArrayList<>()`). El PK compuesto `(user_id, product_id)` ya garantiza unicidad a nivel BD.
- **Sin `cascade`**: borrar un `User` no debe borrar los `Product`. El `ON DELETE CASCADE` de las FKs cubre la limpieza de filas en `user_favorites` automáticamente, sin necesidad de cascadear desde JPA.
- **Sin `orphanRemoval`**: aplicable a relaciones donde la entidad "débil" no puede existir sin la fuerte — no es el caso, un `Product` existe sin ser favorito de nadie.
- **Builder de `User`**: dejar el campo fuera del builder. La relación se manipula vía `FavoriteJpaDao`, no construyendo un `User` con favoritos preseteados.
- **Tipos limpios**: `user_favorites.user_id` BIGINT ↔ `User.id` Long, `user_favorites.product_id` BIGINT ↔ `Product.id` Long. Sin necesidad de `columnDefinition` ni conversiones.

### 3.2 `persistence/.../FavoriteJpaDao.java` — nuevo

```java
package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
public class FavoriteJpaDao implements FavoriteDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public void addFavorite(final Long userId, final Long productId) {
        // INSERT idempotente: WHERE NOT EXISTS evita duplicar la fila si ya está.
        // Usamos native query para no cargar la colección @ManyToMany del User
        // (cargarla sería N elementos para insertar uno).
        em.createNativeQuery(
                "INSERT INTO user_favorites (user_id, product_id) " +
                "SELECT :uid, :pid WHERE NOT EXISTS (" +
                "  SELECT 1 FROM user_favorites WHERE user_id = :uid AND product_id = :pid)")
                .setParameter("uid", userId)
                .setParameter("pid", productId)
                .executeUpdate();
    }

    @Override
    public void removeFavorite(final Long userId, final Long productId) {
        em.createNativeQuery(
                "DELETE FROM user_favorites WHERE user_id = :uid AND product_id = :pid")
                .setParameter("uid", userId)
                .setParameter("pid", productId)
                .executeUpdate();
    }

    @Override
    public boolean isFavorite(final Long userId, final Long productId) {
        // JPQL navegando la relación @ManyToMany: COUNT no carga la colección.
        final Long count = em.createQuery(
                "SELECT COUNT(p) FROM User u JOIN u.favorites p " +
                "WHERE u.id = :uid AND p.id = :pid", Long.class)
                .setParameter("uid", userId)
                .setParameter("pid", productId)
                .getSingleResult();
        return count != null && count > 0;
    }

    @Override
    public Set<Long> findProductIdsByUser(final Long userId) {
        final List<Long> ids = em.createQuery(
                "SELECT p.id FROM User u JOIN u.favorites p " +
                "WHERE u.id = :uid ORDER BY p.id ASC", Long.class)
                .setParameter("uid", userId)
                .getResultList();
        return new LinkedHashSet<>(ids);
    }

    @Override
    public Page<Long> findProductIdsByUser(final Long userId, final int pageNumber, final int pageSize) {
        // Total
        final Long total = em.createQuery(
                "SELECT COUNT(p) FROM User u JOIN u.favorites p WHERE u.id = :uid", Long.class)
                .setParameter("uid", userId)
                .getSingleResult();
        final long totalCount = total != null ? total : 0L;

        if (totalCount == 0L) {
            return new Page<>(Collections.emptyList(), pageNumber, pageSize, totalCount);
        }

        // Patrón 1+1 (wiki §6). Native para los IDs paginados sobre la tabla join directa.
        // La query nativa devuelve Number (no Long) — convertir con Number::longValue (wiki §1).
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
        return new Page<>(ids, pageNumber, pageSize, totalCount);
    }
}
```

Decisiones:

- **Writes via native SQL.** El alternativo "JPA-idiomático" sería `em.find(User.class, uid).getFavorites().add(em.getReference(Product.class, pid))` confiando en dirty checking. Pero eso fuerza a Hibernate a cargar la lista entera del usuario (para detectar cambios en la colección) — N filas para insertar una. La native query es O(1) y se alinea con el patrón del proyecto (los `UPDATE` en `UserJpaDao` también van por JPQL/native explícito, no por dirty checking). La `@ManyToMany` sigue siendo útil para los reads.
- **`addFavorite` idempotente** vía `WHERE NOT EXISTS`. Replica la semántica del `FavoriteJdbcDao` (existe-then-insert) en una sola query atómica, sin race entre el SELECT y el INSERT.
- **`isFavorite` via JPQL `COUNT`** sobre `u.favorites` — no carga la colección.
- **`findProductIdsByUser(userId)`** via JPQL proyectando solo `p.id`. Sin cargar entidades `Product`.
- **`findProductIdsByUser` paginado** sigue el patrón 1+1 (wiki §6): native query para los IDs paginados (la table join es plana y no requiere navegar entidades). El resultset viene como `Number` (regla wiki §1 sobre queries nativas) y se mapea con `Number::longValue`.
- **Sin `@Transactional`** en el DAO (regla del proyecto: vive en el service).

### 3.3 Borrar `FavoriteJdbcDao.java`

Una vez compila `FavoriteJpaDao`, eliminar `persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java`. Spring no debe encontrar dos `@Repository` implementando `FavoriteDao` (checklist §8 de la wiki).

### 3.4 Renombrar `FavoriteJdbcDaoTest` → `FavoriteJpaDaoTest`

```
persistence/src/test/java/ar/edu/itba/paw/persistence/FavoriteJdbcDaoTest.java
  → persistence/src/test/java/ar/edu/itba/paw/persistence/FavoriteJpaDaoTest.java
```

Contenido del test: **sin cambios funcionales**. El test ya:
- Inyecta `FavoriteDao` por interface (`@Autowired private FavoriteDao favoriteDao`).
- Assertea estado persistido con `JdbcTestUtils.countRowsInTableWhere(...)`.
- Lee fixtures de `populator.sql`.

Spring resolverá el bean al `FavoriteJpaDao` automáticamente. Solo se renombra la clase para reflejar el cambio de implementación.

---

## 4. Verificación

```bash
mvn test -pl persistence -Dtest=FavoriteJpaDaoTest   # 14 verdes, mismo populator
mvn test                                              # toda la batería sigue verde
cd webapp && mvn jetty:run                            # arranca, Hibernate validate OK
curl http://localhost:8080/favorites                  # con sesión: HTTP 200, render correcto
```

Smoke en la UI:
1. Loguearse, ir a un producto, marcar favorito → ver la fila en `user_favorites`.
2. `/favorites` lista el producto.
3. Desmarcar → la fila desaparece.
4. Marcar dos veces seguidas → no se duplica (idempotencia del INSERT).

---

## 5. Archivos tocados (referencia)

```
models/src/main/java/ar/edu/itba/paw/models/User.java                                     -- + @ManyToMany favorites + getter
persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java                 -- nuevo
persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java                -- borrado
persistence/src/test/java/ar/edu/itba/paw/persistence/FavoriteJdbcDaoTest.java            -- renombrado a FavoriteJpaDaoTest.java (mismo contenido)
```

**Sin tocar:** `schema.sql`, `populator.sql`, ninguna migración Flyway nueva, ningún `pom.xml`, ni el resto de `User.java`.
