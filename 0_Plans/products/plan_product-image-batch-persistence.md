# Product Image Batch Persistence

## Goal

Remove the one-by-one image persistence calls from `ProductImageServiceImpl`
while preserving generated image ids, returned id order, product image order,
and service-level transaction boundaries.

## Steps

1. Extend `ImageDao` and `ImageService` with batch create/delete operations,
   keeping the existing single-image methods for current callers.
2. Implement batch image inserts/deletes in `ImageJdbcDao`, returning generated
   ids in input order.
3. Refactor `ProductImageServiceImpl.addImages` and `syncImages` to call the
   new batch service methods once per operation.
4. Adjust service and persistence tests to cover ordered batch creation,
   batch deletion, and product-image sync flows without stubbing single-image
   calls where a batch method should be used.

## Scope

No schema migration is needed. Existing image ids remain database-generated,
and `product_images.position` is still assigned by `ProductImageDao`.
