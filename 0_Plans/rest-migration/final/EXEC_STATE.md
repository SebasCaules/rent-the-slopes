# EXEC_STATE — estado vivo del pipeline REST + SPA

> Memoria persistente del pipeline (ver [06 §5](06-orquestacion-frontend-e2e.md)). **Toda sesión lo lee ANTES de tocar nada
> y lo actualiza al cerrar cada paso** (no al final de la sesión). Estados: `TODO` / `DOING` / `DONE` / `BLOCKED`
> (los BLOCKED llevan la pregunta exacta y quién la resuelve, N1 u N0). Branch de trabajo: `rest-migration`.

## Fase 0 — Gaps de reconciliación (06 §2)

| Gap | Estado | Commit | Notas |
|---|---|---|---|
| G-01 anexo reconciliación port↔runbook | DONE | — | `_ANEXO-reconciliacion-port.md` escrito (54 comps + deltas D-a..D-h) + pasos S-F*.0 parcheados |
| G-02 commit del port | DONE | 7d7f9a95 + 32990cda | en `main`, antes del branch |
| G-03 branch `rest-migration` | DONE | — | creado desde `main` @ 32990cda |
| G-04 degradar 02 a referencia conceptual | DONE | — | banner + README + CATALOG |
| G-05 parche ErrorPage S-E.4 vs S-F0.8 | DONE | — | creación única en S-E.4 (`components/`, firma 5 props, + `RouteNotFound`); S-F0.8 reusa |
| G-06 accept-payment `{status: ACTIVE}` | DONE | — | `PAYMENT_ACCEPTED` en 01:422 + 05 B3.2.5; las 3 notas ⚠ de 04 cerradas |
| G-07 archivos fantasma | DONE | — | refs limpiadas + `_ANEXO-endpoints-inventory.md` reconstruido (96 MVC cruzados vs 01 §5; 3 ⚠ adjudicados en N0-6) |
| G-08 triage fix-list 03 §8 + hallazgos design-sync | DONE | — | anexo §5: 6 mueren, 4 resueltos-en-port, paquete CSS `S-B.4b` + guidance, A-01 spawneado como task JSP aparte, FX-12/FX-15 declinados |
| G-09 OpenAPI regenerado desde 01 §5 | DONE | — | `swagger-ui/openapi.yaml`: 30 paths · 49 ops · 35 schemas; cobertura 77/77 verificada por script; ImageRef unificado a shape `_links` |

## Pasos del runbook (05)

