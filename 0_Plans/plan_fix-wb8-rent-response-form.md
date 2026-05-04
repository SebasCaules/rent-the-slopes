# Plan: use RentResponseForm for rent responses

## Goal
Fix WB8 by binding rent accept/reject POSTs through `RentResponseForm` with Bean Validation instead of a raw `@RequestParam boolean accepted`.

## Steps
1. Update `RentRequestController.respond` to receive `@Valid @ModelAttribute("rentResponseForm") RentResponseForm` plus `BindingResult`.
2. Handle validation errors by redirecting back to the rent page with an error flash attribute.
3. Keep the URL `@PathVariable rentId` as the only canonical rent identifier.
4. Remove redundant `rentId` state from `RentResponseForm` and the hidden form inputs.
5. Run focused webapp build/tests.
