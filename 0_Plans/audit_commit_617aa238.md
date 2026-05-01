# Auditoría exhaustiva — commit `617aa238` ("Change Publication to Product")

**Auditado por:** The Overseer (Claude Sonnet 4.7, escrutinio máximo)
**Fecha:** 2026-04-30
**Branch:** `fluctuating-prices`
**Estado del workspace:** HEAD == 617aa238 (no hay commits posteriores).

---

## 1. Resumen ejecutivo

- **Compila:** sí (`mvn clean compile` SUCCESS).
- **Tests:** 200/200 pasan (88 persistence + 112 services + 0 webapp).
- **Refactor estructural:** correcto, separación contracts/implementations bien aplicada para `Product` / `Price` / `ProductImage`. La invariante de dominio "todo `Product` tiene un `Price` actual" se preserva en `ProductServiceImpl.createProduct` con `@Transactional`.
- **Recomendación de merge a `main`:** **NO mergear todavía.** El refactor en sí está bien, pero deja **dos gaps críticos de cobertura de tests** (`PriceJdbcDao` y `ProductImagesJdbcDao` sin tests propios — 0% cobertura para los DAOs nuevos), un **bug latente preexistente que el split hace más fácil de gatillar** (`RentJdbcDao.createRent` pasa `priceId` al slot de `paymentImageId`), y varios issues de naming/consistencia que son baratos de arreglar antes del merge.
- **Riesgo principal:** la lógica que antes vivía en `PublicationJdbcDao.testAddImages` / `testUpdatePrice` ya no tiene tests directos. La cobertura efectiva de inserción de imágenes y rotación de precio bajó.

---

## 2. Findings

### Finding 1 — Cobertura cero para los DAOs nuevos `PriceJdbcDao` y `ProductImagesJdbcDao`

- **Severidad:** Alto
- **Archivos:**
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java`
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java`
- **Problema:** El commit divide `PublicationJdbcDao` en tres DAOs (`ProductJdbcDao`, `PriceJdbcDao`, `ProductImagesJdbcDao`), pero solo se creó `ProductJdbcDaoTest`. Los otros dos no tienen test alguno.
  - El antiguo `PublicationJdbcDaoTest` tenía 35 tests, incluyendo:
    - `testAddImages` — testeaba el path que ahora vive en `ProductImagesJdbcDao.addImages`.
    - `testUpdatePrice` — testeaba el path que ahora vive en `PriceJdbcDao.updatePrice`.
  - El nuevo `ProductJdbcDaoTest` tiene 33 tests; ninguno de los dos casos anteriores fue trasladado.
- **Por qué importa:** según `PAW_Directives.md` §8 ("Reglas adicionales del corrector"): *"Todos los flujos que impactan la BD deben tener test (casos felices e infelices)"*. Tanto `addImages` como `updatePrice` son flujos que impactan la BD y no tienen cobertura.
- **Particularmente delicado:** `PriceJdbcDao.updatePrice` hace una operación de dos pasos (UPDATE el row vigente + INSERT del nuevo) que es exactamente la zona más propensa a regresiones (off-by-one en límites de fecha, doble-update en el mismo día, etc.). Sin test es muy frágil.
- **Fix sugerido:** agregar dos clases nuevas en `persistence/src/test/java/.../persistence/`:
  - `PriceJdbcDaoTest` — tests para `createPrice`, `updatePrice` (caso happy, caso de doble update en el mismo día), `findCurrentByProductId` (con y sin row vigente), `findByProductId`, `findCurrentByProductIds` con IN.
  - `ProductImagesJdbcDaoTest` — tests para `addImages` (vacío, una imagen, varias, posiciones consecutivas cuando ya existían imágenes previas), `findByProductId`, `findByProductIds` (batch + agrupación).

---

### Finding 2 — `RentJdbcDao.createRent` sigue pasando `priceId` al slot de `paymentImageId` (preexistente, no introducido por este commit, pero el commit lo deja sin corregir)

- **Severidad:** Crítico (latente)
- **Archivo / línea:** `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java:79`
- **Código:**
  ```java
  return new Rent(id.longValue(), productId, blockId, renterId, RentStatus.PENDING, priceId);
  ```
