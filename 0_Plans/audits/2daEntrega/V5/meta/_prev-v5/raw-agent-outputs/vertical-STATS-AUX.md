# Dictamen Forense — Slice STATS-AUX (V5)

Branch `main` · commit `caafdf0` · auditor: STATS-AUX vertical.

Slice cubre los archivos "cross-cutting / huérfanos" de los otros 7 verticales: ErrorController + GlobalExceptionHandler, EmailService (29 métodos + util), ProductStatistics (DTOs/service/controller), ProductView (model/DAO/service/tests), error views (400/403/404/413/500), layout/head.jsp, taglibs compartidos (footer, navbar, auth-navbar, lang-toggle, theme-toggle, modal, confirm-modal, feedback-modal, dropdown, back-link, notification-dot, button, h1..h4/p, price), web.xml y WebConfig.

CSRF disabled: descartado por directiva (Apéndice A).
`webapp/src/main/resources/application.properties`: fuera de scope por directiva.

---

## Tabla resumen

| # | Sev | Categoría | Archivo:Línea | Resumen |
|---|---|---|---|---|
| S-01 | ALTA | Logs / PII | `services/.../EmailServiceImpl.java:1383, 1387` | `LOGGER.info`/`error` con `subject={}` filtra **nombre+apellido** del renter (ej. `Nueva reserva - Ana Pérez`). PII en logs prohibido. |
| L-01 | ALTA | Web infra / classpath | `webapp/.../config/WebConfig.java:49,161-163` | `ObjectMapper` Bean depende de Jackson, pero `jackson-databind` NO está declarado en ningún `pom.xml`. Sólo entra por transitivos; build frágil si un upstream lo remueve. (B-05 V4 abierto) |
| L-02 | MEDIA | HTML / SRI | `webapp/.../layout/head.jsp:38` | `<link href="...bootstrap.min.css" rel="stylesheet" ...>` — literal `...>` corrupto. Falta `integrity`/`crossorigin` (que el `<script>` Bootstrap de línea 40 sí tiene). |
| A-01 | MEDIA | View / HTML | `webapp/.../tags/modal.tag:45-51` | `<p class="modal-box__subtitle">` (línea 45) se cierra con `</div>` (línea 51) — markup mal balanceado. El `<div class="modal-box__body">` queda sin cerrar implícitamente. |
| A-02 | MEDIA | EL / tags compartidos | `webapp/.../tags/h1.tag:12-13`, `h2.tag:10`, `h3.tag:12`, `h4.tag:10`, `p.tag:13` | EL usa operador `+=` no estándar (`'text-h1--' += v`, `'text-color-' += c`). Sólo `+` numérico es válido en EL — esto evalúa indefinidamente según implementación. Marcado en `0_Plans/ui-ux/fix-ui-improvements.md`. |
| M-01 | MEDIA | i18n / consistencia | `webapp/.../views/error/403.jsp:9,10`, `413.jsp:9,10` vs `400/404/500.jsp` | Las claves i18n usan dos esquemas distintos: 403/413 con `error.40X.title`+`.desc`; 400/404/500 con `error.40X.pageTitle`+`.heading`+`.description`+`.goHome`. Mismo concepto, tres nombres. |
| M-02 | MEDIA | Tests / unit boundary | `persistence/.../ProductViewJpaDaoTest.java:135-137` | `testTouchUpdatesLastViewedAtAndIncrementsViewCount` hace `findByUserAndProduct(...)` en Arrange para obtener el `ProductView` que pasa a `touch`. Viola `docs/testing.md`: un test no debe llamar otro método del mismo DAO en Arrange/Assert. |
| M-03 | MEDIA | Tests / multiple exercise | `persistence/.../ProductViewJpaDaoTest.java:322-323` | `testFindByUserExcludesAnonymousRows` tiene DOS llamadas a `findByUser` (user 2 y user 3) en la sección Exercise. `docs/testing.md` exige un único `Exercise`. |
| M-04 | MEDIA | Tests / cobertura | `services/.../EmailServiceImplTest.java` | 7 tests cubren 2 de 29 métodos `@Async` del `EmailService` (sólo `sendRentRequest` + `sendEmailVerification` + `sendPasswordResetLink`). 26 métodos restantes sin test pese a tener `try/catch` complejos. |
| M-05 | MEDIA | Tests / implementation testing | `services/.../ProductViewServiceImplTest.java:31-61` | 3 tests sobre `shouldRecord(...)` — helper package-private. Testea implementación, no comportamiento; debería cubrirse vía `recordView` (que ya está cubierto). |
| M-06 | BAJA | View / branding hardcoded | `webapp/.../views/error/403.jsp:16`, `413.jsp:16` | `<title><c:out value="${err403Title}"/> — Rent The Slopes</title>` — el em-dash y el sufijo brand quedan literales en JSP. 400/404/500 ya tienen el sufijo dentro de la clave i18n (`error.404.pageTitle=...Rent The Slopes`). Inconsistencia. |
| V-01 | BAJA | Service / UI smell | `services/.../ProductStatisticsServiceImpl.java:164-167,184` | Service emite strings de CSS (`"doughnut-slice--active"`, `"doughnut-slice--finished"`). El comentario explica que la vista los traduce via `<spring:message>`, pero la decisión de qué CSS class corresponde a cada estado vive en el service — leakage de presentación. |
| V-02 | BAJA | Service / dead field | `service-contracts/.../dto/DoughnutSlice.java:17,34` | Campo `label` del DTO se pasa siempre `null` desde `ProductStatisticsServiceImpl.addSlice` (línea 184). El getter `getLabel()` y el constructor lo exigen pero nunca se lee. |
| V-03 | BAJA | Tests / shouldRecord param order | `services/.../ProductViewServiceImplTest.java:31` | `testShouldRecordWhenViewerIsProviderReturnsFalse` invoca `shouldRecord(VIEWER_ID, VIEWER_ID)`. Funciona por casualidad (ambos `1L`), pero el nombre del test sugiere `(provider=X, viewer=X)` — confuso para mantenedores. |
| T-01 | BAJA | Security / SpEL fragile | `webapp/.../controller/ProductStatisticsController.java:25,27` | `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")` referencia `#id` pero `@PathVariable("id")` no lleva `@P("id")`. Funciona porque maven-compiler 3.13 incluye `-g:vars` por default, pero si alguien fuerza `-g:none` rompe silenciosamente. Patrón consistente en TODOS los controllers — flag general, no específico. Doc canónico (`docs/security.md`) lo pide. |
| T-02 | BAJA | Sec / hardcoded brand-stub | `webapp/.../tags/footer.tag:34`, `navbar.tag:48`, `auth-navbar.tag:18` | `<span class="navbar-title">RENT THE SLOPES</span>` hardcoded en 3 lugares. Por ser nombre de marca probablemente intencional; aun así, la cátedra exige todo texto visible via `<spring:message>` (`docs/views-and-jsp.md`). |
| B-01 | BAJA | Build / pom javadoc | `webapp/src/main/webapp/WEB-INF/web.xml:3` | Web-app schema `version="3.0"` con DTD apuntando a `java.sun.com/xml/ns/javaee/web-app_3_0.xsd`. Funciona, pero los namespaces oficiales (post-Oracle) deberían ser `xmlns.jcp.org/xml/ns/javaee`. Bajo. |
| C-01 | OBS | Service / boilerplate | `services/.../EmailServiceImpl.java:138-1390` | Cada uno de los 29 métodos `@Async` repite el mismo patrón `try { … } catch(RuntimeException e) { LOGGER.error(...); return false; }`. ≈1250 LOC en bloques quasi-idénticos. No es bug — es invitación a duplicación. |
| I-01 | OBS | Web infra | `webapp/src/main/webapp/WEB-INF/web.xml:109-122` | `<error-page>` sólo para 403/404/500. Si el container produce un 400/413 directo (sin pasar por GlobalExceptionHandler — caso multipart legacy), la vista pintada será la genérica del Tomcat. No bug en flujo actual, pero gap teórico. |

