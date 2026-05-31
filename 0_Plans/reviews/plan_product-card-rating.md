# Plan — Bloque de calificación con estrellas en `product-card.tag` (`@Formula`)

**Tipo:** Feature
**Tópico:** `reviews/`
**Estado:** Propuesto (no implementado) — **dividido en fases incrementales** (ver §B).
**Enfoque elegido:** `@Formula` de Hibernate (campos derivados en `Product`). Decidido con el usuario sobre "columna desnormalizada manual" (patrón penalizado por la cátedra) y "batch-map cableado en 7 vistas" (más fricción).

---

## A. Contexto

### A.1 Objetivo

Mostrar en `WEB-INF/tags/product-card.tag`, **debajo del título y antes del subtítulo (categoría/marca)**, un bloque de reputación:

- **Con reseñas:** 5 estrellas rellenas/vacías según el promedio (1–5), el promedio con un decimal (ej. `4.5`) y la cantidad entre paréntesis (ej. `(12 reseñas)`).
- **Sin reseñas:** 5 estrellas vacías/grises + **"Sin reseñas aún"** (es / en / fr) en lugar del número y el conteo.

Decisiones del usuario que enmarcan el plan:
- **Enfoque:** `@Formula` (el rating viaja con el `Product`).
- **Alcance:** solo **mostrar** (no se pide ordenar/filtrar el catálogo por rating en este plan).
- **Reviews:** **solo-insert** (no se editan ni borran) — confirmado en el código.

### A.2 Por qué `@Formula` y no una columna manual

`docs/correcciones-cohorte.md` §4.1 / `docs/anti-patterns.md` penalizan exactamente "contador modificado por varios DAOs" (el fix recomendado **es** `@Formula`) y "una tabla modificada por más de un DAO" (escribir `products` desde el flujo de reviews). `@Formula` es derivado, calculado on-read: siempre correcto, sin migración, sin backfill, sin escribir `products` desde reviews, y **sin** que `ProductService` dependa de `ReviewService` (evita el ciclo `ProductService → ReviewService → RentService → ProductService`).

`models` ya depende de `hibernate-core` (5.6.15.Final, parent) ⇒ `org.hibernate.annotations.Formula` disponible **sin tocar ningún pom**. Sería el primer uso de `@Formula` en el proyecto (avalado por los docs).

### A.3 La sutileza clave: arrastrar el valor a través de `rebuild`

Todos los caminos que llevan un `Product` a la card pasan por `ProductServiceImpl.rebuild(...)`, que hidrata `images`/`effectivePrice` construyendo **un `new Product(...)` vía constructor**. Hibernate puebla los `@Formula` en la entidad cargada (`shell`), pero el `rebuild` no los copia ⇒ se perderían (`rating=0.0/ratingCount=0`). **Por eso la Fase 4 hace que `rebuild` copie los derivados del `shell`.**

---

## B. Fases de implementación

Cada fase es un incremento que **compila y deja la suite verde** y tiene un *Definition of Done (DoD)* verificable. Orden recomendado abajo; las dependencias permiten reordenar las independientes (6, 7).

> Convención: una fase = un commit lógico. No se commitea hasta que el usuario lo pida.

| # | Fase | Depende de | Independiente |
|---|---|---|---|
| 1 | Modelo: campos `@Formula` + accessors | — | |
| 2 | Test de persistencia (gate del SQL) | 1 | |
| 3 | *(Opcional)* Fixture de promedio fraccional + assert | 2 | |
| 4 | Servicio: `rebuild` arrastra el rating | 1 | |
| 5 | Test de servicio: `rebuild` preserva el rating | 4 | |
| 6 | i18n (2 claves ×3 idiomas) | — | ✅ |
| 7 | CSS en `cards.css` | — | ✅ |
| 8 | Tag: taglib `fmt` + rama "con reseñas" | 1 (4 para valores correctos), 6, 7 | |
| 9 | Tag: rama empty-state ("Sin reseñas aún") | 8 | |
| 10 | Verificación end-to-end | todas | |

