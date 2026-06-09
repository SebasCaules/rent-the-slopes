# 1. Catálogo y búsqueda

> 🏠 [Índice del dossier](../DEMO_DOSSIER.md) · 📂 [Archivos referenciados](archivos-referenciados.md) · 🧩 [Parte A — Hibernate/JPA](00-hibernate-jpa.md). Citas como `Archivo.java:línea`.
>
> Persistencia 100% JPA/Hibernate. Las CTEs de precio efectivo/total-en-rango son **nativas PostgreSQL** (`em.createNativeQuery`) por usar `generate_series` + window functions, que JPQL no expresa.

## Catálogo con filtros + paginación + orden — el usuario filtra/ordena/pagina publicaciones activas
**Endpoints / capas:** `CatalogController` (`GET /catalog`) → `ProductService.searchCatalog(CatalogCriteria)` → `ProductJpaDao.findByCriteria` → entidad `Product`. El controller arma un `CatalogCriteria` (modelo inmutable con Builder, `CatalogCriteria.java:36`) y no decide nada de negocio.

**Qué pasa en el back:**
- El controller parsea slugs a enums tolerando basura (`parseSlugs`/`parseEnum` devuelven vacío/null si el slug no existe — nunca 500), `CatalogController.java:343-356`.
- El service normaliza page (`>=1`) y query, fija `CATALOG_PAGE_SIZE=12`, y normaliza el sort al estado de fecha antes de pegarle al DAO (`ProductServiceImpl.java:843-870`).
- `findByCriteria` arma un `WHERE` dinámico con `ParamMap` (binding posicional `:p1,:p2,...`, nunca concatena valores — `ParamMap.java:11`).
- Patrón **1+1**: query 1 trae solo los IDs paginados (nativa, con el join de precio efectivo); query 2 (`findByIdsOrdered`) rehidrata con `JOIN FETCH` filtrando `id IN :ids` (`ProductJpaDao.java:557-573`).
- Filtro fijo `status = ACTIVE` **y** `EXISTS (... users.enabled = TRUE)` para ocultar productos de providers desactivados (`ProductJpaDao.java:615-620`).
- Tras los IDs, el service hidrata en **bulk** imágenes, precio efectivo y rating — un query por concern, sin N+1 (`ProductServiceImpl.java:887-897`).

**Hibernate / JPA (lo que el profe va a picar):**
- `Product.provider`/`Product.location` `@ManyToOne(LAZY)` (`Product.java:36,46`); se materializan con `JOIN FETCH` en `findByIdsOrdered` (`:563-567`).
- **Nativa vs JPQL:** join de precio efectivo (`EFFECTIVE_PRICE_JOIN:46-50`), CTEs de total-en-rango (`:70-95`) y sort por precio normalizado a USD usan **SQL nativo** (`generate_series`, `ROW_NUMBER`); el resto es JPQL.
- El count usa el **mismo** `EFFECTIVE_PRICE_JOIN` (una fila por producto) para no sobre-contar un producto con default+especial en la misma moneda (`:416-424`).
- Las ratings antes eran `@Formula`; ahora agregación `GROUP BY` por página (`ReviewJpaDao.java:150-154`).

**Preguntas anticipadas del profe → respuesta corta:**
- *¿Por qué SQL nativo y no JPQL?* Uso `generate_series` y `ROW_NUMBER() OVER (PARTITION BY producto, día)` para el precio efectivo por día; JPQL no tiene CTEs ni window functions.
- *¿Cómo evitás el N+1 de provider/location?* Patrón 1+1: IDs paginados y después un solo `JOIN FETCH p.provider JOIN FETCH p.location WHERE id IN :ids`.
- *¿Por qué LAZY si igual los traés?* LAZY es el default seguro; los traigo solo cuando los necesito, con FETCH explícito.
- *¿Inyección SQL con el WHERE dinámico?* Todo valor va por `ParamMap` como named parameter; nunca concateno el valor del usuario.
- *¿El count puede mentir?* No: usa el mismo join de precio efectivo (una fila por producto).

## Filtro de rango de fechas — el usuario filtra por disponibilidad y arrastra el rango al detalle
**Endpoints / capas:** `CatalogController` (`GET /catalog`, `catalogDateRangeForm`) → `ProductService.searchCatalog` → `ProductJpaDao.findByCriteria` (subquery `NOT EXISTS` sobre `blocks`).

**Qué pasa en el back:**
- `CatalogDateRangeForm` valida `@FutureOrPresentDate` (dateFrom) + `@ValidDateRange` (from ≤ to).
- Si el binding falla **o** solo un extremo está seteado, el controller **descarta** el filtro (no 500), loguea WARN y marca `hasDateRangeError` para que la UI muestre el mensaje desde el `BindingResult` (`CatalogController.java:171-183,226`).
- En el DAO el rango es un `NOT EXISTS` sobre `blocks` que excluye productos con block solapado (`b.block_from <= :to AND b.block_to >= :from`, `:644-651`).
- El rango viaja al detalle como query params `dateFrom`/`dateTo`; `ProductController.prefillRentDates` los parsea null-safe y precarga el calendario (`:156-163`).

**Hibernate / JPA:**
- El solapamiento se resuelve con **subquery correlacionada `NOT EXISTS`** en SQL nativo, sin traer los `Block` a memoria.
- `Block.product` es `@ManyToOne(LAZY, optional=false)` (`Block.java:30`); el filtro nunca navega la relación (opera a nivel tabla).

