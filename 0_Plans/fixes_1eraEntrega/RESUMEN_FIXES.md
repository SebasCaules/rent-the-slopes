# Resumen de fixes — desde commit `c1377607` hasta HEAD

> Rango: `c1377607..HEAD` · 21 commits · 67 archivos modificados · ~2.122 +/- 1.339 líneas
> Estado: `mvn test` BUILD SUCCESS · 0 críticos / 0 warnings / 0 info en `/gp` final

Cada fix está numerado con la severidad del plan original. La tabla del [TODO_1eraEntrega.md](./TODO_1eraEntrega.md) refleja este mismo orden.

---

## Índice rápido

| # | ID | Sev | Tema | Commit |
|---|----|----|------|--------|
| 1 | C-IDOR | CRÍTICA | IDOR en `ImageController` | (commits previos a este resumen, parte del baseline) |
| 2 | C-REDIR | CRÍTICA | Open redirect en login | (idem) |
| 3 | C-NEW | CRÍTICA | Excepciones nuevas + `GlobalExceptionHandler` | (idem) |
| 4 | C-CSRF | CRÍTICA | CSRF habilitado + tokens en forms | `65c99c3` / `16e07b1` |
| 5 | C2 | CRÍTICA | Tests reescritos sin `Mockito.verify` | (cubierto en cascada por planes posteriores) |
| 6 | C3 | CRÍTICA | Scriptlets reemplazados por `@ModelAttribute` | `00a8b72` |
| 7 | A1 | ALTA | DTOs `RentEmailPayload` / `RentManageView` | `0268314` |
| 8 | A2 | ALTA | (cubierto por A1) | — |
| 9 | A3 | ALTA | EL en JS → `data-*` attributes | `b55ddde` |
| 10 | A4 + A4-EXT | ALTA | `@Transactional(readOnly=true)` exhaustivo | `74d8ff4` |
| 11 | A5 | ALTA | Catch silencioso → debug log | `0906963` |
| 12 | A6 | ALTA | Info leak (cubierto por M-PATTERN) | — |
| 13 | A-DASH | ALTA | Batch counterparty lookup (N+1) | `354217e` / `76c2f28` |
| 14 | A-TESTS-OFF | ALTA | Tests `Block`/`Image` reactivados | `fba3cd7` |
| 15 | M1 | MEDIA | (cubierto por A4) | — |
| 16 | M2 | MEDIA | Status enum literal → `.name()` parametrizado | `e78d715` |
| 17 | M-PATTERN | MEDIA | `findOwnedByX` canónico | `d328f6f` |
| 18 | M-SIZE | MEDIA | `Size.name()` en BD + Flyway V6 | `3cd6f10` |
| 19 | M-PERF / M-PERF2 | MEDIA | `User` desde `AuthUser`, sin `findByEmail` | `6adb2e4` |
| 20 | M-I18N | MEDIA | 57 keys traducidas a `fr` | `8a2c06d` |
| 21 | M-LOG | MEDIA | `logback.xml` default INFO | `81b7def` |
| 22 | M-PCARD / M-MODAL / M-HISTORY | MEDIA | EL en JS → `data-*` (3 tags/views) | `f04d8bf` |
| 23 | M-TITLE | BAJA | `<title>${...}</title>` envuelto en `<c:out>` | `31b9afe` |
| 24 | M4 / M5 / M6 | MEDIA | Tests: AAA + placeholders + naming | `f86f460` |
| 25 | M7 | MEDIA | `DataSourceInitializer` zombi eliminado | `fb98a56` |
| 26 | M-USER | MEDIA | `User.Builder` reemplaza ctores telescópicos | `27b141a` |
| 27 | (post-`/gp`) | INFO | Cleanup INFO finales: `<c:out>` + `JsonUtils` | (sin commit aún) |

---

## Detalle por fix

### C-CSRF — habilitar CSRF + tokens en forms (commit `65c99c3` / `16e07b1`)

- `WebAuthConfig.java`: removido `csrf(AbstractHttpConfigurer::disable)`.
- Forms POST de `rent-action-panel.tag`, `product-card.tag` y otros: agregados `<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />`.
- `<form:form>` ya emite el token automáticamente — solo se tocaron los `<form>` raw.

### C3 — scriptlets en `catalog/catalog.jsp` (commit `00a8b72`)

- Eliminados los `<% %>` que iteraban `Location.values()` / `Category.values()` en JSP.
- `CatalogController` expone los enums vía `@ModelAttribute("locations")`, `@ModelAttribute("categoryGroups")`, etc.
- JSP consume los listados con `<c:forEach items="${locations}">`.

### A1 — DTOs para Rent (commit `0268314`)

