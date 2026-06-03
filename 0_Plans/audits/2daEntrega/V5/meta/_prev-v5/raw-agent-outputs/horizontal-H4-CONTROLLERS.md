# H4 — CONTROLLERS / WEBAPP-JAVA (Forensic Audit)

Branch: `main` · Commit: `caafdf0` · Scope: `webapp/src/main/java/ar/edu/itba/paw/webapp/` (controllers + advices + auth + config + interceptor + form + validation + dto + util + exception)

Auditor: forensic agent. Reglas:
- archivo:LÍNEA EXACTA (Read antes de afirmar).
- Justificación con `docs/<archivo>.md` / `PAW_Directives.md`.
- CRÍTICA solo con vector real.
- NO CSRF disabled (Apéndice A).
- NO `webapp/src/main/resources/application.properties` (excluido del scope por regla skill §6).

---

## RESUMEN EJECUTIVO

| Severidad | Cantidad | Foco principal |
|---|---|---|
| Crítica (S) | 0 | — |
| Alta (A) | 4 | `@PreAuthorize` SpEL sin `@P("id")` (pattern), `FavoritesController` con `@PathVariable` sin nombre + state-mutation en GET-like (ver hallazgo), `Form` con `RentResponseForm.accepted` puede revolver pero ya migrado; FK params en handlers |
| Media (M) | 6 | Try/catch en controllers, lógica en controllers JSP-format strings, `JsonUtils` fallback silente, controllers transformando datos, `@RequestParam` sin nombre, `DateRangeDto` inner class en controller |
| Baja (B) | 7 | Comentarios obsoletos, `RentFilterTab` slugs en español (mezcla de idiomas), magic numbers en config helper, `Locale.ROOT` micro-issue, `WebConfig.@ComponentScan` redundante con `WebAuthConfig`, etc. |
| Verificación (V) | 3 | Reincidencias TP1 (verificado limpio): `@RequestMapping` sin `method=`, ownership en services, scriptlets |
| Apéndice A | 1 | CSRF disabled (NO contar — out of scope) |

---

## PARTE A — HALLAZGOS INDIVIDUALES

### A-CTRL-01 — `@PreAuthorize` SpEL usa `#xxxId` sin `@P("xxxId")` (PATTERN, ALTA)

**Archivo·línea:** 22+ ocurrencias cross-controllers. Ejemplos:
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:86` — `@PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #id)")` sobre `@PathVariable("id") final Long id` (línea 88). Sin `@P("id")`.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java:35,43,76` — `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")` sobre `@PathVariable("id") final Long id`. Sin `@P("id")`.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PausesController.java:45,54,68` — `@PreAuthorize("@productAccessHandler.isOwner(authentication, #productId)")` sin `@P`.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductAvailabilityController.java:44` — sin `@P`.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductStatisticsController.java:25` — sin `@P`.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ReplicateProductController.java:30,38` — sin `@P`.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsProductReportsController.java:49` — sin `@P`.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsReportsController.java:55,67` — sin `@P`.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:53,77,91,107,124,151,158,166,173,180` — 10× sin `@P("rentId")`.

`grep -rn "@P(" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/` devolvió cero ocurrencias.

**Justificación canónica:**
- `docs/security.md`: el bloque que muestra el patrón canónico documenta literalmente:
  > "Controller — declarative; the path variable is annotated with @P so the SpEL #id resolves regardless of the compiler's -parameters flag (Spring Security 5.8)."
  con el ejemplo `@PreAuthorize(...) public ModelAndView editForm(@P("id") @PathVariable("id") final Long id) { ... }`.
- `docs/guidelines.md` § Code Style Guidelines › `@PathVariable` / `@RequestParam` — name your parameters: el rationale análogo aplica acá: NO depender del flag `-parameters` para que Spring resuelva nombres en runtime; siempre declarar el nombre explícitamente.

