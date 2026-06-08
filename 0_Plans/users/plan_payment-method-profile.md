# Plan — Payment method en el perfil (reemplaza la sección CBU)

> Tipo: **Feature / Refactor** · Tópico: `users/`
> Estado: **implementado** (Fases 0–6 + 8, 2026-06-08). Fase 7 (flujo de reserva) sigue diferida.

## 1. Objetivo

Reemplazar la sección **CBU** del perfil por una sección **Método de pago** con dos opciones
combinables: **efectivo** (`CASH`) y **transferencia bancaria** (`BANK_TRANSFER`).

Reglas pedidas:

1. El usuario marca efectivo, transferencia, ambos o ninguno (dos checkboxes).
2. Si marca **transferencia bancaria** → el **CBU es obligatorio** (22 dígitos), siempre que esa
   opción esté tildada (validación de form, no sólo al publicar).
3. La sección **no es obligatoria** en general. **Sí** es obligatoria para **publicar / tener
   publicaciones**: en ese caso el usuario debe tener **al menos un método** (efectivo, transferencia
   o ambos).
4. Nueva **columna en `users`** que indica el método elegido, modelada con un **enum**:
   `CASH`, `BANK_TRANSFER`, `BOTH`, `NONE`.

## 2. Estado actual (lo que ya existe)

| Pieza | Hoy | Archivo |
|---|---|---|
| Columna | `cbu VARCHAR(64)` nullable | `users` (schema.sql:26, V5) |
| Modelo | `User.cbu` + `changeCbu(String)` | `models/.../User.java` |
| DAO | `UserDao.updateCbu` → `UserJpaDao` (`user.changeCbu`) | `persistence(-contracts)` |
| Service | `UserService.updateCbu` + `getMissingPublishPrerequisites` (flag `CBU` si cbu vacío) | `UserServiceImpl:218-240` |
| Prereq enum | `PublishPrerequisite { PICKUP_SPOTS, CBU }` | `models/enums/PublishPrerequisite.java` |
| Form | `UpdateCbuForm` (`@Pattern ^$\|^\d{22}$`) | `webapp/.../form/UpdateCbuForm.java` |
| Controller | `ProfileController` `@ModelAttribute updateCbuForm` + `POST /profile/cbu` | `ProfileController:92-100,220-231` |
| Vista perfil | sección "CBU" (`profile/index.jsp:311-342`) + flags `cbuMissing` | `profile/index.jsp` |
| Publish gate | `PublishProductController` consume `getMissingPublishPrerequisites` | `PublishProductController:50,59-68` |
| Rent approve | gate por CBU presente → `ProviderCbuRequiredException` | `RentServiceImpl.approveRent:194-208` |
| Rent UI provider | warning "Cargá tu CBU antes de aprobar" si `empty providerCbu` | `rent-action-panel.tag:36-50` |

> ⚠️ **Colisión de nombres:** ya existe `models/enums/PaymentMethod.java` con valores
> `UPLOAD`/`CASH` que representa **cómo el inquilino notificó el pago de una reserva** (otro dominio).
> El enum nuevo del perfil **NO** puede llamarse `PaymentMethod`. Se usa **`PaymentPreference`**.

## 3. Decisiones de diseño (defaults elegidos — ajustables en supervisión)

- **Enum nuevo:** `PaymentPreference { NONE, CASH, BANK_TRANSFER, BOTH }` en `models/enums`,
  implementa `HasMessageCode`. Lleva la lógica de mapeo "dos checkboxes → enum" como **única fuente
  de verdad** (no en el controller):
  ```java
  public boolean acceptsCash() { return this == CASH || this == BOTH; }
  public boolean acceptsBankTransfer() { return this == BANK_TRANSFER || this == BOTH; }
  public boolean isNone() { return this == NONE; }
  public static PaymentPreference of(boolean cash, boolean bankTransfer) {
      if (cash && bankTransfer) return BOTH;
      if (cash) return CASH;
      if (bankTransfer) return BANK_TRANSFER;
      return NONE;
  }
  ```
- **Se conserva la columna `cbu`**: el CBU sigue siendo el dato necesario cuando hay transferencia.
  La preferencia y el CBU son columnas separadas. (No se borra `cbu`.)
- **`CBU` al destildar transferencia:** se **conserva** el valor de `cbu` guardado (no se borra), para
  no perder el dato si el usuario lo vuelve a tildar. La preferencia es la que manda en los gates.
- **Validación de form (regla 2):** cross-field, si `acceptsBankTransfer` ⇒ `cbu` no vacío y 22
  dígitos. Implementada como validador **class-level** (`@ValidPaymentMethod`) con contrato/interface,
  error atado al campo `cbu` (mismo patrón que `@ValidPriceRange` / `@PasswordMatch`).
  La regla "al menos un método" **NO** va en el form (sólo se exige al publicar).