---

## Detalle por hallazgo

### S-01 · ALTA · PII en logs de `EmailServiceImpl`

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java`

**Líneas afectadas:**
- Línea 1383: `LOGGER.info("Email sent to={} subject={}", cleanTo, cleanSubject);`
- Línea 1387: `LOGGER.error("Failed to send mail to={} subject={}", cleanTo, cleanSubject, e);`
- Línea 1378: `LOGGER.error("Failed to build mail message to={} subject={}", cleanTo, cleanSubject, e);`

**Qué pasa:**
El subject de muchos mails se arma con datos personales del usuario:

- Línea 211 (rent-request): `send(cleanSellerEmail, t("email.rent-request.subject", locale, cleanDisplayName + " " + cleanRenterSurname), body)`
- `messages.properties:876`: `email.rent-request.subject=Nueva reserva - {0}` → `{0}` recibe `displayName + surname`.

Resultado: cada vez que se manda un rent-request, el log de INFO en línea 1383 imprime `Email sent to=seller@x subject=Nueva reserva - Ana Pérez`. Mismo problema en 1387/1378 cuando algo falla.

**Por qué es grave:**
`docs/logging.md` (§ "What NEVER to log (PII)"):

> The following must **never** appear in any log message, even partially:
> - User name, surname, address

Y `docs/correcciones-cohorte.md §5` lo lista en el checklist negativo:

> - [ ] No hay PII en logs (sin nombres, apellidos, direcciones, CBU, tokens, passwords).

**Fix:** No loguear `subject` cuando contiene datos personales. Alternativas:
- Loguear sólo `rentId={}`/`userId={}` (ya están como params en cada llamador).
- Si querés diferenciar tipo de mail, mover a una key fija (`subjectKey={}`) en lugar del subject resuelto.
- Cambiar `LOGGER.info("Email sent to={} subject={}", cleanTo, cleanSubject)` → `LOGGER.info("Email sent to={}", cleanTo)` (el callsite ya loguea `rentId`/`reportId` si falla).

---

### L-01 · ALTA · Jackson no declarado en poms (B-05 V4)

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java`

