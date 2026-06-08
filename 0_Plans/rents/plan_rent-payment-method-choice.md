# Plan — Elección de método de pago en la reserva (renter) + invariantes de CBU

> Tipo: **Feature** · Tópico: `rents/`
> Estado: **implementado** (2026-06-08). Es la continuación (lado reserva) del plan
> [`users/plan_payment-method-profile.md`](../users/plan_payment-method-profile.md), que ya persiste
> `products.payment_preference` y el snapshot `rents.payment_preference`.
> Detalle de lo entregado y de los fixes posteriores en la **§7**.

## 1. Objetivo

1. **Detalle de producto:** mostrar los métodos de pago que la publicación ofrece **en este momento**
   (`product.paymentPreference` → Efectivo / Transferencia / Ambos). Solo display.
2. **Paso de pago de la reserva (renter):** la decisión cash vs transferencia se maneja con el
   **snapshot** de la reserva (`rent.paymentPreference`, lo ofrecido al crear la reserva), NO con el
   producto actual:
   - **BOTH** → el renter elige efectivo o transferencia.
   - **BANK_TRANSFER** → va directo al flujo de transferencia (CBU + subir comprobante).
   - **CASH** → va directo al flujo de efectivo ("marcar como pagado por afuera").
   - Mapeo al enum existente `PaymentMethod`: transferencia → `UPLOAD`; efectivo → `CASH`
     (la lógica de `initiatePayment(rentId, PaymentMethod, proofBytes)` ya existe y no cambia).
3. **Invariantes de CBU** (garantizan que el CBU está presente cuando se necesita, evitando el caso
   "transferencia ofrecida pero sin CBU"):
   - No se puede **publicar** con transferencia sin CBU. *(Ya implementado: `@ValidProductPaymentMethods`.)*
   - No se puede **borrar el CBU** mientras el proveedor tenga:
     a) alguna publicación (no borrada) que ofrezca transferencia (`BANK_TRANSFER`/`BOTH`), o
     b) alguna reserva **no saldada** cuyo snapshot ofrezca transferencia.
4. **Gate de aprobación del proveedor:** hoy el botón "Aceptar" se deshabilita si el proveedor no tiene
   CBU. Con el modelo nuevo eso está mal (una publicación **solo efectivo** no necesita CBU). Pasa a
   exigir CBU **solo** cuando el snapshot de esa reserva ofrece transferencia (y por las invariantes,
   en ese caso el CBU siempre existe). Cash-only siempre se puede aceptar.

## 2. Estado actual (lo que ya existe)

- `Rent.paymentPreference` (snapshot) y `Product.paymentPreference` persistidos (plan anterior).
- `RentService.initiatePayment(rentId, PaymentMethod, proofBytes)`:
  - `UPLOAD` → exige `paymentProofBytes`, guarda imagen → `PAYMENT_PENDING`.
  - `CASH` → sin imagen → `PAYMENT_PENDING` ("pagado por afuera").
- `InitiatePaymentForm { PaymentMethod paymentMethod=UPLOAD; MultipartFile paymentProof; }`
  + `@PaymentProofRequiredIfUpload` (proof obligatorio solo si UPLOAD).
- `rent-action-panel.tag` (renter, `APPROVED`): hoy ramifica por `${empty providerCbu}`:
  - con CBU → subir comprobante (UPLOAD); sin CBU → "marcar como pagado" (CASH).
- `approveRent` lanza `ProviderCbuRequiredException` si el proveedor no tiene CBU (gate viejo).
- `RentManageView` expone `providerCbu`, `paymentMethod`, etc. (lo arma `RentServiceImpl.buildRentManageView`).
- Perfil: `UpdateCbuForm` (`@Pattern ^$|^\d{22}$`) + `POST /profile/cbu` → `UserService.updateCbu`.

## 3. Decisiones de diseño (resueltas en supervisión)

1. **Plan + implementar ahora.**
2. La elección del renter se maneja con el **snapshot** (`rent.paymentPreference`), no con el producto.
3. **CBU obligatorio garantizado por invariantes** (no fallback en tiempo de pago):
   - publish-time: `@ValidProductPaymentMethods` (ya).
   - removal-time: bloquear borrar CBU si hay productos BT o reservas BT no saldadas.
4. **Gate de aprobación** pasa a depender del snapshot (`acceptsBankTransfer()`), no de "tiene CBU".

### "Reserva no saldada" (para la invariante de borrado de CBU)

Una reserva del proveedor "todavía necesita el CBU" si su snapshot ofrece transferencia y su estado es
**pre-pago-aceptado y no terminal**: `PENDING`, `APPROVED`, `PAYMENT_PENDING`. A partir de
`PAYMENT_ACCEPTED` (o estados terminales) el pago ya está saldado / la reserva ya no requiere el CBU.

## 4. Fases

### Fase 1 — Detalle de producto (display)

