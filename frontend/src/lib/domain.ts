/**
 * Static domain vocabulary replicated from the backend — vocabulario estático replicado
 * del dominio; cambia solo con deploy (D-01, `0_Plans/rest-migration/final/04-frontend-transfer-spec.md`).
 *
 * Mirrors `ar.edu.itba.paw.models.enums.*` (Java, `models/src/main/java/.../enums/`). Every
 * union value is the exact `.name()` string of the Java enum constant — that is what the REST
 * API sends/expects (Jackson's default enum (de)serialization + `docs/architecture.md`: "For
 * persistence and HTTP parameters, use `.name()` directly"). The optional `*_SLUG` /
 * `*_MESSAGE_CODE` maps mirror `HasSlug`/`HasMessageCode` for parity with the JSP-era i18n keys
 * in `webapp/src/main/resources/i18n/messages*.properties` (`enum.category.<slug>`,
 * `report.reason.<NAME>`, etc.) — useful once those keys are ported into the i18n JSON bundles.
 *
 * NOT mirrored here: `Location`. Unlike every enum below, `Location` (see
 * `models/src/main/java/ar/edu/itba/paw/models/Location.java`) is a JPA `@Entity` backed by the
 * `locations` table — a dynamic, admin-managed/approved list, not a static vocabulary. The SPA
 * must fetch it from the API (`GET /locations`), never hardcode it here.
 */

// ---------------------------------------------------------------------------
// CategoryGroup — ar.edu.itba.paw.models.enums.CategoryGroup
// ---------------------------------------------------------------------------

export const CategoryGroup = {
  CLOTHING: 'CLOTHING',
  EQUIPMENT: 'EQUIPMENT',
  FOOTWEAR: 'FOOTWEAR',
  ACCESSORIES: 'ACCESSORIES',
} as const;

export type CategoryGroup = (typeof CategoryGroup)[keyof typeof CategoryGroup];

export const CATEGORY_GROUP_SLUG: Record<CategoryGroup, string> = {
  CLOTHING: 'clothing',
  EQUIPMENT: 'equipment',
  FOOTWEAR: 'footwear',
  ACCESSORIES: 'accessories',
};

// ---------------------------------------------------------------------------
// Category — ar.edu.itba.paw.models.enums.Category
// ---------------------------------------------------------------------------

export const Category = {
  JACKET: 'JACKET',
  PANTS: 'PANTS',
  BASE_LAYER: 'BASE_LAYER',
  MID_LAYER: 'MID_LAYER',
  SNOWSUIT: 'SNOWSUIT',
  VEST: 'VEST',

  SKIS: 'SKIS',
  SKI_POLES: 'SKI_POLES',
  SNOWBOARD: 'SNOWBOARD',

  SKI_BOOTS: 'SKI_BOOTS',
  SNOWBOARD_BOOTS: 'SNOWBOARD_BOOTS',

  GLOVES: 'GLOVES',
  HELMET: 'HELMET',
  GOGGLES: 'GOGGLES',
} as const;

export type Category = (typeof Category)[keyof typeof Category];

export const CATEGORIES: readonly Category[] = Object.values(Category);

export const CATEGORY_SLUG: Record<Category, string> = {
  JACKET: 'jacket',
  PANTS: 'pants',
  BASE_LAYER: 'base-layer',
  MID_LAYER: 'mid-layer',
  SNOWSUIT: 'snowsuit',
  VEST: 'vest',

  SKIS: 'skis',
  SKI_POLES: 'ski-poles',
  SNOWBOARD: 'snowboard',

  SKI_BOOTS: 'ski-boots',
  SNOWBOARD_BOOTS: 'snowboard-boots',

  GLOVES: 'gloves',
  HELMET: 'helmet',
  GOGGLES: 'goggles',
};

export const CATEGORY_GROUP_BY_CATEGORY: Record<Category, CategoryGroup> = {
  JACKET: CategoryGroup.CLOTHING,
  PANTS: CategoryGroup.CLOTHING,
  BASE_LAYER: CategoryGroup.CLOTHING,
  MID_LAYER: CategoryGroup.CLOTHING,
  SNOWSUIT: CategoryGroup.CLOTHING,
  VEST: CategoryGroup.CLOTHING,

  SKIS: CategoryGroup.EQUIPMENT,
  SKI_POLES: CategoryGroup.EQUIPMENT,
  SNOWBOARD: CategoryGroup.EQUIPMENT,

  SKI_BOOTS: CategoryGroup.FOOTWEAR,
  SNOWBOARD_BOOTS: CategoryGroup.FOOTWEAR,

  GLOVES: CategoryGroup.ACCESSORIES,
  HELMET: CategoryGroup.ACCESSORIES,
  GOGGLES: CategoryGroup.ACCESSORIES,
};

