# Plan — Métodos de pago por publicación (product-level) + snapshot en la reserva

> Tipo: **Feature** · Tópico: `users/` (toca `products/` y `rents/`)
> Estado: **en implementación** (2026-06-08). Reemplaza el diseño anterior (preferencia a nivel `users`),
> que fue **revertido**: el perfil vuelve a tener sólo la sección **CBU** (opcional).

## 1. Objetivo

El método de pago deja de ser una propiedad del **usuario** y pasa a ser una propiedad de **cada
publicación**. Al publicar, el proveedor elige qué métodos acepta para **ese** producto: **efectivo**
(`CASH`), **transferencia bancaria** (`BANK_TRANSFER`) o **ambos** (`BOTH`). Puede editarlos después.

Cuando un inquilino reserva, se guarda un **snapshot** en la reserva con los métodos que el proveedor
ofrecía **al momento de crear la reserva** (el proveedor puede editar la publicación más tarde, pero la
reserva conserva lo ofrecido cuando se creó).

Reglas pedidas:

1. `/profile` **no cambia**: sigue con la sección **CBU**, ahora **opcional** (sin gate de publicar).
2. Al **publicar** (y al **editar** / **replicar**) el proveedor marca efectivo / transferencia / ambos
   (al menos uno). Dos checkboxes → enum.
3. Nueva **columna en `products`** que registra los métodos ofrecidos por esa publicación.
4. Nueva **columna en `rents`** (snapshot) con los métodos ofrecidos al crear la reserva.
5. El **CBU** es opcional en el perfil **salvo** que la publicación ofrezca **transferencia**: en ese caso,
   al publicar/editar, el proveedor **debe** tener un CBU cargado (validación de form que bloquea con un
   mensaje que linkea a `/profile`).
6. **Fuera de alcance (otro plan):** la UI donde el **inquilino elige** entre los métodos ofrecidos al
   reservar, y cualquier cambio del flujo de aprobación/pago (`RentServiceImpl.approveRent`,
   `rent-action-panel.tag`, `manage.jsp`, etc.). Este plan **sólo** persiste los métodos por publicación y
   el snapshot en la reserva.

## 2. Estado actual (baseline, tras el revert)

| Pieza | Hoy | Archivo |
|---|---|---|
| Perfil CBU | sección "CBU" + `UpdateCbuForm` + `POST /profile/cbu` + `UserService.updateCbu` | `profile/index.jsp`, `ProfileController`, `UserServiceImpl` |
| Publish gate | `PublishPrerequisite { PICKUP_SPOTS, CBU }`; `getMissingPublishPrerequisites` marca `CBU` si vacío | `models/enums/PublishPrerequisite.java`, `UserServiceImpl` |
| Enum existente | `PaymentMethod { UPLOAD, CASH }` = **cómo el inquilino notificó el pago de una reserva** (otro dominio) | `models/enums/PaymentMethod.java` |
| Product | `Product(...)` constructor; `ProductDao.createProduct(...)`/`updateProduct(...)`; `ProductService.createProduct/updateProduct/replicateProduct` | `models/Product.java`, `ProductJpaDao`, `ProductServiceImpl` |
| Rent | `Rent(product, block, renter, total, currency)`; `RentDao.createRent(productId, blockId, renterId, total, currency)`; snapshot se arma en `RentServiceImpl.createRent` (tiene el `product` cargado con lock) | `models/Rent.java`, `RentJpaDao`, `RentServiceImpl` |
| Forms publicación | `PublishProductForm` (base) + `EditProductForm extends PublishProductForm`; validadores class-level (`@AtLeastOnePickupSpot`, etc.) | `webapp/.../form/*` |
| Controllers | `PublishProductController`, `EditProductController`, `ReplicateProductController` (estos dos extienden `BaseProductFormController`) | `webapp/.../controller/*` |
| UI campos | tag compartido `product-details-fields.tag` (lo usan publish/edit/replicate) | `WEB-INF/tags/` |

> ⚠️ **Colisión de nombres:** el enum nuevo **NO** puede llamarse `PaymentMethod` (ya existe). Se usa
> **`PaymentPreference`**, ahora a nivel **product/rent** (no `users`).

## 3. Decisiones de diseño (resueltas en supervisión)

1. **Reescribir + implementar ahora** (este plan = persistencia + selección al publicar/editar + snapshot).
2. **`users` NO lleva preferencia.** El perfil queda con CBU **opcional**. Como CBU deja de ser requisito
   global de publicar, se **quita `CBU` de `PublishPrerequisite`** (queda sólo `PICKUP_SPOTS`):
   `getMissingPublishPrerequisites` ya no chequea CBU, y el gate del perfil/publish deja de marcarlo.