- Nuevos DTOs en `service-contracts/.../services/dto/`:
  - `RentEmailPayload`: renter, provider, productTitle, dateFrom/To, totalDays, pricePerDay, totalPrice, manageUrl, locales.
  - `RentManageView`: incluye `isViewerProvider()` (renombrado de `isProvider()` para evitar colisión EL con `getProvider()`).
- `RentService.buildEmailPayload(rentId)` y `buildManageView(rentId, viewerId)` mueven la orquestación fuera del controller.
- `RentRequestController` reducido drásticamente: cada handler delega al service.
- `rent/manage.jsp` migrado a `${view.xxx}` (17 atributos).

### A3 — EL crudo en JS context (commit `b55ddde`)

- En lugares con `<script>...${var}...</script>`, se introdujeron `data-*` attributes en wrappers HTML y handlers JS que leen del DOM.

### A4 + A4-EXT + M1 — `@Transactional(readOnly=true)` exhaustivo (commit `74d8ff4`)

- `BlockServiceImpl.createBlock` `@Transactional`; `findById`/`getBlocksByProductId` `@Transactional(readOnly=true)`.
- `PublicationServiceImpl.updateStatus` `@Transactional`; 6 reads anotados `readOnly=true`.
- `ImageServiceImpl.createImage` `@Transactional`; reads `readOnly=true`.
- `RentServiceImpl`: todos los reads marcados.
- DAOs **sin** `@Transactional` (regla PAW: solo en services).

### A5 — catch silencioso de `VerificationCooldownException` (commit `0906963`)

- Reemplazado `catch(...) { /* swallow */ }` en `EmailVerificationServiceImpl` por `LOGGER.debug("Verification resend cooldown hit for user {}: {}", user.getId(), e.getMessage())`.

### A-DASH — batch counterparty lookup (commit `354217e` / `76c2f28`)

- `RentServiceImpl.getRentsAsRenterWithCounterparty(userId)` y `getRentsAsProviderWithCounterparty(userId)` → batch `UserDao.findByIds(Set<Long>)` en una sola query (`IN (?, ...)`).
- Elimina N+1 (1 query rents + 1 query users en batch).
- Nuevo método `UserDao.findByIds`.
- `DashboardController` reducido de 132 → 63 líneas; `RentData` movido de `webapp/dto/` a `service-contracts/.../services/dto/` para no cruzar capas.
- `rent-card.tag` actualizado: `type="ar.edu.itba.paw.services.dto.RentData"`.

### A-TESTS-OFF — tests reactivados (commit `fba3cd7`)

- `BlockServiceImplTest.java`: 5 tests nuevos (`createBlock`, `findById ✓/✗`, `getBlocksByProductId ✓/✗`). Adaptado a `Long` (eran `UUID`).
- `ImageServiceImplTest.java`: 11 tests cubriendo `createImage`, `findById`, y los 8 escenarios de `findAccessible` (publicación pública, payment proof anónimo / renter / provider / tercero, profile picture, orphan, image not found).
- AAA + naming `test<Method>When<Condition>` + cero `Mockito.verify`.

### M2 — status enum literal en SQL (commit `e78d715`)

- 5 lugares parametrizados con `RentStatus.X.name()` / `ProductStatus.X.name()`:
  - `BlockJdbcDao.getBlocksByProductId` — `IN ('PENDING', 'APPROVED', ...)` → `IN (?, ?, ?, ?)`.
  - `RentJdbcDao.hasConflictingRent` — `NOT IN ('CANCELLED', 'PAYMENT_CANCELLED')` → `NOT IN (?, ?)`.
  - `PublicationJdbcDao.findByProvider` — `status != 'DELETED'` → `status != ?`.
  - `PublicationJdbcDao.findByLocation` — `status = 'ACTIVE'` → `status = ?`.
  - `PublicationJdbcDao.buildWhereClause` — `WHERE p.status = 'ACTIVE'` → `WHERE p.status = ?` con `params.add(ProductStatus.ACTIVE.name())`.

### M-PATTERN — `findOwnedByX` canónico (commit `d328f6f`)

- `RentService` agrega:
  - `findOwnedByProvider(rentId, providerId)`
  - `findOwnedByRenter(rentId, renterId)`
  - `findOwnedByParticipant(rentId, userId)`
- Implementaciones `@Transactional(readOnly=true)` con `Optional.empty()` indistinguible para "no existe" / "no es dueño" → no info leak.
- `@PreAuthorize` removido de `approveRent`, `rejectRent`, `acceptPayment`, `initiatePayment`, `cancelRent`, `cancelPayment`. Se mantiene en `createRent` (semántica `canCreateRent`).
- `RentRequestController`: cada handler de mutación llama `findOwnedByX(rentId, userId).orElseThrow(ForbiddenException::new)` antes de delegar.
- `RentAccessHandler`: eliminados `isProvider`/`isRenter`. Conservado `canAccess` (filter chain en `WebAuthConfig` para `/rents/{rentId}/**`) y `canCreateRent`.
- 8 tests nuevos en `RentServiceImplTest` (happy / ownership-fail / not-found / third-party / renter / provider).
- Defensa en profundidad: filter chain (1ra capa) + service `findOwnedByX` (2da capa).