**Preguntas anticipadas:**
- *¿Cómo excluís los ocupados sin N+1?* `NOT EXISTS (SELECT 1 FROM blocks WHERE product_id = p.id AND solapa)` — una query, no cargo los blocks.
- *¿Y si mandan solo `dateFrom`?* Se descarta el filtro (both-or-nothing); no rompe.
- *¿Fecha pasada o inválida?* `@FutureOrPresentDate`/`@ValidDateRange` la marcan, se dropea el filtro y se muestra el error vía `<spring:bind>`.

## Filtro de rango de precio por moneda — min/max por divisa (USD/ARS/EUR)
**Endpoints / capas:** `CatalogController` (`GET /catalog`, `catalogPriceRangeForm`) → validación `@ValidPriceRange` → `ProductJpaDao` (cláusula OR por moneda).

**Qué pasa en el back:**
- `CatalogPriceRangeForm` bindea `minPrice.<slug>`/`maxPrice.<slug>`, implementa el contrato `PriceRangeBounds`.
- `@ValidPriceRange` (class-level) chequea `min ≤ max` por moneda y **ata el error** a `maxPrice.<slug>` (`PriceRangeValidator.java:35-38`).
- El controller solo recolecta qué monedas fallaron y **dropea ese bound** (nunca 500); la vista renderiza con `<spring:bind path="catalogPriceRangeForm.maxPrice.usd">`.
- En el DAO, la cláusula de moneda se vuelve **OR-enumeración**: cada moneda restringe solo sus productos; una moneda sin rango queda libre (`:667-699`).

**Hibernate / JPA:**
- El predicado de precio se aplica sobre la fila de **precio efectivo** (`pr`) que selecciona `EFFECTIVE_PRICE_JOIN`.
- Todo bindeado con `ParamMap` (incluido cada `BigDecimal`).
- Es un **GET con `@Valid @ModelAttribute` + `BindingResult`** — Bean Validation en endpoint de lectura.

**Preguntas anticipadas:**
- *Es un GET, ¿cómo validás con Bean Validation?* `@Valid @ModelAttribute` + `BindingResult`; Spring corre las constraints igual que en un POST.
- *¿Dónde vive la regla min ≤ max?* En el validator `@ValidPriceRange`, no en el controller.
- *¿Cómo filtran varias monedas?* OR-enumeración: `(currency=USD AND amount BETWEEN ...) OR (currency=ARS AND ...)` con paréntesis explícitos.

## Sort por rating / precio total y filtro min-rating
**Endpoints / capas:** `CatalogController` → `ProductService.searchCatalog`/`searchCatalogByTotalPrice` → `ProductJpaDao.findByCriteria`/`findPagedRentTotalsByCriteria`.

**Qué pasa en el back:**
- `minRating` sanitizado en el controller: solo múltiplos de 0.5 en `[0.5,5.0]`; otra cosa → sin filtro (`:136-140`). Se traduce a `AVG_RATING_SUBQUERY >= :p` (`:54-57,652-655`).
- El sort se decide por estado de fecha: **sin rango** → `PRICE` (por día, USD); **con rango** → `TOTAL_PRICE` (total del rango). El service hace el swap autoritativo (`effectiveCatalogOrderBy:830-839`); el controller solo renderiza la opción que aplica.
- `TOTAL_PRICE` va por `findPagedRentTotalsByCriteria`: ordena por el total normalizado a USD **y** devuelve el total por producto en su moneda, así la card se hidrata sin segundo query.

**Hibernate / JPA:**
- El rating es un **subquery escalar nativo** en el `ORDER BY`/`WHERE`; se reemplazó el `@Formula` per-row por agregación `GROUP BY` para el display.
- Sort por precio cruza monedas con `LEFT JOIN exchange_rates ... COALESCE(rate,1.0)`.
- Tiebreaker `, p.id ASC` en todos los sorts → orden determinístico.

**Preguntas anticipadas:**
- *¿Cómo ordenás por rating sin `@Formula` per-row?* Subquery `AVG(rating)` en el `ORDER BY` + agregación `GROUP BY` por página para mostrarlo.
- *¿Cómo ordenás por precio con USD/ARS/EUR mezclados?* Normalizo a USD con `LEFT JOIN exchange_rates`.
- *¿Por qué dos sorts de precio?* Sin rango → por-día (`PRICE`); con rango → total (`TOTAL_PRICE`); el service hace el swap, son excluyentes.

## Búsqueda + preservación de estado
**Endpoints / capas:** `CatalogController` (`GET /catalog`, `search`) → `ProductJpaDao.findByCriteria` (`LIKE` escapado). Estado preservado con hidden fields.

**Qué pasa en el back:**
- `search` se traduce a `LOWER(p.title) LIKE LOWER(:p) ESCAPE '\'`, con el patrón **escapado** vía `LikeEscaper` (escapa `\`, `%`, `_`) → "50%" o "talle_M" no alteran el patrón.
- **Clamp de página en una pasada:** service normaliza el inferior (`page<1→1`), DAO el superior (`Math.min`) → `page=-1`/`page=999` renderiza la última página con resultados, nunca 500.
- Preservación **en la URL, no en JS**: cada form GET lleva hidden fields del resto del estado (search, orderBy, direction, minRating, location, category, gender, condition, currency, size, dateFrom/dateTo). Cambiar filtro/search resetea `page=1`; paginar preserva filtros+search.

**Preguntas anticipadas:**
- *¿Escapás `%` y `_`?* Sí, `LikeEscaper` + `ESCAPE '\'`; el input no rompe el patrón.
- *¿`page=-1` da 500?* No: clamp inferior en service y superior en DAO, misma query.
- *¿Dónde vive la página?* En la URL; recargar cae en el mismo estado.
- *¿Cambiar un filtro me deja en página 5 vacía?* No: filtro/search fuerzan `page=1`.
