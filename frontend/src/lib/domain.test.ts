import { describe, expect, it } from 'vitest';
import {
  Category,
  Currency,
  Gender,
  PaymentPreference,
  ProductStatus,
  RentStatus,
  ReportReason,
  Size,
  applicableSizesByCategory,
  categoryMessageCode,
  conditionMessageCode,
  currencyMessageCode,
  genderMessageCode,
  isProductStatusProviderSettable,
  isRentStatusCompleted,
  isRentStatusExpired,
  isRentStatusFinal,
  isRentStatusRejected,
  isSizeValidForCategory,
  OCCUPYING_DATE_RENT_STATUSES,
  paymentPreferenceAcceptsBankTransfer,
  paymentPreferenceAcceptsCash,
  paymentPreferenceMessageCode,
  paymentPreferenceOf,
  productStatusMessageCode,
  rentStatusMessageCode,
  reportReasonMessageCode,
  sizeMessageCode,
  usesSize,
  Condition,
} from './domain';

describe('usesSize', () => {
  it('returns true for CLOTHING categories', () => {
    // 1. Arrange
    const clothingCategories = [
      Category.JACKET,
      Category.PANTS,
      Category.BASE_LAYER,
      Category.MID_LAYER,
      Category.SNOWSUIT,
      Category.VEST,
    ];

    // 2. Exercise
    const results = clothingCategories.map(usesSize);

    // 3. Assert
    expect(results).toEqual(clothingCategories.map(() => true));
  });

  it('returns true for FOOTWEAR categories', () => {
    // 1. Arrange
    const footwearCategories = [Category.SKI_BOOTS, Category.SNOWBOARD_BOOTS];

    // 2. Exercise
    const results = footwearCategories.map(usesSize);

    // 3. Assert
    expect(results).toEqual(footwearCategories.map(() => true));
  });

  it('returns false for EQUIPMENT categories', () => {
    // 1. Arrange
    const equipmentCategories = [Category.SKIS, Category.SKI_POLES, Category.SNOWBOARD];

    // 2. Exercise
    const results = equipmentCategories.map(usesSize);

    // 3. Assert
    expect(results).toEqual(equipmentCategories.map(() => false));
  });

  it('returns false for ACCESSORIES categories', () => {
    // 1. Arrange
    const accessoriesCategories = [Category.GLOVES, Category.HELMET, Category.GOGGLES];

    // 2. Exercise
    const results = accessoriesCategories.map(usesSize);

    // 3. Assert
    expect(results).toEqual(accessoriesCategories.map(() => false));
  });
});

describe('isSizeValidForCategory', () => {
  it('accepts every CLOTHING size for a CLOTHING category', () => {
    // 1. Arrange
    const clothingSizes = [Size.XXS, Size.XS, Size.S, Size.M, Size.L, Size.XL, Size.XXL];

    // 2. Exercise
    const results = clothingSizes.map((size) => isSizeValidForCategory(size, Category.JACKET));

    // 3. Assert
    expect(results).toEqual(clothingSizes.map(() => true));
  });

  it('rejects FOOTWEAR sizes for a CLOTHING category', () => {
    // 1. Arrange
    const footwearSize = Size.EU_42;

    // 2. Exercise
    const result = isSizeValidForCategory(footwearSize, Category.JACKET);

    // 3. Assert
    expect(result).toBe(false);
  });

  it('accepts every FOOTWEAR size for a FOOTWEAR category', () => {
    // 1. Arrange
    const footwearSizes = [Size.EU_36, Size.EU_42, Size.EU_48];

    // 2. Exercise
    const results = footwearSizes.map((size) =>
      isSizeValidForCategory(size, Category.SKI_BOOTS),
    );

    // 3. Assert
    expect(results).toEqual(footwearSizes.map(() => true));
  });

  it('rejects CLOTHING sizes for a FOOTWEAR category', () => {
    // 1. Arrange
    const clothingSize = Size.M;

    // 2. Exercise
    const result = isSizeValidForCategory(clothingSize, Category.SKI_BOOTS);

    // 3. Assert
    expect(result).toBe(false);
  });
});