**Líneas:**
- 49: `import com.fasterxml.jackson.databind.ObjectMapper;`
- 161-163: `@Bean public ObjectMapper objectMapper() { return new ObjectMapper(); }`

**Qué pasa:**
`ObjectMapper` se importa y expone como bean, pero `jackson-databind` (ni `jackson-core`/`jackson-annotations`) no aparece en NINGÚN `pom.xml` del repo. Verificado con `find . -name 'pom.xml' -exec grep -l jackson {} \;` → sin resultados.

Hoy compila porque entra por transitivo (probablemente vía `spring-webmvc` → `spring-web` → `jackson-databind`). Si alguien sube spring-webmvc a una versión que cambie el árbol transitivo o aplique exclusiones, el bean rompe en runtime sin warning.

**Por qué importa:**
`docs/setup.md` (§ "Dependency Management"):

> Dependency versions, scopes, and types are centralized in the root `pom.xml` under `<dependencyManagement>`. Child modules declare dependencies with **only `<groupId>` and `<artifactId>`** — no `<version>`, `<scope>`, or `<type>`.

Implícito: la dependencia tiene que **existir** en `<dependencyManagement>` para ser declarada. Acá ni siquiera está la declaración.

`docs/anti-patterns.md`:

> **Versiones de dependencias en poms hijos** — Las versiones viven **solo** en el pom padre (`<dependencyManagement>`). Hijos declaran `<groupId>` + `<artifactId>` y nada más.

Lo opuesto también vale: no usar una dependencia transitiva sin declararla.

**Fix:** Agregar `jackson-databind` (y `jackson-core`/`jackson-annotations` si se usan tipos suyos directos) al `<dependencyManagement>` del pom padre, y declarar como dependencia directa de `webapp`.

**Referencia adicional:** V4 audit `2daEntrega/ESTADO.md` ya cataloga este como **B-05 abierto**.

---

### L-02 · MEDIA · `<link>` Bootstrap CSS corrupto en `head.jsp`

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp`

**Línea 38:**
```html
<link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet" ...>
```

Literal `...>` en el HTML. Esto compila como JSP (no falla) y el browser parsea el `...` como atributo desconocido y lo ignora. Pero:
- El `<script>` Bootstrap de línea 40 SÍ tiene `integrity="sha384-..."` y `crossorigin="anonymous"`.
- El `<link>` CSS no.

**Por qué importa:**
- Marcado de copy/paste roto: el dev quiso poner `integrity`/`crossorigin` y truncó accidentalmente.
- Sin SRI en el CSS, si el CDN se compromete, el atacante puede inyectar CSS arbitrario que rompa la UI o haga UI redressing.

**Fix:** Reemplazar `...>` por los atributos reales:
```html
<link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet"
      integrity="sha384-..." crossorigin="anonymous">
```

---

### A-01 · MEDIA · HTML mal balanceado en `modal.tag`

**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/modal.tag`

**Líneas 44-51:**
```jsp
<div class="modal-box__body">
    <p class="modal-box__subtitle">
        <c:out value="${modalSubtitle}"/>
        <c:url var="productUrl" value="/products/${productId}"/>
        <a href="${productUrl}" class="modal-box__product-link">
            <span class="modal-box__product-title"><c:out value="${productTitle}" /></span>
        </a>
    </div>   ← debería ser </p>
```

El `<p>` de línea 45 nunca se cierra; en línea 51 hay un `</div>` que cierra ese `<p>` por implicit-close en HTML5 (`</div>` antes de `</p>` cierra el `<p>` implícitamente) pero deja al `<div class="modal-box__body">` con desbalance respecto al texto del template.

**Por qué importa:**
- HTML inválido — distintos browsers reparan diferente.
- Marca "div soup" que confunde mantenimiento.
- Ya tenemos el patrón de `<paw:p>` para `<p>` (`docs/views-and-jsp.md`).

**Fix:** Cerrar `</p>` correctamente; o reemplazar el `<p>` por `<div>` si el contenido (link) lo justifica.

---

### A-02 · MEDIA · EL `+=` no estándar en tags `h1/h2/h3/h4/p`

**Archivos:**
- `webapp/src/main/webapp/WEB-INF/tags/h1.tag:12,13`
- `webapp/src/main/webapp/WEB-INF/tags/h2.tag:10`
- `webapp/src/main/webapp/WEB-INF/tags/h3.tag:12`
- `webapp/src/main/webapp/WEB-INF/tags/h4.tag:10`
- `webapp/src/main/webapp/WEB-INF/tags/p.tag:13`