- `detail.jsp`: agregar una fila/badge "Métodos de pago" que muestre
  `<spring:message code="${product.paymentPreference.messageCode}"/>` (Efectivo / Transferencia /
  Ambos). Reusar `enum.payment-preference.*` (ya existen). Solo lectura.

### Fase 2 — Snapshot en la vista de gestión

- `RentManageView`: agregar `PaymentPreference paymentPreference` (campo + getter + constructor),
  seteado desde `rent.getPaymentPreference()` en `RentServiceImpl.buildRentManageView`.
- `manage.jsp`: pasar `rentPaymentPreference="${view.paymentPreference}"` a `<paw:rent-action-panel>`
  en cada invocación; y donde hoy decide mostrar el CBU por `empty view.providerCbu`, decidir por
  `view.paymentPreference.acceptsBankTransfer()`.

### Fase 3 — `rent-action-panel.tag` (elección del renter)

- Nuevo atributo `rentPaymentPreference` (String: `CASH`/`BANK_TRANSFER`/`BOTH`).
- Renter `APPROVED`: reemplazar la rama `empty providerCbu` por:
  - `BOTH` → chooser (radios "Efectivo" / "Transferencia"). Al elegir transferencia se muestra el
    CBU del proveedor + el upload de comprobante (submit `paymentMethod=UPLOAD`). Al elegir efectivo,
    botón "marcar como pagado" (submit `paymentMethod=CASH`). Toggle con JS progresivo; el server
    valida con `@PaymentProofRequiredIfUpload`.
  - `BANK_TRANSFER` → directo al subform de transferencia (CBU + upload), `paymentMethod=UPLOAD`.
  - `CASH` → directo al "marcar como pagado", `paymentMethod=CASH`.
- Proveedor `PENDING`: quitar el warning/disable por "sin CBU" (la invariante lo garantiza). El botón
  "Aceptar" queda siempre habilitado.
- Proveedor/renter `PAYMENT_PENDING` y demás: sin cambios (ya ramifican por `paymentMethod`).

### Fase 4 — Gate de aprobación (`approveRent`)

- `RentServiceImpl.approveRent`: exigir CBU del proveedor **solo si**
  `rent.getPaymentPreference().acceptsBankTransfer()` (defensa en profundidad; con las invariantes
  siempre estará presente). Cash-only: no exige CBU. Mantener `ProviderCbuRequiredException`.

### Fase 5 — Invariante: no borrar CBU mientras se necesite

- Queries nuevas (data facts, sin lógica de autorización):
  - `ProductDao/ProductService.providerOffersBankTransfer(providerId)` → boolean: existe producto no
    borrado con `payment_preference IN ('BANK_TRANSFER','BOTH')`.
  - `RentDao/RentService.providerHasUnsettledBankTransferRent(providerId)` → boolean: existe rent del
    proveedor con `payment_preference IN ('BANK_TRANSFER','BOTH')` y `status IN
    ('PENDING','APPROVED','PAYMENT_PENDING')`.
- Validación del form (declarativa, patrón `providerHasCbu`):
  - `UpdateCbuForm` implementa contrato `CbuClearable { getCbu(); isBankTransferObligation(); }`.
  - `@CbuRemovable` (class-level) + `CbuRemovableValidator`: si `cbu` está vacío **y**
    `isBankTransferObligation()` → error en `cbu` (`{cbu.removeBlocked}`).
  - `ProfileController`: en el `@ModelAttribute("updateCbuForm")` factory, setear
    `bankTransferObligation = productService.providerOffersBankTransfer(id) ||
    rentService.providerHasUnsettledBankTransferRent(id)`; `@InitBinder` disallow
    `bankTransferObligation` (anti-tamper). Inyectar `ProductService` en `ProfileController`.
  - El cambio de CBU (a otro válido) sigue permitido; solo se bloquea **vaciarlo**.
  > Se hace en validador alimentado por el controller (no en `UserServiceImpl`) para evitar ciclos:
  > `RentService`→`UserService` ya existe, así que inyectar Rent/Product en `UserServiceImpl` cerraría
  > un ciclo. El controller ya consume `rentService` y puede consumir `productService`.

### Fase 6 — i18n, tests, build

- i18n (es/en/fr): `manage.payment.choose.title`, `manage.payment.choose.cash`,
  `manage.payment.choose.bankTransfer`, `product.detail.paymentMethods.label`, `cbu.removeBlocked`.
  Reusar las claves de pago existentes (`manage.payment.*`, `manage.action.markPaidExternal`, etc.).
- Tests:
  - `ProductJpaDaoTest`/`RentJpaDaoTest`: `providerOffersBankTransfer` / `providerHasUnsettledBankTransferRent`
    (positivos y negativos) sobre `populator.sql` (agregar fixtures si hace falta).
  - `RentServiceImplTest`: `approveRent` cash-only no exige CBU; BT exige (snapshot).
  - Service query passthrough tests solo si tienen lógica (si son passthrough al DAO, no).