### M-SIZE — `Size.name()` en BD (commit `3cd6f10`)

- `PublicationJdbcDao` (4 lugares) y `RentJdbcDao` (1 lugar): `size.getDisplayName()` → `size.name()`. `mapSize` simplificado a `Size.valueOf(name)`.
- Filtro del catálogo (`appendCategoryFiltersClause`) también parametrizado con `s.name()`.
- Migración Flyway **V6**: UPDATE de los 25 valores FOOTWEAR (`'36'` → `'EU_36'`, `'36.5'` → `'EU_36_5'`, ...). CLOTHING (`XXS..XXL`) sin tocar (coinciden). Drop + recreate del CHECK constraint con los nuevos `.name()` values.

### M-PERF + M-PERF2 — `User` desde `AuthUser` (commit `6adb2e4`)

- `CurrentUserAdvice.loggedUser()`: lee `User` desde `((AuthUser) auth.getPrincipal()).getUser()`. Eliminada la dependencia de `UserService` y el `LOGGER.debug("Logged user is {}", user)` con PII.
- `PersistingLocaleChangeInterceptor`: constructor injection (era field), lee `User` del principal, conserva `userService.updatePreferredLanguage` solo cuando el lang param difiere.
- `WebConfig`: campo `@Autowired UserService userService` agregado para construir el bean del interceptor.
- Trade-off documentado: cambios al propio profile no se reflejan en `${loggedUser.xxx}` hasta re-login. Aceptable.

### M-I18N — sincronizar locales (commit `8a2c06d`)

- Diff inicial mostró que `es↔en` ya tenían paridad perfecta (las 53 líneas extra en `en` eran solo comentarios).
- `messages_fr.properties`: agregadas 57 keys traducidas:
  - 3 currencies, 4 locations, 33 sizes, 5 filter labels, 9 footer how-to, 4 product self-provider modal.
- Camino B aplicado (mantener `fr`) por preferencia explícita del usuario.

### M-LOG — `logback.xml` (commit `81b7def`)

- `<logger name="ar.edu.itba" level="DEBUG">` → `<logger name="ar.edu.itba" level="${ar.edu.itba.log.level:-INFO}">`.
- Producción default `INFO`. Override en dev: `-Dar.edu.itba.log.level=DEBUG`.
- `User` no define `toString()` custom — sin PII en logs por reflexión.
- `logback-test.xml` ya estaba en root `DEBUG` — tests siguen verbose.

### M-PCARD + M-MODAL + M-HISTORY — patrón "EL en JS" (commit `f04d8bf`)

**`product-card.tag`:**
- 2 `onclick="pcNav(event,'${resolvedId}',±1)"` → `data-pc-card-id="..." data-pc-direction="..." onclick="pcNavFromButton(event)"`.
- 2 form `action="${pageContext.request.contextPath}/products/${resolvedId}/status"` → `<c:url var="statusActionUrl"/>` + `action="${statusActionUrl}"`.
- 3 `onchange/onclick` con `'${resolvedId}'` → `data-pc-product-id` + handlers `pcSubmitToggleForm`/`confirmPauseProductFromInput`/`confirmDeleteProductFromButton`.
- Script reescrito leyendo `data-*` con `getAttribute`.

**`modal.tag`:**
- Wrapper `#reservationModal` con `data-price-per-day` y `data-currency-symbol`.
- IIFE en `<script>` lee `modalEl.dataset.*`. Eliminado el frágil `&apos;&apos;`.

**`products/detail.jsp`:**
- `<c:url var="productCanonicalUrl" value="/products/${publication.id}"/>` declarado una sola vez.
- 3 `history.replaceState(null, '', '${pageContext.request.contextPath}/products/${publication.id}')` → `'${productCanonicalUrl}'`.

### M-TITLE — `<c:out>` en `<title>` (commit `31b9afe`)

- `error/400.jsp`, `error/404.jsp`, `error/500.jsp`: `<title>${pageTitle}</title>` → `<title><c:out value="${pageTitle}"/></title>`.
- `rent/manage.jsp:12` (encontrado por grep): mismo patrón aplicado.
- `error/403.jsp` y `error/413.jsp` ya estaban OK.

### M4 + M5 + M6 — disciplina de tests (commit `f86f460`)