/** Mirrors `Category.getMessageCode()` — `"enum.category." + slug`. */
export function categoryMessageCode(category: Category): string {
  return `enum.category.${CATEGORY_SLUG[category]}`;
}

/** Mirrors `Category.usesSize()` — true only for CLOTHING/FOOTWEAR groups. */
export function usesSize(category: Category): boolean {
  const group = CATEGORY_GROUP_BY_CATEGORY[category];
  return group === CategoryGroup.CLOTHING || group === CategoryGroup.FOOTWEAR;
}

// ---------------------------------------------------------------------------
// Size — ar.edu.itba.paw.models.enums.Size
// ---------------------------------------------------------------------------

export const Size = {
  // CLOTHING
  XXS: 'XXS',
  XS: 'XS',
  S: 'S',
  M: 'M',
  L: 'L',
  XL: 'XL',
  XXL: 'XXL',

  // FOOTWEAR
  EU_36: 'EU_36',
  EU_36_5: 'EU_36_5',
  EU_37: 'EU_37',
  EU_37_5: 'EU_37_5',
  EU_38: 'EU_38',
  EU_38_5: 'EU_38_5',
  EU_39: 'EU_39',
  EU_39_5: 'EU_39_5',
  EU_40: 'EU_40',
  EU_40_5: 'EU_40_5',
  EU_41: 'EU_41',
  EU_41_5: 'EU_41_5',
  EU_42: 'EU_42',
  EU_42_5: 'EU_42_5',
  EU_43: 'EU_43',
  EU_43_5: 'EU_43_5',
  EU_44: 'EU_44',
  EU_44_5: 'EU_44_5',
  EU_45: 'EU_45',
  EU_45_5: 'EU_45_5',
  EU_46: 'EU_46',
  EU_46_5: 'EU_46_5',
  EU_47: 'EU_47',
  EU_47_5: 'EU_47_5',
  EU_48: 'EU_48',
} as const;

export type Size = (typeof Size)[keyof typeof Size];

export const SIZES: readonly Size[] = Object.values(Size);

export const SIZE_SLUG: Record<Size, string> = {
  XXS: 'xxs',
  XS: 'xs',
  S: 's',
  M: 'm',
  L: 'l',
  XL: 'xl',
  XXL: 'xxl',

  EU_36: 'eu-36',
  EU_36_5: 'eu-36-5',
  EU_37: 'eu-37',
  EU_37_5: 'eu-37-5',
  EU_38: 'eu-38',
  EU_38_5: 'eu-38-5',
  EU_39: 'eu-39',
  EU_39_5: 'eu-39-5',
  EU_40: 'eu-40',
  EU_40_5: 'eu-40-5',
  EU_41: 'eu-41',
  EU_41_5: 'eu-41-5',
  EU_42: 'eu-42',
  EU_42_5: 'eu-42-5',
  EU_43: 'eu-43',
  EU_43_5: 'eu-43-5',
  EU_44: 'eu-44',
  EU_44_5: 'eu-44-5',
  EU_45: 'eu-45',
  EU_45_5: 'eu-45-5',
  EU_46: 'eu-46',
  EU_46_5: 'eu-46-5',
  EU_47: 'eu-47',
  EU_47_5: 'eu-47-5',
  EU_48: 'eu-48',
};

const CLOTHING_SIZES: readonly Size[] = [
  Size.XXS,
  Size.XS,
  Size.S,
  Size.M,
  Size.L,
  Size.XL,
  Size.XXL,
];

export const CATEGORY_GROUP_BY_SIZE: Record<Size, CategoryGroup> = SIZES.reduce(
  (acc, size) => {
    acc[size] = CLOTHING_SIZES.includes(size) ? CategoryGroup.CLOTHING : CategoryGroup.FOOTWEAR;
    return acc;
  },
  {} as Record<Size, CategoryGroup>,
);