- **Problema:** el constructor de 6 argumentos `Rent(Long id, Long productId, Long blockId, Long renterId, RentStatus status, Long paymentImageId)` (models/Rent.java:26) interpreta el sexto argumento como `paymentImageId`. Acá se le está pasando `priceId`. La fila insertada en BD sí queda con `price_id` correcto (línea 74), pero el objeto Java devuelto tiene `paymentImageId == priceId` y `priceId == null`.
- **Por qué importa:** hoy nadie lee el objeto retornado más allá de `getId()` (`ProductController.rentProduct` línea 89–94 solo usa `rent.getId()`), por lo que el bug está oculto. Pero cualquier código futuro que llame a `rentService.createRent(...).getPriceId()` o `getPaymentImageId()` recibirá datos sucios. En particular el bug es invisible al unit test (`RentServiceImplTest.testCreateRent`) porque el mock devuelve un Rent con valores manuales, sin invocar la implementación real.
- **Origen:** introducido en commit `c9e386c` ("Added price_id to prices table in db"), no por este commit. Lo flageo porque el commit actual hace touch a `RentJdbcDao` (cambio de `Publication` por `Product`) sin advertir el bug, y el split de DAOs/services hace que sea cada vez más probable que alguien empiece a leer estos campos.
- **Fix sugerido:** o bien agregar un constructor 7-arg que reciba `(id, productId, blockId, renterId, status, paymentImageId, priceId)` y usarlo acá; o construir el Rent con el constructor 9-arg `Rent(Long id, Long productId, Product product, Long blockId, Block block, Long renterId, RentStatus status, Long paymentImageId, Long priceId)` pasando `null` a los campos sin valor:
  ```java
  return new Rent(id.longValue(), productId, null, blockId, null,
                  renterId, RentStatus.PENDING, null, priceId);
  ```

---

### Finding 3 — Inconsistencia de nombres: `ProductImagesJdbcDao` (plural) implementa `ProductImageDao` (singular)

- **Severidad:** Bajo
- **Archivos:**
  - Interfaz: `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductImageDao.java` — singular.
  - Impl: `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java` — plural.
- **Problema:** la convención en el resto del codebase es `<Entity>JdbcDao implements <Entity>Dao` con el mismo singular/plural. Acá tenemos `ProductImagesJdbcDao implements ProductImageDao` (uno plural, otro singular). El service y el contract son singulares (`ProductImageService` / `ProductImageServiceImpl`). El bean queda como `productImagesJdbcDao` lo cual rompe la simetría con `productImageDao` y `productImageService`. No es un bug funcional pero cualquiera que llegue a esto lo va a leer dos veces.
- **Fix sugerido:** renombrar `ProductImagesJdbcDao` → `ProductImageJdbcDao` (singular).

---

### Finding 4 — Helpers viejos `PublicationFormOptionsHelper` / `PublicationFormInputHelper` siguen con prefijo `Publication`

- **Severidad:** Bajo
- **Archivos:**
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormOptionsHelper.java`
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormInputHelper.java`
  - Usuarios de los helpers: `EditProductController.java:27-33`, `PublishProductController.java:23-29`.
- **Problema:** El commit renombra `PublishPublicationController`→`PublishProductController` y `EditPublicationController`→`EditProductController`, pero los helpers que usan no se renombraron. Quedan con el prefijo viejo. Inconsistencia evidente.
- **Fix sugerido:** renombrar a `ProductFormOptionsHelper` / `ProductFormInputHelper` (la propia clase, los imports y las inyecciones).

---

### Finding 5 — Atributos de modelo en JSPs aún se llaman `publication` / `publications`

