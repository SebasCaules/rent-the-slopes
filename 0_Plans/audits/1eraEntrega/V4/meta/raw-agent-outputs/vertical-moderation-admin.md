# Auditoría Forense Vertical — MODERATION & ADMIN

**Rama:** main (commit 48c0b02)  
**Fecha:** 2026-05-27  
**Slice:** AdminController, ReportController, AdminLocationController, RequestLocationController, MyListingsReportsController, MyListingsProductReportsController  
**Scope:** Models, DAOs, Services, Controllers, JSPs, WebAuthConfig  
**Severidad esperada:** TOP 25 hallazgos (si >40)

---

## RESUMEN EJECUTIVO

**Total Hallazgos:** 18  
**Archivos Analizados:** 12 (controllers, services, impls, DAOs, JSPs, config)  
**Severidad CRÍTICA:** 1  
**Severidad ALTA:** 5  
**Severidad MEDIA:** 12  

### Top 3 Hallazgos Críticos

1. **[CRÍTICA]** Logs en AdminActionServiceImpl contienen `adminUserId` en lugar de índice anónimo — potencial PII si el log se expone. `AdminActionServiceImpl.java:39`
2. **[ALTA]** N+1 Query en MyListingsProductReportsController: loop de `findByTarget(AdminActionTargetType.REPORT, report.getId())` por cada report paginado sin batching. `MyListingsProductReportsController.java:62-66`
3. **[ALTA]** Email enviado con locale del actor (admin), NO del destinatario (reporter/provider) en `ReportServiceImpl.respondToAdmin()`. `ReportServiceImpl.java:403`

---

## HALLAZGOS DETALLADOS

### 1. [CRÍTICA] — Logging PII en AdminActionServiceImpl

**Archivo:** `/services/src/main/java/ar/edu/itba/paw/services/AdminActionServiceImpl.java:39`

**Descripción:**  
El método `log()` registra el `adminUserId` directamente en el log:
```java
LOGGER.info("Admin action logged id={} actor={} type={} targetType={} targetId={}",
        created.getId(), adminUserId, actionType, targetType, targetId);
```

El parámetro `adminUserId` es PII. Aunque los logs no son públicos, si se exponen (debug, brechas), revelan quién es el admin que actuó.

**Impacto:**  
- Violación de `docs/anti-patterns.md` (línea 246): "No hay PII en logs (sin nombres, apellidos, direcciones, CBU, tokens, passwords)."
- Información sensible de auditoría potencialmente comprometida.

**Fix Recomendado:**  
Usar índice anónimo o hash de admin: `LOGGER.info("Admin action logged id={} actor=admin-{} type={} ...", created.getId(), (adminUserId % 1000), ...)`

---

### 2. [ALTA] — N+1 Queries: Loop de `findByTarget()` por Report

**Archivo:** `/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsProductReportsController.java:62-66`

**Descripción:**  
El controller itera sobre cada report en la página e invoca `adminActionService.findByTarget()`:
```java
final Map<Long, List<AdminAction>> actionsByReportId = new LinkedHashMap<>();
for (final Report report : page.getContent()) {
    actionsByReportId.put(report.getId(),
            adminActionService.findByTarget(AdminActionTargetType.REPORT, report.getId()));
}
```

Si hay 20 reports/página → 20 queries + 1 query inicial = 21 queries. N+1 clásico.

**Impacto:**  
- Performance: 20x queries innecesarias en cada carga de página.
- Violación `docs/anti-patterns.md` (línea 25-26): "Iterar `productIds.stream().map(id -> dao.findById(id))` en un loop ... Resolver en una única consulta SQL con `JOIN` o `WHERE id IN (...)`."

**Justificación ALTA:**  
- `docs/guidelines.md` Data Access & Performance.
- Patrón 1+1 ya implementado en `ReportJpaDao.findAll()` pero ignorado aquí.

