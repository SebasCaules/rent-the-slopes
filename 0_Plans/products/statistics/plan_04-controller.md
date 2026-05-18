# Phase 4 — Controller

> Part of the per-product statistics feature. See the parent plan at
> [`0_Plans/products/plan_provider-statistics.md`](../plan_provider-statistics.md) for full context.
> **Prerequisites:** Phase 1 + 2 + 3 (persistence, DTOs/contracts, service impl).

---

## Goal

Add the `ProductStatisticsController` that maps `GET /products/{id}/stats` and hands the pre-computed `ProductStatistics` DTO to the view.

---

## `ProductStatisticsController`

**Location:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductStatisticsController.java`

```java
@Controller
public class ProductStatisticsController {

    private final ProductStatisticsService productStatisticsService;

    @Autowired
    public ProductStatisticsController(final ProductStatisticsService productStatisticsService) {
        this.productStatisticsService = productStatisticsService;
    }

    @RequestMapping(value = "/products/{id}/stats", method = RequestMethod.GET)
    public ModelAndView productStats(
            @PathVariable("id") final Long id,
            @ModelAttribute("loggedUser") final User loggedUser) {

        final ProductStatistics stats = productStatisticsService.getStatistics(id, loggedUser.getId());
        final ModelAndView mav = new ModelAndView("statistics/product");
        mav.addObject("stats", stats);
        return mav;
    }
}
```

### Notes

- `loggedUser` is guaranteed non-null because `/products/{id}/stats` falls under the existing `anyRequest().hasAnyRole(USER, ADMIN)` catch-all in `WebAuthConfig`. No `WebAuthConfig` change needed.
- Ownership is enforced inside `productStatisticsService.getStatistics(...)` via `productService.getOwnedProduct(...)` which throws `ForbiddenException` for non-owners. The `GlobalExceptionHandler` maps that to a 403 page. The controller does **not** try-catch it.
- The view name `"statistics/product"` means the JSP will live at `WEB-INF/views/statistics/product.jsp` (created in Phase 5).

---

## Verification

```bash
mvn clean package -DskipTests
```

Build must succeed. The app won't render the stats page yet (JSP is missing), but visiting `/products/{id}/stats` should produce a 500 with "could not resolve view" rather than a compilation error — that's expected at this stage.