- **Severidad:** Bajo (cosmético + fragilidad de IDE/refactor)
- **Archivos afectados (vistas JSPs no tocadas en el commit):**
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/products/detail.jsp` — usa `${publication.*}` ~20 veces.
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:174,187,190-192` — `${publications}` / `${publication}`.
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/favorites/favorites.jsp:63,66-67`.
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp:78,82-86`.
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp:160-162` — `publication="${view.product}"` (mezcla rara: el atributo del tag se llama `publication` pero se le pasa un `Product` desde `view.product`).
  - Tag: `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/tags/product-card.tag:18` — `<%@ attribute name="publication" required="true" type="ar.edu.itba.paw.models.Product" %>`.
- **Controladores que aún emiten estos nombres:**
  - `ProductController.java:69,109` — `mav.addObject("publication", product)`.
  - `EditProductController.java:122` — idem.
  - `CatalogController.java:114` — `mav.addObject("publications", resultPage.getContent())`.
  - `MyListingsController.java:30` — idem.
- **Problema:** funcionalmente OK (los nombres son strings, el tipo es `Product`), pero es engañoso y lo más importante: si algún día alguien hace un find/replace global de `publication`/`Publication`, va a romper estos JSPs sin avisar.
- **Por qué relevante para PAW:** el JSP no rompe pero la **inconsistencia entre el modelo Java (`Product`) y el nombre del atributo en la vista (`publication`)** es exactamente el tipo de cosa que el corrector pide arreglar. CLAUDE.md no lo dice explícitamente pero la dirección del refactor la deja a medio terminar.
- **Fix sugerido:** renombrar atributo y variable en cada JSP/tag/controller a `product` / `products`. Es un trabajo sistemático pero mecánico.

---

### Finding 6 — `PriceDao.findCurrentByProductId` y `findCurrentByProductIds` están definidos pero nadie los llama (código muerto)

- **Severidad:** Info
- **Archivo:** `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PriceDao.java:19,21`
- **Problema:** ambos métodos se introducen en este commit (no existían en `PublicationDao`) pero nunca son invocados desde ningún service o controller (busqué con `grep -rn`). Llevarse interfaces en compile sin uso es deuda. Además `findCurrentByProductIds` ni siquiera está expuesto vía `PriceService` (la interfaz solo expone `findByProductId`).
- **Fix sugerido:** dos opciones. (a) eliminarlos para mantener la API mínima (recomendado, "ningún método público del service puede quedar fuera de la interfaz" — análogamente, ningún DAO público sin uso); o (b) si se piensan usar pronto en `RentJdbcDao` para evitar el LEFT JOIN, exponerlos a través del service y agregar tests.

---

### Finding 7 — N+1 + wrong-granularity en `ProductServiceImpl.getProductsByProvider` y `findByLocation` (deep dive)

- **Severidad:** Medio (latente Alto en `/my-listings` con muchos productos)
- **Archivos:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:65–77, 121–135`

#### 7.1 Código actual

```java
// ProductServiceImpl.java:64–77 — getProductsByProvider
public List<Product> getProductsByProvider(final Long userId) {
    final List<Product> shells = productDao.findByProvider(userId);          // ① 1 query
    if (shells.isEmpty()) return shells;
    final List<Long> ids = shells.stream().map(Product::getId).collect(Collectors.toList());
    final Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(ids); // ② 1 query (batched)
    return shells.stream()
            .map(shell -> {
                final List<Price> prices = priceService.findByProductId(shell.getId()); // ③ N queries
                final List<Image> images = imagesMap.getOrDefault(shell.getId(), Collections.emptyList());
                return rebuild(shell, images, prices);
            })
            .collect(Collectors.toList());
}
```

`findByLocation` (líneas 121–135) es estructuralmente idéntico.

#### 7.2 Cuantificación del costo

Para un provider con `N` productos:

| Componente | Queries actuales | Queries óptimas |
|---|---:|---:|
| Products (`findByProvider`) | 1 | 1 (con INNER JOIN a current price) |
| Images batch (`findByProductIds`) | 1 | 1 |
| Prices loop (`findByProductId × N`) | **N** | **0** (ya viene en el INNER JOIN) |
| **Total** | **N + 2** | **2** |

Casos concretos:
- 10 productos → 12 queries hoy vs. 2 óptimos (**6×**).
- 30 productos → 32 queries hoy vs. 2 (**16×**).
- 100 productos (provider grande) → 102 queries vs. 2 (**51×**).

Cada round-trip vacío en HSQLDB local cuesta ~1ms; en PostgreSQL prod sobre red, 5–50ms. Un provider con 30 productos puede pagar fácilmente 150–1500ms extra de latencia en la página `/my-listings`.

#### 7.3 Bug oculto adicional: granularidad incorrecta