---

### Fase 1 — Modelo: campos `@Formula` + accessors

**Archivos:** `models/src/main/java/ar/edu/itba/paw/models/Product.java`

**Cambio:**
```java
import org.hibernate.annotations.Formula;

// Notas del @Formula (decisión registrada):
//  - `id` va SIN calificar a propósito: Hibernate califica las columnas peladas
//    del @Formula con el alias de la entidad raíz (-> product0_.id), lo que a la
//    vez correlaciona con products y elimina la ambigüedad. NO usar `products.id`:
//    la tabla raíz queda aliaseada y su nombre original queda oculto -> rompería.
//  - AVG(rv.rating * 1.0) fuerza promedio en punto flotante: en HSQLDB AVG sobre
//    columna entera (rating es SMALLINT) trunca; el *1.0 lo evita y se comporta
//    igual en PostgreSQL. COALESCE(...,0) para productos sin reseñas.
@Formula("(SELECT COALESCE(AVG(rv.rating * 1.0), 0) " +
         "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id " +
         "  WHERE rt.product_id = id)")
private double rating;

@Formula("(SELECT COUNT(*) " +
         "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id " +
         "  WHERE rt.product_id = id)")
private long ratingCount;
```
Accessors + setter de copia (lo usa solo `rebuild`; `@Formula` es read-only para Hibernate ⇒ el setter solo muta en memoria, nunca se persiste; consistente con `docs/architecture.md`):
```java
public double getRating()      { return rating; }
public long   getRatingCount() { return ratingCount; }
public boolean hasReviews()    { return ratingCount > 0; }

public void setRatingSummary(final double rating, final long ratingCount) {
    this.rating = rating;
    this.ratingCount = ratingCount;
}
```
`equals`/`hashCode` (por `id`) no se tocan.

**Verificación (DoD):** `mvn -pl models clean compile` verde. Nada consume los campos todavía (no cambia comportamiento).

---

### Fase 2 — Test de persistencia: el `@Formula` carga valores correctos (gate del SQL)

Valida en HSQLDB que el subselect corre y trae los valores correctos — **caza los riesgos #1 (correlación `id` ambigua) y #2 (truncamiento de `AVG`) antes de tocar la UI.** Read-only: **sin inserts en Arrange, solo `populator.sql`**; constantes para ids/valores.

**Archivos:** test del DAO de `Product` (`persistence/src/test/java/ar/edu/itba/paw/persistence/Product*DaoTest.java`).

Mapeo actual (reviews → rents → product): producto **1** = ratings `3,5,4` ⇒ `4.0`/`3`; producto **2** = sin reseñas ⇒ `0.0`/`0`.

**Tests:**
1. `testFindByIdWhenProductHasReviewsLoadsRatingAndCount` → cargar producto 1; assert `getRating()==4.0`, `getRatingCount()==3`.
2. `testFindByIdWhenProductHasNoReviewsLoadsZeroRating` → cargar producto 2; assert `getRating()==0.0`, `getRatingCount()==0` (verifica `COALESCE`).

**Verificación (DoD):** `mvn -pl persistence test -Dtest=Product*DaoTest` verde. El `id` pelado depende de que Hibernate lo califique con el alias raíz (decisión registrada en la Fase 1). Si NO lo calificara dentro del subselect, como `reviews` y `rents` tienen ambas columna `id`, la base tira **error de "columna id ambigua"** y la carga del producto falla → **acá explota** (no es corrupción silenciosa). Recomendado: correr con `hibernate.show_sql=true` para ver el SQL generado y confirmar que el `id` salió como `product0_.id`. Si fallara, recién ahí reestructurar el formula (no usar `products.id`).

---

### Fase 3 — *(Opcional)* Fixture de promedio fraccional + assert

Hoy todos los promedios del populator dan enteros (4.0) ⇒ un bug de truncamiento de `AVG` **no se detectaría**. Esta fase agrega un caso fraccional.

**Archivos:** `persistence/src/test/resources/populator.sql` (+ el test de la Fase 2).