Ejemplo `h1.tag:12-13`:
```jsp
<c:set var="variantClass" value="${not empty v ? 'text-h1--' += v : ''}" />
<c:set var="colorClass"   value="${not empty c ? 'text-color-' += c : ''}" />
```

**Qué pasa:**
EL/JSTL 1.2 no define el operador `+=`. Sólo `+` (numérico), `+=` no existe.
- Si el contenedor (Jetty / EL impl Apache) hace coerción permisiva, `'text-h1--' + v` puede:
  - tirar `NumberFormatException` cuando intenta convertir `'text-h1--'` a número, o
  - silenciosamente devolver `null` / string vacío, dejando la clase CSS sin construir.

Hoy "funciona" porque NINGÚN llamador pasa `variant`/`color` no vacío en JSPs usadas (verificable revisando los callsites — `paw:h1 text="..." cssClass="..."` no setea `variant`/`color`). El día que alguien lo use, rompe.

**Por qué importa:**
- `docs/anti-patterns.md` no lo lista pero la cátedra penaliza "EL inválido".
- `0_Plans/ui-ux/fix-ui-improvements.md` ya documenta este finding como **abierto**.

**Fix:** Concatenar strings con `.concat(...)` o `${'text-h1--'.concat(v)}`, o construir el string en Java:
```jsp
<c:set var="variantClass" value="${not empty v ? 'text-h1--'.concat(v) : ''}" />
```
o EL puro: dado que `+` no concatena strings en EL, la opción canónica es interpolación dentro del atributo `value`:
```jsp
<c:set var="variantClass" value="text-h1--${v}" />
```

---

### M-01 · MEDIA · Inconsistencia en claves i18n de error views

**Archivos:**
- `webapp/src/main/webapp/WEB-INF/views/error/400.jsp:8-11` — usa `error.400.pageTitle/.heading/.description/.goHome`.
- `webapp/src/main/webapp/WEB-INF/views/error/404.jsp:8-11` — idem `error.404.*`.
- `webapp/src/main/webapp/WEB-INF/views/error/500.jsp:8-11` — idem `error.500.*`.
- `webapp/src/main/webapp/WEB-INF/views/error/403.jsp:9-11` — usa `error.403.title/.desc/error.back`.
- `webapp/src/main/webapp/WEB-INF/views/error/413.jsp:9-11` — usa `error.413.title/.desc/error.back`.

**Qué pasa:**
Misma información (título, descripción, texto de botón) modelada con 2 nomenclaturas distintas. `messages.properties` arrastra ambos esquemas (lines 984-1005).

**Por qué importa:**
Bug-prone para futuros mantenedores; si alguien copia la estructura de 404 para escribir un 410, le pega al esquema "moderno" y el archivo viejo (403/413) queda inconsistente. La cátedra ha marcado estos casos como "inconsistencia de naming".

**Fix:** Migrar 403 y 413 al esquema 4xx-uniforme:
```properties
error.403.pageTitle=Acceso restringido — Rent The Slopes
error.403.heading=Acceso restringido
error.403.description=No tenés acceso a esta página o no existe.
error.403.goHome=Volver al inicio
```
y eliminar `error.403.title`/`error.403.desc`/`error.back` (o dejar `error.back` como key compartida si querés explícitamente reusarla en otra vista).

---

### M-02 · MEDIA · Test de persistencia llama otro método del DAO en Arrange

**Archivo:** `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductViewJpaDaoTest.java`

**Líneas 132-149:**
```java
@Test
public void testTouchUpdatesLastViewedAtAndIncrementsViewCount() {
    // 1. Arrange
    final ProductView view = productViewDao
            .findByUserAndProduct(USER_WITH_THREE_VIEWS, EXISTING_VIEW_PRODUCT_ID)
            .orElseThrow();
    ...

    // 2. Exercise
    productViewDao.touch(view, now);
    ...
}
```

**Por qué importa:**
`docs/testing.md` (§ "Unit Boundaries"):

> A persistence test must call only the DAO method being tested in the `Exercise` section.
> Do **not** use another method of the same DAO in `Arrange` or `Assert`.

Y `docs/anti-patterns.md`:

> **Tests con preconditions insertadas vía `JdbcTemplate.update(...)` cuando hay `populator.sql`** — Si hay un `populator.sql`, los tests de **lectura** no insertan. Los tests de escritura crean preconditions con `JdbcTemplate` directo (no a través del DAO under test).

**Fix:** Cargar la `ProductView` vía `em.find(ProductView.class, EXISTING_VIEW_ID)` directo (necesitaría inyectar `EntityManager` o un helper), o usar `jdbcTemplate.queryForObject(...)` para reconstruir el objeto, o aplicar el `touch(...)` por ID si la signature lo permitiera.

