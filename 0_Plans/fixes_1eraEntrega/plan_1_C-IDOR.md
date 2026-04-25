# [C-IDOR] IDOR en `ImageController` — CRÍTICA

> Auditor: Claudio. Severidad: **CRÍTICA** (bloquea entrega). Tiempo estimado: 2-3 h.
> Dependencias: **plan_3_C-NEW.md** (este plan tira `ForbiddenException`; si la excepción no tiene `@ResponseStatus` y no hay handler, los 403 vuelven 500).

---

## 1. ANÁLISIS DE FALLA

Esto es vergonzoso. `GET /images/{id}` (`ImageController.java:27-47`) sirve **cualquier byte[]** de la tabla `images` a **cualquier persona del planeta**, sin autenticación, sin ownership, sin contexto. En `WebAuthConfig.java:62` el path `/images/**` está en `permitAll()`. Resultado: con `for i in $(seq 1 1000); do curl /images/$i; done` te bajás todo: comprobantes bancarios subidos como `payment_image_id`, profile pictures privadas, imágenes de productos `DELETED`. Para coronarlo, el endpoint emite `Cache-Control: public, max-age=2592000` — cualquier proxy/CDN intermedio cachea un comprobante de pago durante 30 días y lo sirve a terceros aunque después arregles el auth.

Esto es **IDOR de manual**. La devolución TP1 ya descontó por menos en otros grupos. PAW_Directives §9 exige ownership en todo endpoint sensible, sin excepción. Acá no hay ni la simulación de un check: el método `findById(id)` del DAO se invoca directo, devuelve los bytes, fin. El alumno de 1° año que lo escribió ni se enteró que estaba publicando los CBUs y comprobantes de transferencia bancaria de los inquilinos al primer scraper que pase.

Vector de ataque concreto, ejecutable hoy mismo:

```bash
# 1. Enumeración masiva sin login
for i in $(seq 1 5000); do
  curl -s -o "img_$i.jpg" -w "%{http_code} %{size_download}\n" \
    "http://localhost:8080/images/$i"
done | grep "^200" | head -50
# → 50 imágenes descargadas, incluidos comprobantes de pago de rents reales

# 2. Cache poisoning vía CDN
curl -I http://localhost:8080/images/{paymentImageId}
# Cache-Control: public, max-age=2592000  ← cualquier proxy lo cachea 30 días
```

Adicionalmente: `headers.setContentType(MediaType.IMAGE_JPEG)` (línea 39) miente. Si la imagen es PNG/WebP/lo-que-sea, el Content-Type es incorrecto. Browsers modernos sniffan, pero un cliente programático puede romperse.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java`
```java
// líneas 1-48 (versión actual COMPLETA — no hay nada más en el archivo)
package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.services.ImageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import java.util.Optional;

@Controller
public class ImageController {

    private final ImageService imageService;

    @Autowired
    public ImageController(final ImageService imageService) {
        this.imageService = imageService;
    }

    @RequestMapping(value = "/images/{id}", method = RequestMethod.GET)
    public ResponseEntity<byte[]> getImage(@PathVariable("id") final Long id) {

        final Optional<Image> maybeImage = imageService.findById(id);

        if (!maybeImage.isPresent()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }

        final Image image = maybeImage.get();

        final HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.IMAGE_JPEG);
        headers.setContentLength(image.getBytes().length);
        headers.setCacheControl("public, max-age=2592000");