/** Mirrors `Size.getMessageCode()` — `"enum.size." + slug`. */
export function sizeMessageCode(size: Size): string {
  return `enum.size.${SIZE_SLUG[size]}`;
}

/** Mirrors `Size.isValidForCategory(Category)` — same `CategoryGroup` on both sides. */
export function isSizeValidForCategory(size: Size, category: Category): boolean {
  return CATEGORY_GROUP_BY_SIZE[size] === CATEGORY_GROUP_BY_CATEGORY[category];
}

/**
 * Talles aplicables por categoría (D-01): vocabulario estático usado por el filtro de
 * catálogo y por los forms de publicar/editar producto para acotar el `<select>` de talle
 * a los válidos según `Category.usesSize()` + `Size.isValidForCategory(category)`.
 * Categories that don't use size (EQUIPMENT/ACCESSORIES) map to an empty array.
 */
export const applicableSizesByCategory: Record<Category, Size[]> = CATEGORIES.reduce(
  (acc, category) => {
    acc[category] = usesSize(category)
      ? SIZES.filter((size) => isSizeValidForCategory(size, category))
      : [];
    return acc;
  },
  {} as Record<Category, Size[]>,
);

// ---------------------------------------------------------------------------
// Condition — ar.edu.itba.paw.models.enums.Condition
// ---------------------------------------------------------------------------

export const Condition = {
  NEW: 'NEW',
  LIKE_NEW: 'LIKE_NEW',
  GOOD: 'GOOD',
  FAIR: 'FAIR',
} as const;

export type Condition = (typeof Condition)[keyof typeof Condition];

export const CONDITIONS: readonly Condition[] = Object.values(Condition);

export const CONDITION_SLUG: Record<Condition, string> = {
  NEW: 'new',
  LIKE_NEW: 'like-new',
  GOOD: 'good',
  FAIR: 'fair',
};

export function conditionMessageCode(condition: Condition): string {
  return `enum.condition.${CONDITION_SLUG[condition]}`;
}

// ---------------------------------------------------------------------------
// Currency — ar.edu.itba.paw.models.enums.Currency
// ---------------------------------------------------------------------------

export const Currency = {
  USD: 'USD',
  ARS: 'ARS',
  EUR: 'EUR',
} as const;

export type Currency = (typeof Currency)[keyof typeof Currency];

export const CURRENCIES: readonly Currency[] = Object.values(Currency);

export const CURRENCY_SLUG: Record<Currency, string> = {
  USD: 'usd',
  ARS: 'ars',
  EUR: 'eur',
};

export function currencyMessageCode(currency: Currency): string {
  return `enum.currency.${CURRENCY_SLUG[currency]}`;
}

// ---------------------------------------------------------------------------
// Gender — ar.edu.itba.paw.models.enums.Gender
// ---------------------------------------------------------------------------

export const Gender = {
  MEN: 'MEN',
  WOMEN: 'WOMEN',
  UNISEX: 'UNISEX',
} as const;

export type Gender = (typeof Gender)[keyof typeof Gender];

export const GENDERS: readonly Gender[] = Object.values(Gender);

export const GENDER_SLUG: Record<Gender, string> = {
  MEN: 'men',
  WOMEN: 'women',
  UNISEX: 'unisex',
};

export function genderMessageCode(gender: Gender): string {
  return `enum.gender.${GENDER_SLUG[gender]}`;
}

// ---------------------------------------------------------------------------
// ProductStatus — ar.edu.itba.paw.models.enums.ProductStatus
// ---------------------------------------------------------------------------

export const ProductStatus = {
  ACTIVE: 'ACTIVE',
  PAUSED: 'PAUSED',
  DELETED: 'DELETED',
  PENDING_LOCATION: 'PENDING_LOCATION',
  UNDER_REVIEW: 'UNDER_REVIEW',
  // System-managed pause for a publication with zero active pickup spots (see
  // ProductStatus.java) — never reachable from a client form.
  PAUSED_NO_PICKUP_SPOT: 'PAUSED_NO_PICKUP_SPOT',
} as const;

export type ProductStatus = (typeof ProductStatus)[keyof typeof ProductStatus];

export const PRODUCT_STATUSES: readonly ProductStatus[] = Object.values(ProductStatus);