describe('applicableSizesByCategory', () => {
  it('maps CLOTHING categories to exactly the 7 clothing sizes, in enum order', () => {
    // 1. Arrange
    const expected = [Size.XXS, Size.XS, Size.S, Size.M, Size.L, Size.XL, Size.XXL];

    // 2. Exercise
    const result = applicableSizesByCategory[Category.JACKET];

    // 3. Assert
    expect(result).toEqual(expected);
  });

  it('maps FOOTWEAR categories to exactly the 25 footwear sizes, in enum order', () => {
    // 1. Arrange
    const expected = [
      Size.EU_36,
      Size.EU_36_5,
      Size.EU_37,
      Size.EU_37_5,
      Size.EU_38,
      Size.EU_38_5,
      Size.EU_39,
      Size.EU_39_5,
      Size.EU_40,
      Size.EU_40_5,
      Size.EU_41,
      Size.EU_41_5,
      Size.EU_42,
      Size.EU_42_5,
      Size.EU_43,
      Size.EU_43_5,
      Size.EU_44,
      Size.EU_44_5,
      Size.EU_45,
      Size.EU_45_5,
      Size.EU_46,
      Size.EU_46_5,
      Size.EU_47,
      Size.EU_47_5,
      Size.EU_48,
    ];

    // 2. Exercise
    const result = applicableSizesByCategory[Category.SKI_BOOTS];

    // 3. Assert
    expect(result).toEqual(expected);
  });

  it('maps EQUIPMENT/ACCESSORIES categories to an empty array', () => {
    // 1. Arrange
    const nonSizedCategories = [Category.SKIS, Category.GLOVES, Category.HELMET];

    // 2. Exercise
    const results = nonSizedCategories.map((category) => applicableSizesByCategory[category]);

    // 3. Assert
    expect(results).toEqual([[], [], []]);
  });
});

describe('message code helpers', () => {
  it('resolves categoryMessageCode using the kebab-case slug', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const result = categoryMessageCode(Category.BASE_LAYER);

    // 3. Assert
    expect(result).toBe('enum.category.base-layer');
  });

  it('resolves sizeMessageCode using the kebab-case slug', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const result = sizeMessageCode(Size.EU_36_5);

    // 3. Assert
    expect(result).toBe('enum.size.eu-36-5');
  });

  it('resolves conditionMessageCode using the kebab-case slug', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const result = conditionMessageCode(Condition.LIKE_NEW);

    // 3. Assert
    expect(result).toBe('enum.condition.like-new');
  });

  it('resolves currencyMessageCode using the lowercase slug', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const result = currencyMessageCode(Currency.ARS);

    // 3. Assert
    expect(result).toBe('enum.currency.ars');
  });

  it('resolves genderMessageCode using the lowercase slug', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const result = genderMessageCode(Gender.UNISEX);

    // 3. Assert
    expect(result).toBe('enum.gender.unisex');
  });

  it('resolves productStatusMessageCode using the kebab-case slug', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const result = productStatusMessageCode(ProductStatus.PAUSED_NO_PICKUP_SPOT);

    // 3. Assert
    expect(result).toBe('enum.status.paused-no-pickup-spot');
  });

  it('resolves rentStatusMessageCode using the kebab-case slug', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const result = rentStatusMessageCode(RentStatus.PAYMENT_ACCEPTANCE_EXPIRED);

    // 3. Assert
    expect(result).toBe('enum.rent-status.payment-acceptance-expired');
  });

  it('resolves paymentPreferenceMessageCode using the lowercase name', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const result = paymentPreferenceMessageCode(PaymentPreference.BANK_TRANSFER);

    // 3. Assert
    expect(result).toBe('enum.payment-preference.bank_transfer');
  });

  it('resolves reportReasonMessageCode using the raw uppercase name', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const result = reportReasonMessageCode(ReportReason.SPAM_DUPLICATE);

    // 3. Assert
    expect(result).toBe('report.reason.SPAM_DUPLICATE');
  });
});

describe('isProductStatusProviderSettable', () => {
  it('returns true for ACTIVE, PAUSED and DELETED', () => {
    // 1. Arrange
    const settable = [ProductStatus.ACTIVE, ProductStatus.PAUSED, ProductStatus.DELETED];

    // 2. Exercise
    const results = settable.map(isProductStatusProviderSettable);

    // 3. Assert
    expect(results).toEqual([true, true, true]);
  });

  it('returns false for system/admin-managed statuses', () => {
    // 1. Arrange
    const systemManaged = [
      ProductStatus.PENDING_LOCATION,
      ProductStatus.UNDER_REVIEW,
      ProductStatus.PAUSED_NO_PICKUP_SPOT,
    ];

    // 2. Exercise
    const results = systemManaged.map(isProductStatusProviderSettable);

    // 3. Assert
    expect(results).toEqual([false, false, false]);
  });
});

