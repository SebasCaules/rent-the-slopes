## Data Access & Performance

Avoid N+1 query patterns.

Do not:
- fetch entities in a loop calling the DAO multiple times;
- load related data lazily via repeated queries.

Prefer:
- fetching all required data in a single query;
- joining necessary tables;
- returning fully usable data for the use case.

Controllers and services must be aware of query efficiency.

## Error Handling

Controllers must not use try-catch for business errors.

All exceptions must be handled via:
- @ControllerAdvice
- centralized exception handlers

Services throw domain exceptions.
Controllers do not handle them directly.

## Implementation Plans

All implementation plans must be saved to `0_Plans/` in the project root before starting any feature work. Use a descriptive filename that reflects the feature, e.g. `0_Plans/plan_rental-request-flow.md` or `0_Plans/plan_user-profile-page.md`. Never start implementing without a saved plan.

## CSS Guidelines

### Do NOT use `!important`
- Avoid using `!important` in CSS under any circumstances.
- It breaks the natural cascade and makes styles hard to override and maintain.

### Do NOT write CSS inside JSP files
- Do not include `<style>` tags or inline CSS inside JSPs.
- All styles must live in dedicated CSS files (e.g., `/css/components.css`, `/css/colors.css`).

### Preferred approach
- Use Bootstrap utility classes whenever possible.
- If custom styling is needed, define reusable classes in CSS files.
- Keep separation of concerns:
  - JSP → structure & content
  - CSS → styling

## Code Style Guidelines

### Access Modifiers

- Do not omit access modifiers (`public`, `private`, `protected`).
- Every class, method, and field must explicitly declare its visibility.
- Visibility must be intentional and consistent with usage:
  - Use `private` by default.
  - Use `public` only when the element is part of the external API.
  - Avoid package-private unless there is a clear and justified reason.

- Example:
  - DAOs should NOT be package-private if they are used by services.
  - Services should expose only the methods needed by controllers.