export const PRODUCT_STATUS_SLUG: Record<ProductStatus, string> = {
  ACTIVE: 'active',
  PAUSED: 'paused',
  DELETED: 'deleted',
  PENDING_LOCATION: 'pending-location',
  UNDER_REVIEW: 'under-review',
  PAUSED_NO_PICKUP_SPOT: 'paused-no-pickup-spot',
};

export function productStatusMessageCode(status: ProductStatus): string {
  return `enum.status.${PRODUCT_STATUS_SLUG[status]}`;
}

/**
 * Mirrors `ProductStatus.isProviderSettable()` — the only statuses a provider may set on
 * their own publication (`PATCH`/`POST .../status`). The rest are system/admin-managed.
 */
export function isProductStatusProviderSettable(status: ProductStatus): boolean {
  return (
    status === ProductStatus.ACTIVE ||
    status === ProductStatus.PAUSED ||
    status === ProductStatus.DELETED
  );
}

// ---------------------------------------------------------------------------
// RentDashboardCategory — ar.edu.itba.paw.models.enums.RentDashboardCategory
// ---------------------------------------------------------------------------

export const RentDashboardCategory = {
  ACTIVE: 'ACTIVE',
  REJECTED: 'REJECTED',
  EXPIRED: 'EXPIRED',
  FINISHED: 'FINISHED',
} as const;

export type RentDashboardCategory = (typeof RentDashboardCategory)[keyof typeof RentDashboardCategory];

// ---------------------------------------------------------------------------
// RentStatus — ar.edu.itba.paw.models.enums.RentStatus
// ---------------------------------------------------------------------------

export const RentStatus = {
  PENDING: 'PENDING',
  APPROVED: 'APPROVED',
  REJECTED: 'REJECTED',
  CANCELLED: 'CANCELLED',
  PAYMENT_PENDING: 'PAYMENT_PENDING',
  PAYMENT_ACCEPTED: 'PAYMENT_ACCEPTED',
  PAYMENT_CANCELLED: 'PAYMENT_CANCELLED',
  EXPIRED: 'EXPIRED',
  PAYMENT_ACCEPTANCE_EXPIRED: 'PAYMENT_ACCEPTANCE_EXPIRED',
  RETURN_PENDING: 'RETURN_PENDING',
  RETURNED: 'RETURNED',
  RETURN_LATE: 'RETURN_LATE',
} as const;

export type RentStatus = (typeof RentStatus)[keyof typeof RentStatus];

export const RENT_STATUSES: readonly RentStatus[] = Object.values(RentStatus);

export const RENT_STATUS_SLUG: Record<RentStatus, string> = {
  PENDING: 'pending',
  APPROVED: 'approved',
  REJECTED: 'rejected',
  CANCELLED: 'cancelled',
  PAYMENT_PENDING: 'payment-pending',
  PAYMENT_ACCEPTED: 'payment-accepted',
  PAYMENT_CANCELLED: 'payment-cancelled',
  EXPIRED: 'expired',
  PAYMENT_ACCEPTANCE_EXPIRED: 'payment-acceptance-expired',
  RETURN_PENDING: 'return-pending',
  RETURNED: 'returned',
  RETURN_LATE: 'return-late',
};

export const RENT_DASHBOARD_CATEGORY_BY_STATUS: Record<RentStatus, RentDashboardCategory> = {
  PENDING: RentDashboardCategory.ACTIVE,
  APPROVED: RentDashboardCategory.ACTIVE,
  REJECTED: RentDashboardCategory.REJECTED,
  CANCELLED: RentDashboardCategory.REJECTED,
  PAYMENT_PENDING: RentDashboardCategory.ACTIVE,
  PAYMENT_ACCEPTED: RentDashboardCategory.FINISHED,
  PAYMENT_CANCELLED: RentDashboardCategory.REJECTED,
  EXPIRED: RentDashboardCategory.EXPIRED,
  PAYMENT_ACCEPTANCE_EXPIRED: RentDashboardCategory.EXPIRED,
  RETURN_PENDING: RentDashboardCategory.ACTIVE,
  RETURNED: RentDashboardCategory.FINISHED,
  RETURN_LATE: RentDashboardCategory.EXPIRED,
};

/**
 * SSOT (mirrors `RentStatus.occupyingDateStatuses()`): a rent in one of these statuses still
 * holds its block's dates. The released/terminal statuses (REJECTED, CANCELLED, EXPIRED,
 * PAYMENT_CANCELLED, PAYMENT_ACCEPTANCE_EXPIRED) free the dates and are excluded.
 */