describe('rent status dashboard classification', () => {
  it('classifies REJECTED and CANCELLED as rejected', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const results = [RentStatus.REJECTED, RentStatus.CANCELLED].map(isRentStatusRejected);

    // 3. Assert
    expect(results).toEqual([true, true]);
  });

  it('classifies EXPIRED and RETURN_LATE as expired', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const results = [RentStatus.EXPIRED, RentStatus.RETURN_LATE].map(isRentStatusExpired);

    // 3. Assert
    expect(results).toEqual([true, true]);
  });

  it('classifies PAYMENT_ACCEPTED and RETURNED as completed', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const results = [RentStatus.PAYMENT_ACCEPTED, RentStatus.RETURNED].map(isRentStatusCompleted);

    // 3. Assert
    expect(results).toEqual([true, true]);
  });

  it('classifies every non-ACTIVE-dashboard status as final', () => {
    // 1. Arrange
    const active = [RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING, RentStatus.RETURN_PENDING];
    const nonActive = [RentStatus.REJECTED, RentStatus.EXPIRED, RentStatus.RETURNED];

    // 2. Exercise
    const activeResults = active.map(isRentStatusFinal);
    const nonActiveResults = nonActive.map(isRentStatusFinal);

    // 3. Assert
    expect(activeResults).toEqual(active.map(() => false));
    expect(nonActiveResults).toEqual(nonActive.map(() => true));
  });
});

describe('OCCUPYING_DATE_RENT_STATUSES', () => {
  it('contains exactly the statuses that still hold a block', () => {
    // 1. Arrange
    const expected = new Set([
      RentStatus.PENDING,
      RentStatus.APPROVED,
      RentStatus.PAYMENT_PENDING,
      RentStatus.PAYMENT_ACCEPTED,
      RentStatus.RETURN_PENDING,
      RentStatus.RETURNED,
      RentStatus.RETURN_LATE,
    ]);

    // 2. Exercise — nothing to exercise, asserting the constant directly

    // 3. Assert
    expect(OCCUPYING_DATE_RENT_STATUSES).toEqual(expected);
  });

  it('excludes the released/terminal statuses', () => {
    // 1. Arrange
    const released = [
      RentStatus.REJECTED,
      RentStatus.CANCELLED,
      RentStatus.EXPIRED,
      RentStatus.PAYMENT_CANCELLED,
      RentStatus.PAYMENT_ACCEPTANCE_EXPIRED,
    ];

    // 2. Exercise
    const results = released.map((status) => OCCUPYING_DATE_RENT_STATUSES.has(status));

    // 3. Assert
    expect(results).toEqual(released.map(() => false));
  });
});

describe('paymentPreferenceOf', () => {
  it('returns BOTH when both flags are true', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const result = paymentPreferenceOf(true, true);

    // 3. Assert
    expect(result).toBe(PaymentPreference.BOTH);
  });

  it('returns CASH when only cash is true', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const result = paymentPreferenceOf(true, false);

    // 3. Assert
    expect(result).toBe(PaymentPreference.CASH);
  });

  it('returns BANK_TRANSFER when only bank transfer is true', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise
    const result = paymentPreferenceOf(false, true);

    // 3. Assert
    expect(result).toBe(PaymentPreference.BANK_TRANSFER);
  });

  it('throws when neither flag is true', () => {
    // 1. Arrange — nothing to arrange

    // 2. Exercise & 3. Assert
    expect(() => paymentPreferenceOf(false, false)).toThrow();
  });

  it('round-trips with the acceptsCash/acceptsBankTransfer predicates', () => {
    // 1. Arrange
    const both = paymentPreferenceOf(true, true);

    // 2. Exercise
    const acceptsCash = paymentPreferenceAcceptsCash(both);
    const acceptsBankTransfer = paymentPreferenceAcceptsBankTransfer(both);

    // 3. Assert
    expect(acceptsCash).toBe(true);
    expect(acceptsBankTransfer).toBe(true);
  });
});
