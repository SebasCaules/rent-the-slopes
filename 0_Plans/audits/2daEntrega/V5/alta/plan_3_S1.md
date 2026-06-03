# [S1] `replicateProduct` copia imágenes ajenas por ID sin scoping — ALTA

> Auditor: General Audit V5. Severidad: **ALTA** (Seguridad / IDOR). Tiempo estimado: 30–45 min.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

La feature "replicar publicación" (`ReplicateProductController` → `ProductService.replicateProduct`) toma del form la lista `existingImageOrder[]` (IDs de imágenes a conservar del producto fuente) y crea un producto nuevo copiando esos bytes. El controller protege la identidad del **producto fuente** con `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")`, pero el service **no valida que cada `imageId` pertenezca al producto fuente**. Itera con `imageService.findById(imageId)` —no `findViewableById`, el método que aplica el ACL de imágenes (`image_access`, flag `protected`, introducido en A-11)— y agrega los bytes.

**Vector:** un usuario autenticado que es dueño del producto `A` envía el POST de réplica de `A` con `existingImageOrder[]` conteniendo IDs de imágenes de un producto `B` ajeno (los IDs son `BIGINT` secuenciales, descubribles probando `/images/{id}`). El service copia esos bytes a un producto nuevo propiedad del atacante, **bypaseando por completo** el control de acceso de imágenes. El impacto material depende de cuántas imágenes estén realmente `protected` en producción, pero el control de autorización falta de plano y la cátedra penaliza el IDOR ("acceder a un recurso que pertenece a otro usuario es un bug de seguridad aunque el rol sea correcto", `docs/security.md`).

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:844-852`:
```java
final Long providerId = productDao.findById(sourceProductId)
        .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + sourceProductId))
        .getProviderId();
final List<byte[]> keptBytes = new ArrayList<>();
if (sourceImageIds != null) {
    for (final Long imageId : sourceImageIds) {
        imageService.findById(imageId).ifPresent(img -> keptBytes.add(img.getBytes()));
    }
}
```

`productImageService.getImageIdsByProductId(sourceProductId)` ya existe (se usa en `ProductServiceImpl.findById` línea 149) y devuelve los IDs de imagen del producto — es la lista contra la que filtrar.

## 3. OBJETIVOS DE INTERVENCIÓN

- `ProductServiceImpl.replicateProduct` — filtrar `sourceImageIds` contra las imágenes del `sourceProductId` antes de copiar bytes; ignorar (o rechazar) cualquier id ajeno.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Scoping de los IDs al producto fuente

`ProductServiceImpl.java`
ANTES:
```java
final List<byte[]> keptBytes = new ArrayList<>();
if (sourceImageIds != null) {
    for (final Long imageId : sourceImageIds) {
        imageService.findById(imageId).ifPresent(img -> keptBytes.add(img.getBytes()));
    }
}
```
DESPUÉS:
```java
final List<byte[]> keptBytes = new ArrayList<>();
if (sourceImageIds != null && !sourceImageIds.isEmpty()) {
    final Set<Long> ownImageIds = new HashSet<>(productImageService.getImageIdsByProductId(sourceProductId));
    for (final Long imageId : sourceImageIds) {
        if (!ownImageIds.contains(imageId)) {
            LOGGER.warn("Replicate ignored foreign imageId={} for sourceProductId={}", imageId, sourceProductId);
            continue;
        }
        imageService.findById(imageId).ifPresent(img -> keptBytes.add(img.getBytes()));
    }
}
```
(Imports: `java.util.HashSet`, `java.util.Set`.)

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos
```bash
grep -n "getImageIdsByProductId(sourceProductId)" services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java
mvn -q -pl services -am test
```

### 5.2 Pruebas manuales
| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Replicar producto propio con sus propias imágenes | OK | OK (sin cambios) |
| 2 | Replicar producto propio inyectando un `imageId` de otro usuario en `existingImageOrder[]` | la imagen ajena se copia | el id ajeno se ignora (log WARN); no se copia |

### 5.3 Tests a agregar (ProductServiceImplTest)
```java
// testReplicateProductWhenForeignImageIdProvidedExcludesIt
// - mock productImageService.getImageIdsByProductId(SOURCE) -> [10L]
// - replicate con sourceImageIds = [10L, 99L(ajeno)]
// - assert: createProduct recibe solo los bytes del id 10 (1 imagen), no 2
//   (assertando el resultado/estado, sin Mockito.verify)
```

## 6. RIESGOS Y EDGE CASES

- Si `getImageIdsByProductId` no incluye alguna imagen legítima del source (no debería), se perdería en la réplica — verificar que devuelve **todas** las imágenes del producto.
- No cambia el contrato público de `replicateProduct`; solo endurece el filtrado interno.

## 7. DEFINICIÓN DE HECHO

- [ ] `replicateProduct` filtra `sourceImageIds` contra `getImageIdsByProductId(sourceProductId)`.
- [ ] Test de exclusión de id ajeno agregado (sin `Mockito.verify`).
- [ ] `mvn clean test` pasa.