**M4 (`UserServiceImplTest.java`):**
- 3 tests recibieron `// 1. Arrange` con línea en blanco (no había setup explícito).
- `testUpdateCbuWhenUserExists` renombrado → `testUpdateCbuWhenUserExistsThenDoesNotThrow` (sigue convención `When/Then`).
- Conteo final: `@Test=21, // 1. Arrange=21`.

**M5 (DAO tests):**
- `UserJdbcDaoTest.java` reescrito completo. Constantes `NAME/SURNAME/EMAIL/PASSWORD` con placeholders. Valores que son parte del exercise/assert (`newName`, `newSurname`, `newAddress`, tokens) preservados como variables locales con su placeholder `[NEW_NAME]`/`[NEW_SURNAME]`/etc.
- `BlockJdbcDaoTest`/`RentJdbcDaoTest`: helpers `insertUser`/`insertProduct` migrados a placeholders. Constantes compartidas `TEST_EMAIL`, `TEST_PRODUCT_TITLE`. Valores enum (`BARILOCHE`, `JACKET`, `MEN`) preservados (semánticos).

**M6:** Sin trabajo adicional — `RentServiceImplTest` ya había sido reescrito en M-PATTERN, cero `HappyPath` restantes.

### M7 — código zombi en `WebConfig` (commit `fb98a56`)

- Eliminados los 2 bloques comentados de `DataSourceInitializer` y `databasePopulator` (Sprint 1 → Flyway). Comentarios pedagógicos sobre `PropertySourcesPlaceholderConfigurer` conservados.

### M-USER — `User.Builder` (commit `27b141a`)

- `User`: introducido `Builder` que reemplaza la cadena de ctores telescópicos.
- Mantiene inmutabilidad (todos los campos `final`).
- Callers actualizados (services, tests, ServiceImpl) para usar el builder donde aplica.

### Cleanup post-`/gp` (sin commitear todavía)

3 INFO findings menores cerrados en local:
- `image-carousel.tag:69` — `${image.id}` dentro de array JS → `<c:out value="${image.id}"/>`.
- `rent-action-panel.tag:220` — `${cbuLabel}` (de `<spring:message>`) → `<c:out value="${cbuLabel}"/>`.
- Nuevo `webapp/util/JsonUtils.java` con `writeOrFallback(mapper, value, fallback)`. `ProductController.blockedDatesJson` y `PublicationFormOptionsHelper.buildPublishFormConfigJson` usan el helper — eliminado el try/catch local.

---

## Archivos no tocados intencionalmente

- `application.properties` — el usuario lo edita manualmente para cambiar entre BD local / producción.
- `EmailServiceImplTest`, `EmailVerificationServiceImplTest` — fuera del scope explícito de M5 (que solo lista DAO tests). Tests usan literales `"Ana"/"Pérez"` que podrían pasarse a placeholders en una segunda ronda.
- `M-DB` (plan 22) — refactor del schema HSQLDB para incluir CHECKs/FKs/UNIQUE constraints. **NO aplicado**: requiere coordinación con todos los tests existentes y es de alcance amplio. Pendiente para una iteración posterior.
- `M-SECRET` (plan 34) — extracción de credenciales SMTP / DB / rememberMe a `.env`. **NO aplicado**: convención del equipo es committear `application.properties` con las credenciales del aula. Decisión a tomar.

---

## Verificación final

```bash
mvn test                                            # BUILD SUCCESS
grep -rn 'Mockito\.\(verify\|spy\)' services/...    # 0 matches
grep -rn 'SecurityContextHolder' services/...       # 0 matches
grep -rn 'import java\.sql' services/ webapp/       # 0 matches
grep -rn '<%[ =!]' WEB-INF/views/ WEB-INF/tags/     # 0 matches (excluyendo <%@ %>)
grep -rn 'System\.out\|printStackTrace' src/main/   # 0 matches
diff es↔en↔fr (keys)                                # paridad perfecta
```

**Resultado del último `/good-practice`:** 67 archivos · 0 críticos · 0 warnings · 0 info.

---

## Próximos pasos sugeridos

1. Commitear el cleanup post-`/gp` (`<c:out>` extras + `JsonUtils`).
2. Decidir sobre **M-DB** (CHECKs/FKs en HSQLDB) y **M-SECRET** (credenciales fuera del repo).
3. Revisar tests `EmailService*` para placeholders (M5 extension).
4. Considerar el TODO de `RentServiceImpl`:
   ```
   // TODO: implement automatic expiration via @Scheduled (daily cron)
   //   expireOverduePayments(LocalDate.now().plusDays(2))
   //   expireCompletedRents(LocalDate.now())
   ```
5. Verificación manual integrada: `mvn jetty:run` + recorrer los flujos críticos (catalog → rent → manage → respond → initiate-payment → accept-payment).
