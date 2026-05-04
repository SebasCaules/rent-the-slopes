# Plan: Auto-deselect sizes when category is deselected

## Context

When a user selects a category that uses sizes (e.g., JACKET) and selects a size (e.g., M), then deselects that category, the form submits with the `size.jacket=m` parameter still present (the size checkboxes remain in the DOM until the page reloads). This causes `parseCategoryFilters()` in `CatalogController` to throw `InvalidFilterException` → HTTP 400. The same 400 occurs if a user manually constructs a URL like `?size.jacket=m` without `?category=jacket`.

**Intended outcome:** deselecting a category (via UI or URL) silently drops any size filters associated with it — no 400, clean behavior.

---

## Changes

### 1. Frontend — `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp` (lines 194–206)

Modify the existing `change` listener to uncheck all `size.<categorySlug>` checkboxes when a `category` checkbox is unchecked, before the form is submitted.

**Current code:**
```javascript
form.addEventListener('change', function (event) {
    var target = event.target;
    if (target && target.matches('input[type="checkbox"]')) {
        form.submit();
    }
});
```

**Replace with:**
```javascript
form.addEventListener('change', function (event) {
    var target = event.target;
    if (target && target.matches('input[type="checkbox"]')) {
        if (target.name === 'category' && !target.checked) {
            form.querySelectorAll('input[name="size.' + target.value + '"]')
                .forEach(function(cb) { cb.checked = false; });
        }
        form.submit();
    }
});
```

This handles the **filter-panel case**: sizes are unchecked before the form fires, so the URL is clean.

---

### 2. Backend — `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java` (`parseCategoryFilters`, lines 88–123)

Change all `throw new InvalidFilterException(...)` inside the size-parameter loop to `continue` (silently skip). This handles the **URL-manipulation case**: stale or mismatched `size.*` params are simply ignored instead of causing a 400.

Affected cases:
- **Line 97:** invalid category slug in a `size.*` param → `continue`
- **Lines 100–102:** `size.*` for a category not in the selected set → `continue`
- **Lines 103–105:** `size.*` for a category that doesn't support sizes → `continue`
- **Line 114:** invalid size slug value → `continue`
- **Lines 116–118:** size not valid for that category → `continue`

The validations for the main `category`, `location`, `gender`, and `condition` params (via `parseSlugs`) remain unchanged — only size-filter errors are silenced.

---

## Files to modify

| File | Lines |
|------|-------|
| `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp` | 194–206 |
| `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java` | 88–123 |

---

## Verification

1. **Happy path — UI**: Select JACKET + size M → deselect JACKET → page reloads with no category/size filters, no 400.
2. **URL manipulation**: Manually load `/catalog?size.jacket=m` (no category param) → page renders normally (no 400), no publications are filtered by that size.
3. **URL manipulation — non-size category**: Load `/catalog?size.gloves=m` → page renders normally.
4. **Unchanged behavior**: Selecting JACKET + size M (valid URL) → publications filtered correctly. Selecting a non-size category (SKIS) → no sizes shown.
5. **Run tests**: `mvn test -pl webapp` (if any controller tests exist) — no regressions.
