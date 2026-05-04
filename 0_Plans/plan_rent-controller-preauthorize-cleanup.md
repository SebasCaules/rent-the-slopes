# Rent Controller PreAuthorize Cleanup

## Goal

Remove controller-level rent ownership checks that duplicate `@PreAuthorize` authorization already enforced by `RentServiceImpl`.

## Scope

- Update `RentRequestController` provider/renter/participant action endpoints to call the service action directly.
- Remove now-unused imports.
- Keep `cancelRent` unchanged because it currently receives the acting user id and enforces participant access inside the service method, not through `@PreAuthorize`.

## Verification

- Compile the webapp module or run targeted Maven tests if dependencies are available.
