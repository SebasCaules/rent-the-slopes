# Plan: Image Access Control (protected flag + image_access table)

## Context

Currently, `ImageServiceImpl.findAccessible()` derives access permissions *implicitly* from the image's usage context: it checks whether the image is referenced in `product_images`, `users.profile_picture_id`, or `rents.payment_image_id`, and joins through those tables each time a request is served.

The goal is to replace this implicit derivation with an **explicit, table-driven grant model**:
- Add a `protected` boolean column to `images` (default `false`; `true` for payment proofs).
- Add an `image_access` table that stores (image_id, user_id) pairs: the explicit grant list for protected images.
- Enforce access via `@PreAuthorize` on `ImageController.getImage()`, delegating to a new `ImageAccessHandler` component.
- Migrate existing payment proof images in the DB migration.

---

## Files to Create / Modify

### 1. Database migration
**New file:** `persistence/src/main/resources/db/migration/V15__add_image_access_control.sql`

```sql
ALTER TABLE images ADD COLUMN protected BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE IF NOT EXISTS image_access (
    image_id INTEGER NOT NULL REFERENCES images(id) ON DELETE CASCADE,
    user_id  INTEGER NOT NULL REFERENCES users(id)  ON DELETE CASCADE,
    PRIMARY KEY (image_id, user_id)
);

-- Mark all existing payment proof images as protected
UPDATE images
SET protected = TRUE
WHERE id IN (SELECT payment_image_id FROM rents WHERE payment_image_id IS NOT NULL);

-- Grant access to the renter
INSERT INTO image_access (image_id, user_id)
SELECT r.payment_image_id, r.renter_id
FROM rents r
WHERE r.payment_image_id IS NOT NULL;

-- Grant access to the provider
INSERT INTO image_access (image_id, user_id)
SELECT r.payment_image_id, p.provider_id
FROM rents r
JOIN products p ON p.id = r.product_id
WHERE r.payment_image_id IS NOT NULL;
```

Also update the HSQLDB test schema:
**`persistence/src/test/resources/schema.sql`** — add the same two DDL statements (no data migration needed).

---

### 2. Model
**`models/src/main/java/ar/edu/itba/paw/models/Image.java`**

Add `private final boolean protected_` field (or `isProtected`), a constructor that accepts it, and `isProtected()` getter. Existing constructors that don't supply `protected` default to `false`.

---

### 3. Persistence layer

**`persistence-contracts/.../ImageDao.java`** — add:
```java
Image createProtectedImage(byte[] bytes);           // inserts with protected=true
void grantAccess(Long imageId, Long userId);         // INSERT INTO image_access
boolean hasAccess(Long imageId, Long userId);        // SELECT from image_access
```

Remove methods that will no longer be needed (see Cleanup section).

**`persistence/.../ImageJdbcDao.java`**
- Update `ROW_MAPPER` to read the `protected` column.
- Implement `createProtectedImage()` — same as `createImage()` but passes `protected=true` in the insert map.
- Implement `grantAccess()` — `INSERT INTO image_access (image_id, user_id) VALUES (?, ?) ON CONFLICT DO NOTHING`.
- Implement `hasAccess()` — `SELECT COUNT(*) FROM image_access WHERE image_id = ? AND user_id = ? > 0`.
- Remove the three old access-derivation methods (see Cleanup).

---

### 4. Service layer

**`service-contracts/.../ImageService.java`** — add one method, remove one:
```java
// NEW: creates a protected image and atomically grants access to each userId
Image createRestrictedImage(byte[] bytes, Long... grantedUserIds);

// NEW: read-only access check used by ImageAccessHandler
boolean hasAccess(Long imageId, Long userId);
```
Remove `findAccessible()`.  
Do NOT expose `grantAccess()` as a public API — it is an internal implementation detail of `createRestrictedImage()`.

