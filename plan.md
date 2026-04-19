# Plan: Edit Product Feature

## Context
Owners need to edit their published products from "Mis publicaciones". The "Editar producto" button already links to `/products/{id}/edit`. This implements the full GET + POST flow reusing `PublishProductForm`, `productService.updateProduct`, and `priceService.updatePrice`. Images can only be added (not deleted) from the edit form.

---

## Files to Create
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java`
- `webapp/src/main/webapp/WEB-INF/views/edit/index.jsp`

## Files to Modify
1. `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductDao.java` — add `addImages`
2. `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java` — implement `addImages`
3. `service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java` — add `addImages`
4. `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java` — implement `addImages`
5. `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductImagesValidator.java` — allow empty list
6. `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java` — restore "at least 1 image" check manually

---

## Step 1 — Add images (Persistence)

Add to `ProductDao`:
```java
void addImages(Long productId, List<byte[]> images);
```

Implement in `ProductJdbcDao.addImages`:
1. Query current max position: `SELECT COALESCE(MAX(position), 0) FROM product_images WHERE product_id = ?`
2. For each new image byte array:
   - `imageDao.createImage(bytes)` → gets new image ID
   - `INSERT INTO product_images (product_id, image_id, position) VALUES (?, ?, ?)` with position = max + 1, max + 2, ...

Mirrors the existing image-insert loop in `createProduct`. No deletion of existing images.

---

## Step 2 — Add images (Service)

Add to `ProductService` / `ProductServiceImpl`:
```java
void addImages(Long productId, List<byte[]> images);
```
Validates `productId > 0`, delegates to `productDao.addImages(productId, images)`.

---

## Step 3 — Make images optional for edit

**Problem:** `ProductImagesValidator` rejects empty lists, but for edit empty = "don't add new images."

**Fix:** Remove the "at least 1" block from `ProductImagesValidator.isValid()` (lines 30–35). Empty list now returns `true`; type/size/count checks still apply to any files that are uploaded.

**Restore publish behavior:** In `PublishProductController` POST handler, after `extractImages(...)`:
```java
if (imageBytes.isEmpty()) {
    errors.rejectValue("productImages", "validation.publishProductForm.productImages.required",
        "Debés subir al menos una imagen.");
    return new ModelAndView("publish/index");
}
if (errors.hasErrors()) {
    return new ModelAndView("publish/index");
}
```

---

## Step 4 — EditProductController

**GET `/products/{id}/edit`:**
- `productService.findById(id)` → throw `ResourceNotFoundException` if empty
- Check `product.getProviderId().equals(authUser.getUserId())` → throw `ForbiddenException` if false
- `priceService.getPriceAt(id, LocalDate.now())` → get current price
- Build a `PublishProductForm` pre-filled with all product fields + current price + currency
- Add model attributes: `product`, `productId`, plus same enum option maps as `PublishProductController` (`categories`, `conditions`, `genders`, `sizes`, `locations`, `currencies`, `categoryGroupMap`, `sizeGroupMap`)
- Render `edit/index`

**POST `/products/{id}/edit`:**
- Re-verify ownership (same check as GET)But 
- `@Valid @ModelAttribute("publishForm") PublishProductForm form` + `BindingResult errors`
- Call `extractImages(form.getProductImages(), errors)` — same helper as publish
- If `errors.hasErrors()` → re-render `edit/index` with enum maps + `product` + `productId`
- `productService.updateProduct(id, title, description, location, condition, size, brand, gender, category)`
- If `imageBytes` is non-empty → `productService.addImages(id, imageBytes)`
- `priceService.updatePrice(id, form.getPrice(), form.getCurrency())`
- Redirect to `"/my-listings"`

Helper methods to copy from `PublishProductController`: `toOptions`, `formatEnumLabel`, `getEnumDisplayName`, `normalizeOptionalText`, `extractImages`.

---

## Step 5 — `edit/index.jsp`

Mirror `publish/index.jsp` with the following changes:

- Title/heading: "Editar publicación"
- Form: `<form:form modelAttribute="publishForm" action="${pageContext.request.contextPath}/products/${productId}/edit" method="post" enctype="multipart/form-data">`
- All fields (`paw:text-input`, `paw:dropdown`) pre-filled automatically by Spring from the `publishForm` model attribute
- **Existing images section** (above the uploader): read-only thumbnail grid rendering `${product.images}` with label "Fotos actuales" — no delete buttons
- **Image uploader**: same `<paw:image-upload>` tag as publish, hint text: "Podés añadir nuevas fotos. Las fotos actuales se conservarán."
- Buttons: "Guardar cambios" (primary, type=submit) + "Descartar" (outline, href to `/my-listings`)
- Reuse the category/size JS block and number validation JS block verbatim from `publish/index.jsp`
- No success modal — redirect handles it

---

## Reused Existing Code
| What | Where |
|------|-------|
| `productService.updateProduct(...)` | `ProductService.java` + `ProductServiceImpl.java` |
| `priceService.updatePrice(...)` | `PriceService.java` + `PriceServiceImpl.java` |
| `PublishProductForm` | `webapp/form/PublishProductForm.java` |
| `ProductDao.updateProduct` SQL | `ProductJdbcDao.java` ~line 233 |
| image insert pattern | `ProductJdbcDao.createProduct` image loop |
| `ForbiddenException` / `ResourceNotFoundException` | `webapp/controller/` — handled by `GlobalExceptionHandler` |
| `@ModelAttribute` enum maps pattern | `PublishProductController.java` |

---

## Verification
1. `mvn install` — full build + all tests pass
2. `cd webapp && mvn jetty:run`
3. Log in as provider → "Mis publicaciones" → click "Editar producto"
4. Confirm form loads with all fields pre-filled and existing images shown (read-only)
5. Change title, price → "Guardar cambios" → redirects to "Mis publicaciones"
6. Click product → confirm detail page shows updated title and new price
7. Upload new images in edit form → confirm they are added alongside existing ones
8. Leave image uploader empty → confirm existing images are preserved
9. Different user visits `/products/{id}/edit` directly → confirm 403 error page
