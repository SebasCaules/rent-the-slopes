# Fix: Remove duplicate self-provider validator

## Problem

The "can't rent your own product" rule is implemented twice for `POST /products/{id}/rent`:

1. `@PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #id)")` on
   `ProductController.rentProduct`, backed by `RentAccessHandler.canCreateRent` /
   `ProductAccessHandler.isOwner`. Rejects with `AccessDeniedException` (403),
   handled by `ProductControllerAdvice.handleSelfProvider` → redirect with
   `selfProviderError` flash → `product.flash.selfProviderError`.
2. `@NotSelfProvider` class-level constraint on `RentForm`, backed by
   `NotSelfProviderValidator`. Adds a field error on `productId` via
   `validation.rentForm.selfProvider`.

Spring resolves and validates `@Valid` arguments (including `@NotSelfProvider`)
during argument resolution, which happens *before* the `@PreAuthorize` AOP
interceptor runs the method body. So for a self-provider request:

- `@NotSelfProvider` computes a violation that is written into `BindingResult`,
  doing an extra `productService.existsById` + `getProductById` call.
- `@PreAuthorize` then denies access first, throwing `AccessDeniedException`
  before the controller body (which checks `errors.hasErrors()`) ever runs.

Result: `NotSelfProviderValidator` is dead code — its violation and message key
(`validation.rentForm.selfProvider`) are never surfaced to the user, and it
duplicates a rule already enforced declaratively at the web layer
(`docs/security.md` ownership pattern / `docs/domain-and-layering.md` Single
Source of Truth).

## Fix

Keep `@PreAuthorize` + `RentAccessHandler.canCreateRent` as the single source of
truth. Remove the dead validator entirely:

- `webapp/src/main/java/.../form/RentForm.java`: remove `@NotSelfProvider`
  annotation and its import.
- Delete `webapp/src/main/java/.../validation/annotations/NotSelfProvider.java`.
- Delete `webapp/src/main/java/.../validation/validators/NotSelfProviderValidator.java`.
- Remove `validation.rentForm.selfProvider` key from `messages.properties`,
  `messages_en.properties`, `messages_fr.properties`.

`product.flash.selfProviderError` (the key actually shown to the user) and
`ProductControllerAdvice.handleSelfProvider` are unaffected.

## Verification

- `mvn -pl webapp -am compile` to confirm no leftover references.