- `mvn clean package` verde.

## 5. Alcance

Fases **1–6**. No se cambia el modelo de datos (las columnas ya existen). No se toca el flujo de
`initiatePayment`/`acceptPayment`/return — solo **qué** método se ofrece/elige y las invariantes de CBU.

## 6. Build

`mvn clean package` verde — 817 tests (420 services + 397 persistence), incluidos los nuevos
(`approveRent` cash-only sin CBU, `providerOffersBankTransfer`, `providerHasUnsettledBankTransferRent`).

## 7. Estado final — lo entregado y fixes posteriores

### 7.1 Implementado (Fases 1–6)

- **Detalle de producto** (`products/detail.jsp`): muestra los métodos que la publicación ofrece hoy
  (`product.paymentPreference` → Efectivo / Transferencia), solo display. Clave nueva
  `product.detail.paymentMethods.label`.
- **Snapshot en la vista de gestión**: `RentManageView.paymentPreference` (campo + getter + constructor),
  seteado en `RentServiceImpl.buildRentManageView` desde `rent.getPaymentPreference()`. `manage.jsp` lo
  pasa a `<paw:rent-action-panel rentPaymentPreference="…">` y usa `acceptsBankTransfer()` (en vez de
  `empty providerCbu`) para los tips y el CBU del snapshot del paso 3.
- **`rent-action-panel.tag`**: nuevo atributo `rentPaymentPreference`. En `APPROVED` (renter):
  `BOTH` → chooser (radios) que togglea sub-bloque transferencia (CBU + upload, `PaymentMethod.UPLOAD`)
  vs efectivo (`PaymentMethod.CASH`); un solo método va directo. Provider `PENDING`: se quitó el gate
  "sin CBU" (warning + botón deshabilitado) — la invariante garantiza el CBU cuando hace falta.
- **`approveRent`** (`RentServiceImpl`): exige CBU **solo** si `rent.getPaymentPreference().acceptsBankTransfer()`
  (cash-only se aprueba sin CBU).
- **Invariante "no borrar CBU"**: `ProductDao/Service.providerOffersBankTransfer`,
  `RentDao/Service.providerHasUnsettledBankTransferRent`; validador class-level `@CbuRemovable`
  (`CbuClearable` contract) sobre `UpdateCbuForm`, alimentado por `ProfileController` (factory setea
  `bankTransferObligation`; `@InitBinder` lo protege de binding). Inyecté `ProductService` en `ProfileController`.
- **i18n** (es/en/fr): `manage.payment.choose.{title,cash,bankTransfer}`,
  `product.detail.paymentMethods.label`, `cbu.removeBlocked`.
- **Tests**: DAO (`providerOffersBankTransfer`, `providerHasUnsettledBankTransferRent` — positivo + negativo)
  y service (`approveRent` cash-only sin CBU; los tests existentes de `approveRent`/`respondToRent` ahora
  stubean `rent.getPaymentPreference()`).

### 7.2 Fixes posteriores (UX/copy)

- **Mensaje de efectivo equivocado**: el sub-bloque cash reusaba `manage.renter.status.approved.body.noCbu`
  ("El proveedor no configuró un CBU…"), heredado del modelo viejo. Se creó
  `manage.renter.status.approved.body.cash` (es/en/fr) y el tag ahora la usa. Idem la rama provider
  `APPROVED` ahora ramifica por `rentPaymentPreference == 'CASH'` (no por `empty providerCbu`).
- **Espacio faltante en el hint del CBU** (`product-details-fields.tag`): se veía "…saved inyour profile".
  El `<c:url>` sin salida entre el texto y el `<a>` hacía colapsar el espacio; se movió el `<c:url>`
  afuera del `<p>` y se puso texto + link en la misma línea con `&#32;`.

### 7.3 Corrección de datos del backfill (CBU-aware) — `V54`

El backfill de `V52`/`V53` puso **todo** en `BANK_TRANSFER` (supuesto "CBU era requisito para publicar"),
pero hay proveedores **sin CBU** con publicaciones → quedaban ofreciendo transferencia sin poder cobrarla
(viola la invariante). Se agregó la migración:

- **`V54__backfill_payment_preference_by_cbu.sql`**: pone en `CASH` las publicaciones de proveedores sin
  CBU (y los snapshots de las reservas de esos productos). Se hizo como migración **nueva** (no editando
  `V52`/`V53`, ya aplicadas — Flyway fallaría el checksum). Es idempotente. Pendiente: las fixtures del
  `populator.sql` (proveedores sin CBU con productos `BANK_TRANSFER`) quedan inconsistentes con la
  invariante pero no afectan tests (Flyway es PG-only; los tests usan `schema.sql`/`populator`).
