# Horizontal Layer Audit — WEBAPP / CONTROLLERS

Commit: `0eb88155` · Branch: `main`
(Raw output persisted by orchestrator from agent's final message.)
41 archivos Java leídos. Estado general BUENO: sin XSS-en-controller, sin ownership manual, sin Mockito.verify, sin N+1 graves salvo uno.

## Tabla resumen
| # | Sev | Archivo:línea | Hallazgo |
|---|---|---|---|
| C1 | CRÍTICO | config/WebConfig.java:196-197 | hibernate.show_sql=true + format_sql=true en prod |
| A1 | ALTO | LoginControllerAdvice.java:23-24 | PII (nombre+apellido) en LOGGER.debug — NUEVO, no en V2 |
| A2 | ALTO | ImageController.java:55-82 | detectContentType (magic bytes) en controller — finding nominal TP1 sin corregir |
| A3 | ALTO | ImageController.java:27 + WebAuthConfig.java | @PreAuthorize mezclado con matchers WebAuthConfig — ACL no single-source |
| M1 | MEDIO | ErrorController.java:12,18,24 | @RequestMapping sin method= — finding nominal TP1 sin corregir |
| M2 | MEDIO | HistoryController.java:38-45 | Controller decide precio vigente con LocalDate.now() + orquesta 2 services |
| M3 | MEDIO | MyListingsProductReportsController.java:62-66 | N+1: loop adminActionService.findByTarget por report |
| M4 | MEDIO | binding/CommaDecimalEditor.java | Código muerto: nunca registrado vía @InitBinder → validación coma/punto no corre |
| M5 | MEDIO | GlobalExceptionHandler.java:75-80 | NoPriceForRentRangeException → 500 disfraza invariante dominio |
| B1 | BAJO | FavoritesController.java:45,56 | @PathVariable sin nombre explícito (únicos del proyecto) |
| B2 | BAJO | dto/RentData.java:21,69 | DTO expone List<Image> (entidad JPA) hacia vista |
| B3 | BAJO | PasswordResetController.java:50 | @RequestParam("token") required → 500 si falta param |
| V1 | OBS | AdminController.java | FQN inline java.util.Collections en vez de import |
| V2 | OBS | PersistingLocaleChangeInterceptor.java:60 | SecurityContextHolder en interceptor (defendible pero fuera de auth/advice) |

## DETALLE CRÍTICO/ALTO
### C1 — show_sql=true en prod (CRÍTICO)
WebConfig.java:196-197. Cada query a stdout (no LOGGER) → catalina.out. format_sql mal escrito (debe hibernate.format_sql). (= V2 S2, = H6 B1/B2). Refs: logging.md error conceptual grave; anti-patterns.md.

### A1 — PII nombre+apellido en log (ALTO, NUEVO)
LoginControllerAdvice.java:23-24 LOGGER.debug con ex.getExistingName()/getExistingSurname()/getNewName()/getNewSurname(). logging.md §PII prohíbe loguear name/surname even partially. DEBUG mitiga en prod (root WARN) pero regla absoluta. Fix: loguear solo email/id.
Refs: logging.md §What NEVER to log (PII); anti-patterns.md §PII en logs.

### A2 — detectContentType magic bytes en controller (ALTO, reincidente TP1 nominal)
ImageController.java:55-82. = correcciones-cohorte §2.1 finding nominal G10 + checklist §5 item literal. Sin mover → reincidencia doble penalización. Fix: mover a ImageService o persistir content-type en columna images.
Refs: correcciones-cohorte §2.1+§5; domain-and-layering.md §Controllers.

### A3 — @PreAuthorize mezclado con WebAuthConfig (ALTO)
ImageController.java:27 @PreAuthorize + WebAuthConfig.java:37 @EnableMethodSecurity solo para sostener este único. security.md §ACL single source: "Do NOT mix requestMatchers with @PreAuthorize. Pick one." Patrón #11 top TP2. /images/** protección solo en @PreAuthorize → si se refactoriza @EnableMethodSecurity quedan expuestas.
Refs: security.md §ACL single source + Anti-patterns; correcciones-cohorte §4.3 #11. Fix: mover regla a WebAuthConfig con .access(imageAccessHandler...).

## DETALLE MEDIO
### M1 — ErrorController @RequestMapping sin method (MEDIO, reincidente TP1 nominal)
ErrorController.java:12,18,24. = correcciones-cohorte §2.1 + checklist §5. Aceptan todos los verbos. Fix: @GetMapping. (Otros @RequestMapping del proyecto son class-level con method en handlers, válidos.)

### M2 — HistoryController decide precio vigente (MEDIO)
HistoryController.java:38-45 inyecta PriceService + LocalDate.now(). domain-and-layering.md §Controllers lista "deciding which price is effective for a date" como prohibido. Fix: ProductViewService.getViewHistoryWithCurrentPrices.

### M3 — N+1 MyListingsProductReports (MEDIO)
MyListingsProductReportsController.java:62-66 loop adminActionService.findByTarget por report. Comentario admite. Acotado por paginación → MEDIO. Fix: findByTargets(REPORT, reportIds) batch.
Refs: guidelines.md Data Access; anti-patterns.md N+1.

### M4 — CommaDecimalEditor dead code (MEDIO)
binding/CommaDecimalEditor.java nunca registrado (sin @InitBinder/registerCustomEditor). Solo lo referencia su test. Binding BigDecimal usa editor default → regla "precio con coma" jamás aplica. Dead code + bug funcional silencioso. Fix: registrar con @InitBinder o eliminar clase+test.

### M5 — NoPriceForRentRange → 500 (MEDIO)
GlobalExceptionHandler.java:75-80. quote endpoint (ProductController:119-120) ya devuelve 422. Si llega al /rent POST por carrera → 500 "error interno" cuando es estado de negocio. Fix: decidir imposible (eliminar handler) o posible (409/422).

## BAJOS
- B1 FavoritesController.java:45,56 @PathVariable sin nombre (únicos del proyecto). Refs: guidelines.md.
- B2 dto/RentData.java:21,69 expone List<Image> JPA. Inmutable construido en RentData.of con datos resueltos → riesgo bajo. Refs: correcciones-cohorte §4; domain-and-layering.md DTOs.
- B3 PasswordResetController.java:50 @RequestParam("token") required → 500 si falta. Fix: required=false + validateToken(null).

## OBSERVACIONES
- V1 AdminController:311,314,391 FQN java.util.Collections inline. Estilo.
- V2 PersistingLocaleChangeInterceptor:60 SecurityContextHolder en interceptor (fuera de tabla aprobada security.md pero defendible). Mismo caso NotSelfProviderValidator:51, CurrentPasswordMatchesValidator:24.

## BIEN (verificado)
- Ownership centralizado RentAccessHandler/ProductAccessHandler + matchers; cero if(loggedUser.getId()!=owner).
- @ModelAttribute("loggedUser") en todos; CERO @AuthenticationPrincipal AuthUser (V2 DashboardController/RentRequestController CORREGIDO).
- BindingResult siempre tras @Valid en POST handlers.
- PRG correcto.
- WebAuthConfig: orden matchers correcto, rememberMeKey ≥32, sin POST /logout manual, accessDeniedPage.
- DashboardController.computeReviewableRentIds MIGRADO a reviewService. CatalogController.parseCategoryFilters migrado a productService.buildCategorySizeFilters. buildFilterQueryString reemplazado por <form method=get>/MultiValueMap.

Prioridad: C1 → A1,A2,A3 → M1 → resto.