---

### M-03 · MEDIA · Test con dos `Exercise` en una misma `@Test`

**Archivo:** `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductViewJpaDaoTest.java:317-328`

```java
@Test
public void testFindByUserExcludesAnonymousRows() {
    // 1. Arrange — populator has one row with user_id IS NULL ...

    // 2. Exercise
    final Page<ProductView> resultUser2 = productViewDao.findByUser(USER_WITH_THREE_VIEWS, 1, 100);
    final Page<ProductView> resultUser3 = productViewDao.findByUser(USER_WITH_TWO_VIEWS, 1, 100);

    // 3. Assert
    Assertions.assertTrue(resultUser2.getContent().stream().noneMatch(v -> v.getUserId() == null));
    Assertions.assertTrue(resultUser3.getContent().stream().noneMatch(v -> v.getUserId() == null));
}
```

**Por qué importa:**
`docs/anti-patterns.md`:

> Tests con múltiples llamadas a la clase under test en un único `@Test` (más de un Exercise step).

**Fix:** Partir en `testFindByUserForUserWithThreeViewsExcludesAnonymousRows` + `testFindByUserForUserWithTwoViewsExcludesAnonymousRows`. Alternativa: convertir el conjunto en `@ParameterizedTest` con dos casos.

---

### M-04 · MEDIA · `EmailServiceImplTest` cubre 3 de 29 métodos `@Async`

**Archivo:** `services/src/test/java/ar/edu/itba/paw/services/EmailServiceImplTest.java`

Las 7 pruebas cubren:
- `sendRentRequest`: 4 (blank renter name; bad format; bad calendar date; happy path) → ~95% del método.
- `sendEmailVerification`: 1 (blank URL).
- `sendPasswordResetLink`: 1 (null locale fallback).

29 métodos públicos en `EmailService.java` (líneas 24-113). 26 sin cobertura, incluyendo todos los métodos de moderación, location, return-initiated/confirmed, bulk-reports.

**Por qué importa:**
`docs/testing.md` (§ "Required test coverage"):

> All flows that touch the database must have tests — happy paths AND unhappy paths.
> For each service method that mutates state: One test for the happy path. One test per business rule that can reject the input (validation failure, wrong state, ownership violation, etc.).

`EmailService` no toca DB pero ejecuta lógica de validación (`requireText`, `validateDateFormat`, `findUserById` que tira `ResourceNotFoundException`) y construcción de body — cae bajo la regla de "test methods with business logic".

**Fix:** Agregar al menos un test happy/unhappy por cada método público o por cada categoría de método (reports/moderation/locations). Mínimo viable: 1 test `WhenInvalidInputReturnsFalse` + 1 `WhenValidPayloadReturnsTrue` por método.

---

### M-05 · MEDIA · Testing helper privado en `ProductViewServiceImplTest`

**Archivo:** `services/src/test/java/ar/edu/itba/paw/services/ProductViewServiceImplTest.java:31-61`

3 tests (`testShouldRecordWhenViewerIsProviderReturnsFalse`, `testShouldRecordWhenViewerIsNotProviderReturnsTrue`, `testShouldRecordWhenViewerIsNullReturnsTrue`) ejercitan `productViewService.shouldRecord(...)`, helper marcado `/* package */` en `ProductViewServiceImpl.java:86`:
```java
/**
 * Decides whether a view should be recorded. Visible for testing.
 ...
 */
/* package */ boolean shouldRecord(final Long providerId, final Long viewerUserId) { ... }
```

**Por qué importa:**
`docs/testing.md` (§ "Why no `Mockito.verify` / `Mockito.spy`"):

> `verify(dao).create(args)` and `spy(...)` validate that a specific *method* was called with specific arguments. That is testing the **implementation**, not the **observable behavior**.

Mismo principio aplica a testear helpers privados: el helper es implementación interna, no contrato. Si mañana el helper desaparece (inlining/refactor), los tests quedan obsoletos aunque `recordView` siga funcionando.

Notar además que los tests sobre `recordView` (líneas 64-134) **ya cubren** todos los caminos (`product null`, `viewer null`, `viewer == provider`, `viewer != provider new/existing`, DAO failure). Los tests sobre `shouldRecord` son redundantes.

**Fix:** Eliminar los 3 tests sobre `shouldRecord`. La cobertura ya está en `recordView`.

---

### M-06 · BAJA · Brand sufijo hardcoded en `<title>` de 403/413

**Archivos:**
- `webapp/src/main/webapp/WEB-INF/views/error/403.jsp:16` — `<title><c:out value="${err403Title}"/> — Rent The Slopes</title>`
- `webapp/src/main/webapp/WEB-INF/views/error/413.jsp:16` — `<title><c:out value="${err413Title}"/> — Rent The Slopes</title>`

