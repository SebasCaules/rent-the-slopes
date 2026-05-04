# 🎯 Corrector Eyes — TP1 (Primera Entrega) — Review Paralelo

Fecha: 2026-05-03
Modo: TP1 (Sprint 2 explícitamente excluido — todo "ProductStatus ACTIVE filter", "RentStatus de 9 valores", "flujo de pago", "3 forms paginación", "payment_image_id" se ignoró)
Scope: 5 capas auditadas en paralelo por agentes independientes consultando la wiki `PAW_Obsidian`.

## 📚 Fuentes consultadas (consistente en las 5 capas)

- `PAW_Obsidian/wiki/index.md` y navegación a `wiki/concepts/`, `wiki/entities/`
- `wiki/sources/devolucion-tp1.md`
- `wiki/sources/devolucion-tp1-referencia-15-grupos.md`
- `wiki/analyses/errores-comunes-tp1.md`
- `PAW_Directives.md`
- `.claude/skills/corrector-eyes/SKILL.md`
- `docs/{architecture,domain-and-layering,forms-and-validation,testing,guidelines,setup,logging}.md`

## 🧭 Capas auditadas (en paralelo)

| # | Capa | Reporte detallado |
|---|------|-------------------|
| 1 | models | `corrector-eyes-tp1-models-2026-05-03.md` |
| 2 | persistence (+contracts +tests +schema +populator) | `corrector-eyes-tp1-persistence-2026-05-03.md` |
| 3 | services (+contracts +tests) | `corrector-eyes-tp1-services-2026-05-03.md` |
| 4 | webapp · backend (controllers, validation, config, pom, web.xml) | `corrector-eyes-tp1-webapp-backend-2026-05-03.md` |
| 5 | webapp · frontend (JSPs, tags, CSS, i18n) | `corrector-eyes-tp1-webapp-frontend-2026-05-03.md` |

## 📊 Totales

| Severidad | models | persistence | services | wb-backend | wb-frontend | **TOTAL** |
|-----------|:------:|:-----------:|:--------:|:----------:|:-----------:|:---------:|
| 🔴 GRAVES | 3 | 1 | 5 | 8 | 4 | **21** |
| 🟠 CÓDIGO | 5 | 3 | 8 | 12 | 12 | **40** |
| 🟡 ADV    | 5 | 15 | 9 | 15 | 9 | **53** |
| **Total** | 13 | 19 | 22 | 35 | 25 | **114** |

═══════════════════════════════════════

## 🔴 GRAVES (21 hallazgos)

### Capa: models (3)
- **[M1]** Lógica de negocio en `Product.getEffectivePriceAt` — `models/.../Product.java:73-88`. EL-friendly para que las JSPs llamen directo: regla de "qué precio aplica para una fecha" pertenece a `PriceService`.
- **[M2]** `User.hasValidVerificationToken` / `hasValidResetToken` con `LocalDateTime.now()` — `User.java:84-94`. Validación + dependencia del reloj en una entidad inmutable.
- **[M3]** `Product.images/prices` y `Rent.product/block` como composiciones (no IDs) — `Product.java:28-29`, `Rent.java:12,14`. Empuja al DAO a JOINs implícitos y abre la puerta al N+1.

### Capa: persistence (1)
- **[P1]** Magic string SQL `'PAYMENT_ACCEPTED'` en `ReviewJdbcDao.java:122`. Resto del proyecto usa `RentStatus.X.name()` por parámetro. Cita G1/G5/G13.

### Capa: services (5)
- **[S1]** **Ownership delegado al controller** en `RentServiceImpl` para `approveRent`, `rejectRent`, `respondToRent`, `acceptPayment`, `initiatePayment`, `cancelPayment` (`:209-307`). Reciben sólo `rentId`; el controller hace `findOwnedByProvider().orElseThrow()` antes. Si alguien llama directo, no hay defensa.
- **[S2]** `@PreAuthorize` en `RentServiceImpl.createRent:74-77`. Mezcla con ownership manual = inconsistencia G7/G11.
- **[S3]** Service instancia entidades de dominio — `ProductServiceImpl.rebuild:262-267`. G9/G10: solo el DAO debe construir Product.
- **[S4]** N+1 en `ProductImageServiceImpl.addImages/syncImages:30-37,53-60,61-63`. Loops llamando a `imageService.createImage`/`deleteById`. Falta batch en `ImageDao`.
- **[S5]** Tests `assertDoesNotThrow` puros — `ProductImageServiceImplTest`, `UserServiceImplTest:329-351`, etc. El propio test admite "Mockito.verify is forbidden, so unit tests can only assert that the methods do not throw". Mal diseño de contrato (`void`).