**⚠️ BLOQUEADO (hallazgo durante la implementación) — recomendado SALTEAR.** El fixture planeado (reseña en rent 26) **colisiona** con `ReviewJpaDaoTest`: el rent 26 es `POPULATOR_ELIGIBLE_RENT_ID` y el producto 16 es `POPULATOR_ELIGIBLE_PRODUCT_ID`, usados por `testIsEligibleForReviewWhenEligibleReturnsTrue` y `findEligibleRentForReview` (esperan que el rent 26 sea elegible = `RETURNED` y **sin** reseña). Agregarle una reseña lo vuelve inelegible → rompe esos tests.

Tampoco hay un slot limpio: los únicos rents `RETURNED` son el 26 (fixture de elegibilidad, intocable) y el 27 (ya reseñado). Las alternativas son invasivas:
- cambiar un rating existente rompe el test de la Fase 2 y el `testFindAverageRatingByProductId...` de `ReviewJpaDaoTest`;
- agregar un rent `RETURNED` + block + reseña nuevos ripplea sobre los conteos fijos de `ProductJpaDaoTest` (`TOTAL_PRODUCTS`, etc.) y `RentJpaDaoTest`.

**Decisión:** el `AVG(rv.rating * 1.0)` ya es la defensa contra truncamiento y la Fase 2 confirmó que el `@Formula` devuelve `double` correcto, así que esta fase se **omite** salvo pedido explícito. Si se hiciera, requiere la expansión grande de populator + arreglar los asserts de conteo dependientes.

---

### Fase 4 — Servicio: `rebuild` arrastra el rating

**Archivos:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java`

**Cambio** (helper privado `rebuild(...)`, ~líneas 671–678; el overload de 3 args delega en este ⇒ un solo cambio cubre todos los caminos):
```java
final Product rebuilt = new Product(shell.getId(), shell.getProvider(), shell.getTitle(),
        shell.getDescription(), shell.getLocation(), shell.getCondition(),
        shell.getSize(), shell.getBrand(), shell.getGender(), shell.getCategory(),
        shell.getStatus(), images, effectivePrice, defaultPrice, effectiveSpecialPrices);