`priceService.findByProductId` ejecuta:
```sql
SELECT * FROM prices WHERE product_id = ? ORDER BY price_from ASC
```
Devuelve **todas las filas históricas** de precio para el producto. La UI consume **solo `product.currentPrice`** (verificado en `my-listings/products.jsp:84`, `catalog/catalog.jsp:191`, `favorites/favorites.jsp:67`, `products/detail.jsp:88,89,123,128–129,166,284–285`). Si un producto sufrió 5 cambios de precio, se traen 5 filas y se descartan 4 en cada renderizado de `/my-listings`. Esto multiplica el problema: no solo son N queries, son N queries que traen **datos inútiles**.

#### 7.4 Asimetría con el resto del codebase

El refactor migró 50% del proyecto al patrón "INNER JOIN con current price" pero dejó dos métodos sin migrar. Comparativa a la fecha del commit:

| Método del DAO | ¿Trae current price en el SELECT? | N+1 en service? | Tabla |
|---|:---:|:---:|---|
| `findByCriteria` (catalog) | ✅ INNER JOIN (`mapProductForCatalog`) | No | `ProductJdbcDao.java:140-158` |
| `findByIds` (favoritos) | ✅ INNER JOIN (`mapProductForCatalog`) | No | `ProductJdbcDao.java:115-130` |
| `findByProvider` (my listings) | ❌ plain `SELECT *` (`mapProduct`) | **Sí** | `ProductJdbcDao.java:76-80` |
| `findByLocation` (dead) | ❌ plain `SELECT *` (`mapProduct`) | **Sí** | `ProductJdbcDao.java:83-87` |

Es decir, **`mapProductForCatalog` ya existe y resuelve el problema en otros dos lugares.** No hay que escribir código nuevo, solo reutilizarlo.

#### 7.5 Datos importantes que cambian la prioridad

1. **`findByLocation` es código muerto en producción.** Verificado con `grep` exhaustivo:
   - `ProductService.findByLocation` no se invoca desde NINGÚN controller.
   - Solo se invoca desde tests (`ProductServiceImplTest.testFindByLocation`, `ProductJdbcDaoTest.testFindByLocation*`).
   - Conclusión: el N+1 en `findByLocation` es completamente latente. **No degrada producción hoy.** Lo razonable es **eliminar el método** (o el endpoint que un día lo consumirá lo agrega bien hecho desde el inicio).

2. **`getProductsByProvider` sí está vivo.** Único caller: `MyListingsController.myListings` (`/my-listings`). Esta página renderiza un grid de cards de productos del proveedor. Es la única que pega el N+1 hoy.

3. **`Product.getCurrentPrice()` es frágil:**
   ```java
   // models/Product.java:61-63
   public Price getCurrentPrice() {
       return prices.get(prices.size() - 1);
   }
   ```
   Asume que el último de la lista es el actual. En la rama N+1 del service, la lista trae todos los históricos `ORDER BY price_from ASC` (último = más reciente = current). En la rama del catálogo, la lista tiene tamaño 1. Ambas funcionan, pero:
   - **Latente IndexOutOfBoundsException:** si la invariante "todo Product tiene un Price actual" se rompe en algún borde futuro, `prices.size() - 1 = -1` revienta. Con INNER JOIN, el producto sin precio simplemente no aparece (consistente con el catálogo). Este "fallo silencioso" es preferible al crash.

4. **`PriceDao.findCurrentByProductIds` sigue sin exponerse vía `PriceService`** (cf. Finding 6). Si el fix elegido es Opción B (batch en el service), hay que exponerlo. Si es Opción A (INNER JOIN), se puede eliminar como dead code.

#### 7.6 Tres fixes posibles, comparados

##### Opción A — INNER JOIN (recomendada) ✅

Cambio en `ProductJdbcDao`:
```java
@Override
public List<Product> findByProvider(final Long providerId) {
    return jdbcTemplate.query(
            "SELECT p.*, pr.id AS price_id, pr.amount, pr.currency, pr.price_from, pr.price_to"
            + " FROM products p"
            + " INNER JOIN prices pr ON pr.product_id = p.id"
            + "   AND pr.price_from <= CURRENT_DATE AND pr.price_to > CURRENT_DATE"
            + " WHERE p.provider_id = ? AND p.status != ?"
            + " ORDER BY p.id",
            this::mapProductForCatalog, providerId, ProductStatus.DELETED.name());
}
```

