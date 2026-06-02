---
title: Fotos en reviews (multi-foto, públicas, mapeadas en la entidad con Hibernate)
created: 2026-06-02
status: APLICADO
scope: PAW20-215 — el renter adjunta varias fotos públicas opcionales al dejar una review
relacionado: [[F-reviews-and-reputation]] · supersede el bosquejo "1 foto / FK image_id / V37"
---

# Fotos en reviews — PAW20-215

El renter puede adjuntar **varias fotos opcionales** al crear una review; se muestran
**públicamente** (detalle del producto + vista de gestión del rent), servidas por el
`ImageController` existente (`GET /images/{id}`).

## Decisiones

- **Multi-foto** vía join table `review_images(review_id, image_id, position)` espejando `product_images`.
- **Públicas** (`Image.isProtected = false`), igual que las fotos de producto.
- **Mapeo Hibernate puro en la entidad `Review`** (no SQL nativo en un DAO aparte): lo que `Product`
  hacía *antes* del commit `2093133c` — `@ManyToMany @JoinTable @OrderColumn @ListIndexBase(1)`.

### Por qué Hibernate puro acá y `product_images` no

`product_images` se movió a SQL nativo a propósito ([[plan_migracion-product-images-hibernate]]):
la galería de producto **se edita** (reordenar/borrar → `@OrderColumn` es O(n)) y había **doble owner**
(mapping en `Product` + DAO nativo). En reviews esas objeciones no aplican: la review **no se edita**
(las fotos se setean una sola vez, sólo `append`), y mapeándolo **únicamente** en la entidad hay
**un solo owner** de `review_images`. Por eso el mapeo en la entidad es el calce limpio.

## Cambios aplicados

- **Migración `V41__add_review_images.sql`** + `schema.sql` (HSQLDB) — tabla `review_images` (PK
  `(review_id, image_id)`, `CHECK (position > 0)`, FKs `ON DELETE CASCADE`). `position` 1-based vía
  `@ListIndexBase(1)`. `populator.sql`: images 5/6 + review 1 con 2 fotos (resto sin fotos).
- **`Review`**: `@ManyToMany(LAZY) @JoinTable("review_images") @OrderColumn("position") @ListIndexBase(1)
  List<Image> images` + `getImages()` (inmutable) + `addImages(List<Image>)` (mutación de dominio).
- **`ReviewView`**: nuevo `List<Long> imageIds`.
- **`ReviewJpaDao`**: `findByRentId` con `LEFT JOIN FETCH r.images`; `findByProductId` con **modelo 1+1**
  (`initializeImages`: 2ª query `... LEFT JOIN FETCH r.images WHERE r.id IN :ids`) para evitar N+1 en la
  lista paginada. `ReviewDao` sin métodos nuevos.
- **`ReviewService.createReview(rentId, rating, comment, List<byte[]> imageBytes)`**; `ReviewServiceImpl`
  inyecta `ImageService`: tras `save`, si hay fotos → `imageService.createImages(bytes)` +
  `review.addImages(...)` (Hibernate inserta las join rows en el flush, misma tx).
  `getReviewViewsByProduct` mapea `imageIds` desde `getImages()` (ya inicializado por el 1+1).
- **Webapp**: `ReviewForm` + `@ValidReviewImages`/`ReviewImagesValidator` (≤5 archivos, PNG/JPEG, ≤10 MB,
  copia de `@ValidProductImages` con keys propias) + `getImageBytes()` lazy. `RentRequestController`:
  `submitReview` pasa `form.getImageBytes()`; `toReviewView` arma `imageIds` desde `getImages()`.
  `review.jsp` con `enctype="multipart/form-data"` + `<paw:image-upload path="reviewImages" multiple>`;
  `detail.jsp` y `manage.jsp` renderizan miniaturas (`<c:url>/images/{id}` + `loading="lazy"` + `alt` i18n).
  `reviews.css`: `.review-card__photos/.review-card__photo`.
- **i18n**: `reviews.form.photos.label/.hint`, `reviews.photo.alt`,
  `validation.reviewForm.reviewImages.max/.type/.size` (es default + en + fr; es hereda).
- **Tests**: `ReviewJpaDaoTest` +3 (read ordenado, 1+1, write del mapeo con `em.flush()` +
  `countRowsInTableWhere` por `position`); `ReviewServiceImplTest` +2 (con/sin fotos, asserts sobre el
  retorno, sin `Mockito.verify`).

## Verificación

`mvn clean package` verde. `ReviewJpaDaoTest` 20/20, `ReviewServiceImplTest` 17/17.
Manual: subir 2–3 fotos en `/rents/{id}/review` → miniaturas en manage + detalle; casos borde
(no-imagen, >10 MB, >5 archivos → error inline; >30 MB total → `error/413`).