### Capa: webapp · backend (8)
- **[WB1]** **Archivo basura** `webapp/src/main/webapp/controller/ProductController.java` (stub vacío empaquetado en el WAR estático).
- **[WB2]** **Credenciales Gmail commiteadas** — `application.properties:15-17` (incluye `mail.password`). Rotar la app-password.
- **[WB3]** **`rememberme.key` débil** y commiteada — `application.properties:24`. Permite forjar tokens "Recordarme".
- **[WB4]** Lógica de negocio en `EditProductController.saveEdit:67-68` resolviendo currency.
- **[WB5]** Lógica de negocio en `ProductController.productDetail:90-94` decidiendo favorito + rent elegible.
- **[WB6]** Controllers transforman colecciones (mapping → DTOs/JSON) — `ProductController:130-206`, `EditProductController:124-135`.
- **[WB7]** `ProductController.handleSelfProvider/handleReviewError:135-162` — `@ExceptionHandler` local + `extractProductId(URI)` parser manual.
- **[WB8]** `RentRequestController.respond:70-80` recibe `@RequestParam boolean accepted` sin `@Valid`/form (`RentResponseForm` existe sin usar).

### Capa: webapp · frontend (4)
- **[WF1]** `${productSpecialPricesJson}` crudo en `<script>` — `products/detail.jsp:383`. XSS pattern.
- **[WF2]** `${productCanonicalUrl}` en `history.replaceState` — `products/detail.jsp:367,376`.
- **[WF3]** EL crudo en `<script>` para `currencySymbol`, `defaultAmount` — `products/detail.jsp:385,391`.
- **[WF4]** **`messages_es.properties` VACÍO** — todo el ES vive en el default `messages.properties`. Riesgo grave de configuración i18n.

═══════════════════════════════════════

## 🟠 CÓDIGO (40 hallazgos — resumen)

### models (5)
- Import sin uso (`UUID`) en `Block.java:4`.
- Constructores telescópicos en `Rent.java:23-58` (5 firmas con null defaults).
- Inconsistencia `long` vs `Long` — `Review.java:7-9` usa `long` primitivo.
- Parámetros sin `final` en constructores — `Product.java:31-34`, `Block.java:13`, `Image.java:10,14,18`, `Review.java:14`.
- Lógica de clasificación en `RentStatus.java:18-59` (`isRejected/isExpired/isCompleted/isFinal`).

### persistence (3)
- Regla "qué status ocupa block" hardcodeada en `BlockJdbcDao.getBlocksByProductId:62-73`.
- **`hsqldb`, `spring-test`, `junit-jupiter-params` SIN `<scope>test</scope>`** en `persistence/pom.xml` — error conceptual del G4.
- `LOGGER.debug` en DAO — `FavoriteJdbcDao:22,44`.

### services (8)
- Magic strings `"EXISTING"`/`"NEW"` para `identityChoice` (UserServiceImpl, RegisterForm, register.jsp).
- Field injection `@Value("${app.base-url}")` en `RentServiceImpl:60` (resto usa constructor).
- Plugin versions hardcodeadas en `services/pom.xml` y `service-contracts/pom.xml` (TODO comment lo admite).
- 8 `try/catch` envolviendo `@Async emailService.send*` en `RentServiceImpl` que no capturan nada útil.
- `assembleAsRenter`/`assembleAsProvider:411-439` filtra silenciosamente rents sin counterparty.
- Fallback inventado a `Currency.ARS + total=0` en `RentServiceImpl:80-97` (viola invariante "todo product tiene precio").
- `ImageServiceImpl` sin logger pese a mutar 2 tablas en `createRestrictedImage`.
- `EmailServiceImpl.send:619-633` captura `MessagingException` y retorna silenciosamente.

### webapp · backend (12)
- `WebConfig` componentScan duplicado/incompleto + Flyway/DataSource/TxManager en webapp en vez de persistence.
- Field injection en `WebConfig` (FQN UserService) y en validators (`NewUserValidator`, etc.).
- Try-catch en `CatalogController:147,160,226,237` — el código tiene un `// TODO`.
- `CatalogController.catalog` >100 líneas + 8 helpers privados de parsing.
- `DashboardController.computeTabCounts/groupForActiveRows:102-127` — agrupado/ordenado en controller.
- `FavoritesController.safeRedirect:64-90` parsea URI a mano (duplicado con `AuthSupport.sanitizeInternalUrl`).
- `RentManageView$ProgressResult` con campos sin modificador (`:226-234`).
- `ProductController` recibe `ObjectMapper` para JSON inline (7 dependencias).
- `webapp/pom.xml:91-93` `commons-fileupload` con `<version>1.5</version>` en hijo.
- `RentManageView` con `LocalDate.now()` + `pricePerDay` calc + `computeProgress(RentStatus)`.

### webapp · frontend (12)
- **30 keys EN faltan en ES**, **18 keys ES faltan en EN** — drift completo de bundles.
- "Fotos actuales" hardcodeado — `editProduct.jsp:48`.
- Textos en JS/HTML sin `<spring:message>` — `rent-action-panel.tag:663,678`, `image-upload.tag:111`, `product-attribute-total.tag:22-23`, `head.jsp:108`.
- `aria-label="Logo"`/`"Toggle navigation"`/`"Close"` en navbar/profile/auth-navbar.
- `value="${value}"` sin `fn:escapeXml` en `filter-checkbox.tag:53`.
- `${fn:escapeXml(title)}` en lugar de `<c:out>` en `confirm-modal.tag:42`.
- URLs paginación concatenadas con `&` (`pagination.tag:32,48,65,85,105,122`).
- Sintaxis ambigua de comillas en atributo HTML — `verify-email-sent.jsp:46`.