Cambio en `ProductServiceImpl.getProductsByProvider`:
```java
public List<Product> getProductsByProvider(final Long userId) {
    final List<Product> partials = productDao.findByProvider(userId);  // trae current price
    if (partials.isEmpty()) return partials;
    final List<Long> ids = partials.stream().map(Product::getId).collect(Collectors.toList());
    final Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(ids);
    return partials.stream()
            .map(p -> rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()), p.getPrices()))
            .collect(Collectors.toList());
}
```

Idéntico al patrón ya usado en `searchCatalog` (líneas 188–199). Se reutiliza `mapProductForCatalog`. Se borra el `priceService.findByProductId` del loop. Total: **2 queries** (products+prices joineados, images batch).

**Pros:**
- Mínimo número de queries posibles.
- Reutiliza patrón ya probado en catálogo.
- Mismo SQL que `findByIds` / `findByCriteria` → consistencia total.
- Permite borrar `findCurrentByProductId(s)` (resuelve Finding 6 también).
- Elimina la fuga de datos históricos hacia la UI.
- Convierte el potencial `IndexOutOfBoundsException` en "el producto no se muestra" — degradación elegante.

**Contras:**
- Tests de service (`testGetProductsByProvider`) hay que reescribirlos: el shell mock ahora debe traer el `currentPrice`; sobra el `priceService.findByProductId` mock.
- Tests del DAO (`testFindByProvider`, `testFindByLocation*`) **YA insertan precios** (líneas 192, 208, 224 del test) — pasan sin cambios.
- Cambio sutil: si por alguna razón un product sin price actual existe (invariante rota), desaparece del listing. Es el comportamiento que ya tiene el catálogo, así que es consistente.

##### Opción B — Batch en el service (sugerencia original del audit)

Exponer `findCurrentByProductIds` en `PriceService`, y en el service:
```java
final List<Price> currentPrices = priceService.findCurrentByProductIds(ids);
final Map<Long, List<Price>> pricesByProductId = currentPrices.stream()
        .collect(Collectors.groupingBy(Price::getProductId));
```

**Pros:**
- Cambio menos invasivo en `ProductDao`.
- No requiere cambiar los tests del DAO.

**Contras:**
- 3 queries en lugar de 2 (no mejora respecto a A).
- Mantiene `findCurrentByProductIds` como API pública — más superficie a mantener.
- Inconsistente con el patrón del catálogo / favoritos.

##### Opción C — Borrar `findByLocation` + Opción A para `findByProvider`

`findByLocation` no tiene callers en producción. El método más responsable: borrarlo. El día que se necesite, se agrega ya bien hecho. Combinar con Opción A para `getProductsByProvider`.

**Pros:**
- Menos código muerto (también se podría borrar `findCurrentByProductId(s)` por Finding 6).
- Resuelve el problema real (my-listings) y elimina el latente.

**Contras:**
- Hay que actualizar el test del service (`testFindByLocation`) y eliminar el del DAO.

#### 7.7 Recomendación de fix

**Opción C (= A + dead-code removal).** Justificación: el commit ya es un refactor masivo; aprovechar la ventana para emparejar el patrón en los 4 callers de listas (`findByCriteria`, `findByIds`, `findByProvider`, ⌫`findByLocation`) deja la capa de persistencia 100% consistente y elimina superficie inútil.

#### 7.8 Lista de tests a actualizar

| Test | Acción |
|---|---|
| `ProductJdbcDaoTest.testFindByProvider` | Sin cambios: ya inserta `current price` (línea 192). El SQL nuevo lo retornará igual. |
| `ProductJdbcDaoTest.testFindByLocation` / `testFindByLocationWhenNoResults` | **Eliminar** si se sigue Opción C. Si Opción A, sin cambios (ya insertan price). |
| `ProductServiceImplTest.testGetProductsByProvider` | Reescribir: el mock de `productDao.findByProvider` debe devolver un `Product` con `prices=List.of(price)`; eliminar el mock de `priceService.findByProductId`. |
| `ProductServiceImplTest.testFindByLocation` | **Eliminar** si Opción C. Si Opción A, mismo cambio que `testGetProductsByProvider`. |

Si se sigue Opción C también: borrar de `ProductService` y `ProductDao` la firma `findByLocation`, y de `PriceService`/`PriceDao` el método `findCurrentByProductIds` no usado (Finding 6).

---

### Finding 8 — Mensaje en español "Publicación" sigue en inglés `i18n/messages_en.properties`