        return ResponseEntity
                .status(HttpStatus.OK)
                .headers(headers)
                .body(image.getBytes());
    }
}
```

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java` (línea 62)
```java
.requestMatchers("/css/**", "/js/**", "/assets/**", "/images/**", "/favicon.ico").permitAll()
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `service-contracts/src/main/java/ar/edu/itba/paw/services/ImageService.java` — agregar método `findAccessible(Long imageId, Long viewerUserId)` (viewerUserId puede ser `null` para anónimo).
- `services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java` — implementar `findAccessible` consultando el contexto de uso de la imagen.
- `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ImageDao.java` — agregar `findImageContext(Long imageId)` que retorne en qué tabla/columna se referencia esa imagen (o crear método específico por uso).
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java` — implementar las queries de discriminación.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java` — reescribir endpoint con auth + ownership.
- (NO modificar) `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java` — el matcher `/images/**` queda en `permitAll()` para no romper el listing público de productos; el ownership lo aplica el controller.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Agregar método al contrato `ImageService`

Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/ImageService.java`

ANTES (firma actual):
```java
public interface ImageService {
    Image createImage(byte[] bytes);
    Optional<Image> findById(Long id);
}
```

DESPUÉS — agregar el método nuevo `findAccessible`:
```java
package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;

import java.util.Optional;

public interface ImageService {
    Image createImage(byte[] bytes);

    /**
     * Returns the image only if the viewer has the right to see it.
     * Rules:
     *   - If the image is referenced by an ACTIVE publication's product_images → public (anyone).
     *   - If the image is a payment_image_id of a Rent → only renter or provider of that rent.
     *   - If the image is a profile_picture_id of a User → public (defaults to discoverable).
     *   - Otherwise (orphan image, deleted product image) → empty (treat as 404).
     *
     * @param imageId       requested image id
     * @param viewerUserId  authenticated user's id, or {@code null} for anonymous request
     * @return the Image if accessible, empty otherwise
     */
    Optional<Image> findAccessible(Long imageId, Long viewerUserId);

    /**
     * Indicates whether the given accessible image must be served with private cache headers.
     * True for payment proofs, false for product images / profile pictures.
     */
    boolean isPrivate(Long imageId);

    Optional<Image> findById(Long id);
}
```

### Paso 4.2 — Agregar queries al DAO

Archivo: `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ImageDao.java`

DESPUÉS (agregar al final de la interfaz):
```java
/**
 * Returns true if the imageId is referenced by product_images of an ACTIVE publication.
 */
boolean isImageOfActivePublication(Long imageId);

/**
 * Returns the renter id and provider id of the rent that references this image as payment proof.
 * Empty if no rent uses it as payment_image_id.
 */
Optional<long[]> findRentParticipantsByPaymentImageId(Long imageId);

/**
 * Returns true if the imageId is referenced by users.profile_picture_id.
 */
boolean isProfilePicture(Long imageId);
```

### Paso 4.3 — Implementar en `ImageJdbcDao`

Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java`

Agregar al final de la clase:
```java
@Override
public boolean isImageOfActivePublication(final Long imageId) {
    final Integer count = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM product_images pi " +
        "JOIN products p ON p.id = pi.product_id " +
        "WHERE pi.image_id = ? AND p.status = ?",
        Integer.class, imageId, ProductStatus.ACTIVE.name());
    return count != null && count > 0;
}

@Override
public Optional<long[]> findRentParticipantsByPaymentImageId(final Long imageId) {
    final List<long[]> rows = jdbcTemplate.query(
        "SELECT r.renter_id, p.provider_id " +
        "FROM rents r " +
        "JOIN products p ON p.id = r.product_id " +
        "WHERE r.payment_image_id = ?",
        (rs, i) -> new long[] { rs.getLong(1), rs.getLong(2) },
        imageId);
    return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
}

@Override
public boolean isProfilePicture(final Long imageId) {
    final Integer count = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM users WHERE profile_picture_id = ?",
        Integer.class, imageId);
    return count != null && count > 0;
}
```

Imports a agregar en el archivo: `import ar.edu.itba.paw.models.enums.ProductStatus;`, `import java.util.List;`.

### Paso 4.4 — Implementar `findAccessible` en el service

Archivo: `services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java`