**Vector:** sin `@P("id")` el SpEL `#id` (en `@rentAccessHandler.canCreateRent(authentication, #id)`) depende de que el JAR esté compilado con `-parameters`. El POM padre del proyecto no lo declara (verificable con `grep -rn 'parameters' webapp/pom.xml pom.xml` — no aparece), así que la resolución se basa en metadata default de Spring (que en Spring Security 5.8+ avisa que sin `@P` el binding por nombre puede caer al índice del argumento). Si el orden de argumentos cambia, el match silenciosamente apunta a otra variable.

**Severidad:** ALTA. Documentado explícitamente como obligatorio en `docs/security.md`. PATRÓN ≥3 archivos (22 ocurrencias en 9 archivos). Cero defensas en el proyecto.

**Fix:** agregar `@P("nombre")` a cada `@PathVariable` que aparezca en una SpEL de `@PreAuthorize`. Importar `org.springframework.security.access.method.P;`.

---

### A-CTRL-02 — `@PathVariable` sin nombre explícito en `FavoritesController` (ALTA, reincidencia TP1)

**Archivo·línea:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:45` — `addFavorite(@PathVariable final Long productId, ...)`.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:56` — `removeFavorite(@PathVariable final Long productId, ...)`.

**Justificación canónica:**
- `docs/guidelines.md` § Code Style Guidelines › `@PathVariable` / `@RequestParam` — name your parameters:
  > `// WRONG — relies on -parameters compilation flag`
  > `public ModelAndView m(@PathVariable Long id) { ... }`
  > `// RIGHT — robust, no compile-flag dependency`
  > `public ModelAndView m(@PathVariable("id") final Long id) { ... }`
- `docs/anti-patterns.md` § Severidad: error grave › `@PathVariable` sin nombre explícito — listado como reincidente del TP1.
- `docs/correcciones-cohorte.md` § 3.2 "`@PathVariable` sin nombre explícito" — grupo 7 marcado en TP1.

**Vector:** depende de `-parameters` durante compilación; sin esa flag (no garantizada por el POM) Spring no puede mapear `productId` y la resolución cae a fallback (orden posicional o reflection). Reincidencia explícita TP1 = doble penalización.

**Severidad:** ALTA (cátedra-graded como "error grave" + reincidente TP1).

**Fix:** `@PathVariable("productId") final Long productId`.

---

### A-CTRL-03 — `try/catch` de excepción de negocio en `ProductController.quote` (ALTA)

**Archivo·línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:115-121`
```java
try {
    final RentPriceResult result = productService.computeRentPrice(id, from, to);
    return ResponseEntity.ok(QuoteResponse.from(result));
} catch (NoPriceForRentRangeException e) {
    return ResponseEntity.unprocessableEntity().build();
}
```

**Justificación canónica:**
- `docs/guidelines.md` § Error Handling:
  > "Controllers must not use try-catch for business errors. All exceptions must be handled via: @ControllerAdvice, centralized exception handlers. Services throw domain exceptions. Controllers do not handle them directly."
- `docs/anti-patterns.md` § Checklist negativo: "No hay try-catch de excepciones de negocio en controllers."
- `GlobalExceptionHandler.java:90-95` YA tiene handler para `NoPriceForRentRangeException` que devuelve `error/400` con status 409. El catch acá lo intercepta antes de que llegue al advice, así que es lógica duplicada Y diferente (422 vs 409).

**Vector:** la inconsistencia HTTP (422 vs 409) entre el catch y el advice indica que el flow JSON de `/quote` necesitaba 422; pero la forma correcta es agregar un advice específico (ej. `ProductControllerAdvice` o un `@ExceptionHandler` local que devuelva `ResponseEntity.unprocessableEntity()`), NO try/catch inline. El doc es explícito: "Controllers do not handle them directly."

**Severidad:** ALTA (doc lo califica de "must not"; finding nominal del Grupo 10 TP1: "No hay try-catch de excepciones de negocio en controllers").

**Fix:** agregar `@ExceptionHandler(NoPriceForRentRangeException.class)` en un `ProductControllerAdvice` (o `GlobalExceptionHandler`) que devuelva `ResponseEntity.unprocessableEntity().build()` para los endpoints JSON. Quitar el try/catch del método `quote()`.

---

### A-CTRL-04 — `try/catch` de excepción de negocio en `RentRequestController.initiatePayment` (ALTA)

**Archivo·línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:143-149`
```java
private static byte[] readBytes(final InitiatePaymentForm form) {
    try {
        return form.getPaymentProof().getBytes();
    } catch (final IOException e) {
        throw new UncheckedIOException("Failed to read payment proof bytes", e);
    }
}
```