- **Severidad:** Bajo
- **Archivo:** `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/resources/i18n/messages_en.properties:251-253`
- **Código:**
  ```
  myListings.flash.statusActivated=Publication reactivated.
  myListings.flash.statusPaused=Publication paused.
  myListings.flash.statusDeleted=Publication deleted.
  ```
- **Problema:** ahora que la entidad de dominio se llama Product en español/inglés, los textos de UI siguen diciendo "Publication". En español ("Publicación reactivada/pausada/eliminada", líneas 161-163 de `messages.properties`) está bien (es el término natural), pero en inglés "Listing" o "Product" sería más coherente con el resto del refactor.
- **Fix sugerido:** decisión de producto. Si se mantiene "publicación" en español, considerar "Listing" para inglés ("Listing reactivated.") o coincidir con "Product" si así se prefiere internamente.

---

### Finding 9 — `Rent.java` constructores: 5 sobrecargas con orden de parámetros similar pero distinto invitan a más bugs como el del Finding 2

- **Severidad:** Bajo (debt)
- **Archivo:** `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/models/src/main/java/ar/edu/itba/paw/models/Rent.java:18-53`
- **Problema:** hay 5 constructores con prácticamente los mismos parámetros en distintos órdenes. El bug del Finding 2 ocurrió justamente porque alguien al llamar `new Rent(..., RentStatus.PENDING, priceId)` confundió cuál sobrecarga estaba usando. El refactor no toca esto, pero la complejidad atrae bugs nuevos.
- **Fix sugerido:** considerar reducir a 1-2 constructores (uno mínimo, uno completo) y migrar los call-sites. No es bloqueante para el merge.

---

### Finding 10 — `validateSizeForCategory` documentado como "no re-valida" en el service, pero `ProductSizeForCategoryValidator` ya pasó por el validator → seguro pero conceptualmente redundante

- **Severidad:** Info
- **Archivos:**
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:144-163` — método `validateSizeForCategory`.
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductSizeForCategoryValidator.java` — único caller.
- **Problema:** el service expone `validateSizeForCategory` pero internamente (en `createProduct` / `updateProduct`) no lo llama. Esto es **correcto** según CLAUDE.md ("La invariante se enforce en el form/validator → el service confía"), pero deja la API del service como "método para uso del validator". Está bien siempre y cuando el contrato del service no diga "createProduct valida tamaño". Hoy no lo dice. OK como está.
- **Recomendación:** ningún cambio, pero conviene comentar en `ProductService.createProduct` algo como "Caller must validate size/category compatibility (see ProductSizeForCategoryValidator)".

---

### Finding 11 — `ProductController.productDetail` no chequea `product.status`

- **Severidad:** Medio (preexistente, no introducido aquí, pero detectado durante el audit)
- **Archivo / línea:** `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:60-76`
- **Problema:** el endpoint `/products/{id}` devuelve cualquier producto sin importar su `ProductStatus`. Un producto `PAUSED` o `DELETED` puede ser visto por URL directa, aunque el catálogo lo filtre. PAW directives §9 dice "Catálogo y búsquedas deben mostrar **sólo `ACTIVE`**" — silencio sobre acceso directo, pero `DELETED` (soft delete) probablemente debería devolver 404.
- **Es regresión?** No. Es preexistente.
- **Fix sugerido:** discutir con el equipo si el detalle debe respetar el status. Si sí, en `ProductService.getProductById` o en el controller, devolver `ResourceNotFoundException` cuando `status == DELETED` (y posiblemente cuando `status == PAUSED` y el viewer no es el owner).

---

### Finding 12 — `ProductController.productDetail` muestra producto sin verificar si renter==provider; depende del validator para bloquear `rentProduct`

- **Severidad:** Info (no es un bug; es una cadena de defensa que vale la pena entender)
- **Archivos:**
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:78-97`
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java:27-37`
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java`
- **Cadena:** `NotSelfProviderValidator` (form-level) → si fallara → `@PreAuthorize("@rentAccessHandler.canCreateRent(...)")` en `RentServiceImpl.createRent` → `AccessDeniedException` → atrapado por el controller con un mensaje de error.
- **Auditado:** ambos `RentAccessHandler.canCreateRent` y `NotSelfProviderValidator` siguen usando `productService` correctamente (no DAO). ✓
- **Auditado:** `productService.getProductById` lanza `ResourceNotFoundException`, atrapado en ambos lados. ✓
- **No hay bug**, pero es bueno saber que la cadena defensiva está intacta tras el rename.

---

### Finding 13 — `RentJdbcDao.queryRents` deja un comentario obsoleto: `// First pass: collect raw data without building Publications`

