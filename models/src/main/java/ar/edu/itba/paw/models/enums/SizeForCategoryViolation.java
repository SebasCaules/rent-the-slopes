package ar.edu.itba.paw.models.enums;

/**
 * Outcome of the size/category compatibility rule (see {@code ProductService.validateSizeForCategory}).
 * Returned wrapped in an {@code Optional}: an empty optional means the size is valid for the category.
 */
public enum SizeForCategoryViolation implements HasMessageCode {
    /** A clothing/footwear category requires a size, but none was provided. */
    SIZE_REQUIRED,
    /** An accessories/equipment category does not admit a size, but one was provided. */
    SIZE_NOT_ALLOWED,
    /** A size was provided for a clothing/footwear category, but it is not valid for that category. */
    SIZE_INVALID_FOR_CATEGORY;

    @Override
    public String getMessageCode() {
        return "enum.size-for-category-violation." + name().toLowerCase().replace('_', '-');
    }
}
