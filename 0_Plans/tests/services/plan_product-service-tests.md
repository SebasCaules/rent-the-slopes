# ProductService unit test cleanup

## Scope

Review `ProductServiceImpl` public contract and improve `ProductServiceImplTest` without changing production behavior unless a clear bug is found.

## Public methods to cover

- `getProductById`
- `getOwnedProduct`
- `getProductsByProvider`
- `createProduct`
- `updateProduct`
- `updateStatus`
- `validateSizeForCategory`
- `searchCatalog`

`existsById` is intentionally excluded because `ProductServiceImpl.existsById` only delegates to `ProductDao.existsById` without service-level behavior.
`findByLocation` is intentionally removed from the service because it has no product call-site; the remaining DAO method is outside this service cleanup.

## Test strategy

- Keep the existing JUnit 5 + Mockito style used by the services module.
- Use only mocked dependencies (`ProductDao`, `PriceService`, `ProductImageService`).
- Keep AAA comments in every test.
- Exercise exactly one `ProductServiceImpl` public method per test.
- Prefer contract assertions on returned products/pages/exceptions over implementation-detail verifications.
- Add focused scenarios for ownership, empty pages/results, missing images on create, price special cases, status updates, and catalog normalization.

## Verification

- Run the services module ProductService test class.
- If needed, run the full services module test suite.