3. **Enum `PaymentPreference { CASH, BANK_TRANSFER, BOTH }`** (sin `NONE`: una publicación siempre ofrece
   ≥1 método), reutilizado en `Product` y `Rent`. Implementa `HasMessageCode`. Lleva el mapeo
   "dos checkboxes → enum" como única fuente de verdad:
   ```java
   public boolean acceptsCash()         { return this == CASH || this == BOTH; }
   public boolean acceptsBankTransfer() { return this == BANK_TRANSFER || this == BOTH; }
   public static PaymentPreference of(boolean cash, boolean bankTransfer) {
       if (cash && bankTransfer) return BOTH;
       if (cash)                 return CASH;
       if (bankTransfer)         return BANK_TRANSFER;
       throw new IllegalArgumentException("a product must offer at least one payment method");
   }
   ```
   El `of(false,false)` no se alcanza nunca porque el validador exige al menos uno antes de mapear; tira
   excepción como defensa en profundidad.
4. **CBU requerido si la publicación ofrece transferencia.** Validación **declarativa de form** (no en el
   controller): un validador class-level `@ValidProductPaymentMethods` sobre el contrato
   `ProductPaymentSelection { isAcceptsCash(); isAcceptsBankTransfer(); isProviderHasCbu(); }`:
   - error si **ningún** método está tildado (atado a `acceptsCash`);
   - error si `acceptsBankTransfer` y **no** hay CBU (atado a `acceptsBankTransfer`, mensaje que linkea a `/profile`).
   El **fact** `providerHasCbu` lo **provee el controller** (mismo patrón que `hasActiveRents` en el self-deactivate):
   se setea en un `@ModelAttribute("publishForm")` factory desde `loggedUser.getCbu()` y se protege de binding
   con `@InitBinder` (`setDisallowedFields("providerHasCbu")`).
5. **Snapshot del rent:** lo arma `RentServiceImpl.createRent`, que ya tiene el `product` cargado (con lock
   pesimista) → pasa `product.getPaymentPreference()` a `RentDao.createRent(...)`; el constructor de `Rent`
   recibe el `PaymentPreference` explícito (no se navega un proxy lazy adentro del modelo).
6. **Backfill:** bajo el modelo viejo, **CBU era requisito para publicar**, así que todo producto existente
   tiene proveedor con CBU → backfill de `products.payment_preference = 'BANK_TRANSFER'`; y
   `rents.payment_preference` se copia del producto de cada reserva.
   > ⚠️ **Corregido después:** el supuesto no era cierto (hay proveedores **sin CBU** con publicaciones).
   > Se agregó **`V54__backfill_payment_preference_by_cbu.sql`** que pasa a `CASH` las publicaciones de
   > proveedores sin CBU y los snapshots de sus reservas. Migración nueva (no se editaron `V52`/`V53`, ya
   > aplicadas). Detalle en [`rents/plan_rent-payment-method-choice.md`](../rents/plan_rent-payment-method-choice.md) §7.3.

## 4. Fases

### Fase 0 — Migración y schema (paridad PG ↔ HSQLDB)

- `V52__add_product_payment_preference.sql`:
  ```sql
  ALTER TABLE products ADD COLUMN payment_preference VARCHAR(16) NOT NULL DEFAULT 'BANK_TRANSFER';
  ALTER TABLE products ADD CONSTRAINT chk_product_payment_preference
      CHECK (payment_preference IN ('CASH','BANK_TRANSFER','BOTH'));
  -- backfill: bajo el modelo viejo el CBU era requisito de publicar → existentes aceptaban transferencia
  UPDATE products SET payment_preference = 'BANK_TRANSFER';
  ```
- `V53__add_rent_payment_preference.sql`:
  ```sql
  ALTER TABLE rents ADD COLUMN payment_preference VARCHAR(16) NOT NULL DEFAULT 'BANK_TRANSFER';
  ALTER TABLE rents ADD CONSTRAINT chk_rent_payment_preference
      CHECK (payment_preference IN ('CASH','BANK_TRANSFER','BOTH'));
  -- snapshot histórico: copiar lo que ofrecía el producto de cada reserva
  UPDATE rents r SET payment_preference =
      (SELECT p.payment_preference FROM products p WHERE p.id = r.product_id);
  ```