**Justificación canónica:**
- `docs/guidelines.md` § Excecption handling — pick the specific exception type: "Wrapping risky calls only to log and rethrow is noise. Either: Add context by wrapping in a domain exception with a useful message; or Let the exception propagate and let the `GlobalExceptionHandler` (or async `try/catch` for `@Async`) deal with it."
- El `UncheckedIOException` se relanza pero no hay mapper específico en `GlobalExceptionHandler` para él — cae al catch-all `RuntimeException → 500`.

**Vector:** un fallo de lectura de bytes del upload no es semánticamente un 500. Lo correcto es propagar `MultipartException` (que `GlobalExceptionHandler:84` mapea a 413) o convertirlo en una excepción de dominio. El try/catch adentro del helper solo oculta IO sin agregar contexto útil.

**Severidad:** ALTA (no es business exception en sí, pero acopla controller con manejo de IO que pertenece al service; ver "Controllers must only orchestrate" en `docs/domain-and-layering.md`).

**Fix:** mover `readBytes(MultipartFile)` a `RentService.initiatePayment` para que el controller no haga IO, o lanzar una excepción de dominio mapeada por `GlobalExceptionHandler`.

---

### M-CTRL-05 — `try/catch` en `AdminController` y `FavoritesController` (MEDIA)

**Archivo·línea:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java:431` — dentro de `parseEnumOrNull(...)`: try/catch `IllegalArgumentException` para validar parámetro de filtro. Helper privado estático, no de negocio. NO es violación: es validación de un `@RequestParam` (filtro opcional). Listado como verificación.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:70-91` — `safeRedirect` try/catch `IllegalArgumentException` de `URI.create()`. Validación defensiva del header `Referer`. Acceptable per `docs/pagination-and-search.md` ("clamp instead of crash" — same spirit).

**Justificación:** ambos son try/catch de **input parsing**, no de business exception, así que NO violan `docs/guidelines.md` § Error Handling. Pero el patrón es señal de que cada controller reinventa parseo defensivo.

**Severidad:** MEDIA. Estilo: el parsing podría vivir en un util compartido (`AuthSupport.sanitizeInternalUrl` ya existe).

**Fix:** consolidar `safeRedirect` en `AuthSupport` (ya tiene `sanitizeInternalUrl` con la misma intención). El parseo de enum query-param también podría vivir en un util.

---

### M-CTRL-06 — Lógica de orquestación pesada en `CatalogController.catalog` (MEDIA)