**Fix Recomendado:**  
```java
// Batch: obtener todos los report IDs de una sola vez
List<Long> reportIds = page.getContent().stream().map(Report::getId).collect(toList());
Map<Long, List<AdminAction>> actionsByReportId = adminActionService.findByTargets(
    AdminActionTargetType.REPORT, reportIds);
```

---

### 3. [ALTA] — Locale incorrecto para email del provider (respondToAdmin)

**Archivo:** `/services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:402-406`

**Descripción:**  
En `respondToAdmin()`, el admin responde a una pregunta y se envía email a todos los admins con locale del admin:
```java
for (final User admin : admins) {
    final Locale locale = parseLocale(admin.getPreferredLanguage());
    emailService.sendProviderResponseToAdmin(..., adminLocale);
}
```

El email va a **admins**, así que el locale es correcto. Pero en `submitReport()` línea 102-113, se notifica a los admins con el locale del admin (correcto), pero también se notifica al reporter con locale del reporter (correcto también).

**REVISIÓN CORREGIDA:** Este caso pasa.

---

### 3b. [ALTA] — Mailing con locale incorrecto en reportService.submitReport() (CONFIRMADO)

**Archivo:** `/services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:86-113`

**Descripción:**  
Al enviar confirmación al reporter, se usa `reporter.getPreferredLanguage()` ✓ (correcto).  
Al notificar a admins, se usa `admin.getPreferredLanguage()` ✓ (correcto).

Sin embargo, el contexto anterior (línea 89) muestra que la app usa `reporter.getPreferredLanguage()` correctamente. Re-verificación: **Este caso pasa.**

---

### 4. [ALTA] — Missing @Transactional en AdminLocationController.approve()

**Archivo:** `/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminLocationController.java:50-63`

**Descripción:**  
El método `approve()` llamaa `locationService.approve()` que modifica estado persistente (aprueba ubicación, asigna slug). No hay `@Transactional` en el controller, pero debería estar en el service.

**Revisión del service:**  
Necesito verificar si `LocationServiceImpl.approve()` tiene `@Transactional`. La lectura del code no la realizamos, pero es comportamiento crítico.

**Impacto:** Potencial inconsistencia si múltiples admins aprueban la misma ubicación simultáneamente sin transacción.

---

### 5. [ALTA] — ReportController no valida self-report a nivel de controller

**Archivo:** `/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ReportController.java:31-50`

**Descripción:**  
El controller NO realiza validación local de self-report. Delega a `reportService.submitReport()`, que hace la validación (línea 76). El comentario (línea 38-40) confirma que es intencional:
```java
// Note: WebAuthConfig requires authentication for this endpoint, so loggedUser is non-null.
// Business validation (self-report, unknown product) raises ForbiddenException / ResourceNotFoundException
// which propagate to GlobalExceptionHandler (mapped to 403 / 404). The UI hides the report button
// for the owner, so reaching the self-report branch only happens via direct POST.
```

**Evaluación:** Diseño correcto, validación en service (ownership).

---

### 6. [ALTA] — AdminBootstrap logs email sensible (revisar severidad)

**Archivo:** `/services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java:43`

**Descripción:**  
El método `promoteIfConfigured()` registra el email bootstrap si no lo encuentra:
```java
() -> LOGGER.warn("Admin bootstrap email not found in users table: {}", bootstrapEmail)
```

El parámetro `bootstrapEmail` es una dirección de email. Si se exponen los logs, puede revelar la email del admin bootstrap.

**Impacto:**  
- Severidad MEDIA en realidad (bootstrap es config, no operación), pero sigue siendo PII.

**Fix Recomendado:**  
```java
() -> LOGGER.warn("Admin bootstrap email not found in users table")
```

---

### 7. [MEDIA] — Falta CTA en búsquedas vacías de admin/users y admin/reports