- `persistence/src/test/resources/schema.sql`: agregar las dos columnas + checks (HSQLDB) para paridad.
- `persistence/src/test/resources/populator.sql`: el default `'BANK_TRANSFER'` cubre los fixtures (los
  `INSERT` no listan la columna). Setear un valor explícito sólo donde un test nuevo lo necesite (vía
  `JdbcTemplate` en tests de escritura, no en el populator).

> Regla del proyecto: **nunca tocar la DB remota**; toda migración es local. Sólo agregar `V52`/`V53`; no
> editar migraciones aplicadas.

### Fase 1 — Modelo (`models`)

- Nuevo `models/enums/PaymentPreference.java` (ver §3) con `getMessageCode()` → `enum.payment-preference.<lower>`.
- `Product`:
  - Campo `@Enumerated(EnumType.STRING) @Column(name="payment_preference", length=16, nullable=false) private PaymentPreference paymentPreference;`
  - Getter `getPaymentPreference()`.
  - Agregar el parámetro al **constructor** (`Product(... category, paymentPreference, status, imageIds, ...)`)
    y propagarlo en `ProductServiceImpl.rebuild(...)`.
- `Rent`:
  - Campo `@Enumerated(EnumType.STRING) @Column(name="payment_preference", length=16, nullable=false) private PaymentPreference paymentPreference;`
  - Getter `getPaymentPreference()`.
  - Agregar el parámetro al **constructor** `Rent(product, block, renter, totalPrice, currency, paymentPreference)`.

### Fase 2 — Persistencia (`persistence-contracts` + `persistence`)

- `ProductDao.createProduct(...)`/`updateProduct(...)`: agregar `PaymentPreference paymentPreference`.
  - `ProductJpaDao.createProduct`: pasarlo al constructor de `Product`.
  - `ProductJpaDao.updateProduct`: agregar `p.paymentPreference = :pp` al JPQL UPDATE.
- `RentDao.createRent(...)`: agregar `PaymentPreference paymentPreference`; `RentJpaDao` lo pasa al
  constructor de `Rent`.
- Tests:
  - `ProductJpaDaoTest`: `createProduct` y `updateProduct` asertan `payment_preference` (entre las columnas
    escritas) con `JdbcTestUtils.countRowsInTableWhere`.
  - `RentJpaDaoTest`: `createRent` asierta que la reserva quedó con el `payment_preference` pasado.

### Fase 3 — Servicios (`service-contracts` + `services`)

- `ProductService.createProduct/updateProduct/replicateProduct`: agregar `PaymentPreference paymentPreference`.
  - `ProductServiceImpl`: pasarlo a `createProductShell`/`productDao.createProduct`/`productDao.updateProduct`.
  - `rebuild(...)` propaga `paymentPreference` (mapped column → presente en el shell).
- `RentServiceImpl.createRent`: pasar `product.getPaymentPreference()` a `rentDao.createRent(...)` (snapshot).
- `PublishPrerequisite`: quitar `CBU` (queda `PICKUP_SPOTS`). `UserServiceImpl.getMissingPublishPrerequisites`
  deja de chequear CBU. (CBU pasa a validarse por-publicación en el form.)
- Tests:
  - `ProductServiceImplTest`: que `createProduct`/`updateProduct`/`replicateProduct` propaguen el `PaymentPreference`
    (mockear `productDao` y asertar el valor pasado vía retorno/estado, **sin** `verify`).
  - `UserServiceImplTest`: actualizar `getMissingPublishPrerequisites` (ya no incluye CBU).

### Fase 4 — Forms + validación (`webapp`)

- `PublishProductForm` (base, lo hereda `EditProductForm`):
  - Campos `boolean acceptsCash`, `boolean acceptsBankTransfer`, `boolean providerHasCbu` (+ getters/setters).
  - `getPaymentPreference()` → `PaymentPreference.of(acceptsCash, acceptsBankTransfer)` (usado por los controllers).
  - Implementa `ProductPaymentSelection`; anotada `@ValidProductPaymentMethods`.
- `webapp/validation/ProductPaymentSelection.java` (contrato).
- `webapp/validation/annotations/ValidProductPaymentMethods.java` (`@Target(TYPE)`).
- `webapp/validation/validators/ProductPaymentMethodsValidator.java`:
  - si `!acceptsCash && !acceptsBankTransfer` → error en `acceptsCash` (`{product.payment.required}`);
  - si `acceptsBankTransfer && !providerHasCbu` → error en `acceptsBankTransfer` (`{product.payment.cbuRequired}`).
