package ar.edu.itba.paw.models.enums;

/**
 * Outcome of the size/category compatibility rule (see {@code ProductService.validateSizeForCategory}).
 * Returned wrapped in an {@code Optional}: an empty optional means the size is valid for the category.
 * The webapp validator maps each value to its localized message, so the domain layer stays free of
 * i18n message keys.
 */
public enum SizeForCategoryViolation {
    /** A clothing/footwear category requires a size, but none was provided. */
    SIZE_REQUIRED,
    /** An accessories/equipment category does not admit a size, but one was provided. */
    SIZE_NOT_ALLOWED,
    /** A size was provided for a clothing/footwear category, but it is not valid for that category. */
    SIZE_INVALID_FOR_CATEGORY
}