═══════════════════════════════════════

## 🟡 ADVERTENCIAS (53 hallazgos — pointers a reportes por capa)

- **models (5)**: defensas contra `null` en colecciones (`Product.getImages/getPrices`), `Page.getTotalPages` con regla "0 → 1 página", `Price.isSpecial` codifica regla, falta `equals/hashCode/toString`, mensaje en inglés en `EmailAlreadyUsedException`.
- **persistence (15)**: tests sin asserts completos (Bytes, Maps, Pages), tests no unitarios (`testFindByCriteriaOrders…` con 2 calls al DAO bajo test), cobertura paginación con filtros incompleta para `findByCriteria`, `RentJdbcDao` sin `RowMapper static final`, etc.
- **services (9)**: faltan tests para `existsById`/`findByIds`/`sendUpcomingRentReminders`/passthroughs token; `[EMAIL]` con brackets en `UserServiceImplTest` (debería ser `lower@example.com`); `escapeHtml` reimplementa `HtmlUtils.htmlEscape`; etc.
- **webapp · backend (15)**: `web.xml 3.0` (subir a 4.0), `commons-fileupload` y `jetty-maven-plugin` con `<version>` en hijo, `LandingController:13-14` código comentado, `WebAuthConfig.replaceHistorySuccessHandler` HTML+JS inline con escape manual, etc.
- **webapp · frontend (9)**: `alt=""` en avatar, `alt="${name}"` sin escape defensivo, EL en string JS, encoding UTF-8 frágil, `mailto:` sin URL-encoding, etc.

═══════════════════════════════════════

## 📊 Resumen del corrector

```
🔴 GRAVES:        21
🟠 CÓDIGO:        40
🟡 ADVERTENCIAS:  53
─────────────────────
TOTAL:           114
```

## 🎯 Top 10 a arreglar YA (prioridad descontable)

1. **Rotar y sacar la app-password de Gmail del repo** — `application.properties:15-17`. Riesgo real (no solo descuento). Mover a env var.
2. **`rememberme.key` débil + commiteada** — generar 32+ bytes random (`openssl rand -base64 48`) y mover a env. Permite forjar tokens "Recordarme".
3. **Borrar `webapp/src/main/webapp/controller/ProductController.java`** — basura del WAR. Trivial.
4. **Llenar `messages_es.properties`** — copiar todo el contenido de `messages.properties`.
5. **Ownership delegado al controller en `RentServiceImpl`** — agregar `userId` a `approveRent/rejectRent/respondToRent/acceptPayment/initiatePayment/cancelPayment` y mover el `findOwnedByProvider().orElseThrow()` adentro del service. Eliminar la llamada del controller.
6. **Lógica de negocio + transformaciones en controllers** — `EditProductController.saveEdit:67-68` (currency), `ProductController.productDetail:90-94` (favorito + rent), `ProductController:130-206` (mappings → JSON), `DashboardController.groupForActiveRows`, `CatalogController.parseCategoryFilters`, `RentRequestController.buildManageView`. Mover a services + DTOs ready-to-render.
7. **XSS pattern en `products/detail.jsp:367,376,383,385,391`** — mover los 4 EL crudos en `<script>` a atributos `data-*` (patrón ya usado en `editProduct.jsp:75`).
8. **`hsqldb`/`spring-test`/`junit-jupiter-params` sin `<scope>test</scope>`** en `persistence/pom.xml` — error conceptual del G4 ("incluyen `hsqldb` en `compile`").
9. **`@PreAuthorize` en `RentServiceImpl.createRent:74-77`** — unificar control de acceso (todo en services o todo en `WebAuthConfig`, no las dos a la vez).
10. **`@ExceptionHandler` local en `ProductController:135-162`** — sacar y dejar en `GlobalExceptionHandler`. Eliminar `extractProductId(URI)` parser manual.

## 💰 Estimación de descuento

| Estado | Descuento estimado sobre 10 |
|--------|-----------------------------|
| Si entregás así | **~3-5 pts** |
| Arreglando los 10 del Top 10 | **~1-2 pts** |
| Arreglando todos los GRAVES + CÓDIGO | **<1 pt (entrega limpia)** |

Riesgos materiales (aparte del descuento):
- App-password de Gmail expuesta — rotala incluso si no entregás correcciones.
- `rememberme.key` débil → tokens forjables → impersonación silenciosa.

## 📁 Reportes detallados por capa

- `0_Plans/audits/corrector-eyes-tp1-models-2026-05-03.md`
- `0_Plans/audits/corrector-eyes-tp1-persistence-2026-05-03.md`
- `0_Plans/audits/corrector-eyes-tp1-services-2026-05-03.md`
- `0_Plans/audits/corrector-eyes-tp1-webapp-backend-2026-05-03.md`
- `0_Plans/audits/corrector-eyes-tp1-webapp-frontend-2026-05-03.md`
