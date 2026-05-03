# Plan: Review Submission (US — As a renter, I want to leave a review for a completed rental)

## Context

The display layer for reviews is already built. This plan adds the write path:
a user who completed a rent (`status = PAYMENT_ACCEPTED`) can leave a rating (1–5) and
an optional comment for the product. The DB constraint `UNIQUE (rent_id)` already prevents
duplicates at the storage level; the service layer enforces it gracefully before the insert.

## Files

| # | File | Action |
|---|------|--------|
| 1 | `service-contracts/.../services/exceptions/AlreadyReviewedException.java` | Create |
| 2 | `persistence-contracts/.../persistence/ReviewDao.java` | Modify (add 2 methods) |
| 3 | `persistence/.../persistence/ReviewJdbcDao.java` | Modify (implement 2 methods) |
| 4 | `service-contracts/.../services/ReviewService.java` | Modify (add 2 methods) |
| 5 | `services/.../services/ReviewServiceImpl.java` | Modify (inject RentService, implement) |
| 6 | `webapp/.../webapp/form/ReviewForm.java` | Create |
| 7 | `webapp/.../webapp/controller/ProductController.java` | Modify (GET + new POST handler) |
| 8 | `webapp/.../WEB-INF/views/products/detail.jsp` | Modify (add form + flash) |
| 9 | `webapp/.../css/reviews.css` | Modify (star rating input styles) |
| 10 | `webapp/.../i18n/messages*.properties` (×4) | Modify |
| 11 | `persistence/.../persistence/ReviewJdbcDaoTest.java` | Modify (add 5 tests) |
| 12 | `services/.../services/ReviewServiceImplTest.java` | Modify (add 5 tests) |

## Implementation

### 1. `AlreadyReviewedException`
```java
package ar.edu.itba.paw.services.exceptions;
public class AlreadyReviewedException extends RuntimeException { ... }
```

### 2. `ReviewDao` additions
```java
Review save(long productId, long reviewerId, long rentId, int rating, String comment);
Optional<Long> findEligibleRentForReview(long userId, long productId);
```

`findEligibleRentForReview` returns the most recent completed rent for that user+product
that has no review yet:
```sql
SELECT r.id FROM rents r
WHERE r.renter_id = ? AND r.product_id = ?
  AND r.status = 'PAYMENT_ACCEPTED'
  AND NOT EXISTS (SELECT 1 FROM reviews rv WHERE rv.rent_id = r.id)
ORDER BY r.id DESC LIMIT 1
```

### 3. `ReviewJdbcDao` additions
- `save`: `SimpleJdbcInsert` (already wired); catch `DuplicateKeyException` → throw `AlreadyReviewedException`
- `findEligibleRentForReview`: query above, return `Optional.ofNullable(result)`

### 4. `ReviewService` additions
```java
Review createReview(long userId, long rentId, int rating, String comment);
Optional<Long> findEligibleRentForReview(long userId, long productId);
```

### 5. `ReviewServiceImpl`
New dependency: `RentService` (to look up the rent — never inject DAO directly).
`createReview` logic:
1. `rentService.findById(rentId)` → throw `RentNotFoundException` if absent
2. `rent.getRenterId() != userId` → throw `ForbiddenException`
3. `!rent.getStatus().isCompleted()` → throw `InvalidRentStateException(rent.getStatus())`
4. `reviewDao.save(rent.getProductId(), userId, rentId, rating, comment)`
5. Log: `LOGGER.info("Review created rentId={} productId={} rating={}", ...)`

### 6. `ReviewForm`
```java
private Integer rating;   // @NotNull, @Min(1), @Max(5)
private String  comment;  // @Size(max=500)
private Long    rentId;   // hidden field, no annotation — service validates ownership
```

### 7. `ProductController` changes

**GET** `/products/{id}` — add:
```java
if (loggedUser != null) {
    reviewService.findEligibleRentForReview(loggedUser.getId(), id)
        .ifPresent(rentId -> mav.addObject("eligibleRentId", rentId));
}
```
Also add `@ModelAttribute("reviewForm") ReviewForm reviewForm` to the GET signature so
Spring keeps the form in scope for the view.

**POST** `/products/{id}/reviews`:
```java
@PostMapping("/products/{id}/reviews")
public ModelAndView submitReview(@PathVariable Long id,
    @Valid @ModelAttribute("reviewForm") ReviewForm form, BindingResult errors,
    @ModelAttribute("loggedUser") User loggedUser)
```
- Validation errors → re-render detail (call shared helper that also loads reviews/average/eligible)
- `reviewService.createReview(loggedUser.getId(), form.getRentId(), form.getRating(), form.getComment())`
- `ForbiddenException` / `InvalidRentStateException` / `AlreadyReviewedException` → re-render with error flag
- Success → `redirect:/products/{id}?reviewSent=true`

### 8. `detail.jsp` additions
- Flash: show success banner when `?reviewSent=true`
- Form (visible only when `${eligibleRentId != null}`):
  - Star rating: 5 radio inputs (`name="rating"`) styled with CSS — no JS required
  - Textarea for comment (optional, `maxlength="500"`)
  - Hidden input for `rentId`
  - Submit button

### 9. `reviews.css` additions
Star rating input: radio buttons hidden, labels styled as clickable stars that
highlight on hover/selection using the `~` CSS sibling combinator (pure CSS, no JS).

### 10. i18n keys (all 4 files)
```
reviews.form.title, reviews.form.rating.label, reviews.form.comment.placeholder,
reviews.form.submit, reviews.form.sent.title, reviews.form.sent.desc,
reviews.form.error.forbidden, reviews.form.error.already,
Min.reviewForm.rating, Max.reviewForm.rating, NotNull.reviewForm.rating,
Size.reviewForm.comment
```

### 11–12. New tests
`ReviewJdbcDaoTest`: `testSaveWhenValid`, `testSaveWhenDuplicateRent` (→ `AlreadyReviewedException`),
`testFindEligibleRentWhenEligible`, `testFindEligibleRentWhenAlreadyReviewed`,
`testFindEligibleRentWhenRentNotCompleted`

`ReviewServiceImplTest`: `testCreateReviewWhenValid`, `testCreateReviewWhenNotRenter`,
`testCreateReviewWhenRentNotCompleted`, `testCreateReviewWhenAlreadyReviewed`,
`testCreateReviewWhenRentNotFound`