**Archivo·línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java:99-200` — el handler:
- parsea ≥7 listas de slugs en enums (líneas 116-123),
- valida half-star multiples de minRating con cálculo aritmético inline (líneas 124-130),
- materializa errores de BindingResult en lista nueva (137-156),
- resuelve location-slugs → ids → slug Set (158-162),
- decide cuándo re-querear al service por clamping (170-176).

**Justificación canónica:**
- `docs/domain-and-layering.md` § Controllers:
  > "Controllers must only orchestrate the HTTP flow: receive request parameters or validated forms; call services; choose the view or redirect; add already-computed data to the model."
- `docs/correcciones-cohorte.md` § 2.1: nominal del Grupo 10 TP1 — `CatalogController.parseCategoryFilters` señalado explícitamente como business logic en controller. Verificar que **NO REAPARECE** — actualmente la lógica fue movida a `productService.buildCategorySizeFilters(categories, extractSizeFilters(allParams))` (línea 132-133). ✅ Eso está bien.

**Sin embargo:**
- `extractSizeFilters` (línea 240) sigue en el controller — extrae sizes del MultiValueMap con prefix matching. Es parseo de query-params, así que el controller es el dueño legítimo (el SIZE_PREFIX = "size." es un detalle HTTP-layer). Aceptable.
- La validación `minRating % 0.5 == 0` (línea 124-130) es validación de input — pertenece a `@ValidMinRating` o a un método de service `productService.normalizeMinRating(...)`. Hoy mezcla controller con regla "minRating debe ser múltiplo de 0.5".
- El re-query con clamping (170-176) podría vivir en el service: `searchCatalog(criteria)` debería ya clampar internamente.

**Severidad:** MEDIA. No es la magnitud del finding TP1 (parseCategoryFilters fue migrado), pero la regla "half-star multiples within [0.5, 5.0]" es business logic. Reincidencia parcial.

**Fix:** mover la normalización de `minRating` a `productService.normalizeMinRating(Double raw)` y el clamping de página al service (que ya recibe `criteria`).

---

### M-CTRL-07 — `RentRequestController.toReviewView` formatea fechas en el controller (MEDIA)

**Archivo·línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:32` define `private static final DateTimeFormatter REVIEW_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy")`; `RentRequestController.java:69-75` usa el formatter para construir `ReviewView` en el controller. Mismo patrón en `ProductController.java:42` (`REVIEW_DATE_FORMATTER`) y `RentRequestController` pasa el formatter a `reviewService.getReviewViewsByProduct(id, reviewPage, REVIEW_DATE_FORMATTER)` (línea 82) — el service recibe el formato del controller.

**Justificación canónica:**
- `docs/domain-and-layering.md` § Views (JSP) & JavaScript: "they are only responsible for: rendering data already computed by the server; simple UI transformations (formatting, ...)" — esto sugiere que el formateo es responsabilidad de la **vista**.
- `docs/anti-patterns.md` § Severidad estilo: "Modelos del dominio con fechas formateadas como `String` — el formateo es responsabilidad de la vista, no del modelo."

**Severidad:** MEDIA. El formato lo construye el controller y lo inyecta al model como String, en lugar de pasar `LocalDate` y dejar que el JSP haga `<fmt:formatDate>` o un custom tag. Inyectar el formatter al service es un acoplamiento extra.

**Fix:** pasar `LocalDate` (no string) al view; el JSP formatea con `<fmt:formatDate value="${rv.createdAt}" pattern="dd/MM/yyyy"/>` o un tag `<paw:date>`.

---

### M-CTRL-08 — `ProductAvailabilityController` mapea entidades a DTO con transformación complejas (MEDIA)

**Archivo·línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductAvailabilityController.java:64-71`:
```java
private List<DateRangeDto> toRanges(final List<Rent> rents) {
    return rents.stream()
            .map(r -> new DateRangeDto(
                    r.getBlock().getBlockFrom().format(ISO_DATE),
                    r.getBlock().getBlockTo().format(ISO_DATE),
                    r.getRenter().getName() + " " + r.getRenter().getSurname()))
            .collect(Collectors.toList());
}
```

**Justificación canónica:**
- `docs/domain-and-layering.md` § Controllers:
  > "Controllers must not perform complex data transformations. They must not: filter collections; sort domain data; deduplicate entities; resolve conflicts. These transformations belong to the service layer."
- `docs/domain-and-layering.md` § DTOs / View Models:
  > "DTOs and view models are data carriers only. DTOs must be fully ready to be consumed by the view. All computations must be done before constructing the DTO."

El controller:
1. Convierte `LocalDate → String` via DateTimeFormatter (presentación).
2. Concatena `name + " " + surname` (es decisión de presentación que ya hubo TP1 sobre privacidad — exponer nombre completo del renter en el calendario público).
3. Define `DateRangeDto` como inner class del controller.

**Severidad:** MEDIA. La concatenación `name + " " + surname` es una decisión que debería decidirse en el service (privacidad: ¿se muestra siempre nombre completo? ¿se debe truncar?). Mover la transformación al service o crear un `RentRangeView` en `services/dto`.

**Fix:** el service expone `findActiveByProduct(id)` → `List<RentRangeView>` ya con `from`, `to`, `renterDisplayName` resueltos. El DTO `DateRangeDto` se mueve a `services/dto` o el controller solo lo envuelve sin lógica.

---

### M-CTRL-09 — `AdminController` orquestación pesada con stream-mapping de IDs en handler (MEDIA)

**Archivo·línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java:112-127` (`buildUsersView`), `:182-186` (`listProducts`), `:259-277` (`productIdsOf`/`reporterIdsOf` helpers).