- **Publish prerequisite:** se reemplaza `PublishPrerequisite.CBU` por `PublishPrerequisite.PAYMENT_METHOD`.
  `getMissingPublishPrerequisites` marca faltante si `user.getPaymentPreference() == NONE`.
- **Rent approve gate (defensa en profundidad):** cambia de "tiene CBU" a "tiene método de pago"
  (`paymentPreference != NONE`). **Se mantiene el nombre** `ProviderCbuRequiredException` (decisión:
  simplicidad, evitar renombre cross-capa) — su semántica pasa a "el proveedor no tiene método de
  pago configurado"; agregar comentario aclaratorio en la clase. Esto evita el bug de que un proveedor
  **sólo efectivo** publique pero no pueda aprobar reservas.
- **Backfill de la migración:** filas con `cbu` no vacío → `BANK_TRANSFER`; resto → `NONE`.

## 4. Fases

### Fase 0 — Migración y schema (paridad PG ↔ HSQLDB)

- `persistence/src/main/resources/db/migration/V52__add_user_payment_preference.sql`:
  ```sql
  ALTER TABLE users ADD COLUMN payment_preference VARCHAR(16) NOT NULL DEFAULT 'NONE';
  ALTER TABLE users ADD CONSTRAINT chk_user_payment_preference
      CHECK (payment_preference IN ('NONE','CASH','BANK_TRANSFER','BOTH'));
  -- backfill: quien ya tenía CBU cargado quedaba habilitado para cobrar por transferencia
  UPDATE users SET payment_preference = 'BANK_TRANSFER'
      WHERE cbu IS NOT NULL AND TRIM(cbu) <> '';
  ```
- `persistence/src/test/resources/schema.sql`: agregar la columna + check a la tabla `users`
  (HSQLDB) para mantener paridad.
- `persistence/src/test/resources/populator.sql`: si hay usuarios con `cbu` en fixtures, setearles
  `payment_preference` coherente; el resto `NONE` (default cubre, pero declararlo donde un test lo
  necesite).

> Regla del proyecto: **nunca tocar la DB remota**; toda migración es local. No editar migraciones ya
> aplicadas; sólo agregar `V52`.

### Fase 1 — Modelo (`models`)

- Nuevo `models/enums/PaymentPreference.java` (ver §3) con `getMessageCode()` →
  `enum.payment-preference.<name lower>`.
- `User`:
  - Campo `@Enumerated(EnumType.STRING) @Column(name="payment_preference", length=16, nullable=false)`
    `private PaymentPreference paymentPreference = PaymentPreference.NONE;` (patrón igual a
    `deactivationSource`).
  - Getter `getPaymentPreference()`.
  - Mutación de dominio: extender `changeCbu` o agregar
    `changePaymentMethod(PaymentPreference preference, String cbu)` que setea ambos campos juntos
    (intención de negocio única). El builder agrega `paymentPreference(...)` con default `NONE`.

### Fase 2 — Persistencia (`persistence-contracts` + `persistence`)

- `UserDao`: reemplazar `updateCbu(Long, String)` por
  `updatePaymentMethod(Long userId, PaymentPreference preference, String cbu)`
  (o agregar el nuevo y deprecar el viejo; preferible **reemplazar** para no dejar dos caminos).
- `UserJpaDao`: implementar llamando `user.changePaymentMethod(preference, cbu)`.
- Tests `UserJpaDaoTest`: test de escritura que asserta con `JdbcTestUtils.countRowsInTableWhere`
  sobre `payment_preference` **y** `cbu` (todas las columnas escritas), happy path por cada
  combinación relevante (CASH sin cbu, BANK_TRANSFER con cbu, BOTH, NONE limpia).

### Fase 3 — Servicio (`service-contracts` + `services`)

- `UserService`:
  - Reemplazar `updateCbu` por `updatePaymentMethod(Long userId, PaymentPreference preference, String cbu)`.
  - `getMissingPublishPrerequisites`: cambiar el chequeo `CBU` por
    `if (user.getPaymentPreference() == null || user.getPaymentPreference().isNone()) missing.add(PAYMENT_METHOD);`
- `UserServiceImpl`: `@Transactional`, normaliza cbu (`normalizeNullable`), log INFO sin PII
  (no loguear el CBU; sí `userId` y la `preference`).
- **NO se toca `RentServiceImpl` ni `ProviderCbuRequiredException`** (lado reserva diferido — ver
  Fase 7). El gate de aprobar reserva sigue exigiendo CBU como hoy.
- Tests services (Mockito, sin `verify`):
  - `UserServiceImplTest`: `getMissingPublishPrerequisites` → con `NONE` incluye `PAYMENT_METHOD`;
    con `CASH`/`BANK_TRANSFER`/`BOTH` no lo incluye. (Mockear `pickupSpotService`.)

