# Plan: Error Handling & Exception Management Refactor

## Context

The app's error handling was inconsistent:
- Some services returned `boolean` / `Optional.empty()` / custom result objects to signal errors; controllers branched on these with `if` checks.
- One controller used a `try-catch` for business logic (`ProductController` catching `AccessDeniedException`).
- The global `@ControllerAdvice` handled exceptions that should be dealt with per-controller (e.g. `InvalidRentStateException` as a toast, not a 500/400 page).
- `NotSelfProviderValidator` caught a business exception (`ResourceNotFoundException`) internally.

**Goal:** Three-tier error handling — validator (inline) → toast (flash + redirect) → error page — with services always throwing semantic exceptions and controllers only orchestrating.

---

## Priority Order

1. **Validator** — catches anticipated input errors before the service call; shows inline field errors.
2. **Toast** — service throws a business exception for recoverable operation failures; per-controller `@ExceptionHandler` redirects with a flash attribute rendered as a toast.
3. **Error page** — unrecoverable / security / infrastructure failures handled globally.

---

## New Exception Classes

All in `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/`:

| Class | Replaces | Thrown by |
|---|---|---|
| `InvalidPasswordResetTokenException` | `boolean false` from `isTokenValid` / `resetPassword` | `PasswordResetServiceImpl` |
| `InvalidVerificationTokenException` | `Optional.empty()` from `verifyByToken` | `EmailVerificationServiceImpl` |
| `IdentityConflictException` | `RegistrationResult.Status.IDENTITY_CONFLICT` | `UserServiceImpl` — carries existing/new names for the modal |

---

## Service Changes

### `PasswordResetService`
- `boolean isTokenValid(String)` → `void validateToken(String)` — throws `InvalidPasswordResetTokenException`
- `boolean resetPassword(String, String)` → `void resetPassword(String, String)` — throws instead of returning false

### `EmailVerificationService`
- `Optional<User> verifyByToken(String)` → `User verifyByToken(String)` — throws `InvalidVerificationTokenException`

### `UserService`
- `RegistrationResult registerOrLinkGuest(...)` → `User registerOrLinkGuest(...)` — throws `IdentityConflictException` on guest conflict
- CREATED vs COMPLETED_GUEST differentiated via `user.isVerified()`
- `RegistrationResult` model deleted

### `RentService` — no changes

---

## Controller Changes

| Controller | Change |
|---|---|
| `LoginController` | Remove `RegistrationResult` checks; add `@ExceptionHandler(IdentityConflictException)` → re-render register form with modal |
| `PasswordResetController` | Remove boolean checks; add `@ExceptionHandler(InvalidPasswordResetTokenException)` → `auth/reset-password-invalid` |
| `VerifyEmailController` | Remove null/Optional checks; add `@ExceptionHandler(InvalidVerificationTokenException)` → `auth/verify-email-invalid` |
| `ProductController` | Remove `try-catch(AccessDeniedException)` + `hasSelfProviderError()`; add `@ExceptionHandler(AccessDeniedException)` → redirect + `selfProviderError` toast; add `@ExceptionHandler(ForbiddenException, AlreadyReviewedException, InvalidRentStateException)` → redirect + `reviewError` toast |
| `RentRequestController` | Add `@ExceptionHandler(InvalidRentStateException)` → redirect + `rentStateError` toast to `/dashboard/my-rents` |
| `GlobalExceptionHandler` | Remove `InvalidRentStateException` handler (moved per-controller) |

---

## Validator Fix

`NotSelfProviderValidator` — replaced `try-catch(ResourceNotFoundException)` around `getProductById()` with an `existsById()` guard call first.

---

## JSP / i18n

- `products/detail.jsp`: removed `selfRentModal` HTML and its JS trigger; replaced with `.rts-flash` toast span; added `reviewError` toast span (from main review feature merge).
- `rents-list.jsp`: added `rentStateError` toast span.
- All 3 locale files: added `product.flash.selfProviderError` and `rent.flash.stateError` keys.

---

## Try-Catch Blocks Kept (Infrastructure Concerns)

| File | Catch | Reason |
|---|---|---|
| `AuthSupport.java` | `IllegalArgumentException` on `URI.create()` | URL parsing, safe fallback |
| `FavoritesController.java` | `IllegalArgumentException` on `URI.create()` | Referer header parsing |
| `CatalogController.java` | `IllegalArgumentException` on enum slug parsing | GET query param; silently skips invalid filters |
| `EmailVerificationServiceImpl.resendByEmail` | `VerificationCooldownException` | Intentional: prevents user-enumeration via response timing |

---

## Validation Groups (Infrastructure)

`OnCreate` and `OnUpdate` marker interfaces added in `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/groups/`. Apply via `@Validated(OnCreate.class)` / `@Validated(OnUpdate.class)` when a form has constraints that differ between create and update paths.