```java
final List<Long> userIds = usersPage.getContent().stream()
        .map(User::getId)
        .collect(Collectors.toList());
final Map<Long, Long> profilePictureByUserId = userService.findProfilePictureIdsByUserIds(userIds);
```

**Justificación canónica:**
- `docs/domain-and-layering.md` § Controllers: "They must not: filter collections; sort domain data; deduplicate entities".
- Extraer una lista de IDs de una lista de entidades para hacer un segundo lookup es una mini-coreografía que cuenta como "complex data transformations".

**Severidad:** MEDIA. Es un patrón común para evitar N+1, pero el orquestador debería ser el service: `userService.findUsersWithProfilePicturesPaginated(query, page)` devuelve un wrapper. Hoy el controller decide el "1+1" pattern.

**Fix:** introducir un service method que devuelva la view completa (`UserListView` con `users + profilePicByUserId + adminUserIds`).

---

### M-CTRL-10 — `JsonUtils.writeOrFallback` swallow-and-log silencioso de excepción (MEDIA)

**Archivo·línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/util/JsonUtils.java:21-29`. Usado desde:
- `ProductController.java:148` → `blockedDatesJson`
- `PausesController.java:91,92`
- `ProductAvailabilityController.java:53,54`
- `PublicationFormOptionsHelper.java:45`

**Justificación canónica:**
- `docs/logging.md` § Do not catch-and-log just to rethrow (extendido): catch + log + fallback es ruido cuando el caller no puede actuar sobre el fallback. Acá el fallback es `"[]"` o `"{}"` que el JSP usa para inicializar JS — el JS asume datos válidos.
- `docs/anti-patterns.md`: el catch-all + fallback silente para JSON es señal de que el servicio puede fallar silenciosamente y el front nunca se entera.

**Severidad:** MEDIA. El comentario del propio archivo reconoce: "structurally unreachable for our usage" — entonces el catch existe defensivamente sin un fallback semántico real. Si Jackson falla, el calendario muestra "no hay reservas" en vez de avisar al provider.

**Fix:** dejar que `JsonProcessingException` propague hasta `GlobalExceptionHandler` (mapea a `RuntimeException → 500`). Esto convierte un edge silente en un fallo visible. O al menos rendering del JSP debe leer una flag y mostrar un error al usuario, no `"[]"`.

---

### B-CTRL-11 — `RentFilterTab` slugs mezclan idiomas (BAJA)

**Archivo·línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentFilterTab.java:6-9` — slugs en español: `"activas"`, `"finalizadas"`, `"caducadas"`, `"rechazadas"`. El resto del proyecto usa slugs en inglés (ver `CatalogOrderBy.tryFromSlug`, `ProductStatus.getSlug`, `Category::tryFromSlug`).

**Justificación canónica:**
- `docs/guidelines.md` § Naming conventions: "Pick one language for identifiers (Spanish or English) and stick to it. Mixing them in the same interface is a graded error."
- `docs/anti-patterns.md` § Mezcla inglés/español en nombres — grupo 4 TP1 explícitamente marcado por `buscarConFiltros` + `findByEmail`.

**Severidad:** BAJA. Los slugs aparecen en URL pública (`/dashboard/my-rents?filter=activas`), así que cambiarlos es breaking change UX, pero el doc lo marca como "graded error" para nuevos commits. Documentar la decisión o renombrar a `active`/`finished`/`expired`/`rejected`.