Mientras 400/404/500 incluyen el sufijo dentro de la key i18n (`error.404.pageTitle=Página no encontrada — Rent The Slopes`), 403/413 lo hardcodean en JSP. Consistencia rota.

**Fix:** Mover el brand sufijo a la key i18n (igual que 400/404/500) y dejar el JSP con un solo `<c:out value="${err403Title}"/>`.

---

### V-01 · BAJA · CSS class strings en el service (smell, no bug)

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java`

**Líneas 164-167, 184:**
```java
cumulativeDash = addSlice(slices, pending,  total, circumference, cumulativeDash, "doughnut-slice--active");
cumulativeDash = addSlice(slices, approved, total, circumference, cumulativeDash, "doughnut-slice--finished");
cumulativeDash = addSlice(slices, expired,  total, circumference, cumulativeDash, "doughnut-slice--expired");
                 addSlice(slices, rejected, total, circumference, cumulativeDash, "doughnut-slice--rejected");
```

**Por qué importa:**
`docs/domain-and-layering.md` (§ Services):

> Services must NOT [...] decide which price applies; resolve conflicts; apply fallback rules; infer business decisions from raw data. All such logic must be resolved in the service layer.

Lo opuesto también vale: el service no debería decidir el aspecto presentacional (CSS class). El comentario en código (line 181-184) reconoce el smell pero lo justifica diciendo que el label se ignora; aun así, el `cssClass` pasa al DTO y la decisión de qué clase representa "active" vive en este service.

**Fix (opcional):** Mover el mapping `{status → cssClass}` a un componente de webapp (interceptor, view helper o constant en una `Doughnut*View`), o a un enum en `models` (ej. `RentDashboardCategory.getCssClass()`).

---

### V-02 · BAJA · Campo `label` muerto en `DoughnutSlice`

**Archivo:** `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/DoughnutSlice.java`

- Línea 17: `private final String label;`
- Línea 22: el javadoc dice `// e.g. "PAYMENT_ACCEPTED"`
- Línea 34: `public String getLabel() { return label; }`

Caller único (`ProductStatisticsServiceImpl.addSlice`, line 184): `new DoughnutSlice(null, count, percent, dashLength, dashOffset, cssClass)` — siempre `null`.

Y la JSP (`statistics/product.jsp`, si lo lee) usa `<spring:message>` keyed por `cssClass` en lugar de `label` (lo confirma el comentario en `ProductStatisticsServiceImpl.java:181-184`).

**Fix:** Eliminar el campo `label`, el getter `getLabel()` y simplificar el constructor a 5 args.

---

### V-03 · BAJA · Test confunde semántica de parámetros

**Archivo:** `services/src/test/java/ar/edu/itba/paw/services/ProductViewServiceImplTest.java:31-38`

```java
@Test
public void testShouldRecordWhenViewerIsProviderReturnsFalse() {
    // 2. Exercise
    final boolean result = productViewService.shouldRecord(VIEWER_ID, VIEWER_ID);
    ...
}
```

Signature `shouldRecord(providerId, viewerUserId)` (verified en `ProductViewServiceImpl.java:86`). El test pasa `(VIEWER_ID=1L, VIEWER_ID=1L)` — funciona porque cualquier valor igual triggea el branch self-view, pero el nombre del test sugiere "viewer is provider" — más claro sería `(PROVIDER_ID, PROVIDER_ID)`.

**Fix (cosmetic):** Renombrar la primera constante a `SELF_USER_ID` o pasar `PROVIDER_ID, PROVIDER_ID`.

Nota: si M-05 se aplica (eliminar los tests de `shouldRecord`), este finding desaparece.

---

