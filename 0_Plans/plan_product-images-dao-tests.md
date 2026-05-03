## Product Images DAO Test Updates

1. Add coverage for adding images to a product that already has images, including appended positions.
2. Add coverage that an empty image list leaves existing product images untouched.
3. Expand batch `findByProductIds` tests to include multiple product IDs from `populator.sql`, while keeping read tests fixture-only.
4. Run the focused persistence test class.
