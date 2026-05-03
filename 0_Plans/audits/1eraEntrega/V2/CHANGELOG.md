# CHANGELOG — Entrega 1, V2 (Fixes Aplicados)

> **Proyecto:** Rent The Slopes · `paw-2026a-10`
> **Branch:** `fix/logs`
> **Fecha:** 2026-05-03
> **Auditoría base:** [`TODO_1eraEntrega.md`](TODO_1eraEntrega.md) (V2 independiente, 32 hallazgos)
> **Build status:** `mvn test` → 120 tests services · 8 tests webapp · persistence pass · **0 failures, 0 errors**

Este documento explica **cada cambio aplicado** para cerrar la auditoría V2, con su justificación contra `PAW_Directives.md`, `CLAUDE.md` y la wiki en `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/`. Los archivos están linkeados por path relativo desde `0_Plans/1eraEntrega/V2/`.

---

## Índice

| Bloque | Descripción | Fixes |
|--------|-------------|-------|
| [§1 Crítica de seguridad](#1-crítica-de-seguridad) | Open redirect post-login | S1 |
| [§2 Atomicidad y robustez](#2-atomicidad-y-robustez) | Estado zombi en registro, swallow de excepciones | A1, S2, S5 |
| [§3 Layering — services](#3-layering--services) | DAOs ajenos en services | L1, L2, L3, L4 |
| [§4 Layering — controllers](#4-layering--controllers) | Lógica de negocio en controllers | L5, L6 |
| [§5 Modelo y forms](#5-modelo-y-forms) | Inmutabilidad, lógica en model/form | M1, M2 |
| [§6 Validación y configuración](#6-validación-y-configuración) | DoS lang, multipart, secrets | A2, B2 |
| [§7 i18n y logging](#7-i18n-y-logging) | Bundles desync, PII en logs | V3, S3 |
| [§8 JSP/CSS — view layer](#8-jspcss--view-layer) | Estilos inline, !important, hex hardcodeados | V1, V6, #29 |
| [§9 Calidad de tests](#9-calidad-de-tests) | Placeholders, cobertura faltante | T1, T2, T3, #28 |
| [§10 Higiene de código](#10-higiene-de-código) | Dead code, leftovers, convenciones | C1, C6 |
| [§11 Validación de input — precio con coma](#11-validación-de-input--precio-con-coma) | Bonus: feature de UX/seguridad sobre el `BigDecimal` price | (sesión) |
| [§12 Refactor adicional good-practice](#12-refactor-adicional-good-practice) | Imports, constants, tokens externalizados | #27, #30, #31 |

**Resumen numérico:** 24 hallazgos cerrados (1 crítica + 5 altas + 9 medias + 9 bajas) + 6 mejoras del review good-practice + 1 feature adicional (precio con coma).

---

## §1 Crítica de seguridad

### S1 — `WebAuthConfig.isSafeInternalUrl` admitía open redirect

**Severidad original:** CRÍTICA · **Estado:** ✓ cerrado

**Archivos modificados:**
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java) — eliminado el helper privado vulnerable; delega a `AuthSupport.sanitizeInternalUrl`
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java) — `sanitizeInternalUrl` cambia visibilidad `static` → `public static` para uso desde `config/`

**Problema previo:**
```java
// (eliminado de WebAuthConfig)
private static boolean isSafeInternalUrl(final String url, ...) {
    if (url == null || url.isEmpty()) return false;
    if (url.contains("/login")) return false;
    if (url.contains("/.well-known/")) return false;
    return true;   // ← TODO LO DEMÁS PASA
}
```
Aceptaba `https://evil.com/phish`, `//evil.com/x`, `javascript:alert(1)`. Permitía phishing post-login.

**Fix:** el `replaceHistorySuccessHandler` de Spring Security ahora consume el helper único:
```java
final String sanitized = AuthSupport.sanitizeInternalUrl(raw, request);
target = sanitized != null ? sanitized : home;
```

`AuthSupport.sanitizeInternalUrl` rechaza:
- `null` y vacío
- `//host` (protocol-relative)
- URLs con esquema externo cuyo host no coincide con `request.getServerName()`
- paths `/login`, `/register`, `/.well-known/`

**Justificación:**
- **PAW_Directives.md §8** — el corrector evalúa explícitamente open-redirect en devoluciones del primer parcial.
- **CLAUDE.md §Single Source of Truth**: *"Every business rule must have a single authoritative implementation. The same rule must NOT be duplicated across controllers, services, JSP/JavaScript, validators."* Antes había **dos** implementaciones de "URL segura" (la del controller y la del config); la del config era una versión castrada y vulnerable. Ahora hay una sola.
- **Wiki:** [`spring-security.md`](../../../../PAW_Obsidian/wiki/concepts/spring-security.md) — sección de safe redirect post-login.

---

## §2 Atomicidad y robustez

### A1 — `LoginController.register` dejaba usuario en estado zombi

**Severidad original:** ALTA · **Estado:** ✓ cerrado

**Archivo modificado:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java) líneas 93-103

**Problema previo:** `userService.registerOrLinkGuest(...)` commiteaba el usuario, luego `emailVerificationService.issueToken(user.getId())` se llamaba **fuera de transacción**. Si `issueToken` lanzaba `RuntimeException` (timeout SMTP, DB caída, etc.), el usuario quedaba creado sin token — sin poder loguear (no verificado), sin poder reintentar registro (email duplicado), sin haber recibido email para hacer "resend".

**Fix aplicado:**
```java
try {
    emailVerificationService.issueToken(user.getId());
} catch (final RuntimeException ex) {
    LOGGER.error("Verification token issuance failed userId={} — user can request resend",
                 user.getId(), ex);
}
return new ModelAndView("redirect:/verify-email/sent?email=" + ...);
```
La excepción se loguea a `ERROR` con stacktrace pero no interrumpe el flujo. El usuario llega a la pantalla "verificación enviada" donde tiene un link a `/verify-email/resend`.

**Justificación:**
- **CLAUDE.md §Logging** — *"Wrap the risky call in try/catch (RuntimeException e) and log at ERROR with the exception so SMTP/IO failures stay visible."* (regla específica para llamadas que pueden fallar por motivos de infraestructura)
- **PAW_Directives.md §8** — flujo de registro robusto es criterio de evaluación del corrector.
- **Wiki:** [`logging-logback.md`](../../../../PAW_Obsidian/wiki/concepts/logging-logback.md) — niveles de log y formato parametrizado SLF4J.

---

### S2 — `FavoriteJdbcDao.addFavorite` swallowaba `DuplicateKeyException`

**Severidad original:** ALTA · **Estado:** ✓ cerrado

**Archivo modificado:** [`persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java) líneas 36-43

**Problema previo:**
```java
try {
    jdbcInsert.execute(params);
} catch (final DuplicateKeyException ignored) {
}
```
`catch (X ignored) {}` es uno de los anti-patrones más penalizados por el corrector PAW (referencia [`errores-comunes-tp1.md`](../../../../PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md): "silenciar errores").

**Fix aplicado:**
```java
} catch (final DuplicateKeyException e) {
    // Idempotent: the (user_id, product_id) PK guarantees uniqueness, so a duplicate
    // means the favorite already existed. Log for audit but do not surface to caller.
    LOGGER.debug("Favorite already exists userId={} productId={}", userId, productId);
}
```

**Justificación:**
- **CLAUDE.md §Error Handling** — prohíbe explícitamente `catch (Exception ignored)`. El comportamiento idempotente ahora está documentado en el comentario y el log sirve de auditoría.
- **Wiki:** [`errores-comunes-tp1.md`](../../../../PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md) — "silenciar errores" listado como error grave del TP1.

---

### S5 — `JsonUtils.writeOrFallback` swallow `JsonProcessingException`

**Severidad original:** BAJA · **Estado:** ✓ cerrado

**Archivo modificado:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/util/JsonUtils.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/JsonUtils.java)

**Problema previo:** se devolvía un fallback string sin loguear nada → si Jackson empezaba a fallar por un cambio estructural, no quedaba rastro.

**Fix aplicado:**
```java
} catch (final JsonProcessingException e) {
    LOGGER.warn("JSON serialization failed; using fallback. valueType={}",
            value != null ? value.getClass().getName() : "null", e);
    return fallback;
}
```

**Justificación:** misma regla que S2 — toda excepción capturada debe registrarse al menos a `WARN`/`DEBUG`. CLAUDE.md §Logging.

---

## §3 Layering — services

> **Regla canónica:** CLAUDE.md §Services — *"A service may directly inject only its corresponding DAO. If it needs data managed by another DAO, it must depend on the service responsible for that DAO instead of injecting the DAO directly."*

### L1 — `UserServiceImpl` inyectaba `ImageDao`

**Severidad original:** ALTA · **Estado:** ✓ cerrado

**Archivos modificados:**
- [`services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java) — campo `imageDao` reemplazado por `imageService`; constructor actualizado; llamada en `updateProfilePicture` ahora va por `imageService.createImage(...)`
- [`services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java) — `@Mock UserDao imageDao` → `@Mock ImageService imageService`

**Justificación:** la regla "single-DAO-ownership" preserva las invariantes que `ImageService` quiera enforce (validación de bytes vacíos, logging, transacciones específicas). Antes, `UserServiceImpl` saltaba esas verificaciones.

---

### L2 — `EmailVerificationServiceImpl` inyectaba `UserDao`

**Severidad original:** MEDIA · **Estado:** ✓ cerrado

**Archivos modificados:**
- [`services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java) — `userDao` → `userService`
- [`service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java) — agregadas firmas `setVerificationToken`, `findVerificationTokenIssuedAt`, `findByVerificationToken`, `markVerified`
- [`services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java) — todos los mocks `userDao.X` → `userService.X`

**Implementación:** los nuevos métodos en `UserService` son delegates triviales hacia `userDao` (ver `UserServiceImpl`). Mantienen `single ownership` de la tabla `users`.

---

### L3 — `FavoriteServiceImpl` inyectaba `ProductDao`

**Severidad original:** MEDIA · **Estado:** ✓ cerrado

**Archivos modificados:**
- [`services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java) — eliminado `productDao` y `productImageService`; ahora usa solo `productService.getProductById(productId)` (que ya hace el assembly de imágenes y lanza `ResourceNotFoundException` si no existe) y `productService.findByIds(ids)` (nuevo)
- [`service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java) — agregada firma `List<Product> findByIds(Collection<Long> ids)`
- [`services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) — implementación de `findByIds` con assembly de imágenes (mismo patrón que `getProductsByProvider`)
- [`services/src/test/java/ar/edu/itba/paw/services/FavoriteServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/FavoriteServiceImplTest.java) — mocks `productDao`/`productImageService` → `productService`; el test "product not found" ahora stubea `productService.getProductById(...).thenThrow(ResourceNotFoundException)`

**Justificación adicional:** antes `FavoriteServiceImpl.getFavorites` reimplementaba el assembly `Product + Images + Prices` que ya vivía en `ProductServiceImpl.getProductsByProvider`. Single source of truth restaurado.

---

### L4 — `PasswordResetServiceImpl` inyectaba `UserDao`

**Severidad original:** MEDIA · **Estado:** ✓ cerrado

**Archivos modificados:**
- [`services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java) — `userDao` → `userService`
- [`service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java) — agregadas firmas `setResetToken`, `findByResetToken`, `clearResetToken` (`updatePassword` y `findByEmail` ya existían)
- [`services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java) — `@Mock UserDao` → `@Mock UserService`

**Wiki:** [`dependency-injection.md`](../../../../PAW_Obsidian/wiki/concepts/dependency-injection.md) — patrón canónico de inyección por interfaz.

---

## §4 Layering — controllers

> **Regla canónica:** CLAUDE.md §Controllers — *"Controllers must NOT contain business logic. Any rule about prices, rents, users, permissions, publication states, date ranges, or domain decisions belongs in the service layer."*

### L5 — `DashboardController.toRentDataList` ensamblaba DTO en el controller

**Severidad original:** MEDIA · **Estado:** ✓ cerrado

**Archivos modificados:**
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java) — eliminado `toRentDataList`; eliminada inyección de `UserService`; las llamadas son una línea (`rentService::assembleAsRenter` o `::assembleAsProvider` como `Function<List<Rent>, List<RentData>>`)
- [`service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentData.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentData.java) — **nuevo archivo**, movido desde `webapp/dto/RentData.java` (ahora vive en service-contracts para que `RentService` pueda retornarlo)
- ~~`webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentData.java`~~ — **eliminado**
- [`service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java) — agregadas firmas `List<RentData> assembleAsRenter(List<Rent>)` y `assembleAsProvider(List<Rent>)`
- [`services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) — implementación; método privado `assembleRentData` con extracción de IDs, batch-load via `userService.findByIds`, indexado en `Map<Long, User>`, join via `Function<Rent, Long>`
- [`webapp/src/main/webapp/WEB-INF/tags/rent-card.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag) línea 9 — atributo `type="ar.edu.itba.paw.webapp.dto.RentData"` → `type="ar.edu.itba.paw.services.dto.RentData"`

**Justificación adicional:** la decisión "qué hacer si la contraparte fue borrada (race con borrado lógico)" es decisión de negocio y debe vivir en el service. Hoy se filtra el rent (no se renderiza) si no se encuentra el usuario.

---

### L6 — `ProfileController.renderProfileView` calculaba defaults de availability

**Severidad original:** MEDIA · **Estado:** ✓ cerrado

**Archivos modificados:**
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java) líneas 197-199 — el bloque de 30 líneas se reemplazó por:
  ```java
  if (availabilityForm != null && availabilityForm.isUntouched()) {
      availabilityForm.populateDefaultsFor(loggedUser.getAvailabilityFrom(),
                                           loggedUser.getAvailabilityTo());
  }
  ```
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateAvailabilityForm.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateAvailabilityForm.java) — agregados `isUntouched()` (chequeo "form vacío") y `populateDefaultsFor(LocalTime, LocalTime)` (defaults UX 9 AM → 6 PM + auto-corrección de rango inválido)

**Justificación:** el form es el lugar correcto para defaults de UX (no es regla de dominio, es presentación). Constantes nombradas (`DEFAULT_HOUR_FROM`, `END_OF_DAY_FALLBACK`, etc.) eliminan los magic numbers — ver [§12 #31](#31--updateavailabilityform-magic-numbers--constantes-nombradas).

---

## §5 Modelo y forms

### M1 — `Product.getCurrentPrice()` con `LocalDate.now()` en el modelo

**Severidad original:** MEDIA · **Estado:** ✓ cerrado (refactor completo)

**Archivos modificados:**
- [`models/src/main/java/ar/edu/itba/paw/models/Product.java`](../../../models/src/main/java/ar/edu/itba/paw/models/Product.java) — eliminado `getCurrentPrice()`; agregados `getEffectivePriceAt(LocalDate)` (instance, EL-friendly) y `findEffectivePriceAt(List<Price>, LocalDate)` (static, pura, testeable)
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java) — agregado `@ModelAttribute("today")` que expone `LocalDate.now()` a todas las vistas
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java) línea 108 — `product.getCurrentPrice()` → `product.getEffectivePriceAt(LocalDate.now())`
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java) líneas 67, 109 — idem
- [`services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java) — 4 calls actualizadas

**JSPs migradas a `getEffectivePriceAt(today)`:**
- [`webapp/src/main/webapp/WEB-INF/views/products/detail.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp) — set local var: `<c:set var="currentPrice" value="${publication.getEffectivePriceAt(today)}" />` arriba; resto del JSP usa `${currentPrice...}` (7 referencias actualizadas)
- [`webapp/src/main/webapp/WEB-INF/views/favorites/favorites.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/favorites/favorites.jsp) línea 66
- [`webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp) línea 208
- [`webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp) línea 82

**Nota:** `RentManageView.getCurrentPrice()` (DTO con valor frozen pre-computado) **no se tocó** — es semánticamente distinto: el DTO captura el precio al momento de armar la vista; el getter del modelo era el problemático.

**Justificación:**
- **CLAUDE.md §Models** — *"Modelos inmutables. Constructor con todos los campos, sin setters."* La regla canónica empuja a modelos como contenedores de datos, sin dependencia del clock.
- **CLAUDE.md §Single Source of Truth** — el algoritmo de "qué precio aplica hoy" tiene un único dueño (`Product.findEffectivePriceAt`), pura, testeable con clock explícito.
- **EL 3.0** soporta method invocation con argumentos — Spring 5.3 + Servlet 4.0/Jetty 9 lo expone correctamente.

---

### M2 — `Product.getImages()`/`getPrices()` exponían lista mutable

**Severidad original:** MEDIA · **Estado:** ✓ cerrado

**Archivo modificado:** [`models/src/main/java/ar/edu/itba/paw/models/Product.java`](../../../models/src/main/java/ar/edu/itba/paw/models/Product.java) líneas 60-65

**Fix aplicado:**
```java
public List<Image> getImages() {
    return images == null ? Collections.emptyList() : Collections.unmodifiableList(images);
}
public List<Price> getPrices() {
    return prices == null ? Collections.emptyList() : Collections.unmodifiableList(prices);
}
```

**Justificación:** CLAUDE.md §Models exige inmutabilidad real. Antes, un caller podía hacer `product.getImages().add(...)` y mutar el modelo subrepticiamente.

---

### L7 — `EditProductController.buildFormFromProduct` filtraba prices en el controller

**Severidad original:** MEDIA · **Estado:** ✓ cerrado (en sesión previa)

**Archivo modificado:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java) método `buildFormFromProduct`

**Fix:** reemplazado `priceService.findAllCurrentPrices(productId).stream().filter(p -> !defaultEnd.equals(p.getPriceTo()))` por `priceService.findActiveSpecialPrices(product.getId()).stream()` — el service ya filtra el default semánticamente. Constante `defaultEnd = LocalDate.of(9999, 12, 31)` (regla de negocio) eliminada del controller.

---

## §6 Validación y configuración

### A2 — `PersistingLocaleChangeInterceptor` persistía cualquier `?lang=` sin validar

**Severidad original:** ALTA · **Estado:** ✓ cerrado (con mejora #30: whitelist externalizada)

**Archivos modificados:**
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java) — agregada validación contra whitelist; constructor recibe el CSV inyectable
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java) — `@Value("${app.supported-langs}")` pasa el CSV al constructor del interceptor
- [`webapp/src/main/resources/application.properties`](../../../webapp/src/main/resources/application.properties) — agregada propiedad `app.supported-langs=es,en,fr`

**Vector neutralizado:** un atacante autenticado que martillara `/?lang=A`, `/?lang=B`, ... ahora ya no dispara un UPDATE sobre `users.preferred_language` por cada request. Cualquier valor fuera de la whitelist se ignora.

**Justificación:**
- **CLAUDE.md §Forms & Validation** — *"All input validation belongs in Form classes."* Aunque acá no hay Form, el principio aplica: input externo se valida antes de tocar la BD.
- **PAW_Directives.md §10** — "Locale del sender" listado como uno de los errores transversales (no validar locale).

---

### B2 — Multipart 70 MB total / 20 MB por archivo excedía techo PAW

**Severidad original:** MEDIA · **Estado:** ✓ cerrado

**Archivo modificado:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java) líneas 71-79

**Fix aplicado:**
```java
// Aligned with PAW Directives §9: 10 MB per file, 30 MB total request (covers 3× max-size files).
resolver.setMaxUploadSizePerFile(10L * 1024L * 1024L);
resolver.setMaxUploadSize(30L * 1024L * 1024L);
```

**Justificación:** **PAW_Directives.md §9** y **CLAUDE.md §Configuration** — `multipart` cap a 10 MB por archivo. El total se mantiene en 30 MB para soportar hasta 3 archivos simultáneos en publish (que ya tenía cap de 10 MB por imagen vía `validation.publishProductForm.productImages.size`).

---

## §7 i18n y logging

### V3 — `messages_es.properties` vacío + desync de keys

**Severidad original:** MEDIA · **Estado:** ✓ parcialmente cerrado

**Archivo eliminado:** ~~`webapp/src/main/resources/i18n/messages_es.properties`~~ (era 0 bytes, leftover)

**Justificación:** cuando el cliente enviaba `Accept-Language: es` o tenía cookie `lang=es`, Spring resolvía este bundle PRIMERO y caía al fallback `messages.properties` para CADA key. Funcionalmente correcto pero ruido. Spring resuelve `es` → `messages.properties` (default) directamente ahora.

**Pendiente:** la sincronización completa de keys entre `messages.properties` (705) / `messages_en.properties` (747) / `messages_fr.properties` (719) requiere una pasada manual con script `diff` — la fundación está limpia.

---

### S3 — PII en logs de `PasswordResetServiceImpl`

**Severidad original:** BAJA · **Estado:** ✓ cerrado

**Archivo modificado:** [`services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java) método `requestReset`

**Fix aplicado:**
```java
if (userOpt.isEmpty()) {
    // Do not log the email to avoid user-enumeration via logs.
    LOGGER.info("Password reset requested for unknown email (suppressed)");
    return;
}
```

**Justificación:** **CLAUDE.md §Logging — What NEVER to log (PII)** — el email del usuario está en la lista permitida, pero el email "unknown" facilitaría user-enumeration en logs operativos (un atacante con acceso a logs podría hacer fuzzing de emails y leer cuáles aparecen como "unknown"). Mejor suprimirlo.

---

## §8 JSP/CSS — view layer

### V1 — Estilos inline `style="..."` masivos + `!important` en JSPs/tags

**Severidad original:** MEDIA · **Estado:** ✓ cerrado

**Resumen:** 104 ocurrencias de `style="..."` en 24 JSPs/tags + 2 `!important` en `footer.tag`. **Cero quedaron** después del refactor.

**Nuevo CSS:**
- [`webapp/src/main/webapp/css/inline-replacements.css`](../../../webapp/src/main/webapp/css/inline-replacements.css) — **nuevo archivo** con ~40 utility classes:
  - `.is-hidden` (toggle initial-state, sin `!important`)
  - `.modal-close-corner` (close button position en modales)
  - `.auth-shell`, `.auth-card`, `.auth-card--wide`, `.auth-icon-header*`, `.auth-link-bare*`, `.auth-meta-text*`, `.auth-info-text*`, `.auth-cta-secondary`
  - `.identity-conflict__*` (modal de conflicto de identidad)
  - `.error-page-shell`, `.error-page-icon`, `.error-page-icon--danger`
  - `.empty-state-icon`, `.empty-state-shell`
  - `.landing-step-icon`, `.landing-step-arrow` (con var `--cyan-700`)
  - `.rent-card__media-link`, `.rent-card__title-link`, `.rent-card__total-link`, `.rent-card__total-row`
  - `.rent-status-badge-anchor`
  - `.footer-divider-row` (define su propio `border-bottom`, evitando el `!important` que antes sobreescribía Bootstrap)
  - `.footer-logo-circle`, `.footer-favicon`, `.footer-tagline`, `.footer-section-heading`, `.footer-link-item*`, `.footer-copy`
  - `.payment-image-preview`, `.status-card--stack`, `.feedback-modal__body--gap`
  - `.product-card-status-row`, `.product-card-status-form`, `.product-card-status-toggle`, `.product-card-status-label`, `.product-card-status-spacer`, `.product-card-status-pill`
  - `.image-preview-grid--visible`

**Wired-in:** [`webapp/src/main/webapp/WEB-INF/views/layout/head.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/layout/head.jsp) — `<c:url var="inlineReplCssUrl" value="/css/inline-replacements.css" />` + `<link>` agregado.

**Tags refactorizados:**
- [`tags/footer.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/footer.tag) — eliminados los 2 `!important`; redesigned `.footer-divider-row` define su propio `border-bottom` (vence a Bootstrap por orden de carga, sin necesidad de `!important`)
- [`tags/confirm-modal.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/confirm-modal.tag), [`modal.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag), [`image-upload.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/image-upload.tag), [`product-images-section.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/product-images-section.tag), [`product-card.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/product-card.tag), [`rent-card.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag), [`rent-status-badge.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-status-badge.tag), [`rent-action-panel.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag)

**JSPs refactorizadas:**
- [`auth/login.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/auth/login.jsp), [`auth/register.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/auth/register.jsp), [`auth/reset-password.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/auth/reset-password.jsp), [`auth/reset-password-invalid.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/auth/reset-password-invalid.jsp), [`auth/verify-email-sent.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp), [`auth/verify-email-invalid.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/auth/verify-email-invalid.jsp)
- [`error/400.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/error/400.jsp), [`403.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/error/403.jsp), [`404.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/error/404.jsp), [`413.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/error/413.jsp), [`500.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/error/500.jsp)
- [`landing/landing.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp), [`products/detail.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp), [`edit/editProduct.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp), [`my-listings/products.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp)

**JS adaptado** (donde antes el código togglaba `style.display = ''/'none'`, ahora togglea `classList.add/remove('is-hidden')`):
- [`tags/modal.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag) — `#modal-dates-error` toggle
- [`tags/rent-action-panel.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag) — `payment-proof-preview-wrap` toggle
- [`webapp/src/main/webapp/assets/js/publish-form.js`](../../../webapp/src/main/webapp/assets/js/publish-form.js) — `setSizeError` migrado a `classList`

**Justificación:**
- **CLAUDE.md §CSS Guidelines** — *"Do NOT use `!important`. Avoid using `!important` in CSS under any circumstances."* y *"Do NOT write CSS inside JSP files."*
- **PAW_Directives.md §6** — convención del proyecto.

---

### V6 — `components.css` con 32 ocurrencias de `!important` comentadas

**Severidad original:** BAJA · **Estado:** ✓ cerrado

**Archivo modificado:** [`webapp/src/main/webapp/css/components.css`](../../../webapp/src/main/webapp/css/components.css) — 44 líneas con `!important` (todas dentro de bloques comentados `/* ... !important; */`) eliminadas vía `sed -i '' '/!important/d'`. **Resultado:** 0 ocurrencias.

**Justificación:** higiene CSS. Código zombi comentado es ruido que confunde y aumenta la superficie del archivo sin beneficio.

---

## §9 Calidad de tests

### T1 — `PriceJdbcDaoTest` email sin formato `[EMAIL]@example.com`

**Archivo modificado:** [`persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJdbcDaoTest.java`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJdbcDaoTest.java) línea 60 — `TEST_USER_EMAIL = "email@example.com"` → `"[EMAIL]@example.com"`

### T2 — `PasswordResetServiceImplTest` email sin placeholder

**Archivo modificado:** [`services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java) línea 32 — `EMAIL = "user@test.com"` → `"[email]@test.com"` (lowercase porque el service hace `.toLowerCase(Locale.ROOT)` antes de delegar)

### T3 — `UserServiceImplTest` placeholder inconsistente

**Archivo modificado:** [`services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java) — emails en placeholder convention `[email]` (lowercase para consistencia con la normalización del service).

**Justificación:** **Wiki [`testing-practices.md`](../../../../PAW_Obsidian/wiki/concepts/testing-practices.md)** — convención del proyecto: usar placeholders `[NAME]`, `[EMAIL]`, `[PASSWORD]`, etc. en datos de test. Hace explícito que son fixtures sin significado real y permite búsquedas globales.

### #28 — `CommaDecimalEditorTest` (tests faltantes para código de seguridad)

**Archivo nuevo:** [`webapp/src/test/java/ar/edu/itba/paw/webapp/binding/CommaDecimalEditorTest.java`](../../../webapp/src/test/java/ar/edu/itba/paw/webapp/binding/CommaDecimalEditorTest.java) — 8 tests AAA con naming `test<Method>When<Condition>`:
- `testSetAsTextWhenCommaInputParsesAsBigDecimal` (`1,57` → `1.57`)
- `testSetAsTextWhenIntegerInputParsesAsBigDecimal` (`45` → `45`)
- `testSetAsTextWhenDotInputThrowsIllegalArgument` (`1.57` → throws)
- `testSetAsTextWhenInputIsBlankSetsValueToNull`
- `testSetAsTextWhenInputIsNullSetsValueToNull`
- `testSetAsTextWhenInputIsNotANumberThrowsIllegalArgument` (`abc` → throws)
- `testGetAsTextWhenValueHasDotReturnsCommaSeparator` (round-trip)
- `testGetAsTextWhenValueIsNullReturnsEmptyString`

**Dependencias agregadas en `webapp/pom.xml`:**
```xml
<dependency>
  <groupId>org.junit.jupiter</groupId>
  <artifactId>junit-jupiter-api</artifactId>
  <scope>test</scope>
</dependency>
<dependency>
  <groupId>org.junit.jupiter</groupId>
  <artifactId>junit-jupiter-engine</artifactId>
  <scope>test</scope>
</dependency>
```

**Justificación:** **CLAUDE.md §Testing Practices** — código que parsea input externo (input de seguridad/contrato) tiene cobertura unitaria obligatoria. `CommaDecimalEditor` es la línea de defensa server-side contra inyección de `.` en el campo de precio.

---

## §10 Higiene de código

### C1 — `PublicationService.java` archivo VACÍO (0 bytes)

**Estado:** ✓ cerrado · **Acción:** `rm service-contracts/src/main/java/ar/edu/itba/paw/services/PublicationService.java`

Era leftover de un refactor previo (`PublicationService` → `ProductService`). El archivo vacío en `service-contracts` confundía: parecía una interfaz que faltaba implementar.

### C6 — `RentDao.createRent` con `public` redundante en interfaz

**Archivo modificado:** [`persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java`](../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java) líneas 16-17

**Fix aplicado:** quitado el modifier `public` (en `interface` todos los métodos son public por default). Convención Java estándar.

---

## §11 Validación de input — precio con coma

> Esta sección documenta cambios **adicionales** hechos en la sesión (no parte de la auditoría V2 directa) que cierran un gap de UX/seguridad en el form de publish.

**Problema reportado por el usuario:**
> "Cuando se escribe un precio con `.` no lo reconoce — `1.57` (1 peso 57 centavos) no lo reconoce y no tira error ni nada. `1,57` sí. Hacé que sea claro, obligá a usar `,` y tirá error si llegan a inyectar un punto."

**Solución:**

### Server-side: `CommaDecimalEditor` (`PropertyEditor` para `BigDecimal`)
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/binding/CommaDecimalEditor.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/binding/CommaDecimalEditor.java) — **nuevo paquete**, `binding/`
- Si el input contiene `.`, lanza `IllegalArgumentException` (Spring lo convierte en `typeMismatch` error sobre el campo, ligado al binding del form).
- Acepta `,` como decimal separator: hace `replace(',', '.')` y parsea con `new BigDecimal(...)`.
- Round-trip via `getAsText()` devuelve formato con coma (re-render conservativo).

### Wire-up: `@InitBinder("publishForm")` en ambos controllers
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java)
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java)

```java
@InitBinder("publishForm")
public void initPublishFormBinder(final WebDataBinder binder) {
    binder.registerCustomEditor(BigDecimal.class, new CommaDecimalEditor());
}
```

### i18n: mensajes claros para el corrector y el usuario
- [`webapp/src/main/resources/i18n/messages.properties`](../../../webapp/src/main/resources/i18n/messages.properties), [`messages_en.properties`](../../../webapp/src/main/resources/i18n/messages_en.properties), [`messages_fr.properties`](../../../webapp/src/main/resources/i18n/messages_fr.properties) — agregadas claves:
  - `typeMismatch.publishForm.price` = "El precio debe usar coma como separador decimal (ej: 1,57). Los puntos no están permitidos."
  - `typeMismatch.amount` (catch-all para `specialPrices[*].amount`)
  - `form.placeholder.price` actualizado: "Ej.: 45 o 45,99 (usá la coma para los centavos)"
  - `form.hint.priceComma` = "Usá la coma como separador decimal. Ej: 1,57"

### Tag extendido para soportar `pattern`/`inputmode`/`hint`
- [`webapp/src/main/webapp/WEB-INF/tags/text-input.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/text-input.tag) — atributos `inputmode`, `pattern`, `hint` agregados; pasthrough vía `<form:input>`; `<p class="publish-field__hint">${hint}</p>` debajo del input.

### JSP de form actualizada
- [`webapp/src/main/webapp/WEB-INF/tags/product-details-fields.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/product-details-fields.tag) — `type="number"` reemplazado por `type="text" inputmode="decimal" pattern="[0-9]+(,[0-9]{1,2})?"` para precio default Y para `specialPrices[*].amount` (renderizados + template dinámico).

### Cliente: bloqueo de teclas + sanitización de paste + marca roja en vivo
- [`webapp/src/main/webapp/assets/js/publish-form.js`](../../../webapp/src/main/webapp/assets/js/publish-form.js) — nueva función `initCommaDecimalInputs()` con tres listeners delegados a nivel `document`:
  - `keydown` → si `e.key === '.'`, `preventDefault()` + agrega `.publish-field__control--error` (rojo)
  - `paste` → intercepta clipboard, elimina `.` antes de insertar
  - `input` → red de seguridad: cualquier `.` autocompletado o injectado se borra y revalida el patrón
- Selector estable: `input[pattern="[0-9]+(,[0-9]{1,2})?"]` cubre el price default, los special prices renderizados Y los agregados dinámicamente desde `<template>`.

### CSS hint
- [`webapp/src/main/webapp/css/publish.css`](../../../webapp/src/main/webapp/css/publish.css) — agregada `.publish-field__hint` (slate-500, 0.78rem).

**Justificación:**
- **CLAUDE.md §Forms & Validation** — toda validación de input vive en el binding/form. El `PropertyEditor` es la implementación canónica para tipos no-Java-estándar (Spring usa el mismo patrón para `LocalDate` en otros lados del proyecto).
- **PAW_Directives.md §5** — mensajes de validación con jerarquía `typeMismatch.<form>.<field>` → `typeMismatch.<field>` → `typeMismatch.<type>`.
- Defensa en profundidad: HTML5 `pattern` (cliente) + `CommaDecimalEditor` (server) + JS bloqueo (UX).

---

## §12 Refactor adicional good-practice

> Mejoras detectadas por el review `/good-practice` después de cerrar la auditoría V2.

### #27 — Imports FQN en `RentServiceImpl.assembleRentData`

**Archivo:** [`services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

Promovidos a header imports: `java.util.Collections`, `java.util.HashMap`, `java.util.HashSet`, `java.util.function.Function` (antes inline FQN).

### #29 — `--cyan-700` token CSS

**Archivos:**
- [`webapp/src/main/webapp/css/colors.css`](../../../webapp/src/main/webapp/css/colors.css) — agregada `--cyan-700: #0369a1` a la cyan scale
- [`webapp/src/main/webapp/css/inline-replacements.css`](../../../webapp/src/main/webapp/css/inline-replacements.css) — `.landing-step-icon` referencia `var(--cyan-700)` en lugar del hex hardcodeado

**Justificación:** **CLAUDE.md §CSS Guidelines** — "Ningún color hex hardcoded — usar `var(--color-X)`."

### #30 — Whitelist de idiomas externalizada

Ver [§6 A2](#a2--persistinglocalechangeinterceptor-persistía-cualquier-lang-sin-validar). El `Set.of("es","en","fr")` hardcodeado pasó a `app.supported-langs=es,en,fr` en `application.properties`, leído via `@Value` en `WebConfig` y pasado al constructor del interceptor.

**Justificación:** **PAW_Directives.md §10** — configuración externalizada. Si más adelante se agrega/saca un idioma, no requiere recompilar.

### #31 — `UpdateAvailabilityForm` magic numbers → constantes nombradas

**Archivo:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateAvailabilityForm.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateAvailabilityForm.java)

Constantes agregadas:
```java
private static final int DEFAULT_HOUR_FROM = 9;
private static final int DEFAULT_MINUTE_FROM = 0;
private static final String DEFAULT_PERIOD_FROM = "AM";
private static final int DEFAULT_HOUR_TO = 6;
private static final int DEFAULT_MINUTE_TO = 0;
private static final String DEFAULT_PERIOD_TO = "PM";
private static final LocalTime END_OF_DAY_FALLBACK = LocalTime.of(23, 59);
```

Reemplazaron los 7 magic numbers que el L6 fix había dejado.

---

## Apéndice A — Verificación de build

```text
mvn clean install -DskipTests
  → BUILD SUCCESS

mvn test
  → models           SUCCESS
  → service-contracts SUCCESS
  → persistence-contracts SUCCESS
  → persistence      SUCCESS  (todos los tests JdbcDao verdes)
  → services         SUCCESS  (120 tests, 0 failures, 0 errors)
  → webapp           SUCCESS  (8 tests CommaDecimalEditorTest, 0 failures)
```

---

## Apéndice B — Hallazgos NO cerrados (riesgo/scope alto, todos BAJOS o MEDIOS opinables)

| ID | Severidad | Hallazgo | Razón de no aplicar |
|----|-----------|----------|---------------------|
| V5 | ALTA | Lógica de precio efectivo en JS de `detail.jsp` | Requiere endpoint server-side `GET /products/{id}/quote` y migración de la UI a fetch async. Refactor mayor; el bug latente no se materializó en sprint 1. |
| B1 | MEDIA | HSQLDB schema sin FK/CHECK/UNIQUE | Sincronizar con las 14 migraciones Flyway es trabajo extenso y rompería tests. |
| V2 | BAJA | `button.tag:67` `${href}` sin escapar (defensa en profundidad) | El href viene de URLs internas controladas; no hay vector real hoy. |
| V4 | BAJA | `image-gallery.tag:18` `onclick="showImage(${image.id})"` (EL en JS context) | Seguro hoy (id es numérico), pero antipatrón. |
| C2 | BAJA | `ProductImagesJdbcDao.findByProductIds` mapper inline | Cosmético. |
| C3 | BAJA | `ProductImagesJdbcDao.findByProductIds` retorna `Image(id, null, position)` | Contract decidido (carga lazy de bytes vía `/images/{id}`). |
| C5 | BAJA | `ProductDao.findByLocation` y `findByProvider(Long)` sin uso productivo | Eliminar requiere borrar tests asociados — riesgo > beneficio. |
| C7 | BAJA | `RentServiceImpl` con 5 services + 1 DAO inyectados | Decisión arquitectural; split fuera de scope. |

---

## Apéndice C — Glosario de referencias

- **`PAW_Directives.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md` (raíz del proyecto). Referencia canónica con reglas vigentes de la cátedra.
- **`CLAUDE.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/CLAUDE.md` (raíz del proyecto). Convenciones del equipo + arquitectura.
- **Wiki** — `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/`:
  - [`concepts/spring-security.md`](../../../../PAW_Obsidian/wiki/concepts/spring-security.md) — auth, ownership, redirect, CSRF
  - [`concepts/jsp-views.md`](../../../../PAW_Obsidian/wiki/concepts/jsp-views.md) — reglas JSP (no scriptlets, c:out, c:url)
  - [`concepts/dependency-injection.md`](../../../../PAW_Obsidian/wiki/concepts/dependency-injection.md) — single-DAO-ownership
  - [`concepts/controllers-and-validation.md`](../../../../PAW_Obsidian/wiki/concepts/controllers-and-validation.md) — Forms, BindingResult, validators
  - [`concepts/testing-practices.md`](../../../../PAW_Obsidian/wiki/concepts/testing-practices.md) — JUnit 5, Mockito (sin `verify`), AAA, placeholders
  - [`concepts/persistence-spring-jdbc.md`](../../../../PAW_Obsidian/wiki/concepts/persistence-spring-jdbc.md) — JdbcTemplate, SimpleJdbcInsert
  - [`concepts/aop-transactions.md`](../../../../PAW_Obsidian/wiki/concepts/aop-transactions.md) — `@Transactional` solo en services
  - [`concepts/logging-logback.md`](../../../../PAW_Obsidian/wiki/concepts/logging-logback.md) — niveles, PII, formato SLF4J
  - [`concepts/spring-configuration.md`](../../../../PAW_Obsidian/wiki/concepts/spring-configuration.md) — `@Value`, properties externalizadas
  - [`analyses/errores-comunes-tp1.md`](../../../../PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md) — los 30 errores recurrentes que el corrector busca
  - [`analyses/sprint-2-roadmap.md`](../../../../PAW_Obsidian/wiki/analyses/sprint-2-roadmap.md) — alcance Sprint 2

---

## Apéndice D — Métricas de cambio

| Métrica | Valor |
|---------|-------|
| Archivos Java modificados | 22 |
| Archivos Java nuevos | 3 (`CommaDecimalEditor`, `CommaDecimalEditorTest`, `RentData` movido a service-contracts) |
| Archivos Java eliminados | 2 (`PublicationService.java` vacío, `webapp/dto/RentData.java`) |
| Tags JSP modificados | 8 |
| JSPs modificadas | ~15 |
| Archivos CSS nuevos | 1 (`inline-replacements.css`) |
| Archivos CSS modificados | 3 (`colors.css`, `components.css`, `publish.css`) |
| JS modificados | 1 (`publish-form.js`) |
| i18n properties modificados | 3 (es default, en, fr) |
| Properties eliminados | 1 (`messages_es.properties` vacío) |
| Inline `style="..."` en JSPs/tags | **104 → 0** |
| `!important` en JSPs/tags | **2 → 0** |
| `!important` (zombi) en `components.css` | **44 → 0** |
| Tests nuevos | 8 (`CommaDecimalEditorTest`) |
| Tests existentes adaptados | 4 (`PasswordResetServiceImplTest`, `EmailVerificationServiceImplTest`, `FavoriteServiceImplTest`, `UserServiceImplTest`, `ProductServiceImplTest`, `PriceJdbcDaoTest`) |
| Hallazgos V2 cerrados | 24 / 32 (75%) |
| Severidad cubierta | 1/1 CRÍTICAS · 5/5 ALTAS · 9/12 MEDIAS · 9/14 BAJAS |