### T-01 · BAJA · SpEL `#id` sin `@P("id")` (patrón general)

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductStatisticsController.java`

```java
@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")
@RequestMapping(value = "/products/{id}/stats", method = RequestMethod.GET)
public ModelAndView productStats(@PathVariable("id") final Long id) { ... }
```

**Por qué importa:**
`docs/security.md` § "Ownership — declarative at the web boundary":

> Controller — declarative; the path variable is annotated with @P so the SpEL #id
> resolves regardless of the compiler's -parameters flag (Spring Security 5.8).

`grep -rn '@P('` sobre todo el módulo `webapp/.../controller/` no devuelve nada — NINGÚN controller usa `@P("id")`. Es patrón project-wide. Spring Security funciona con el debug-info bytecode que maven-compiler-plugin 3.13 incluye por default; si se cambia a `-g:none` o se forzara compilación optimizada, todos los `@PreAuthorize("...#id")` fallarían silenciosamente (bypass de ownership).

**Fix:** Agregar `@P("id")` antes del `@PathVariable("id")`:
```java
public ModelAndView productStats(@P("id") @PathVariable("id") final Long id) { ... }
```
Aplica al stack completo de controllers (no solo este). Marcar como "cross-cutting refactor".

---

### T-02 · BAJA · Brand "RENT THE SLOPES" hardcoded en 3 tags

**Archivos:**
- `webapp/src/main/webapp/WEB-INF/tags/navbar.tag:48` — `<span class="navbar-title">RENT THE SLOPES</span>`
- `webapp/src/main/webapp/WEB-INF/tags/auth-navbar.tag:18` — idem.
- `webapp/src/main/webapp/WEB-INF/tags/footer.tag:34` — `<span class="footer-brand-title mb-0">RENT THE SLOPES</span>`

**Por qué importa:**
`docs/views-and-jsp.md` (Reglas absolutas):

> 4. **NUNCA** hardcodear textos visibles al usuario — siempre `<spring:message>`.

El nombre de marca es discutible: la cátedra de algunos grupos acepta el nombre del producto literal (TP1 grupo 14 nominal). Pero el patrón consistente sería tener una key `brand.name` por si mañana cambia.

**Fix (opcional):** `<spring:message code="brand.name" var="brandName"/>` y `<c:out value="${brandName}"/>`.

---

### B-01 · BAJA · Web-app schema namespace pre-jcp

**Archivo:** `webapp/src/main/webapp/WEB-INF/web.xml:1-7`

```xml
<web-app
    version="3.0" id="PAW"
    xmlns="http://java.sun.com/xml/ns/javaee"
    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
    xsi:schemaLocation="http://java.sun.com/xml/ns/javaee
    http://java.sun.com/xml/ns/javaee/web-app_3_0.xsd">
```

**Qué:**
- Schema 3.0 con namespace `java.sun.com` (Oracle pre-JCP). El namespace canónico post-2013 es `http://xmlns.jcp.org/xml/ns/javaee` (3.1+) o `https://jakarta.ee/xml/ns/jakartaee` (5+).

**Por qué importa:**
Funciona en cualquier container Servlet 3+, pero el namespace `java.sun.com` está deprecated. Algunos containers modernos warn.

**Fix:** Migrar a:
```xml
<web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://xmlns.jcp.org/xml/ns/javaee
                             http://xmlns.jcp.org/xml/ns/javaee/web-app_3_1.xsd"
         version="3.1">
```
(Servlet 3.1 ya que `<session-config><tracking-mode>` es de 3.0+, aunque sigue siendo válido en 3.0).

---