### Fase 4 — Form + validación (`webapp`)

- Nuevo `webapp/.../form/UpdatePaymentMethodForm.java`:
  - `boolean acceptsCash`, `boolean acceptsBankTransfer`, `String cbu` (con `@Size(max=22)`).
  - Implementa contrato `PaymentMethodSelection { isAcceptsCash(); isAcceptsBankTransfer(); getCbu(); }`.
- Validador class-level:
  - `annotations/ValidPaymentMethod.java` (`@Target(TYPE)`, mensaje `{payment.method.cbu.required}`).
  - `validators/PaymentMethodValidator.java`: si `acceptsBankTransfer` ⇒ `cbu` matchea `^\d{22}$`;
    error con `addPropertyNode("cbu")`. (No exige "al menos uno".)
- Borrar `UpdateCbuForm` (y su uso) una vez migrado.
- Registrar el validador en `docs/forms-and-validation.md` (tabla "Current validators inventory").

### Fase 5 — Controller (`ProfileController`)

- `@ModelAttribute("updatePaymentMethodForm")`: prefill desde
  `loggedUser.getPaymentPreference()` (`acceptsCash`/`acceptsBankTransfer`) + `getCbu()`.
- Endpoint: reemplazar `POST /profile/cbu` por `POST /profile/payment-method`:
  - `@Valid` + `BindingResult` inmediatamente después.
  - En error → re-render `profile/index` (no redirect).
  - OK → `userService.updatePaymentMethod(id, PaymentPreference.of(acceptsCash, acceptsBankTransfer), cbu)`
    + flash `paymentMethodSuccess` + `redirect:/profile`.
- `renderProfileView`: cambiar `missingPublishCbu` → `missingPublishPaymentMethod`
  (`missing.contains(PublishPrerequisite.PAYMENT_METHOD)`).

### Fase 6 — Vista perfil (`profile/index.jsp`) + i18n

- Reemplazar el bloque `<%-- ===== CBU ===== --%>` (líneas ~311-342) por la sección **Método de pago**,
  **editable** (mismo patrón lectura→editar→guardar/cancelar que el resto del perfil, vía
  `data-inline-form`):
  - **Estado de lectura (read):** muestra el método actual del usuario (`loggedUser.paymentPreference`
    vía `getMessageCode()` con `<spring:message>` → "Efectivo", "Transferencia bancaria", "Ambos",
    "Ninguno configurado") y, si acepta transferencia, el CBU enmascarado/visible. Botón **Editar**
    (`data-inline-action="edit"`).
  - **Estado de edición (edit):** los dos checkboxes (`<form:checkbox path="acceptsCash">`,
    `<form:checkbox path="acceptsBankTransfer">`) con `<spring:message>` + `<c:out>`, el campo CBU, y
    botones **Cancelar** (`data-inline-action="cancel"`, restaura los valores originales) y **Guardar**
    (submit). Como hay 2 checkboxes + 1 input, **no** sirve el inline de una sola línea del CBU actual:
    usar el toggle read/edit a nivel de bloque (la sección entra en modo edición completa).
  - Campo CBU **condicional**: visible/required sólo cuando "transferencia" está tildada (toggle por JS
    progresivo dentro del modo edición; el server igual valida con `@ValidPaymentMethod`). Reusar el
    input numérico existente (`inputmode`, `maxlength=22`, `pattern`, `oninput` replace `\D`) y los
    `data-original-value` para que **Cancelar** revierta sin recargar.
  - `<form:errors path="cbu">` para el mensaje de "CBU requerido" (si hay error, la sección abre directo
    en modo edición, igual que hoy con `cbuHasErrors`).
  - Flag `profile-section--needs-attention` cuando `missingPublishPaymentMethod`
    (`data-publish-prereq="PAYMENT_METHOD"`).
- **JS inline (dentro de `index.jsp`, ~595-694):** hoy maneja un solo input de texto y restaura
  `data-original-value` al cancelar. Adaptarlo (o agregar una rama) para que **Cancelar** restaure
  también el estado `checked` de los dos checkboxes y vuelva a esconder/mostrar el CBU según
  corresponda. El auto-open por publish-prereq (~682-694) ya busca `[data-inline-form]` dentro de la
  sección → reusable tal cual con `data-publish-prereq="PAYMENT_METHOD"`.