rebuilt.setRatingSummary(shell.getRating(), shell.getRatingCount());
return rebuilt;
```
`ProductServiceImpl` **NO** inyecta `ReviewService` (sin ciclo). El `shell` viene de Hibernate con el `@Formula` ya poblado.

**Verificación (DoD):** `mvn -pl services clean compile` verde + `mvn clean compile` (multi-módulo) verde.

---

### Fase 5 — Test de servicio: `rebuild` preserva el rating

`rebuild` arrastrando el rating es la lógica que se rompe en silencio si se olvida ⇒ se asegura con un test. Mockito sobre los DAOs/servicios (sin `Mockito.verify`; assert del valor de retorno — `docs/testing.md`).

**Archivos:** `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java`

**Test:** `testFindByIdsPreservesRatingFromLoadedEntity` → el mock de `productDao.findByIds(...)` devuelve un shell con `setRatingSummary(4.5, 2)`; mockear `productImageService`/`priceService` con vacíos; tras `productService.findByIds(...)`, assert que el `Product` devuelto tiene `getRating()==4.5` y `getRatingCount()==2`.

**Verificación (DoD):** `mvn -pl services test -Dtest=ProductServiceImplTest` verde.

---

### Fase 6 — i18n (2 claves nuevas ×3 idiomas) · *independiente*

`reviews.count.single`/`many` **ya existen** y se reusan. Solo se agregan 2 claves.

**Archivos:** `webapp/src/main/resources/i18n/messages.properties`, `messages_en.properties`, `messages_fr.properties` (confirmar que `messages_es.properties` existe, aunque herede del default).

```properties
# messages.properties (es, default)
productCard.reviews.none=Sin reseñas aún
productCard.rating.aria=Calificación: {0} de 5
# messages_en.properties
productCard.reviews.none=No reviews yet
productCard.rating.aria=Rating: {0} out of 5
# messages_fr.properties
productCard.reviews.none=Pas encore d''avis
productCard.rating.aria=Note : {0} sur 5
```

**Verificación (DoD):** las 2 claves presentes en `messages`, `_en`, `_fr`; `_es` existe. (No cambia render aún.)

---

### Fase 7 — CSS en `cards.css` · *independiente*

`reviews.css` solo se carga en `detail.jsp`; se definen clases propias en `cards.css` (global, cargado en `layout/head.jsp`). Sin `!important`, con variables del design system.

**Archivos:** `webapp/src/main/webapp/css/cards.css`

```css
.product-card__rating { display: inline-flex; align-items: center; gap: 0.35rem; margin-bottom: 0.35rem; }
.product-card__rating-stars { display: inline-flex; gap: 0.05rem; }
.product-card__rating-star { font-size: 0.95rem; color: var(--color-accent-hover); }
.product-card__rating-stars--empty .product-card__rating-star { color: var(--color-text-muted); }
.product-card__rating-score { font-weight: 700; font-size: 0.9rem; color: var(--color-text); }
.product-card__rating-count,
.product-card__rating-none { font-size: 0.8rem; color: var(--color-text-muted); }
```

**Verificación (DoD):** clases definidas; confirmar que `--color-accent-hover` / `--color-text-muted` / `--color-text` existen en `colors.css`. (Sin uso aún hasta la Fase 8.)

---

### Fase 8 — Tag: taglib `fmt` + rama "con reseñas"

**Archivos:** `webapp/src/main/webapp/WEB-INF/tags/product-card.tag`

**Cambio 8.1** — agregar taglib (tope del archivo):
```jsp
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
```
**Cambio 8.2** — mensaje pre-resuelto (junto a los otros `<spring:message ... var=...>`):
```jsp
<spring:message code="reviews.count.single" var="pcReviewsCountSingle"/>
```
**Cambio 8.3** — bloque entre `</h3>` (cierre del título, ~línea 144) y el `<c:set var="resolvedSubtitle">` (~línea 146), **solo la rama con reseñas** (el caso 0 se agrega en la Fase 9):
```jsp
<%-- Reputación: el rating viaja con el Product (@Formula). --%>
<div class="product-card__rating">
    <c:if test="${publication.ratingCount > 0}">
        <spring:message code="productCard.rating.aria" arguments="${publication.rating}" var="pcRatingAria"/>
        <span class="product-card__rating-stars" aria-label="${pcRatingAria}">
            <c:forEach var="i" begin="1" end="5">
                <i class="bi ${i le publication.rating ? 'bi-star-fill' : 'bi-star'} product-card__rating-star" aria-hidden="true"></i>
            </c:forEach>
        </span>
        <span class="product-card__rating-score">
            <fmt:formatNumber value="${publication.rating}" minFractionDigits="1" maxFractionDigits="1"/>
        </span>
        <span class="product-card__rating-count">
            (<c:choose>
                <c:when test="${publication.ratingCount == 1}"><c:out value="${pcReviewsCountSingle}"/></c:when>
                <c:otherwise>
                    <spring:message code="reviews.count.many" arguments="${publication.ratingCount}" var="pcReviewsCountMany"/>
                    <c:out value="${pcReviewsCountMany}"/>
                </c:otherwise>
            </c:choose>)
        </span>
    </c:if>
</div>
```

**Verificación (DoD):** levantar la app (`mvn jetty:run`) → en el catálogo, los productos **con** reseñas muestran estrellas + promedio (1 decimal) + `(N reseñas)`; los productos sin reseñas no muestran nada todavía (se completa en la Fase 9). Sin lógica de negocio en el tag; `<c:out>` en textos; `aria-label` por `<spring:message>`.

---

### Fase 9 — Tag: rama empty-state ("Sin reseñas aún")

**Archivos:** `webapp/src/main/webapp/WEB-INF/tags/product-card.tag`

**Cambio 9.1** — mensaje pre-resuelto (tope):
```jsp
<spring:message code="productCard.reviews.none" var="pcReviewsNone"/>
```
**Cambio 9.2** — convertir el `<c:if>` de la Fase 8 en `<c:choose>` agregando el `<c:otherwise>`:
```jsp
<c:otherwise>
    <span class="product-card__rating-stars product-card__rating-stars--empty" aria-hidden="true">
        <c:forEach var="i" begin="1" end="5"><i class="bi bi-star product-card__rating-star"></i></c:forEach>
    </span>
    <span class="product-card__rating-none"><c:out value="${pcReviewsNone}"/></span>