**Fix:** documentar la decisión (slugs en español = decisión consciente) en `docs/anti-patterns.md` o renombrar.

---

### B-CTRL-12 — Magic numbers en `PublicationFormOptionsHelper.buildPublishFormConfigJson` (BAJA)

**Archivo·línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/util/PublicationFormOptionsHelper.java:38-39`:
```java
config.put("maxMb", 10);
config.put("maxFiles", 7);
```

Estos valores duplican `ValidProductImages.maxFiles() default 7` (`webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/ValidProductImages.java`:25) y el límite de 10 MB del `multipartResolver` (`WebConfig.java:84`).

**Justificación canónica:**
- `docs/guidelines.md` § Magic Strings & Magic Numbers: "Use enums (...) for controlled vocabularies and `private static final` constants for everything else."
- `docs/forms-and-validation.md` § File upload — two layers of size limits: la documentación marca que estos límites están en dos capas (Spring + validator) — agregar un tercer punto (JS config) sin extraer la constante es invitación a desync.

**Severidad:** BAJA. Tres lugares mantienen el mismo número manualmente — si la cátedra pide subir el límite, hay tres lugares a actualizar.

**Fix:** centralizar `MAX_PRODUCT_IMAGE_FILES = 7` y `MAX_FILE_MB = 10` como `private static final` constantes a nivel `PublicationFormOptionsHelper` (o en un `UploadLimits` util). El `ValidProductImages.maxFiles()` default y el `multipartResolver` lo siguen leyendo de la misma fuente vía `@Value("${...}")`.

---

### B-CTRL-13 — `WebConfig.@ComponentScan` lista paquetes que `WebAuthConfig` también escanea (BAJA)

**Archivo·línea:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:55-57` — `@ComponentScan({"ar.edu.itba.paw.webapp.controller", "ar.edu.itba.paw.webapp.auth", "ar.edu.itba.paw.webapp.util", "ar.edu.itba.paw.webapp.validation.validators", "ar.edu.itba.paw.webapp.interceptor", "ar.edu.itba.paw.services", "ar.edu.itba.paw.persistence"})`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:36` — `@ComponentScan("ar.edu.itba.paw.webapp.auth")`

**Justificación:** `ar.edu.itba.paw.webapp.auth` está escaneado por ambos. Spring tolera el doble scan (idempotente para componentes), pero es redundante y dificulta razonamiento sobre qué config posee cada bean.

**Severidad:** BAJA. Estilo. La idea original era separar concerns; el doble scan rompe esa intención.

**Fix:** sacar `ar.edu.itba.paw.webapp.auth` del `@ComponentScan` de `WebConfig` (queda solo en `WebAuthConfig`).

---

### B-CTRL-14 — Comentario obsoleto/confuso sobre Hibernate en `WebConfig.entityManagerFactory` (BAJA)

**Archivo·línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:196-198`
```java
// SQL visibility is controlled via logback (logger `org.hibernate.SQL`). Enabled in
// `logback-test.xml` (dev) and disabled in `logback.xml` (prod) — avoids writing
// SQL to stdout/catalina.out and prevents `show_sql=true` from leaking into prod.
```

No es un finding per se — el comentario es correcto pero asume conocimiento de Logback que no todo el equipo va a tener. No critico.

**Severidad:** BAJA (informativo).

---

### B-CTRL-15 — `AdminController.parseEnumOrNull` usa `Locale.ROOT` que es correcto pero parece magic (BAJA)