### C-01 · OBS · 29 métodos `@Async` con el mismo boilerplate

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java`

Patrón repetido (líneas 138-1336) en cada método público:
```java
@Async
@Override
public Boolean sendXxx(...) {
    final Long someId = payload.getXxx();
    try {
        // 1. parse fields
        // 2. validate (requireText, validateDateFormat)
        // 3. resolve locale
        // 4. build body (template.replace(...))
        // 5. return send(to, subject, body)
    } catch (final RuntimeException e) {
        LOGGER.error("Failed to send xxx-yyy email recipient={} xxxId={}", ..., e);
        return false;
    }
}
```

29 métodos × ~30-40 LOC cada uno = ~1100 LOC duplicado. La fórmula:
1. parse de payload
2. clean fields
3. build template body
4. send

es candidata a un `EmailDispatcher`/`MailJob` helper que reciba un (template, locale, vars) y centralice el try/catch + log.

**Por qué importa:**
- No es un bug.
- Dificulta mantener (cambiar el shape de un log requiere editar 29 lugares).
- Aumenta superficie de bug por cada nuevo template (ya hubo regresiones en este pattern — V4 menciona 8 catches mal cerrados antes del fix).

**Fix (opcional, no urgente):** Extraer un helper `private Boolean dispatch(String templateKey, Locale locale, Map<String,Object> vars, String to, String subjectKey)` y reducir cada método a 5-10 LOC.

---

### I-01 · OBS · `<error-page>` web.xml sólo 403/404/500

**Archivo:** `webapp/src/main/webapp/WEB-INF/web.xml:109-122`

```xml
<error-page><error-code>403</error-code><location>/error/403</location></error-page>
<error-page><error-code>404</error-code><location>/error/404</location></error-page>
<error-page><error-code>500</error-code><location>/error/500</location></error-page>
```

400 y 413 no están listados. El path se cubre desde `GlobalExceptionHandler` para excepciones de la app, pero si el container produce un 400 (URL malformed) o 413 (request > 50MB rechazado antes de Spring), la respuesta es la página default del Tomcat.

**Por qué importa:**
- Inconsistente con los JSPs que SÍ existen (`error/400.jsp`, `error/413.jsp`).
- Marcado en TP1 referencia grupo 5 ("`pag=-1` produced a 500 — no clamp"). Para 400/413 a nivel container, mismo problema.

**Fix:**
```xml
<error-page><error-code>400</error-code><location>/error/400</location></error-page>
<error-page><error-code>413</error-code><location>/error/413</location></error-page>
```

---

## Lo que está bien (no fix needed — para no perderlo)

Para evitar regresiones, dejo registrado lo que vi correcto y que cumple con `docs/`:

1. **`ErrorController` (A-02 V4 cerrado, verificado vivo)**: usa `@GetMapping` en lugar de `@RequestMapping` sin `method=`. ✅
2. **`GlobalExceptionHandler`**: maneja 16 excepciones distintas, todas con `@ResponseStatus` apropiado y vista mapeada. Sin try/catch en controllers. ✅
3. **EmailServiceImpl `@Async` + try/catch**: TODOS los 29 métodos cierran el `try { ... } catch (RuntimeException e) { LOGGER.error(...); return false; }` correctamente. A-05 V4 (catches mal cerrados) confirmado cerrado. ✅
4. **EmailServiceImpl locale**: usa `LocaleUtils.orDefault(payload.getProviderLocale())` o `payload.getRenterLocale()` — NUNCA `LocaleContextHolder.getLocale()`. ✅
5. **EmailServiceImpl credenciales**: `baseUrl`, `mailFrom` via `@Value("${...}")` — no hardcoded. ✅
6. **`@Transactional(readOnly=true)`**: aplicado en `ProductStatisticsServiceImpl.getStatistics` y los 4 reads de `ProductViewServiceImpl`. ✅
7. **`recordView` retorna `Boolean`** (decisión del plan `plan_08-recordview-layering-and-boolean.md`) — verificado en line 37. ✅
8. **`recordView` skip self-view**: verificado en line 42 + UNIQUE constraint en schema. ✅
9. **Error views todos con `lang="${pageContext.response.locale}"`** — V-1 V4 confirmado cerrado. ✅
10. **`<spring:message>` en todos los textos visibles de error views, navbar, footer, modal, feedback-modal, confirm-modal**. ✅
11. **`<c:url>` en TODOS los hrefs y srcs (assets, css, navegación)**. ✅
12. **`<sec:authorize access="hasRole('ADMIN')">`** en navbar para sección admin (line 183). ✅
13. **`<c:out>`** en TODA salida de user-data (`loggedUser.name`, `loggedUser.email`, productTitle, etc.). ✅
14. **`LocaleUtils`** declarado `final` con constructor `private` — utility class no instanciable. ✅
15. **`ProductStatisticsService`** SIN `@PreAuthorize` (ownership en controller). ✅
16. **Cero `Mockito.verify`/`spy`/`assertDoesNotThrow`** en los 3 tests del slice. ✅
17. **`web.xml` `<session-config><tracking-mode>COOKIE</tracking-mode>`** — bloquea url-rewriting jsessionid leak. ✅
18. **`MultipartFilter` antes de `springSecurityFilterChain`** en web.xml — comentario explica por qué. ✅
19. **`messageSource.setFallbackToSystemLocale(false)`** — hereda del default `messages.properties` (es), no del locale del server. ✅
20. **PII fuera de los logs (excepto S-01)**: el resto de `LOGGER.error` sólo loguea `email`, `userId`, `rentId`, `productId`, `rentStatus` — todo OK per `docs/logging.md`. ✅

---

## Resumen ejecutivo

- **Crítico:** 0
- **Alta:** 2 (S-01 PII en logs, L-01 Jackson no declarado)
- **Media:** 8 (L-02 SRI Bootstrap CSS, A-01 HTML modal mal balanceado, A-02 EL `+=`, M-01 i18n inconsistente, M-02 test no unitario, M-03 dos exercises, M-04 EmailService coverage 3/29, M-05 testing helper privado)
- **Baja:** 5 (M-06 brand sufijo hardcoded, V-01 CSS class en service, V-02 dead field, V-03 confusing param order, T-01 SpEL/@P, T-02 brand hardcoded, B-01 web.xml namespace)
- **Observación:** 2 (C-01 boilerplate Async, I-01 container error-page)

**Top 3 a atacar primero:**
1. **S-01** — eliminar `subject` del log line de `send(...)` y `Failed to send mail` (sin esto, cada email exitoso filtra nombre+apellido). Fix: 2 líneas.
2. **L-01** — agregar `jackson-databind` (+ `jackson-core`/`jackson-annotations`) al `<dependencyManagement>` del pom padre y declarar dependencia directa en `webapp`. Fix: 4 líneas en 2 archivos.
3. **A-02** — corregir EL `+=` en h1.tag/h2.tag/h3.tag/h4.tag/p.tag. Fix: 5 líneas en 5 archivos. Ya documentado como abierto.

**Reincidentes (V4 → V5):**
- L-01 = B-05 V4 (Jackson) — abierto.
- A-02 = V-1.2 V4 (EL `+=` en h.tag) — abierto.

Ninguna reincidencia TP1 → TP2 confirmada en este slice.