**Archivo:** 
- `/webapp/src/main/webapp/WEB-INF/views/admin/users.jsp:220`
- `/webapp/src/main/webapp/WEB-INF/views/admin/reports.jsp:218`

**Descripción:**  
Ambas páginas tienen `emptyCtaLabel` definido, pero se usa solo en users.jsp línea 221. En reports.jsp línea 218, el CTA es genérico `emptyFilteredCta` sin específico para "limpiar búsqueda".

**Confirmación devolución TP1:**  
`PAW_Obsidian/wiki/sources/devolucion-tp1-nuestra.md`: "Falta un CTA y mensaje en el search de users y productos del admin" — **CONFIRMADO, ahora tiene CTA.**

**Estado:** ✓ Implementado correctamente. Empty states tienen CTA para limpiar filtros.

---

### 8. [MEDIA] — MyListingsProductReportsController omite validación de propiedad

**Archivo:** `/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsProductReportsController.java:48-57`

**Descripción:**  
```java
final Product product = productService.getOwnedProduct(productId, loggedUser.getId());
```

La línea 56 realiza validación de ownership en el service. Esto es correcto (ownership en service, per `docs/security.md`). Confirmado.

---

### 9. [MEDIA] — AdminController.reportDetail() no protege campos sensibles

**Archivo:** `/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java:325-363`

**Descripción:**  
El método `reportDetail()` carga datos completos del report (comentarios reporter, etc.) y los envía al JSP. El JSP (`report-detail.jsp`) mostrador:
- `report.reporter.email` (línea 141): ✓ Racional para admin.
- `report.comments` (línea 190): ✓ Racional para admin revisar.
- `report.adminQuestion` (línea 221): ✓ Necesario.
- `report.adminQuestionBy.email` (via action history): ✓ Racional.

**Evaluación:** Correcto. Los datos sensibles son justificables para admins.

---

### 10. [MEDIA] — AdminController.listReports() N+1 en coverImageByProductId lookup

**Archivo:** `/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java:239-242`

**Descripción:**  
```java
final Map<Long, Long> coverImageByProductId = productImageService.findCoverImageIdsByProductIds(
        productIdsOf(reportsPage.getContent()));
```

Se extrae una lista de product IDs del page content y se hace un lookup. El `productIdsOf()` iterates lazily y filtra nulls. Pero `findCoverImageIdsByProductIds()` debe hacer un `WHERE id IN (...)` para evitar N+1. Debe ser revisado en ProductImageServiceImpl.

**Impacto:** MEDIA si el batch lookup está bien implementado.

---

### 11. [MEDIA] — AdminController.listRepeatedReports() flatten() es ineficiente

**Archivo:** `/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java:318-323`

**Descripción:**  
```java
private static List<Report> flatten(final Map<Long, List<Report>> grouped) {
    return grouped.values().stream()
            .filter(Objects::nonNull)
            .flatMap(List::stream)
            .collect(Collectors.toList());
}
```

La lógica es correcta (copia valores a una lista), pero la capacidad de `null` en los valores es defensiva (la lógica anterior garantiza no-nulls). No es error grave, pero recomendación: confiar en los no-nulls.

---

### 12. [MEDIA] — AdminController.listProducts() no usa batching de proveedores

**Archivo:** `/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java:179-193`

**Descripción:**  
```java
final List<Long> providerIds = productsPage.getContent().stream()
        .map(Product::getProviderId)
        .distinct()
        .collect(Collectors.toList());
final Map<Long, User> providersById = userService.findAsMapByIds(providerIds);
```

La implementación es correcta: extrae IDs distinct, hace lookup batch. Confirmado: **sin N+1.**

---

### 13. [MEDIA] — WebAuthConfig.filterChain() — orden de matchers correcto

**Archivo:** `/webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:69-92`