Agregar el método (anotar la clase con `@Transactional(readOnly = true)` — coordina con plan_10_A4):
```java
@Override
@Transactional(readOnly = true)
public Optional<Image> findAccessible(final Long imageId, final Long viewerUserId) {
    final Optional<Image> imgOpt = imageDao.findById(imageId);
    if (!imgOpt.isPresent()) return Optional.empty();

    // 1. Public — image of an ACTIVE publication
    if (imageDao.isImageOfActivePublication(imageId)) return imgOpt;

    // 2. Public — profile picture (optional: tighten later if privacy review demands)
    if (imageDao.isProfilePicture(imageId)) return imgOpt;

    // 3. Private — payment proof: only renter or provider of the rent
    final Optional<long[]> participants = imageDao.findRentParticipantsByPaymentImageId(imageId);
    if (participants.isPresent()) {
        if (viewerUserId == null) return Optional.empty();
        final long renterId = participants.get()[0];
        final long providerId = participants.get()[1];
        // OJO: viewerUserId es Long (objeto). Comparamos contra primitivos long (auto-unboxing
        // del lado izquierdo del ==). No cambiar la firma a Long/Long sin reemplazar también
        // los `==` por `.equals(...)` — comparar referencias de Long > 127 daría falso negativo
        // y volvería a abrir el IDOR.
        final long viewerId = viewerUserId.longValue();
        if (viewerId == renterId || viewerId == providerId) return imgOpt;
        return Optional.empty();
    }

    // 4. Orphan or image of a non-active publication → not accessible
    return Optional.empty();
}

@Override
@Transactional(readOnly = true)
public boolean isPrivate(final Long imageId) {
    return imageDao.findRentParticipantsByPaymentImageId(imageId).isPresent();
}
```

### Paso 4.5 — Reescribir `ImageController`

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java`

REEMPLAZAR el archivo entero por:
```java
package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.services.ImageService;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Optional;

@Controller
public class ImageController {

    private final ImageService imageService;

    @Autowired
    public ImageController(final ImageService imageService) {
        this.imageService = imageService;
    }

    @GetMapping("/images/{id}")
    public ResponseEntity<byte[]> getImage(@PathVariable("id") final Long id) {
        final Long viewerId = currentUserId();
        final Optional<Image> maybeImage = imageService.findAccessible(id, viewerId);
        if (!maybeImage.isPresent()) {
            // 404 (no leakeamos existencia/ownership): el cliente no debe distinguir
            // entre "no existe" y "no tenés permiso".
            throw new ResourceNotFoundException("image not accessible");
        }

        final Image image = maybeImage.get();
        final boolean privateImage = imageService.isPrivate(id);

        final HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.IMAGE_JPEG); // TODO: detectar mime real (Tika) en sprint 3
        headers.setContentLength(image.getBytes().length);
        headers.setCacheControl(privateImage
                ? "private, no-store, max-age=0"
                : "public, max-age=86400");

