# Plan: Favoritos de usuario

Permitir que un usuario logueado guarde publicaciones como "favoritas", las vea en una pantalla dedicada `/favorites` y las identifique en el catálogo. El toggle de estado vive en la **pantalla de detalle del producto**; en las cards del catálogo y en la pantalla de favoritos sólo se muestra un **ícono indicador** (no es accionable).

---

## Decisiones tomadas

| Tema | Decisión |
|---|---|
| ¿Quién puede favoritar? | Sólo usuarios autenticados. Spring Security ya cubre `/favorites/**` con `hasRole("USER")`. |
| ¿Puede el dueño favoritar su propio producto? | No. Se valida en `FavoriteServiceImpl` (lanza `ForbiddenException`). |
| Toggle | Vive sólo en `/products/{id}` (detalle). Las cards del catálogo y de `/favorites` muestran sólo un ícono indicador. |
| Idempotencia del add | Sí — `addFavorite` ignora `DuplicateKeyException` (PK ya existe). |
| Idempotencia del remove | Sí — `DELETE` sobre fila inexistente no rompe. |
| Redirect post-acción | Honrar `Referer` **sólo** si empieza con `/` (mismo origen). Fallback: `/products/{id}` para add, `/favorites` para remove. |
| Orden en `/favorites` | Por `product_id DESC` (proxy aproximado de "más reciente"). Si más adelante se quiere "más recientemente favoriteado", agregar columna `created_at` a `user_favorites`. |
| Feedback al usuario | Toasts vía `RedirectAttributes.addFlashAttribute` + spans `rts-flash` (mismo patrón que login/profile). Renderizados en `detail.jsp` y `favorites.jsp`. |
| i18n | 3 idiomas: es (default), en, fr. Claves `favorite.add`, `favorite.remove`, `favorite.indicator`, `favorite.flash.added`, `favorite.flash.removed`, `myFavorites.*`, `navbar.favorites`. |

---

## Fases

### Fase 1 — Base de datos
**Crear:** `persistence/src/main/resources/db/migration/V10__add_user_favorites.sql`

```sql
CREATE TABLE user_favorites (
    user_id    INTEGER NOT NULL,
    product_id INTEGER NOT NULL,
    PRIMARY KEY (user_id, product_id),
    FOREIGN KEY (user_id)    REFERENCES users(id)    ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
);
```

**Modificar:** `persistence/src/test/resources/schema.sql` — replicar la tabla sin FKs (mismo patrón que el resto del schema de test).

### Fase 2 — Persistencia
**Nuevo:** `persistence-contracts/.../FavoriteDao.java` con cuatro métodos: `addFavorite`, `removeFavorite`, `isFavorite`, `findProductIdsByUser`.

**Nuevo:** `persistence/.../FavoriteJdbcDao.java` — `JdbcTemplate` + `SimpleJdbcInsert("user_favorites")`. `addFavorite` swallowea `DuplicateKeyException` para idempotencia.

**Modificar:** `PublicationDao` / `PublicationJdbcDao` — agregar `findByIds(Collection<Long>)` para resolver las publicaciones favoritas en una sola query (filtra `DELETED`, incluye precio actual e imágenes via batch). El service re-ordena el resultado según el orden del input para preservar consistencia.

**Tests:** `FavoriteJdbcDaoTest` con AAA + `JdbcTestUtils.countRowsInTable` para los seis casos (add/remove × {favorited, not favorited}, isFavorite × 2, findProductIdsByUser × 2).

### Fase 3 — Servicio
**Nuevo:** `service-contracts/.../FavoriteService.java` con `addFavorite`, `removeFavorite`, `isFavorite`, `getFavorites` (resuelve a `List<Publication>`), `getFavoriteProductIds` (Set de IDs, para que el catálogo decida qué cards muestran el ícono).

**Nuevo:** `services/.../FavoriteServiceImpl.java`. Reglas de negocio:
- `addFavorite`: rechaza si la publicación no existe (`ResourceNotFoundException`) o si el usuario es el dueño (`ForbiddenException`).
- `getFavorites`: pide los IDs al `FavoriteDao` y resuelve via `publicationDao.findByIds`.

**Tests:** `FavoriteServiceImplTest` con Mockito + AAA. Cubre owner-self-fav, producto inexistente, isFavorite × 2, getFavorites con/sin favoritos.

### Fase 4 — Controllers
**Nuevo:** `FavoritesController` con tres endpoints:
- `GET /favorites` → vista `favorites/favorites.jsp`.
- `POST /favorites/{productId}/add` → redirect a Referer si es path relativo, fallback `/products/{productId}`.
- `POST /favorites/{productId}/remove` → redirect a Referer si es path relativo, fallback `/favorites`.

**Modificar:** `CatalogController` — inyectar `FavoriteService`, exponer `favoriteProductIds` al modelo cuando hay `loggedUser`.

**Modificar:** `ProductController` — inyectar `FavoriteService`, exponer `isFavorite` al modelo cuando el usuario logueado no es el dueño.

### Fase 5 — Vistas / tags / CSS
**Modificar:** `WEB-INF/tags/product-card.tag` — agregar atributo `isFavorite`. Si `true`, renderizar un **ícono indicador** (no accionable) `bi-heart-fill` posicionado absolute. **Sin botón ni form** — el toggle vive en `/products/{id}`.

**Modificar:** `WEB-INF/views/products/detail.jsp` — al lado del condition-badge, mostrar un botón-form `bi-heart`/`bi-heart-fill` que postea a `/favorites/{id}/add|remove`. Sólo se renderiza si hay `loggedUser` y no es el dueño.

**Modificar:** `WEB-INF/views/catalog/catalog.jsp` — pasar `isFavorite="${favoriteProductIds.contains(publication.id)}"` a la card.

**Nuevo:** `WEB-INF/views/favorites/favorites.jsp` — listado tipo grid de cards (sin pasar `isFavorite`, ya que en el contexto de "Mis favoritos" el ícono sería redundante).

**Modificar:** `WEB-INF/tags/navbar.tag` — agregar entrada "Mis favoritos" en el dropdown de perfil.

**Modificar:** `css/cards.css` — `.product-card__favorite-badge` (posición absolute top-left, círculo color cyan-soft).

**Modificar:** `css/colors.css` — tokens `--cyan-soft-*`.

**Modificar:** `css/buttons.css` — variante `.btn-cyan-soft-custom` para el toggle del detail.

### Fase 6 — i18n
Agregar a los tres `messages*.properties`:
- `navbar.favorites`
- `favorite.add` / `favorite.remove`
- `myFavorites.title` / `myFavorites.empty.title` / `myFavorites.empty.desc` / `myFavorites.empty.cta`

---

## Seguridad

- Spring Security cubre `/favorites/**` (cae bajo `anyRequest().hasRole("USER")`).
- CSRF: forms incluyen `${_csrf}` (mismo patrón que el resto de la app).
- Open redirect: `Referer` se acepta sólo si empieza con `/` — caso contrario se usa el fallback fijo del endpoint.

## Invariantes que NO se tocan

- `Publication` siempre tiene `currentPrice` (usado en las cards).
- `findByIds` filtra `DELETED` para no mostrar productos borrados; productos `PAUSED` sí aparecen en `/favorites` (decisión: el usuario favorito un producto, conviene mostrárselo aunque esté pausado para que sepa el estado).