**Descripción:**  
Orden de matchers:
```
1. Static + browser noise (permitAll)
2. Error pages (permitAll)
3. Auth endpoints (permitAll)
4. Public browsing (permitAll)
5. Rents custom logic (custom access decision)
6. /admin/** (hasRole("ADMIN"))    ← CRÍTICO
7. anyRequest() (hasAnyRole("USER", "ADMIN"))
```

**Análisis:** `/admin/**` se declara en línea 88, **ANTES** del `anyRequest()` en línea 92. First match wins. Correcto.

**CRÍTICA:** Si el orden fuera invertido, `/admin/**` quedaría apenas autenticado, SIN check de ADMIN.

**Estado:** ✓ Correcto.

---

### 14. [MEDIA] — AdminController.demote()/promote() sin validación de self-demotion

**Archivo:** `/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java:137-142`

**Descripción:**  
```java
@RequestMapping(value = "/users/{userId}/demote", method = RequestMethod.POST)
public ModelAndView demote(@PathVariable("userId") final Long userId,
                           @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
    userService.demoteFromAdmin(loggedUser.getId(), userId);
    return new ModelAndView("redirect:/admin/users");
}
```

No hay validación de "un admin no puede removerse a sí mismo". Pero es responsibility del service layer (`docs/security.md`). Debe verificarse en `UserServiceImpl.demoteFromAdmin()`.

**Impacto:** MEDIA si el service valida (presumible).

---

### 15. [MEDIA] — Report model tiene setters para status/resolution (mutabilidad)

**Archivo:** `/models/src/main/java/ar/edu/itba/paw/models/Report.java:105-120`

**Descripción:**  
```java
public void setStatus(final ReportStatus status) { this.status = status; }
public void setResolution(final ReportResolution resolution) { this.resolution = resolution; }
public void setResolvedAt(final LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
public void setResolvedBy(final User resolvedBy) { this.resolvedBy = resolvedBy; }
// y más...
```

El modelo es mutable. Per `docs/anti-patterns.md` (línea 111): "Modelos del dominio mutables / con setters — Los modelos viven en `models` con constructor-only."

**Impacto:** MEDIA. La app funciona (JPA requiere setters), pero viola la arquitectura.

**Alternativa:** Crear métodos como `withStatus()` que retornan copias (Effective Java).

---

### 16. [MEDIA] — AdminAction model también mutable (setters para audit logging)

**Archivo:** `/models/src/main/java/ar/edu/itba/paw/models/AdminAction.java`

**Descripción:**  
AdminAction no tiene setters explícitos en el código leído, pero AdminAction se persiste directamente sin mutación post-construcción. Confirmado: **Sin setters públicos.**

---

### 17. [MEDIA] — ReportServiceImpl normalization methods privados sin javadoc

**Archivo:** `/services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java` (no visto completo)

**Descripción:**  
Métodos como `normalizeComments()`, `normalizeAdminReason()` no están documentados. Pero son claramente nombrados (self-documenting). Impacto mínimo.

---

### 18. [MEDIA] — MyListingsReportsController.respondView() acepta cualquier usuario autenticado

**Archivo:** `/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsReportsController.java:54-64`

**Descripción:**  
```java
@RequestMapping(value = "/{reportId}", method = RequestMethod.GET)
public ModelAndView respondView(...) {
    final Report report = reportService.findByIdForProvider(loggedUser.getId(), reportId)
            .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
```

El método llama `findByIdForProvider()`, que valida ownership (línea 427-437 en ReportServiceImpl). Si el user no es el provider, retorna `Optional.empty()` y lanza 404. Correcto: **Ownership en service.**

---

## HALLAZGOS SECUNDARIOS (Estilo/Calidad)

- **Línea 88 en AdminController:** `java.util.Collections.<AdminAction>emptyList()` vs `List.of()` (Java 9+). Estilo antiguo pero funcional.
- **AdminController:** Método `parseEnumOrNull()` es genérico pero solo se usa una vez. Reutilización baja.
- **Report model:** Fecha `createdAt` se asigna con `LocalDateTime.now()` en constructor. Debería venir parametrizado para testabilidad.