| Paso | Estado | Commit | Notas |
|---|---|---|---|
| B0.1 — Deps Jersey en el pom padre | TODO | — | Parte I — Backend infra/JWT/mappers |
| B0.2 — Deps Jersey en webapp/pom.xml | TODO | — | Parte I — Backend infra/JWT/mappers |
| B0.3 — Paquete webapp.api + JerseyConfig + @ComponentScan | TODO | — | Parte I — Backend infra/JWT/mappers |
| B0.4 — ObjectMapperContextResolver | TODO | — | Parte I — Backend infra/JWT/mappers |
| B0.5 — PingResource (PoC) | TODO | — | Parte I — Backend infra/JWT/mappers |
| B0.6 — web.xml: montar el filtro Jersey bajo /api/* | TODO | — | Parte I — Backend infra/JWT/mappers |
| B0.7 — WebAuthConfig: permitAll temporal para /api/ping | TODO | — | Parte I — Backend infra/JWT/mappers |
| B0.CHECK — Checkpoint Fase 0 (≈ 01 §2.7) | TODO | — | Parte I — Backend infra/JWT/mappers |
| B1.1 — Deps jjwt + jwt.* en application.properties | TODO | — | Parte I — Backend infra/JWT/mappers |
| B1.2 — JwtTokenService | TODO | — | Parte I — Backend infra/JWT/mappers |
| B1.3 — JwtAuthenticationFilter | TODO | — | Parte I — Backend infra/JWT/mappers |
| B1.4 — DisabledReasonResolver | TODO | — | Parte I — Backend infra/JWT/mappers |
| B1.5 — WebAuthConfig → STATELESS | TODO | — | Parte I — Backend infra/JWT/mappers |
| B1.6 — AuthResource (/api/auth): login, refresh, logout, redención de token temporal | TODO | — | Parte I — Backend infra/JWT/mappers |
| B1.CHECK — Checkpoint Fase 1 (adaptado de 01 §3.6 — sin UserResource, todavía no existe) | TODO | — | Parte I — Backend infra/JWT/mappers |
| B2.1 — ErrorDto | TODO | — | Parte I — Backend infra/JWT/mappers |
| B2.2 — Anotación @PATCH | TODO | — | Parte I — Backend infra/JWT/mappers |
| B2.3 — PaginationLinks | TODO | — | Parte I — Backend infra/JWT/mappers |
| B2.4 — ExceptionMappers: familia 404 (NotFoundExceptionMapper) | TODO | — | Parte I — Backend infra/JWT/mappers |
| B2.5 — ExceptionMappers: familia 403 (ForbiddenExceptionMapper) | TODO | — | Parte I — Backend infra/JWT/mappers |
| B2.6 — ExceptionMappers: familia 409 (ConflictExceptionMapper) — 11 clases | TODO | — | Parte I — Backend infra/JWT/mappers |
| B2.7 — ExceptionMappers: familia 400 no-validación (BadRequestExceptionMapper) | TODO | — | Parte I — Backend infra/JWT/mappers |
| B2.8 — ConstraintViolationMapper (400, validación, i18n por Accept-Language) | TODO | — | Parte I — Backend infra/JWT/mappers |
| B2.9 — ExceptionMappers: familia 410 (GoneExceptionMapper) | TODO | — | Parte I — Backend infra/JWT/mappers |
| B2.10 — PayloadTooLargeExceptionMapper (413) + GenericExceptionMapper (500) | TODO | — | Parte I — Backend infra/JWT/mappers |
| B2.11 — Borrar las 2 excepciones muertas | TODO | — | Parte I — Backend infra/JWT/mappers |
| B2.CHECK — Checkpoint Fase 2 (≈ 01 §4.4) | TODO | — | Parte I — Backend infra/JWT/mappers |
| B3.0.1 — UserResource: GET /users (listado ADMIN) y GET /users/{id} | TODO | — | Parte II — Backend rollout Ola 0 |
| B3.0.2 — UserResource: POST /users (registro normal) | TODO | — | Parte II — Backend rollout Ola 0 |
| B3.0.3 — UserResource: POST /users rama token-request (reset / verify / reactivate unific | TODO | — | Parte II — Backend rollout Ola 0 |
| B3.0.4 — UserResource: PATCH /users/{id} (campos por rol) | TODO | — | Parte II — Backend rollout Ola 0 |
| B3.0.5 — UserResource: rama admin-invite de POST /users (D-18, POST-first) | TODO | — | Parte II — Backend rollout Ola 0 |
| B3.0.6 — ImageResource: GET /images/{id} (binario + ACL) | TODO | — | Parte II — Backend rollout Ola 0 |
| B3.0.7 — ImageResource: POST /images (subida binaria) + PATCH /users/{id} foto de perfil  | TODO | — | Parte II — Backend rollout Ola 0 |
| B3.0.CHECK — Checkpoint Ola 0 | TODO | — | Parte II — Backend rollout Ola 0 |
| B3.1.1 — ProductResource: GET /products (catálogo público + filtros ADMIN + owner=) | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.1.2 — ProductResource: GET /products/{id} + MIME decorated (averageRating) | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.1.3 — ProductResource: POST /products (crear, multipart) + rama {source:id} (replicar, | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.1.4 — ProductResource: PATCH /products/{id} (edit + status + reorder imágenes) + DELET | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.1.5 — ProductResource: GET /products/{id}/quote | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.1.6 — ProductResource: GET /products/{id}/availability (payload por rol, D-02/D-03) | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.1.7 — ProductResource: GET /products/{id}/statistics | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.1.8 — ProductResource: GET/POST /products/{id}/pauses + DELETE /products/{id}/pauses/{ | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.1.9 — ProductResource: imágenes N-N (GET/POST/DELETE /products/{id}/images) | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.1.10 — FavoriteResource: GET /users/{id}/favorites + POST /users/{id}/favorites + DELET | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.1.11 — PickupSpotResource: CRUD bajo /users/{id}/pickup-spots | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.1.12 — UserResource: GET /users/{id}/history | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.1.CHECK — Checkpoint Ola 1 | TODO | — | Parte II — Backend rollout Ola 1 |
| B3.2.1 — RentResource: POST /rents (crear) | TODO | — | Parte II — Backend rollout Ola 2 |
| B3.2.2 — RentResource: GET /rents/{id} + GET /rents?role=&filter=&page= | TODO | — | Parte II — Backend rollout Ola 2 |
| B3.2.3 — RentResource: PATCH /rents/{id} — respond (ACCEPTED/REJECTED) | TODO | — | Parte II — Backend rollout Ola 2 |
| B3.2.4 — RentResource: PATCH /rents/{id} — pago (initiate-payment) | TODO | — | Parte II — Backend rollout Ola 2 |
| B3.2.5 — RentResource: PATCH /rents/{id} — accept-payment / cancel / cancel-payment / ini | TODO | — | Parte II — Backend rollout Ola 2 |
| B3.2.6 — RentResource: POST /rents/{id}/reviews (crear) | TODO | — | Parte II — Backend rollout Ola 2 |
| B3.2.7 — ReviewResource: GET /reviews/{id} + GET /reviews?productId={id} — estructura cer | TODO | — | Parte II — Backend rollout Ola 2 |
| B3.2.8 — ReviewResource: PATCH /reviews/{id} (reply del provider) | TODO | — | Parte II — Backend rollout Ola 2 |
| B3.2.CHECK — Checkpoint Ola 2 | TODO | — | Parte II — Backend rollout Ola 2 |
| B3.3.1 — ReportResource: POST /reports (crear) | TODO | — | Parte II — Backend rollout Ola 3 |
| B3.3.2 — ReportResource: GET /reports (ADMIN, filtros + groupBy) | TODO | — | Parte II — Backend rollout Ola 3 |
| B3.3.3 — ReportResource: GET /reports?product={id} (admin + provider, payload por rol) +  | TODO | — | Parte II — Backend rollout Ola 3 |
| B3.3.4 — ReportResource: GET /reports/{id} | TODO | — | Parte II — Backend rollout Ola 3 |
| B3.3.5 — ReportResource: PATCH /reports/{id} (resolve) + guard de conflicto de interés (D | TODO | — | Parte II — Backend rollout Ola 3 |
| B3.3.5b — ProductResource: PATCH /products/{id} — start-review (ADMIN, D-21) | TODO | — | Parte II — Backend rollout Ola 3 |
| B3.3.6 — ReportResource: POST/GET /reports/{id}/conversation (D-23) | TODO | — | Parte II — Backend rollout Ola 3 |
| B3.3.7 — LocationResource: GET /locations (activas, ?featured=true, ?status= admin-only) | TODO | — | Parte II — Backend rollout Ola 3 |
| B3.3.8 — LocationResource: POST /locations (campos por rol) + PATCH /locations/{id} | TODO | — | Parte II — Backend rollout Ola 3 |
| B3.3.9 — AdminActionsResource: GET /admin-actions | TODO | — | Parte II — Backend rollout Ola 3 |
| B3.3.CHECK — Checkpoint Ola 3 (fin de Fase 3 / rollout completo) | TODO | — | Parte II — Backend rollout Ola 3 |
| S-A.1 — Crear el módulo Maven frontend (vacío) y registrarlo en el pom padre | DONE | 14067de7 | done-test verde (packaging con -DskipTests; suite completa corre en S-I.2) |
| S-A.2 — frontend-maven-plugin: instala Node/npm y corre el build en la fase prepare-pack | DONE | 14067de7 | done-test verde (packaging con -DskipTests; suite completa corre en S-I.2) |
| S-A.3 — webapp empaqueta el dist/ del SPA en el WAR | DONE | 14067de7 | done-test verde (packaging con -DskipTests; suite completa corre en S-I.2) |
| S-A.CHECK — Checkpoint A | DONE | 14067de7 | done-test verde (packaging con -DskipTests; suite completa corre en S-I.2) |
| S-B.1 — Scaffold Vite (react-ts) + dependencias npm exactas | DONE | 14067de7 | build Vite real con hash; colors.css byte-idéntico; Manrope D-26; check de dev-server+proxy pendiente de backend (CHECK-real) |
| S-B.2 — vite.config.ts: base = context-path del WAR + proxy de dev | DONE | 14067de7 | build Vite real con hash; colors.css byte-idéntico; Manrope D-26; check de dev-server+proxy pendiente de backend (CHECK-real) |
| S-B.3 — Estructura de carpetas de frontend/src/ | DONE | 14067de7 | build Vite real con hash; colors.css byte-idéntico; Manrope D-26; check de dev-server+proxy pendiente de backend (CHECK-real) |
| S-B.4 — Portar colors.css + cargar Manrope | DONE | 14067de7 | build Vite real con hash; colors.css byte-idéntico; Manrope D-26; check de dev-server+proxy pendiente de backend (CHECK-real) |
| S-B.CHECK — Checkpoint B | DONE | 14067de7 | build Vite real con hash; colors.css byte-idéntico; Manrope D-26; check de dev-server+proxy pendiente de backend (CHECK-real) |
| S-C.1 — api/client.ts: instancia de axios + interceptores request/response | DONE | cfee9f53 | tests verdes (client 401→refresh 1 vez→retry; 403 no refresca; parser Link 5 casos) |
| S-C.2 — api/links.ts: parser del header Link (RFC 8288) + test unitario | DONE | cfee9f53 | tests verdes (client 401→refresh 1 vez→retry; 403 no refresca; parser Link 5 casos) |
| S-C.3 — QueryClient + QueryClientProvider montado en la raíz | DONE | cfee9f53 | tests verdes (client 401→refresh 1 vez→retry; 403 no refresca; parser Link 5 casos) |
| S-C.4 — Componente de prueba + test de refresh-by-retry (MSW) | DONE | cfee9f53 | tests verdes (client 401→refresh 1 vez→retry; 403 no refresca; parser Link 5 casos) |
| S-C.CHECK — Checkpoint C | DONE | cfee9f53 | tests verdes (client 401→refresh 1 vez→retry; 403 no refresca; parser Link 5 casos) |
| S-D.1 — tokenStore.ts completo + login() | DONE | cfee9f53 | tests MSW verdes; refresh real registrado vía auth/refresh (indirection, N0-5) |
| S-D.2 — refreshTokens() real (reemplaza el placeholder de S-C.1) | DONE | cfee9f53 | tests MSW verdes; refresh real registrado vía auth/refresh (indirection, N0-5) |
| S-D.3 — AuthContext + ProtectedRoute | DONE | cfee9f53 | tests MSW verdes; refresh real registrado vía auth/refresh (indirection, N0-5) |
| S-D.4 — Páginas mínimas /login y /register (mecánica de auth, sin diseño final) | DONE | cfee9f53 | CHECK-mock: LoginPage.test (MSW) verde + smoke visual dev server; done-test manual contra backend real = pendiente CHECK-real |
| S-D.5 — Flujo token-temporal client-side (reset / verify / reactivate) | DONE | cfee9f53 | tests MSW verdes; refresh real registrado vía auth/refresh (indirection, N0-5) |
| S-D.CHECK — Checkpoint D | DONE | cfee9f53 | suite src/auth verde (11 tests); parte manual pendiente de backend (CHECK-real) |
| S-E.1 — web.xml final: assets estáticos + catch-all del SPA | BLOCKED | — | N0-1: requiere backend B0 (filtro Jersey en web.xml + DispatcherServlet fuera, 01 §2.4). Resuelve: sesión backend |
| S-E.2 — index.html: script de theme pre-paint inline | DONE | cfee9f53 | pre-paint rts-theme antes del primer <link>; sobrevive al build |
| S-E.3 — document.title por ruta | DONE | cfee9f53 | useDocumentTitle + test; verificado visual (título por ruta) |
| S-E.4 — Páginas de error client-side (ErrorPage parametrizado) | DONE | cfee9f53 | ErrorPage único en components/ + RouteNotFound (patrón G-05); 6 códigos testeados |
| S-E.CHECK — Checkpoint E (el más importante para la nota) | BLOCKED | — | N0-1: depende de S-E.1 (WAR integrado + deep-links reales). CHECK-mock de F1 lo sustituye hasta que haya backend |
| S-F0.0 — Componentes base de Ola 0: AuthNavbar, ThemeToggle, LangToggle, TokenInvalidStat | DONE | ver git log F2 | componentes adaptados del port (f6b77427) + i18n runtime N0-9 |
| S-F0.1 — /login | DONE | ver git log F2 | verificación adversarial VERDE; CHECK-mock cumplido |
| S-F0.2 — /register | DONE | ver git log F2 | verificación adversarial VERDE; CHECK-mock cumplido |
| S-F0.3 — /reset-password | DONE | ver git log F2 | verificación adversarial VERDE; CHECK-mock cumplido |
| S-F0.4 — /verify-email/sent y /verify-email | DONE | ver git log F2 | verificación adversarial VERDE; CHECK-mock cumplido |
| S-F0.5 — /account/reactivate | DONE | ver git log F2 | verificación adversarial VERDE; CHECK-mock cumplido |
| S-F0.6 — /profile?intent=publish | DONE | ver git log F2 | verificación adversarial VERDE; CHECK-mock cumplido |
| S-F0.7 — /onboarding/pickup-spot | DONE | ver git log F2 | verificación adversarial VERDE; CHECK-mock cumplido |
| S-F0.8 — Páginas de error (ErrorPage + wiring transversal) | DONE | ver git log F2 | verificación adversarial VERDE; CHECK-mock cumplido |
| S-F0.9 — /admin/users | DONE | ver git log F2 | verificación adversarial VERDE; CHECK-mock cumplido |
| S-F1.0 — Componentes compartidos de Ola 1 (chrome + listing + form de producto) | DONE | 202ff52d | componentes + domain.ts (Location excluido: entidad dinámica) + Layout compartido |
| S-F1.1 — / (landing) | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F1.2 — /products (catálogo) | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F1.3 — /products/:id (detalle) | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F1.4 — /products/:id/availability | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F1.5 — /my-listings | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F1.6 — /publish | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F1.7 — /products/:id/edit | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F1.8 — /products/:id/replicate | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F1.9 — /products/:id/statistics | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F1.10 — /products/:id/pauses | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F1.11 — /favorites | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F1.12 — /history | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F1.13 — /locations/request | DONE | ec87d218 | verificación adversarial VERDE (13/13); CHECK-mock cumplido; muro onboarding en /publish (carry-over F2 cerrado) |
| S-F2.0 — Componentes compartidos de Ola 2: RentTabs, RentCard, DashboardRowGroup | DONE | (commit F4) | RentTabs/RentCard/RentStatusBadge exhaustivo (D-g)/DashboardRowGroup/ReservationModal/ExpandableText/ReviewCard + lib rentDashboard |
| S-F2.1 — /dashboard/rents (rol renter) | DONE | (commit F4) | VERDE; findings menores → plan S-11..S-15 |
| S-F2.2 — /dashboard/received (rol provider) | DONE | (commit F4) | VERDE tras integración de ruta (orquestador); fork de UI → plan S-10 |
| S-F2.3 — /rents/:rentId (gestión de reserva) | DONE | (commit F4) | VERDE (recovery tras 529: build parcial auditado y completado); PAYMENT_ACCEPTED verificado, ramas RETURNED/RETURN_LATE presentes |
| S-F2.4 — /rents/:rentId/review | DONE | (commit F4) | VERDE; elegibilidad derivada del RentDto (N0-6) |
| S-F3.0 — Componentes compartidos de Ola 3: AdminReportItem, ReportsSubTabs, filtros difer | DONE | (commit F5) | AdminReportItem/AdminReportsListModal/ReportsSubTabs + useDeferredFilters |
| S-F3.1 — /admin/products | DONE | (commit F5) | VERDE (10/10); CHECK-mock cumplido |
| S-F3.2 — /admin/reports | DONE | (commit F5) | VERDE (10/10); CHECK-mock cumplido |
| S-F3.3 — /admin/reports/repeated | DONE | (commit F5) | VERDE (10/10); CHECK-mock cumplido |
| S-F3.4 — /admin/reports/by-product/:productId | DONE | (commit F5) | VERDE (10/10); CHECK-mock cumplido |
| S-F3.5 — /admin/reports/:reportId | DONE | (commit F5) | VERDE (10/10); CHECK-mock cumplido |
| S-F3.6 — /admin/locations | DONE | (commit F5) | VERDE (10/10); CHECK-mock cumplido |
| S-F3.7 — /admin/actions | DONE | (commit F5) | VERDE (10/10); CHECK-mock cumplido |
| S-F3.8 — /my-listings/reports | DONE | (commit F5) | VERDE (10/10); CHECK-mock cumplido |
| S-F3.9 — /my-listings/products/:productId/reports | DONE | (commit F5) | VERDE (10/10); CHECK-mock cumplido |
| S-F3.10 — /my-listings/reports/:reportId | DONE | (commit F5) | VERDE (10/10); CHECK-mock cumplido |
| S-G.1 — Generar bundles es.json/en.json/fr.json desde messages*.properties | DONE | (commit F6) | paridad ×3 verificada con scripts/check-i18n.mjs (0 gaps); claves reales por namespace (N0-9); alineaciones S-04/05/06/13 cerradas |
| S-G.2 — Wiring react-i18next + <html lang> + Accept-Language | DONE | (commit F6) | hecho en F2 (N0-9): react-i18next + Accept-Language en interceptor + <html lang> en setLanguage |
| S-G.3 — Barrido final de textos hardcodeados | DONE | (commit F6) | sweep exhaustivo: 4 hits reales arreglados ×3 locales; resto limpio |
| S-H.1 — Cache no condicional + file-revving para /assets/* | DONE | (commit F6) | lado frontend completo: hash de contenido + code-splitting en 7 chunks (S-08); headers Cache-Control del WAR = pendiente backend (web.xml no se toca hasta B0, N0-1) |
| S-H.2 — ETag para /api/images/{id} | BLOCKED | (commit F6) | ETag de /api/images = backend puro (B3.0.6) |
| S-I.1 — Tests transversales restantes (parser Link, interceptor 401→refresh, mapeo Error | DONE | (commit F6) | los 3 transversales verificados/completados (Link parser, 401→refresh→retry/403, ErrorDto→fields) |
| S-I.2 — Corrida completa verde (frontend + backend) | DONE | (commit F6) | gate verde: frontend 993/993 (119 files) + backend mvn test BUILD SUCCESS + build 7 chunks. Corrida "real" E2E contra API = pendiente backend |
| FIN.1 — Purga MVC/JSP + WAR final + checklist de defensa | BLOCKED | (commit F6) | precondición: backend B0-B3 completo (manifiesto de purga listo en plan_migracion-repo-github.md F-F) |

## Veredicto F7 — auditoría final (2026-07-25)

**Pipeline frontend E2E (F0-F7 de 06) COMPLETO.** 7 auditores horizontales + verificación adversarial:
20 findings → 12 confirmados → 12 corregidos → gates finales verdes (frontend 996/996 en 119 files ·
tsc limpio · check-i18n ×3 sin gaps · build 7 chunks hasheados · backend mvn BUILD SUCCESS · WAR con
la SPA integrada). Sin hallazgos altos abiertos. Quedan BLOCKED-on-backend (fuera del alcance de 06):
S-E.1/S-E.CHECK (web.xml), S-H.2 (ETag), FIN.1 (purga — manifiesto listo en
plan_migracion-repo-github.md F-F) y los CHECK-real por ola. Fixes menores diferidos: tabla S-nn del
plan de hallazgos (S-16, S-18..S-22).

## Registro de decisiones N0 tomadas en ejecución

- **N0-1 (2026-07-25):** `S-E.1` y `S-E.CHECK` tienen dependencia dura de backend B0 (asumen el filtro Jersey montado en `web.xml` y el DispatcherServlet removido en `01 §2.4`). Backend = 0% y fuera del alcance de 06 → esos 2 pasos quedan **BLOCKED-on-backend-B0**; el resto de F1 corre mock-first (MSW). El `CHECK-mock` de F1 = Vite dev + Vitest verde + WAR aditivo de S-A.
- **N0-2 (2026-07-25):** G-05 resuelto a favor de la firma completa: `ErrorPage` se crea UNA vez en `S-E.4` en `components/` con `{code, icon?, headingKey?, descKey?, ctaKey?}` + wrapper `RouteNotFound` en `routes/error/`; `S-F0.8` solo agrega el mapeo status→variante en `api/client.ts` y la sub-variante 409.
- **N0-3 (2026-07-25):** Triage G-08 — FX-12 (colapsar Price/RentTotalPrice) y FX-15 (unificar API de headings) **declinados**: se mantiene la fidelidad del port; consolidación opcional post-paridad. A-01 (bug JSP vivo) va en sesión aparte sobre `main` (task chip spawneado), no en este branch.
- **N0-5 (2026-07-25):** mecanismo de refresh aclarado (01 §3.5 era ambiguo): ante `401 TOKEN_EXPIRED` el interceptor central hace **`POST /auth` con `Authorization: Bearer <refresh>`** → 200 + headers con ambos tokens rotados (single-use) → reintenta el request original UNA vez. Coincide con S-C.4/S-D.2; 403 nunca se refresca. 01 §3.5 anotado.
- **N0-6 (2026-07-25):** los 3 ⚠ del anexo de endpoints adjudicados como cubiertos por contrato: fila 2 `POST /account/reactivate` → mecanismo token-temporal (D-05, el flujo credenciales-directas muere con la SPA); fila 77 `GET /rents/{id}/review` → form muere con la SPA, elegibilidad derivada del `RentDto` + ausencia de `_links.review`; fila 93 `GET /verify-email` → D-04 (mails emiten `?token=&email=`).
- **N0-7 (2026-07-25):** `frontend.node.version` = **v22.12.0** (no el v20.11.0 del plan): Vite 8 exige node ^20.19||>=22.12 (`util.styleText` no existe en 20.11 — fallo reproducido bajo el node de Maven).
- **N0-8 (2026-07-25):** el paquete CSS S-B.4b vive en el branch `rest-migration`; como también cura bugs del JSP vivo (A-02, FX-04), considerar cherry-pick de `70029e40` a `main` cuando el equipo lo pida.
- **N0-9 (2026-07-25):** el runtime de `react-i18next` se ADELANTA a F2 (era S-G.2): namespaces por pantalla en `frontend/src/i18n/locales/{es,en,fr}/<pantalla>.json` con las claves REALES de `messages*.properties` (valores copiados de los 3 bundles). Cero texto hardcodeado desde la primera pantalla (estándar 7 de 04 §1). S-G.1 luego reemplaza/consolida con los bundles generados completos — mismo esquema de claves, swap superset.
- **N0-10 (2026-07-25):** el CSS completo del design system se bundlea en la SPA desde F2 (no estaba en el runbook: S-B.4 solo portaba colors.css): `frontend/src/styles/rts/*.css` = copia de `webapp/css/*.css` en el orden de head.jsp + bootstrap 5.3.8/bootstrap-icons 1.11.3 por npm (mismas versiones que el CDN del JSP). Si el CSS del webapp cambia, re-copiar (JSP congelado durante la migración — riesgo bajo).
- **Carry-overs de F2 (2026-07-25)** *(consolidados con el resto de los fixes sugeridos en [`plan_hallazgos-app-desde-design-sync.md` §Fixes sugeridos](../../design-sync/plan_hallazgos-app-desde-design-sync.md) — S-01..S-09; esa tabla es el registro canónico de acá en más)*: (a) el enforcement del muro de onboarding (forzar navegación HACIA /onboarding/pickup-spot desde flujos que lo requieren) se implementa con `/publish` en S-F1.6 — la pantalla ya se auto-guarda al revés (redirige fuera si no falta el prerequisito); (b) asunción en RegisterPage: tras 201 con adminInviteToken se loguea client-side con las credenciales — confirmar contra backend real (CHECK-real Ola 0); (c) mismatch menor en el handler default de msw (Content-Type 'user-token-request' vs 'user.token-request') — los tests usan handlers propios, revisar al consolidar en S-I.
- **N0-4 (2026-07-25):** nuevo paso `S-B.4b` (paquete de fixes CSS compartido, anexo G-01 §5.c.1) — se ejecuta en F1 junto a S-B.4 sobre `webapp/css/*.css` (la SPA bundlea esos archivos; el JSP se beneficia gratis).
