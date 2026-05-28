# [A3] `product_images` con doble propietario (`@ManyToMany @OrderColumn` + writes raw-JDBC) — ALTA

> Auditor: General Audit V4. Severidad: **ALTA**. Tiempo estimado: 3-4 h (decisión arquitectónica).

---

## 1. ANÁLISIS DE FALLA

`Product.images` está mapeado como relación gestionada por Hibernate:
```java
// Product.java:79-86
@ManyToMany
@JoinTable(name = "product_images",
    joinColumns = @JoinColumn(name = "product_id"),
    inverseJoinColumns = @JoinColumn(name = "image_id"))
@OrderColumn(name = "position")
@ListIndexBase(1)
private List<Image> images;
```
Pero **toda** lectura/escritura real de `product_images` pasa por `ProductImagesJdbcDao` (JDBC raw, con su propio contador de `position`), y el service rehidrata `images` por una vía paralela (`ProductImagesJdbcDao.findByProductIds` + `rebuild`), nunca vía la colección JPA. `grep 'JOIN FETCH.*images'` → 0.

Hay **dos fuentes de verdad** sobre la misma tabla y la misma columna `position`:
1. El mapping `@OrderColumn` declara que Hibernate gestiona `position` en cada flush.
2. El JDBC dao escribe `position` con su propio contador.

Hoy se alinean por casualidad (`@ListIndexBase(1)` + JDBC arrancando en 1). Pero un `removeFromProduct` sin reindexar dejaría huecos que `@OrderColumn` interpretaría como `null`; y si algún flujo llamara `getImages()` sobre un `Product` cargado por `em.find` (no `rebuild`), Hibernate dispararía un lazy-load propio del join table — un camino de lectura divergente del manual. Viola "cada tabla tiene un único DAO".

## 2. CONTEXTO DEL CÓDIGO ACTUAL

- `models/.../Product.java:79-86` — el `@ManyToMany @OrderColumn`.
- `persistence/.../ProductImagesJdbcDao.java:33-104` — writes JDBC con `position` manual.
- `services/.../ProductServiceImpl.java:161,164` — `productImageService.findByProductIds` + `rebuild`.

## 3. OBJETIVOS DE INTERVENCIÓN

Elegir **un** dueño de `product_images`. Decisión arquitectónica entre:

**Opción A (recomendada, alineada con la migración a Hibernate):**
- Eliminar `ProductImagesJdbcDao`.
- Gestionar la colección vía `product.getImages().add/remove/clear`, dejando que Hibernate sincronice `position`.
- Cargar con `JOIN FETCH p.images` (en un patrón 1+1 para no romper paginación — las imágenes son blobs, ojo con el cartesian product; puede convenir hidratar imágenes en batch separado y NO con `@ManyToMany` fetch).

**Opción B (mantener control fino vía JDBC):**
- Quitar el `@ManyToMany @OrderColumn` de `Product`.
- Dejar `images` como `@Transient`, siempre hidratado por `ProductImagesJdbcDao` (como ya hace el service hoy).
- Así `product_images` tiene un único escritor (el JDBC dao) y un único lector, sin el mapping JPA fantasma.

**Recomendación:** Opción B es el cambio de menor riesgo dado que el código ya hidrata por JDBC en todos los flujos — solo hay que quitar el mapping `@ManyToMany` que nadie usa para leer/escribir y que solo introduce ambigüedad. Opción A es más "purista JPA" pero requiere resolver el fetch de blobs sin cartesian product.

## 4. PASOS DE REFACTORIZACIÓN (Opción B)

### Paso 4.1 — quitar el mapping fantasma de `Product`
`Product.java`:
ANTES:
```java
@ManyToMany
@JoinTable(name = "product_images", ...)
@OrderColumn(name = "position")
@ListIndexBase(1)
private List<Image> images;
```
DESPUÉS:
```java
@Transient
private List<Image> images = new ArrayList<>();
```

### Paso 4.2 — confirmar que ningún flujo dependía del lazy-load JPA
```bash
grep -rn "getImages()" services/src/main/java webapp/src/main/java
```
Verificar que todos los consumidores reciben un `Product` ya hidratado por el service (vía `rebuild`/`findByProductIds`), no uno crudo de `em.find`.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos
```bash
grep -n "@ManyToMany\|@OrderColumn\|product_images" models/src/main/java/ar/edu/itba/paw/models/Product.java
mvn test -pl persistence -Dtest=ProductImagesJpaDaoTest,ProductJpaDaoTest
```

### 5.2 Pruebas manuales
| # | Acción | Esperado |
|---|--------|----------|
| 1 | Publicar producto con 3 imágenes | se muestran en orden 1,2,3 |
| 2 | Editar: reordenar y eliminar una | orden y borrado correctos, sin huecos |
| 3 | Ver detalle de un producto existente | imágenes en orden |

## 6. RIESGOS Y EDGE CASES
- **Opción A:** `JOIN FETCH` de una colección de blobs (`images`) junto con paginación rompe el patrón 1+1 (cartesian product + paginación in-memory). Si se va por A, hidratar imágenes en batch separado igual que hoy, NO via `@ManyToMany` EAGER.
- **Opción B:** asegurarse de que el `@Transient` se inicializa a lista vacía (no null) para evitar NPE en vistas que iteran `images`.
- El test `ProductImagesJpaDaoTest` (que en realidad testea el JDBC dao) sigue válido en opción B.
- Comparar con `user_favorites`, que tiene un split read(JPA)/write(JDBC) **documentado e intencional** — la diferencia es que ahí no hay `@OrderColumn` ni doble escritura de la misma columna.

## 7. DEFINICIÓN DE HECHO
- [ ] `product_images` tiene un único dueño (un solo lector/escritor).
- [ ] Publicar/editar/reordenar imágenes funciona sin huecos de `position`.
- [ ] `mvn test` pasa.