export const OCCUPYING_DATE_RENT_STATUSES: ReadonlySet<RentStatus> = new Set([
  RentStatus.PENDING,
  RentStatus.APPROVED,
  RentStatus.PAYMENT_PENDING,
  RentStatus.PAYMENT_ACCEPTED,
  RentStatus.RETURN_PENDING,
  RentStatus.RETURNED,
  RentStatus.RETURN_LATE,
]);

export function rentStatusMessageCode(status: RentStatus): string {
  return `enum.rent-status.${RENT_STATUS_SLUG[status]}`;
}

export function rentStatusesForDashboardCategory(
  category: RentDashboardCategory,
): RentStatus[] {
  return RENT_STATUSES.filter((status) => RENT_DASHBOARD_CATEGORY_BY_STATUS[status] === category);
}

export function isRentStatusRejected(status: RentStatus): boolean {
  return RENT_DASHBOARD_CATEGORY_BY_STATUS[status] === RentDashboardCategory.REJECTED;
}

export function isRentStatusExpired(status: RentStatus): boolean {
  return RENT_DASHBOARD_CATEGORY_BY_STATUS[status] === RentDashboardCategory.EXPIRED;
}

export function isRentStatusCompleted(status: RentStatus): boolean {
  return RENT_DASHBOARD_CATEGORY_BY_STATUS[status] === RentDashboardCategory.FINISHED;
}

export function isRentStatusFinal(status: RentStatus): boolean {
  return RENT_DASHBOARD_CATEGORY_BY_STATUS[status] !== RentDashboardCategory.ACTIVE;
}

// ---------------------------------------------------------------------------
// PaymentPreference — ar.edu.itba.paw.models.enums.PaymentPreference
// ---------------------------------------------------------------------------

export const PaymentPreference = {
  CASH: 'CASH',
  BANK_TRANSFER: 'BANK_TRANSFER',
  BOTH: 'BOTH',
} as const;

export type PaymentPreference = (typeof PaymentPreference)[keyof typeof PaymentPreference];

export const PAYMENT_PREFERENCES: readonly PaymentPreference[] = Object.values(PaymentPreference);

export function paymentPreferenceMessageCode(preference: PaymentPreference): string {
  return `enum.payment-preference.${preference.toLowerCase()}`;
}

export function paymentPreferenceAcceptsCash(preference: PaymentPreference): boolean {
  return preference === PaymentPreference.CASH || preference === PaymentPreference.BOTH;
}

export function paymentPreferenceAcceptsBankTransfer(preference: PaymentPreference): boolean {
  return preference === PaymentPreference.BANK_TRANSFER || preference === PaymentPreference.BOTH;
}

/**
 * Mirrors `PaymentPreference.of(boolean, boolean)` — folds the two publish-form checkboxes
 * (cash / bank transfer) into the corresponding preference. At least one must be true.
 */
export function paymentPreferenceOf(cash: boolean, bankTransfer: boolean): PaymentPreference {
  if (cash && bankTransfer) {
    return PaymentPreference.BOTH;
  }
  if (cash) {
    return PaymentPreference.CASH;
  }
  if (bankTransfer) {
    return PaymentPreference.BANK_TRANSFER;
  }
  throw new Error('a product must offer at least one payment method');
}

// ---------------------------------------------------------------------------
// ReportReason — ar.edu.itba.paw.models.enums.ReportReason
// ---------------------------------------------------------------------------

export const ReportReason = {
  INAPPROPRIATE_CONTENT: 'INAPPROPRIATE_CONTENT',
  FRAUDULENT_LISTING: 'FRAUDULENT_LISTING',
  MISLEADING_INFO: 'MISLEADING_INFO',
  PROHIBITED_ITEM: 'PROHIBITED_ITEM',
  SPAM_DUPLICATE: 'SPAM_DUPLICATE',
  OTHER: 'OTHER',
} as const;

export type ReportReason = (typeof ReportReason)[keyof typeof ReportReason];

export const REPORT_REASONS: readonly ReportReason[] = Object.values(ReportReason);

/** Mirrors `ReportReason.getMessageCode()` — `"report.reason." + name()` (NOT lowercased). */
export function reportReasonMessageCode(reason: ReportReason): string {
  return `report.reason.${reason}`;
}