- Flash: `cbuSuccess` → `paymentMethodSuccess`.
- i18n (los 3 archivos `messages*.properties` — `es` puede heredar del default):
  - **Nuevas:** `profile.paymentMethod.title/description/cash.label/bankTransfer.label/cbu.label`,
    `payment.method.cbu.required`, `enum.payment-preference.{none,cash,bank_transfer,both}`,
    `enum.publish-prerequisite.payment_method`, `profile.flash.paymentMethodUpdated`,
    `publish.gate.field.payment_method`.
  - **Revisar/retirar** las viejas de CBU que queden huérfanas (`profile.cbu.*`,
    `profile.flash.cbuUpdated`, `enum.publish-prerequisite.cbu`, `publish.gate.field.cbu`).
  - Mantener `cbu.invalid` (lo reusa el mensaje de formato 22 dígitos) y las claves del flujo de
    reserva (`manage.payment.cbu.label`, `manage.copy.cbu`, etc.).

### Fase 7 — Flujo de reserva (UI provider + renter) — ⛔ FUERA DE ALCANCE (diferida)

> **Decisión:** el lado de la reserva se planea aparte, en otro trabajo. Esta fase **no se implementa
> ahora** y el código de reserva **no se toca** (`RentServiceImpl`, `ProviderCbuRequiredException`,
> `rent-action-panel.tag`, `detail.jsp`/`manage.jsp` quedan como están, anclados a CBU).
>
> **Gap conocido y aceptado mientras tanto:** un proveedor que elija **sólo efectivo** podrá *publicar*
> (gate nuevo), pero al *aprobar* una reserva el código actual le seguirá exigiendo CBU
> (`ProviderCbuRequiredException`). Se resolverá en el plan futuro del lado reserva.

Cuando se retome (referencia para el plan futuro):

- `rent-action-panel.tag`: condicionar el warning del proveedor a `paymentPreference == NONE` (no a
  `empty providerCbu`); pasar `providerPaymentPreference` al tag.
- `detail.jsp` / `manage.jsp`: mostrar CBU sólo si el proveedor acepta transferencia; si sólo efectivo,
  copy "coordinar pago en efectivo". Reusar `pawCopyToClipboard`.
- `RentServiceImpl.approveRent`: mover el gate de `provider.getCbu()` a `provider.getPaymentPreference()`.
- Enhebrar la preferencia del proveedor en `RentManageView`/payload (`RentServiceImpl` ~640-670).

### Fase 8 — Tests, docs y limpieza

- Tests de persistencia y servicios (fases 2-3) verdes; `mvn clean package` sin warnings nuevos.
- Actualizar docs afectados: `docs/forms-and-validation.md` (validador nuevo),
  y este plan registrado en `0_Plans/CATALOG.md` (sección `users/`).
- Buscar referencias residuales: `grep -rin "cbu" webapp services` para no dejar copy/flag colgado.
- Correr `/gp` (good-practice) sobre los archivos modificados antes de cerrar.

## 5. Checklist de convenciones (anti-reincidencia cátedra)

- [ ] Enum nuevo con `HasMessageCode`; **sin** `getDisplayName()`. `name()` para persistencia/HTTP.
- [ ] Lógica "checkboxes→enum" y "al menos un método" en **modelo/servicio**, no en el controller ni el JSP.
- [ ] `@Transactional` en writes del service; `getMissingPublishPrerequisites` es read.
- [ ] Validador inyecta **service** (si necesitara DB), no DAO; aquí es puro form → sin inyección.
- [ ] Migración + paridad `schema.sql`; `populator.sql` consistente; check constraint.
- [ ] Tests de write asertan **todas** las columnas escritas con `JdbcTestUtils.countRowsInTableWhere`.
- [ ] Sin `Mockito.verify`/`spy`; asertar retorno/estado.
- [ ] JSP: `<c:out>` en datos de usuario, `<spring:message>` en todo texto, `<form:errors>` para el CBU.
- [ ] Sin PII en logs (no loguear el CBU).
- [ ] Versiones sólo en POM padre; nada nuevo de Spring Boot.

## 6. Decisiones de supervisión (resueltas)

1. **CBU al destildar transferencia → CONSERVAR.** No se borra el valor de `cbu`; la preferencia es la
   que manda en los gates.
2. **Enum nuevo `PaymentPreference`** (no se reusa el `PaymentMethod` existente: son dominios distintos
   — `UPLOAD/CASH` es "cómo notificó el pago el inquilino" sobre `rents`; lo nuevo es la preferencia del
   proveedor sobre `users`, con 4 estados `NONE/CASH/BANK_TRANSFER/BOTH` que no mapean al otro).
3. **Excepción: se mantiene `ProviderCbuRequiredException`** (simplicidad, sin renombre cross-capa);
   su semántica pasa a "el proveedor no tiene método de pago".

4. **Fase 7 (flujo de reserva) → DIFERIDA, fuera de alcance.** Por ahora no se toca nada del lado de
   la reserva; se planea aparte. Gap conocido aceptado: proveedor sólo-efectivo puede publicar pero el
   aprobar reserva sigue exigiendo CBU hasta que se haga ese plan.

### Alcance de este trabajo

Fases **0–6 + 8**. La Fase 7 queda como referencia para un plan futuro.
