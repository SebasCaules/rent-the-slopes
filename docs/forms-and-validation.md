## Forms & Validation

### Where to validate

All input validation belongs in **Form classes**. Use standard `javax.validation` annotations wherever possible (`@NotBlank`, `@Email`, `@Size`, etc.).

Rules enforced by form validation must not be revalidated in controllers.

Controllers must rely on @Valid and must not duplicate validation logic.

Services may assume that input coming from forms is already validated.

However, when a business rule is critical for domain consistency, the method to validate it must live in the service layer and be used only by validators. 

| Concern                           | Location                             |
| --------------------------------- | ------------------------------------ |
| Simple field validation           | Bean Validation annotations on forms |
| Cross-field validation            | Custom class-level validators        |
| Validation requiring DB access    | Custom validator calling a service   |
| Business rules used by validators | Service methods                      |


### Custom validators

Custom validator classes live in `webapp/validation/`. Use subdirectories `webapp/validation/annotations` and `webapp/validation/validators` to keep them organised as the project grows.

### Validators that need database access

If a validator must look up data (e.g. checking whether a `productId` exists), inject a **Service** into the validator — never inject a DAO directly.

### Business-rule validation

When validation encodes a business rule (e.g. size/category compatibility), the logic belongs in the **Service** as a dedicated method (e.g. `validateSizeForCategory`). The custom validator calls that service method:

```java
productService.validateSizeForCategory(size, category);
```

The service does **not** need to re-validate these rules — anything that reaches the service is assumed to have already passed form validation.

### Cross-field validation

When a constraint spans more than one field, declare the annotation at **class level** on the form:

```java
@ProductSizeForCategory
public class PublishProductForm { ... }
```

In the validator, bind the error to a specific field so it renders next to the right input in the UI:

```java
context.buildConstraintViolationWithTemplate(message)
       .addPropertyNode("size")
       .addConstraintViolation();
```

### Summary

| Concern | Where it lives |
|---------|---------------|
| Simple constraints | Standard `javax.validation` annotations on form fields |
| Complex constraints | Custom validator in `webapp/validation/` |
| Business logic | Service method called by the validator |
| DB lookups | Via Service (never direct DAO) |
| Cross-field rules | Class-level annotation on the form |
| Controllers | Orchestrate only — no validation |