// ---------------------------------------------------------------------------
// Slug -> enum reverse lookups (generic helper, S-F1.2)
// ---------------------------------------------------------------------------
//
// Every `*_SLUG` map above only goes enum -> slug (for building URLs/labels).
// Parsing a query param back into its enum (e.g. the catalog filter reading
// `?category=jacket` off `useSearchParams`) needs the reverse direction.
// `bySlug` builds that reverse `Map` once per enum and returns a lookup
// function that mirrors `HasSlug.tryFromSlug` (Java): `undefined` for an
// unknown/malformed slug, never a thrown error — callers `.filter(Boolean)`
// away anything that didn't resolve (same "invalid filter -> ignored, never
// 500" rule as `docs/pagination-and-search.md`).
function bySlug<E extends string>(slugMap: Record<E, string>): (slug: string) => E | undefined {
  const reverse = new Map<string, E>();
  (Object.keys(slugMap) as E[]).forEach((key) => reverse.set(slugMap[key], key));
  return (slug: string) => reverse.get(slug);
}

export const categoryFromSlug = bySlug(CATEGORY_SLUG);
export const sizeFromSlug = bySlug(SIZE_SLUG);
export const conditionFromSlug = bySlug(CONDITION_SLUG);
export const currencyFromSlug = bySlug(CURRENCY_SLUG);
export const genderFromSlug = bySlug(GENDER_SLUG);

// ---------------------------------------------------------------------------
// CatalogOrderBy — ar.edu.itba.paw.models.enums.CatalogOrderBy
// ---------------------------------------------------------------------------

export const CatalogOrderBy = {
  TITLE: 'TITLE',
  CONDITION: 'CONDITION',
  PRICE: 'PRICE',
  TOTAL_PRICE: 'TOTAL_PRICE',
  RATING: 'RATING',
} as const;

export type CatalogOrderBy = (typeof CatalogOrderBy)[keyof typeof CatalogOrderBy];

export const CATALOG_ORDER_BY_SLUG: Record<CatalogOrderBy, string> = {
  TITLE: 'title',
  CONDITION: 'condition',
  PRICE: 'price',
  TOTAL_PRICE: 'total-price',
  RATING: 'rating',
};

export const catalogOrderByFromSlug = bySlug(CATALOG_ORDER_BY_SLUG);

/** Mirrors `CatalogOrderBy.isApplicableWithDateRange(boolean)`: PRICE requires no date range, TOTAL_PRICE requires one, everything else is always available. */
export function isCatalogOrderByApplicableWithDateRange(
  orderBy: CatalogOrderBy,
  hasDateRange: boolean,
): boolean {
  if (orderBy === CatalogOrderBy.TOTAL_PRICE) {
    return hasDateRange;
  }
  if (orderBy === CatalogOrderBy.PRICE) {
    return !hasDateRange;
  }
  return true;
}

/**
 * Mirrors `ProductServiceImpl.effectiveCatalogOrderBy` — swaps PRICE<->TOTAL_PRICE to stay
 * coherent with whether a date range is active, leaving every other sort untouched (including
 * `null`/no sort requested). The catalog `<Select>` must display this value, not the raw
 * `orderBy` query param, since a previously-applied sort can go stale after the date filter
 * changes (`04 V1 §2` "Paridad no obvia — Sort options condicionales").
 */
export function effectiveCatalogOrderBy(
  requested: CatalogOrderBy | null,
  hasDateRange: boolean,
): CatalogOrderBy | null {
  if (hasDateRange && requested === CatalogOrderBy.PRICE) {
    return CatalogOrderBy.TOTAL_PRICE;
  }
  if (!hasDateRange && requested === CatalogOrderBy.TOTAL_PRICE) {
    return CatalogOrderBy.PRICE;
  }
  return requested;
}

// ---------------------------------------------------------------------------
// OrderDirection — ar.edu.itba.paw.models.enums.OrderDirection
// ---------------------------------------------------------------------------

export const OrderDirection = {
  ASC: 'ASC',
  DESC: 'DESC',
} as const;

export type OrderDirection = (typeof OrderDirection)[keyof typeof OrderDirection];

export const ORDER_DIRECTION_SLUG: Record<OrderDirection, string> = {
  ASC: 'asc',
  DESC: 'desc',
};

export const orderDirectionFromSlug = bySlug(ORDER_DIRECTION_SLUG);