</c:otherwise>
```
(El `<c:if test="${publication.ratingCount > 0}">` pasa a `<c:when test="...">` dentro de un `<c:choose>`.)

**Verificación (DoD):** en el catálogo, los productos **sin** reseñas muestran 5 estrellas grises + "Sin reseñas aún".

---

### Fase 10 — Verificación end-to-end

**Archivos:** ninguno.

**Acciones:**
- `mvn clean package` verde (todos los módulos + tests).
- Levantar la app y revisar **todas** las vistas que usan la card (catálogo, favoritos, my-listings, history, rent/manage, product-reports, report-detail): el rating aparece sin cablear nada.
- Probar un producto con reseñas y uno sin reseñas.
- Cambiar idioma (es/en/fr) → "Sin reseñas aún" / "No reviews yet" / "Pas encore d'avis".
- Validar en dark mode (colores por variable).

**Verificación (DoD):** build verde + render correcto en los 3 idiomas y ambos temas.

---

## C. Riesgos / notas de performance

- **Correlación `id` en el `@Formula`** (Riesgo #1): se deja el `id` **sin calificar** (Hibernate le inyecta el alias raíz; `products.id` rompería porque la tabla queda aliaseada). Si Hibernate no lo calificara, la base daría error de columna ambigua — caído de inmediato por la Fase 2 (no hay corrupción silenciosa). Validar el SQL generado con `show_sql`.
- **`AVG` y truncamiento cross-DB**: mitigado con `AVG(rv.rating * 1.0)`; cubierto por la Fase 3.
- **Costo de lectura**: cada `@Formula` es un subselect correlacionado que la BD ejecuta dentro del mismo SELECT (un round-trip por página) — **no es N+1 de Hibernate**. Despreciable a la escala del TP.
- **`@Formula` se evalúa en cada carga de `Product`**; aceptable. Si molestara, se puede hacer lazy con bytecode enhancement (no necesario).

---

## D. Checklist anti-patrones (pre-merge)

- [ ] Rating **derivado** con `@Formula` (no columna manual ni contador escrito por varios DAOs).
- [ ] `products` no escrita desde el dominio de reviews; `ProductService` **no** inyecta `ReviewService` (sin ciclo).
- [ ] `rebuild` copia `rating`/`ratingCount` (Fase 4) — si no, la card siempre mostraría "Sin reseñas aún".
- [ ] `AVG(rv.rating * 1.0)` + `COALESCE(...,0)`.
- [ ] XSS: todo texto con `<c:out>`; `aria-label` por `<spring:message>`.
- [ ] i18n en `messages`/`_en`/`_fr`; `_es` existe.
- [ ] CSS en `cards.css` (global), sin `!important`, sin `<style>` en JSP.
- [ ] Tests: persistencia (0, entero y fraccional) + servicio (rebuild preserva). Sin `Mockito.verify`.
- [ ] Sin migración / `schema.sql` / cambios de pom.

---

## E. Decisiones abiertas

1. **Fase 3 (fixture fraccional):** incluirla o no según si rompe tests existentes de Review.
2. **Migrar `detail.jsp`** a `publication.rating`/`publication.ratingCount` y quitar la llamada separada `reviewService.getAverageRating(id)` del `ProductController` (single source of truth). Fuera de alcance; mejora futura.
3. **Media estrella** (`bi-star-half`): el enunciado pide rellenas/vacías; se replica `detail.jsp`. Mejora futura.