- **Severidad:** Info
- **Archivo / línea:** `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java:185`
- **Problema:** el comentario dice "Publications" pero ya no construye `Publication`, construye `Product`. Además línea 251 sigue diciendo lo mismo en el codebase (en el comentario no migrado).
- **Fix sugerido:** reemplazar "Publications" por "Products" en el comentario.

---

### Finding 14 — `ImageDao.isImageOfPublication` y `ImageJdbcDao.isImageOfPublication` siguen con el nombre viejo

- **Severidad:** Bajo
- **Archivos:**
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ImageDao.java:18`
  - `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java:55`
  - Caller: `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java:46`
  - Tests: `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java:69-194` (varios casos).
- **Problema:** el método `isImageOfPublication(Long imageId)` consulta la tabla `product_images` (línea 57), pero su nombre sigue diciendo "Publication". Coherente con el refactor en curso, debería llamarse `isImageOfProduct`.
- **Fix sugerido:** rename simple, también actualizar el test name `testFindAccessibleWhenImageOfPublicationThenReturnedAsPublicForAnonymous`.

---

### Finding 15 — Constructor `Product` (13 args) es difícil de leer y de mantener; cada DAO/Service que reconstruye un Product (5 lugares) repite los 13 args

- **Severidad:** Bajo (debt, no bug)
- **Lugares con reconstrucción manual del Product:**
  - `ProductServiceImpl.rebuild` (líneas 211-216) — un único helper, ✓.
  - `FavoriteServiceImpl.getFavorites` (líneas 70-76) — 7 líneas a mano.
  - `RentJdbcDao.queryRents` (líneas 254-268) — a mano.
  - `ProductJdbcDao.mapProduct` (líneas 161-176) y `mapProductForCatalog` (línea 195-209) — a mano.
- **Problema:** la duplicación aumenta el riesgo de que en el futuro alguien agregue un campo a `Product` y se olvide de actualizar uno de los 5 lugares.
- **Fix sugerido:** centralizar en un único helper estático en `Product.java` (`Product.copyWith(images=..., prices=...)`) o un Builder. Fuera de scope para este merge, pero registrarlo como deuda.

---

### Finding 16 — `Page<Product>` reconstruido manualmente en `ProductServiceImpl.searchCatalog` línea 201

- **Severidad:** Info
- **Archivo / línea:** `ProductServiceImpl.java:201-202`
- **Detalle:** se reconstruye un nuevo `Page<>(products, partialPage.getPageNumber(), partialPage.getPageSize(), partialPage.getTotalCount())`. Si `Page` adquiere campos en el futuro (ej. `totalPages`), este constructor manual se queda atrás. Sería mejor un `Page.withContent(newContent)` o similar.
- **Fix sugerido:** opcional, refactor menor.

---

## 3. Cobertura de tests perdida (resumen formal)

### En el split de DAOs (`PublicationJdbcDaoTest` → `ProductJdbcDaoTest`):

| Test viejo | Cubría lógica que ahora está en | ¿Test equivalente nuevo? |
|---|---|---|
| `testCreatePublication` | `ProductJdbcDao.createProduct` + `PriceJdbcDao.createPrice` + `ProductImagesJdbcDao.addImages` | Solo cubre `createProduct`. El insert de price/images NO está cubierto. |
| `testFindByProductIdWhenExists/NotExists` | `ProductJdbcDao.findById` | ✅ `testFindByIdWhenExists/NotExists`. |
| `testUpdatePublicationFields` | `ProductJdbcDao.updateProduct` | ✅ `testUpdateProductFields`. |
| **`testAddImages`** | **`ProductImagesJdbcDao.addImages`** | **❌ AUSENTE.** |
| **`testUpdatePrice`** | **`PriceJdbcDao.updatePrice`** | **❌ AUSENTE.** |

### En el split de Services (`PublicationServiceImplTest` → `ProductServiceImplTest`):

Mapping 1:1 limpio. Sin pérdida.

### Servicios sin tests propios (introducidos por este commit):

- `PriceServiceImpl` — pasamano puro al DAO, según las directivas de PAW §8 NO necesita tests propios (*"Testear services sólo cuando tienen lógica de negocio real. Si el service es un pasamanos al DAO, testear el DAO directamente"*). **Pero entonces hay que testear el DAO, ver Finding 1.**
- `ProductImageServiceImpl` — agrega lógica mínima (orquesta `imageService.createImage` por cada byte[] y luego delega al DAO). Borderline. Recomendación: agregar 2-3 tests si se quiere defender la composición; alternativamente cubrir el flow vía `ProductImagesJdbcDaoTest`.

---

## 4. Build & tests — output relevante

```
$ mvn clean compile
[INFO] BUILD SUCCESS
[INFO] Total time:  1.417 s
```
Sin errores. Solo warnings de `--source/target 21` no críticos y de Mockito self-attaching.

```
$ mvn test
Tests run (persistence):  88, Failures: 0, Errors: 0, Skipped: 0
Tests run (services):    112, Failures: 0, Errors: 0, Skipped: 0
Tests run (webapp):       0  (no hay tests en webapp)
[INFO] BUILD SUCCESS
```

Todos los tests pasan (200 en total). `ProductJdbcDaoTest` (33 tests), `ProductServiceImplTest` (14 tests), `FavoriteServiceImplTest` (7 tests), `RentServiceImplTest` (33 tests) — todos verdes.

---

## 5. Lista de referencias huérfanas a `Publication`

### Java (clases / símbolos):

Cero referencias a los tipos eliminados (`Publication`, `PublicationDao`, `PublicationService`, `PublicationServiceImpl`, `PublicationJdbcDao`). Verificado con:

```bash
grep -rn "PublicationDao\|PublicationService\|Publication " ... --include="*.java"
# (sin output)
```

### Java (nombres de método / variables / clases que no se renombraron):

| Símbolo | Archivo | Tipo |
|---|---|---|
| `PublicationFormOptionsHelper` | webapp/.../controller/ | Clase no renombrada (Finding 4) |
| `PublicationFormInputHelper` | webapp/.../controller/ | Clase no renombrada (Finding 4) |
| `isImageOfPublication` | persistence-contracts/ImageDao.java, persistence/ImageJdbcDao.java, services/ImageServiceImpl.java, services tests | Método no renombrado (Finding 14) |
| Comentario "Publications" | persistence/RentJdbcDao.java:185 | Comentario obsoleto (Finding 13) |
| Variable de model `"publication"` / `"publications"` | controllers + JSPs | Naming inconsistente (Finding 5) |

### JSPs y tags:

`${publication}` / `${publications}` aparece en (no exhaustivo):
- `WEB-INF/views/products/detail.jsp` (~25 usos).
- `WEB-INF/views/catalog/catalog.jsp:174,187,190-192`.
- `WEB-INF/views/favorites/favorites.jsp:63-67`.
- `WEB-INF/views/my-listings/products.jsp:78,82-84`.
- `WEB-INF/views/rent/manage.jsp:160-162`.
- `WEB-INF/tags/product-card.tag` (atributo `publication` en líneas 18, 23-33, 135-211).

### i18n:

| Archivo | Líneas | Contenido |
|---|---|---|
| `messages_en.properties` | 251-253 | "Publication reactivated/paused/deleted." (Finding 8) |
| `messages.properties` (es) | 74, 156, 159, 161-163, 167 | "publicaciones" / "publicación" — aceptable en español, sería "publicación" o "anuncio" según preferencia. |

---

## 6. Cierre

**Recomendación final:** **NO mergear a `main` tal como está**. Resolver al menos:

1. **Finding 1 (Alto)** — agregar `PriceJdbcDaoTest` y `ProductImagesJdbcDaoTest`. Bloquante para mantener la regla "todos los flujos de BD tienen test".
2. **Finding 2 (Crítico latente)** — corregir el `priceId` mal pasado en `RentJdbcDao.createRent`. Aunque sea preexistente, este commit es la oportunidad ideal para arreglarlo.

Después se puede mergear, y los Findings 3-16 se pueden tratar en un follow-up cleanup PR (renames consistentes, eliminación de código muerto, batch del N+1, etc.).