**`services/.../ImageServiceImpl.java`**
- `createRestrictedImage()` is `@Transactional`: calls `imageDao.createProtectedImage(bytes)`, then inserts one `image_access` row per `grantedUserId` via `imageDao.grantAccess()`.
- `hasAccess()` delegates directly to `imageDao.hasAccess()`.
- Remove `findAccessible()` and its internal `isParticipant()` helper.
- Keep `findById()`, `createImage()`, `deleteById()` unchanged.

**`services/.../RentServiceImpl.java`** — update `initiatePayment()`:
```java
// was:
//   final Image image = imageService.createImage(paymentProofBytes);
// new:
final Image image = imageService.createRestrictedImage(
    paymentProofBytes,
    rent.getRenterId(),
    rent.getProduct().getProviderId()
);
rentDao.updatePaymentImageId(rentId, image.getId());
```
Add `LOGGER.info("Payment proof image created imageId={} renterId={} providerId={}", ...)` after the call.

---

### 5. Auth component (new)
**New file:** `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/ImageAccessHandler.java`

```java
@Component
public class ImageAccessHandler {

    private final ImageService imageService;

    @Autowired
    public ImageAccessHandler(final ImageService imageService) {
        this.imageService = imageService;
    }

    public boolean canViewImage(final Authentication auth, final Long imageId) {
        final Optional<Image> imageOpt = imageService.findById(imageId);
        if (imageOpt.isEmpty()) return true;            // not found → let controller 404
        if (!imageOpt.get().isProtected()) return true; // public image
        final Long userId = resolveUserId(auth);
        if (userId == null) return false;               // unauthenticated + protected → 403
        return imageService.hasAccess(imageId, userId); // check image_access table
    }

    private Long resolveUserId(final Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof AuthUser))
            return null;
        return ((AuthUser) auth.getPrincipal()).getUser().getId();
    }
}
```

---

### 6. Controller
**`webapp/.../ImageController.java`**

1. Add `@PreAuthorize("@imageAccessHandler.canViewImage(authentication, #id)")` on `getImage()`.
2. Replace the `imageService.findAccessible(id, currentUserId())` call with `imageService.findById(id)` (access already guaranteed by `@PreAuthorize`).
3. Replace `accessibleImage.isPrivateImage()` cache-header check with `image.isProtected()`.
4. Remove `currentUserId()` helper if it's only used there.

---

### 7. Cleanup (delete / remove)

| Artifact | Location | Reason |
|---|---|---|
| `ImageDao.isImageOfPublication()` | `persistence-contracts` + `ImageJdbcDao` | Replaced by `protected=false` default |
| `ImageDao.isProfilePicture()` | same | same |
| `ImageDao.findRentParticipantsByPaymentImageId()` | same | Replaced by `image_access` table |
| `ImageService.findAccessible()` | `service-contracts` + `ImageServiceImpl` | Replaced by `findById()` + `@PreAuthorize` |
| `AccessibleImage` DTO | `service-contracts/.../dto/` | Cache policy now from `image.isProtected()` |

---

## Verification

**Manual (browser / curl):**
1. Anonymous user → GET `/images/{product-image-id}` → 200 ✓
2. Anonymous user → GET `/images/{profile-pic-id}` → 200 ✓
3. Anonymous user → GET `/images/{payment-proof-id}` → 403 ✓
4. Authenticated renter → GET `/images/{their-payment-proof-id}` → 200 ✓
5. Authenticated provider → GET `/images/{payment-proof-id-for-their-product}` → 200 ✓
6. Authenticated third party → GET `/images/{payment-proof-id}` → 403 ✓
7. Any user → GET `/images/99999` (non-existent) → 404 ✓

**Tests to add / update:**
- `ImageJdbcDaoTest` — `testGrantAccess`, `testHasAccess`, `testCreateProtectedImage`
- `ImageServiceImplTest` — update existing tests that reference `findAccessible()` to use `findById()` + mock `hasAccess()`
- `RentServiceImplTest` — verify `initiatePayment()` calls `grantAccess()` twice (renter + provider) — confirmed via `Assertions` on `hasAccess()` mock return, no `verify()`

Run: `mvn test -pl persistence services` to confirm all tests pass.