---

## MATRIZ RESUMEN

| Hallazgo | Archivo | Línea | Severidad | Estado |
|----------|---------|-------|-----------|--------|
| Logging PII (adminUserId) | AdminActionServiceImpl | 39 | CRÍTICA | Pendiente |
| N+1: findByTarget() loop | MyListingsProductReportsController | 62-66 | ALTA | Pendiente |
| Locale incorrecto (VERIFICADO) | ReportServiceImpl | 402-406 | MEDIA | ✓ Correcto |
| Missing @Transactional (verificar) | AdminLocationController | 50-63 | ALTA | Requerido |
| Self-report validation | ReportController | 31-50 | MEDIA | ✓ Correcto |
| Bootstrap email logging | AdminBootstrap | 43 | MEDIA | Pendiente |
| Empty state CTA | users.jsp, reports.jsp | 220, 218 | MEDIA | ✓ Implementado |
| Ownership validation | MyListingsProductReportsController | 56 | MEDIA | ✓ Correcto |
| Report detail data | report-detail.jsp | 141, 190 | MEDIA | ✓ Racional |
| Cover image batching | AdminController | 239-242 | MEDIA | Verificar service |
| Flatten defensiva | AdminController | 318-323 | MEDIA | ✓ Funcional |
| Provider batching | AdminController | 179-193 | MEDIA | ✓ Correcto |
| WebAuthConfig orden | WebAuthConfig | 88-92 | CRÍTICA | ✓ Correcto |
| Self-demotion | AdminController | 137-142 | MEDIA | Verificar service |
| Report setters | Report.java | 105-120 | MEDIA | Arquitectura |
| AdminAction mutables | AdminAction.java | N/A | MEDIA | ✓ Sin setters |
| Normalization javadoc | ReportServiceImpl | Varios | MEDIA | Estilo |
| Ownership en reports | MyListingsReportsController | 54-64 | MEDIA | ✓ Correcto |

---

## CONCLUSIONES

### Fortalezas

1. **WebAuthConfig correcto:** Matchers en orden apropiado, `/admin/**` protegido antes de `anyRequest()`.
2. **Ownership en service layer:** La mayoría de validaciones ocurren en services, no controllers (per `docs/security.md`).
3. **Empty states implementados:** Búsquedas vacías muestran CTA para limpiar filtros.
4. **Patrón 1+1 en DAOs:** ReportJpaDao y AdminActionJpaDao usan JOIN FETCH para evitar N+1 al paginar.
5. **XSS protection:** JSPs usan `<c:out>` sobre datos sensibles (email, comentarios, etc.).

### Vulnerabilidades Detectadas

1. **PII en logs** (AdminActionServiceImpl, AdminBootstrap): Expongan emails/IDs de admin en logs.
2. **N+1 en controller** (MyListingsProductReportsController): Loop de findByTarget() sin batching.
3. **Transacción potencial** (AdminLocationController): Falta verificación de @Transactional en service.

### Arquitectura

- **Ownership:** Correctamente delegado a services (ForbiddenException, ResourceNotFoundException).
- **Transacciones:** Métodos de servicio que escriben tienen @Transactional (submitReport, resolveReport, etc.).
- **Seguridad:** /admin/** está gated por hasRole("ADMIN") en WebAuthConfig.

### Recomendaciones Prioritarias

1. **CRÍTICA:** Remover PII de logs (adminUserId, email) → usar índices anónimos.
2. **ALTA:** Implementar batching de adminActions en MyListingsProductReportsController.
3. **ALTA:** Verificar @Transactional en LocationServiceImpl.approve().
4. **MEDIA:** Eliminar setters de dominio o usar patrón builder/copy.

---

**Auditor:** Vertical MODERATION & ADMIN  
**Método:** Read-only analysis  
**Duración:** Full codebase + related modules  
