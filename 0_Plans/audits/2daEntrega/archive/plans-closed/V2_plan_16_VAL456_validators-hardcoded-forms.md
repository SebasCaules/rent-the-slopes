# Plan: Validators acoplados a forms concretos — generalizar

**Hallazgos:** [VAL-4](../TODO_2daEntrega.md#tabla-adicional--hallazgos-v21), VAL-5, VAL-6, CC-2 (depreca `@NewPasswordMatch` + `@PasswordMatch`)
**Severidad:** ALTA · **Estado:** ⬜ pendiente
**Archivos primarios:** `webapp/.../validation/validators/*Validator.java` (8 archivos), `webapp/.../validation/annotations/*.java` (2 a deprecar)

## Problema

Ocho validators implementan `ConstraintValidator<MyAnno, ConcreteForm>` en lugar de `ConstraintValidator<MyAnno, Object>` + introspection:

| Validator | Hardcoded a | Anotación |
|---|---|---|
| `PasswordMatchValidator` | `RegisterForm` | `@PasswordMatch` |
| `NewPasswordMatchValidator` | `ChangePasswordForm` | `@NewPasswordMatch` |
| `AtLeastOneImageValidator` | `EditProductForm` | `@AtLeastOneImage` |
| `RequiredNewImagesValidator` | `PublishProductForm` | `@RequiredNewImages` |
| `NoOverlappingSpecialPricesValidator` | `PublishProductForm` | `@NoOverlappingSpecialPrices` |
| `NoSpecialMatchingDefaultValidator` | `PublishProductForm` | `@NoSpecialMatchingDefault` |
| `RentAvailabilityValidator` | `RentForm` | `@ValidRentAvailability` |
| `ProductSizeForCategoryValidator` | `PublishProductForm` | `@ProductSizeForCategory` |

Solo `PasswordsMatchValidator` está bien diseñado (usa `BeanWrapperImpl` con field names parametrizables).

## Justificación

`docs/forms-and-validation.md` § "Decoupling validators from specific forms" (verbatim):
> *"A validator like `@PasswordMatch` should not assume it is validating exactly RegisterForm. Use reflection / a contract interface … so the same constraint can be reused on ResetPasswordForm, ChangePasswordForm, etc."*

## Fix por validator

### Password matching (consolidar en `@PasswordsMatch`)

1. Borrar `@PasswordMatch` + `PasswordMatchValidator` (estaba hardcoded a `RegisterForm.password`/`confirmPassword`).
2. Borrar `@NewPasswordMatch` + `NewPasswordMatchValidator` (estaba hardcoded a `ChangePasswordForm.newPassword`/`confirmPassword`).
3. En `RegisterForm.java` reemplazar `@PasswordMatch` por `@PasswordsMatch(password="password", confirmPassword="confirmPassword")`.
4. En `ChangePasswordForm.java` reemplazar `@NewPasswordMatch` por `@PasswordsMatch(password="newPassword", confirmPassword="confirmPassword")`.
5. Borrar las claves i18n específicas si quedan duplicadas; reutilizar las de `@PasswordsMatch`.

### Image validators (`@AtLeastOneImage` + `@RequiredNewImages`)

Crear un **contract interface**:
```java
public interface ImageFormHolder {
    List<MultipartFile> getNewImages();
    List<Long> getExistingImageOrder();   // null/empty si es publish
}
```

`PublishProductForm` y `EditProductForm` implementan `ImageFormHolder`. Los dos validators pasan a:
```java
public class AtLeastOneImageValidator implements ConstraintValidator<AtLeastOneImage, ImageFormHolder> { ... }
```

(Las anotaciones siguen siendo dos para distinguir las semánticas "publish exige nuevos" vs "edit exige al menos uno total".)

### Special price validators (NoOverlapping, NoSpecialMatchingDefault)

Crear `SpecialPricesHolder` interface con `getSpecialPrices()` + `getPriceDefault()`. Aplica a `PublishProductForm` y eventualmente a un futuro `EditPriceForm`.

### `RentAvailabilityValidator` y `ProductSizeForCategoryValidator`

Generalizar a `Object` y usar `BeanWrapperImpl` para leer field names parametrizables (como `PasswordsMatchValidator`). Las anotaciones reciben `String fromField()` / `String toField()` / `String sizeField()` / `String categoryField()`.

## Plan de tests

Cada validator necesita test (Mockito-less, `Validator` real):
- Happy path en cada form que usa la anotación.
- Unhappy path: campos invertidos, faltantes, valores incorrectos.

## Verificación

- `mvn test` → green.
- Re-validar GET y POST de cada form en el browser (register, change-password, publish, edit, rent, request-rent).

## Riesgo

- MEDIO. Cambia el tipo del segundo parámetro genérico de varios validators (`<Anno, X>`). Hibernate Validator debe poder resolver — se hace probando.
- Bajo si se hace incremental (uno por uno).