**Archivo·línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java:429-436` — `value.toUpperCase(Locale.ROOT)`. Correcto (evita Turkish-i issue para `valueOf`). No findings.

**Severidad:** BAJA (verificación positiva).

---

### B-CTRL-16 — `ProductController` y `RentRequestController` definen `DateTimeFormatter` con pattern hardcoded (BAJA)

**Archivo·línea:**
- `ProductController.java:42` — `DateTimeFormatter.ofPattern("dd/MM/yyyy")`
- `RentRequestController.java:32` — `DateTimeFormatter.ofPattern("dd/MM/yyyy")`
- `ProductAvailabilityController.java:26` — `DateTimeFormatter.ISO_LOCAL_DATE` (OK porque ISO).

**Justificación:** los dos primeros duplican el pattern. El formato visible es decisión de UX, debería vivir en una constante compartida (o ser i18n por locale).

**Severidad:** BAJA (estilo).

**Fix:** mover a `WebConfig` o a un `DateTimeFormats` util.

---

### B-CTRL-17 — `RentResponseForm` tiene un campo `Boolean` que requiere boxed null-check defensivo (BAJA)

**Archivo·línea:** `webapp/src/main/java/ar/edu/itba/paw/webapp/form/RentResponseForm.java:7-11` — `@NotNull private Boolean accepted;`. El controller `RentRequestController.java:118` documenta: "@NotNull on form.accepted guarantees non-null here.". Boxed Boolean es correcto porque el `@NotNull` distingue "no enviado" de `false`.

**Severidad:** BAJA (correcto — no es finding, es verificación positiva del fix A-RENT-01 TP1 finding citado).

---

## VERIFICACIONES (V) — Reincidencias TP1 confirmadas LIMPIAS

### V-CTRL-V1 — `@RequestMapping` sin `method=` (TP1 finding nominal) — LIMPIO ✅

`grep -rn "@RequestMapping" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/` devolvió 25+ ocurrencias, todas con `method = RequestMethod.*` o son class-level `@RequestMapping("/admin")` sin `method=` (legítimo: solo declara el prefix).

**Verificado:** A-02 del V4 ESTÁ cerrado. Los handlers `MyListingsReportsController.java:43`, `MyListingsProductReportsController.java:50`, `AdminLocationController.java:43`, `LandingController.java:20`, etc. todos declaran `method=`. La reincidencia TP1 no apareció.

### V-CTRL-V2 — `SecurityContextHolder` fuera de `webapp.auth` / `CurrentUserAdvice` — LIMPIO ✅

`grep -rn "SecurityContextHolder" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/` devolvió SOLO:
- `CurrentUserAdvice.java:13,38` (autorizado por `docs/security.md`).

`grep -rn "@AuthenticationPrincipal" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/` devolvió **cero**.

Todos los controllers usan `@ModelAttribute("loggedUser") final User loggedUser`. ✅

### V-CTRL-V3 — Scriptlets, `@PreAuthorize` en services — verificación cross-capa

`grep -rn "@PreAuthorize" services/src/main/java/` está fuera del scope de este horizontal, pero ver vertical-AUTH para verificación específica.

---

## PARTE B — PATRONES TRANSVERSALES (≥3 archivos)

### P-CTRL-A — `@PreAuthorize(...#xxxId)` sin `@P("xxxId")` (PATTERN AMPLIO, ALTA)

Ver A-CTRL-01. **9 archivos** afectados (`EditProductController`, `PausesController`, `ProductAvailabilityController`, `ProductStatisticsController`, `ReplicateProductController`, `MyListingsProductReportsController`, `MyListingsReportsController`, `RentRequestController`, `ProductController`). 22+ `@PreAuthorize`. Cero `@P`. Documentado explícitamente en `docs/security.md` como obligatorio para Spring Security 5.8+.

### P-CTRL-B — Controllers crean estructuras "1+1 query" manualmente con `.stream().map(::getId)` (PATTERN MEDIA)

Archivos:
- `AdminController.java:116-119` (userIds → profilePicture map)
- `AdminController.java:182-186` (providerIds map)
- `AdminController.java:259-277` (productIdsOf/reporterIdsOf helpers)
- `MyListingsProductReportsController.java:61-71` (reportIds → actions map)
- `HistoryController.java:42-44` (productIds → currentPrices map)

Patrón aceptable para evitar N+1, pero el orquestador es el controller. Como `docs/domain-and-layering.md` exige "Controllers must only orchestrate", la versión canónica sería que cada service devuelva una view-model completa que el controller solo wrapea. Hoy el controller decide qué relaciones hidratar y en qué orden.

### P-CTRL-C — Formateo de `LocalDate` con `DateTimeFormatter` en controller (PATTERN BAJA)

Archivos:
- `ProductController.java:42`
- `RentRequestController.java:32`
- `ProductAvailabilityController.java:26`

Ver M-CTRL-07 y B-CTRL-16.

### P-CTRL-D — Helpers privados `parseEnumOrNull` / `parseSlugs` duplicados en múltiples controllers (PATTERN BAJA)

Archivos:
- `CatalogController.java:250-263` — `parseSlugs<E>` + `parseEnum<E>`.
- `MyListingsController.java:88-109` — `parseSlugs<E>`.
- `AdminController.java:429-436` — `parseEnumOrNull<E extends Enum<E>>`.

DRY violation: tres versiones del mismo helper genérico. Lugar correcto: un util en `webapp.util` (existe `JsonUtils`, faltaría `QueryParamUtils`).

**Severidad:** BAJA (estilo / DRY).

---

## APÉNDICE A — Findings excluidos por reglas del skill

### CSRF disabled
`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:140` — `.csrf(AbstractHttpConfigurer::disable)`. **EXCLUIDO** por regla skill §5 (no reportar `WebAuthConfig.csrf(...disable)`).

### `application.properties`
`webapp/src/main/resources/application.properties` — **EXCLUIDO** por regla skill §6 (no auditar).

---

## RESUMEN FINAL

**0 críticos**, **4 altos**, **6 medios**, **7 bajos**, **3 verificaciones limpias**, **1 apéndice (out of scope)**.

**Top 3 a fixear:**
1. **A-CTRL-01** — agregar `@P("id")` / `@P("xxxId")` a cada `@PathVariable` referenciado por `@PreAuthorize`. 22 ocurrencias en 9 archivos. PATRÓN cross-controller. Documentado explícitamente en `docs/security.md`.
2. **A-CTRL-02** — `FavoritesController.java:45,56` agregar `@PathVariable("productId")`. Reincidencia TP1 confirmada = doble penalización si reaparece en TP2.
3. **A-CTRL-03** — quitar `try/catch (NoPriceForRentRangeException)` de `ProductController.quote`. Mover a `@ExceptionHandler` en `ProductControllerAdvice` o `GlobalExceptionHandler` con `ResponseEntity.unprocessableEntity()`.

**Patrones que necesitan refactor estructural (no urgentes pero cumulativos):**
- Controllers como orquestadores 1+1 query con `.stream().map(::getId)` → mover al service como view-model.
- `parseSlugs` / `parseEnumOrNull` duplicado en 3 controllers → util compartido.
- `DateTimeFormatter` hardcoded duplicado en 2 controllers → constante compartida o i18n.

**Verificaciones positivas (no reincidieron):**
- TP1 nominal `@RequestMapping` sin `method=` → todos los handlers declaran method.
- TP1 nominal `parseCategoryFilters` en `CatalogController` → migrado a `productService.buildCategorySizeFilters`.
- `SecurityContextHolder` fuera de `webapp.auth` / `CurrentUserAdvice` → cero ocurrencias en controllers.
- `@AuthenticationPrincipal` → cero ocurrencias.
- Validators inyectan **servicios**, nunca DAOs (verificado en los 6 validators con DI).
- Todos los date fields en forms tienen `@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)`.
- Ningún form reusa entidades de modelo (`User`/`Product`).
- `BindingResult` aparece SIEMPRE inmediatamente después de `@Valid` (verificado en 24 handlers POST).
- PRG pattern respetado: éxito → `redirect:`, error → view (verificado en todos los POSTs).
- `WebAuthConfig` matchers: públicos primero, `anyRequest()` al final ✅; `@EnableMethodSecurity(prePostEnabled=true)` presente ✅; `rememberMeKey` externalizado vía `@Value("${rememberme.key}")` con length-check >= 32 ✅; `formLogin().usernameParameter("email")` ✅; `accessDeniedPage("/error/403")` ✅; POST `/logout` lo maneja Spring Security (no hay controller manual).