- Registrar el validador en `docs/forms-and-validation.md`.

### Fase 5 — Controllers (`webapp`)

- `BaseProductFormController.buildFormFromProduct`: prefilla `acceptsCash`/`acceptsBankTransfer` desde
  `product.getPaymentPreference()`.
- `PublishProductController`, `EditProductController`, `ReplicateProductController`:
  - `@ModelAttribute("publishForm")` factory que crea el form con `providerHasCbu` seteado desde `loggedUser`
    (CBU no vacío). (En edit/replicate también prefilla lo que corresponda; el factory es el target de binding/validación.)
  - `@InitBinder` con `setDisallowedFields("providerHasCbu")` (anti-tamper).
  - Pasar `form.getPaymentPreference()` a `createProduct`/`updateProduct`/`replicateProduct`.
- Quitar `CBU` del gate de publicar: `PublishProductController` ya consume `getMissingPublishPrerequisites`
  (que ahora sólo trae `PICKUP_SPOTS`); el modal de `publishProduct.jsp` borra la rama `field eq 'CBU'`.
- `ProfileController.renderProfileView`: quitar `missingPublishCbu` (CBU ya no es prereq). La sección CBU del
  perfil queda como campo **opcional** (sin flag de "necesario para publicar").

### Fase 6 — Vistas + i18n

- `product-details-fields.tag`: nueva `<paw:form-section>` "Métodos de pago" con dos `<form:checkbox>`
  (`acceptsCash`, `acceptsBankTransfer`), `<form:errors>` para ambos, y una nota/aviso de que transferencia
  requiere CBU (link a `/profile`). Compartida por publish/edit/replicate (un solo lugar).
- `publishProduct.jsp`: borrar la rama `field eq 'CBU'` del modal de prerequisitos.
- `profile/index.jsp`: quitar el flag `data-publish-prereq="CBU"` / `cbuMissing` de la sección CBU (el campo CBU queda).
- i18n (`messages*.properties`, `es` hereda del default):
  - **Nuevas:** `product.payment.section(.title/.intro)`, `product.payment.cash.label`,
    `product.payment.bankTransfer.label`, `product.payment.cbuHint`, `product.payment.required`,
    `product.payment.cbuRequired`, `enum.payment-preference.{cash,bank_transfer,both}`.
  - **Revisar/retirar** huérfanas: `enum.publish-prerequisite.cbu`, `publish.gate.field.cbu` (si quedan sin uso).
  - **Mantener** `cbu.invalid`, `profile.cbu.*` (la sección sigue) y las claves del flujo de reserva.

### Fase 7 — Build, tests, docs

- `mvn clean package` verde, sin warnings nuevos.
- `docs/forms-and-validation.md`: alta del validador `@ValidProductPaymentMethods`.
- `grep` de referencias residuales a CBU como prereq (`PublishPrerequisite.CBU`, `missingPublishCbu`).

## 5. Checklist de convenciones (anti-reincidencia cátedra)

- [ ] Enum nuevo con `HasMessageCode`; **sin** `getDisplayName()`; `name()` para persistencia/HTTP.
- [ ] Mapeo "checkboxes→enum" en el **modelo** (`PaymentPreference.of`), no en controller/JSP.
- [ ] Validación de "≥1 método" y "transferencia⇒CBU" en **validador**, no en el controller (el controller
      sólo **provee el fact** `providerHasCbu`).
- [ ] `@Transactional` en writes de service; reads `readOnly`.
- [ ] Snapshot del rent tomado del `product` ya cargado (sin navegar proxy lazy en el modelo).
- [ ] Migración + paridad `schema.sql`; check constraints; populator consistente (default cubre).
- [ ] Tests de write asertan **todas** las columnas escritas con `JdbcTestUtils.countRowsInTableWhere`.
- [ ] Sin `Mockito.verify`/`spy`; asertar retorno/estado.
- [ ] JSP: `<c:out>` en datos de usuario, `<spring:message>` en todo texto, `<form:errors>` por campo.
- [ ] FK como entidad (`@ManyToOne`), no `Long xId` (no aplica acá: sólo se agregan columnas enum).

## 6. Alcance

Fases **0–7**. **Fuera de alcance:** la elección del método por el inquilino al reservar y todo el flujo de
aprobación/pago (se hará en un plan aparte de `rents/`). Mientras tanto, el snapshot `rents.payment_preference`
queda persistido y listo para ese plan.