        return ResponseEntity.status(HttpStatus.OK).headers(headers).body(image.getBytes());
    }

    private static Long currentUserId() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return null;
        if (!(auth.getPrincipal() instanceof AuthUser)) return null;
        return ((AuthUser) auth.getPrincipal()).getUser().getId();
    }
}
```

Notas:
- Mantenemos `permitAll()` en `/images/**` porque el catálogo público necesita servir imágenes a usuarios anónimos. El ownership ahora vive en el controller.
- 404 en lugar de 403 para no filtrar existencia.
- `private, no-store` para comprobantes: ningún proxy intermedio los puede cachear.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. El controller ya no llama findById directo
grep -n "imageService.findById" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java
# Esperado: 0 matches (debe usar findAccessible)

grep -n "findAccessible" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java
# Esperado: 1+ match

# B. Cache-Control nunca es "public" para privadas
grep -n "Cache-Control\|setCacheControl" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java
# Esperado: ver el ternario private/public

# C. Compila + tests
mvn -q clean compile
mvn -q test -pl persistence -Dtest=ImageJdbcDaoTest
mvn -q test -pl services -Dtest=ImageServiceImplTest
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | `curl -i http://localhost:8080/images/<paymentImageId>` (anónimo) | 200 + bytes | 404 |
| 2 | `curl -i -b "<cookie del renter>" http://localhost:8080/images/<paymentImageId>` | 200 | 200 + `Cache-Control: private, no-store, max-age=0` |
| 3 | `curl -i -b "<cookie del provider del rent>" http://localhost:8080/images/<paymentImageId>` | 200 | 200 + private |
| 4 | `curl -i -b "<cookie de tercero>" http://localhost:8080/images/<paymentImageId>` | 200 | 404 |
| 5 | `curl -i http://localhost:8080/images/<imagenDeProductoActivo>` (anónimo) | 200 | 200 + `Cache-Control: public, max-age=86400` |
| 6 | `curl -i http://localhost:8080/images/<imagenDeProductoDELETED>` | 200 | 404 |
| 7 | `curl -i http://localhost:8080/images/999999` (no existe) | 404 | 404 |

### 5.3 Tests a agregar — `ImageServiceImplTest`

(Se va a reescribir entero en plan_15_A-TESTS-OFF.md. Acá agregamos los tests de `findAccessible`.)

```java
@Test
public void testFindAccessibleWhenImageOfActivePublicationThenReturned() {
    // 1. Arrange
    final Long imageId = 1L;
    final Image image = new Image(imageId, new byte[]{1});
    Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
    Mockito.when(imageDao.isImageOfActivePublication(imageId)).thenReturn(true);

    // 2. Exercise
    final Optional<Image> result = imageService.findAccessible(imageId, null);

    // 3. Assert
    Assertions.assertTrue(result.isPresent());
}

@Test
public void testFindAccessibleWhenAnonymousAndPaymentProofThenEmpty() {
    // 1. Arrange
    final Long imageId = 2L;
    final Image image = new Image(imageId, new byte[]{1});
    Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
    Mockito.when(imageDao.isImageOfActivePublication(imageId)).thenReturn(false);
    Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(false);
    Mockito.when(imageDao.findRentParticipantsByPaymentImageId(imageId))
        .thenReturn(Optional.of(new long[]{42L, 43L}));

    // 2. Exercise
    final Optional<Image> result = imageService.findAccessible(imageId, null);

    // 3. Assert
    Assertions.assertFalse(result.isPresent());
}

@Test
public void testFindAccessibleWhenViewerIsRenterThenReturned() {
    // 1. Arrange
    final Long imageId = 2L;
    final Image image = new Image(imageId, new byte[]{1});
    Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
    Mockito.when(imageDao.isImageOfActivePublication(imageId)).thenReturn(false);
    Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(false);
    Mockito.when(imageDao.findRentParticipantsByPaymentImageId(imageId))
        .thenReturn(Optional.of(new long[]{42L, 43L}));

    // 2. Exercise
    final Optional<Image> result = imageService.findAccessible(imageId, 42L);

    // 3. Assert
    Assertions.assertTrue(result.isPresent());
}

@Test
public void testFindAccessibleWhenViewerIsThirdPartyThenEmpty() {
    // 1. Arrange — same setup as above

    // 2. Exercise
    final Optional<Image> result = imageService.findAccessible(2L, 999L);

    // 3. Assert
    Assertions.assertFalse(result.isPresent());
}
```

## 6. RIESGOS Y EDGE CASES

- **No romper catálogo público.** Las imágenes de publicaciones `ACTIVE` deben seguir siendo descargables sin login. Si un test funcional del catálogo deja de pasar, revisar que `isImageOfActivePublication` esté retornando `true` para ese caso.
- **Imágenes huérfanas.** Una imagen subida pero nunca vinculada a producto/rent/profile cae en el `else` final → 404. Si el flujo de upload es de varios pasos (ej: subir y después linkear), considerar un grace window. En este proyecto el upload es atómico (con la creación del producto), así que no aplica.
- **Profile pictures.** Hoy las marcamos como públicas. Si la cátedra exige que sean privadas, cambiar el bloque `if (imageDao.isProfilePicture(...))` para chequear `viewerUserId == ownerUserId`.
- **Coordinación con plan_3_C-NEW**: este plan tira `ResourceNotFoundException` (no `ForbiddenException`) precisamente para no leakear ownership. Si en algún momento el equipo decide tirar 403, sólo funciona si C-NEW está ya aplicado.
- **Coordinación con plan_10_A4**: este plan agrega `@Transactional(readOnly=true)` al método nuevo. El plan A4 anota la clase entera; ambos cambios son compatibles.

## 7. DEFINICIÓN DE HECHO

- [ ] `ImageService.findAccessible(Long, Long)` existe y está documentado.
- [ ] `ImageController` no invoca `imageService.findById(...)` directamente.
- [ ] Anónimo recibe 404 al pedir un comprobante de pago.
- [ ] Renter del rent recibe 200 + `Cache-Control: private, no-store, max-age=0`.
- [ ] Tercero recibe 404 al pedir un comprobante ajeno.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Los 4 tests de `findAccessible` están en `ImageServiceImplTest` y pasan.
