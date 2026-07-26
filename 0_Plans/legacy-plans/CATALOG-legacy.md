# Catálogo de Planes — ARCHIVO (`0_Plans/legacy-plans/`)

> **Este índice es histórico y está congelado.** Es la foto del `CATALOG.md` al 2026-07-25, justo
> antes de archivar los planes de la app Spring MVC/JSP. El catálogo **vigente** es
> [`../CATALOG.md`](../CATALOG.md) — todo plan **nuevo** se registra ahí, no acá.
>
> Los planes listados abajo describen features ya implementadas y entregadas en la app JSP
> (rama `legacy-jsp` del repo). Se conservan como referencia de diseño, decisiones y trazabilidad
> para la defensa; **no se actualizan más**.

## Qué se movió y qué no

| Estaba en `0_Plans/` | Ahora vive en | Estado |
|---|---|---|
| `auth/ cross-cutting/ demo-prep/ locations/ moderation/ persistence/ prices/ products/ rents/ reviews/ sprint-6/ tests/ ui-ux/ users/` | `legacy-plans/<misma carpeta>/` | archivado |
| `audits/{1eraEntrega,2daEntrega,ad-hoc,prompts}/` | `legacy-plans/audits/…` | archivado |
| `rest-migration/plans/` (superseded) | `legacy-plans/rest-migration/plans/` | archivado |
| `audits/{ADJUDICACIONES,AUDIT_GUIDE,README}.md` | `0_Plans/audits/` | **vivo** |
| `rest-migration/{final,swagger-ui}/`, `plan_migracion-repo-github.md` | `0_Plans/rest-migration/` | **vivo** |
| `design-sync/`, `claude-harness/`, `BUGS.md` | `0_Plans/` | **vivo** |

Las secciones de abajo que apuntan a carpetas vivas (`rest-migration/`, `design-sync/`,
`claude-harness/`, auditorías vigentes) tienen sus links ya reapuntados con `../`.

> **Deuda conocida heredada:** 10 entradas de este índice apuntan a planes que nunca llegaron a
> escribirse (`auth/fix-f25-…`, `cross-cutting/fix-f23-…`, `cross-cutting/fix-m-h3-02/03-…`,
> `cross-cutting/plan_domain-object-params-refactor`, `cross-cutting/plan_email-links-context-and-fallback`,
> `locations/fix-m-h3-01-…`, `moderation/fix-f20-…`, `persistence/fix-f79-…`,
> `products/fix-b-h3-03-…`). Ya estaban rotas antes del archivado; se dejan como registro.

---

## `sprint-6/` — Sprint 6 (agrupado por feature; empezar por el índice)

| Archivo | Tipo | Descripción |
|---|---|---|
| [00-index.md](sprint-6/00-index.md) | Doc | Índice maestro: features→stories→pts, dependencias, migraciones V36+, orden por olas |
| [A-catalogue.md](sprint-6/A-catalogue.md) | Feature | PAW20-244/243: iconos size/gender + compartir link. Solo vista |
| [B-filters.md](sprint-6/B-filters.md) | Feature | PAW20-221/212/211/206/21: prefill fechas, sort rating/precio total, min rating, rango precio. Depende de F |
| [C-pickup-return-experience.md](sprint-6/C-pickup-return-experience.md) | Feature | PAW20-235/234/233/210/209/208: contactar provider, reminders, pickup location/schedules/meeting point. Schema ⚠️ |
| [D-provider-discovery.md](sprint-6/D-provider-discovery.md) | Feature | PAW20-242/241/240: rating provider, otros productos, perfil público. Sin schema |
| [E-provider-product-management.md](sprint-6/E-provider-product-management.md) | Feature | PAW20-222/218: contadores de caracteres, alerta 30 días sin reservas |
| [F-reviews-and-reputation.md](sprint-6/F-reviews-and-reputation.md) | Feature | PAW20-213/214/216/215: avg rating, breakdown, reply, foto. Define contrato de reputación. Schema ⚠️ |
| [G-user-account-management.md](sprint-6/G-user-account-management.md) | Feature | PAW20-219: soft delete recuperable de cuenta. Reusa V24; necesita V39 |

---

## `rest-migration/` — Entrega final: migración a API REST + SPA (empezar por el índice)

> **Vigente: [`rest-migration/final/`](../rest-migration/final/README.md)** (set consolidado post-consulta + hardening Fable 5 2026-07-03, **6 docs + anexo + changelog**). La carpeta `plans/` + `swagger-ui/` de abajo quedó **superseded** (2026-07-02): se escribió con 14 preguntas abiertas ya resueltas; sus decisiones de `PUT`/`forwardOn404`/preguntas-abiertas están superadas. Sigue útil como referencia (deps, patrón DTO/ExceptionMapper, mapeo old→new).

### `rest-migration/` — operativa del repo

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_migracion-repo-github.md](../rest-migration/plan_migracion-repo-github.md) | Doc (operativa) | **Migración del repo a GitHub** (2026-07-25, Fable 5): origin actual = Bitbucket de la cátedra (fork nativo no aplica) → repo nuevo privado + push de `rest-migration`→`main` (default, sigue el pipeline) y `main` viejo→`legacy-jsp` (congelada, demo JSP); 7 fases F-A..F-G con actor por paso ([VOS]/[CLAUDE]), regla dura "Claude nunca commitea/pushea — entrega bloques bash copy-paste", manifiesto de purga FIN.1 (15 paths que mueren, con la aclaración css→copia en `frontend/src/styles/rts/`, vs 9 que sobreviven) con previews `git rm -n`, sección "qué NO migra" y checklist final |

### `rest-migration/final/` — set consolidado (VIGENTE)

| Archivo | Tipo | Descripción |
|---|---|---|
| [README.md](../rest-migration/final/README.md) | Doc (índice) | Entrada del set final: los 3 docs, orden de trabajo (contrato → backend fases 0-2 → olas backend⇄front en espejo), corte mínimo (olas 0-3), decisiones de trabajo tomadas |
| [00-decisiones-y-convenciones.md](../rest-migration/final/00-decisiones-y-convenciones.md) | Doc (contrato/SSOT) | **El contrato.** Reglas resueltas por la consulta: URNs/verbos/códigos, HATEOAS `_links`, paginación `Link`+`X-Total-Count`, auth stateless (tokens en `X-Access/Refresh-Token`, refresh single-use rota ambos, refresh-by-retry), reset token-temporal (con el conflicto de fuentes anotado), reglas por recurso (favoritos/imágenes/reviews/reports-conversation/locations/rents-PATCH), cache+file-revving, errores, testing. Orden de autoridad de fuentes + las 14 preguntas cerradas |
| [01-backend-rest-api.md](../rest-migration/final/01-backend-rest-api.md) | Feature/Doc | **Backend** teoría+pasos. Piezas reusables con refs reales (`ProductJpaDao` 1+1, 5 access handlers, 26 excepciones, flujos de token). Fase 0 infra Jersey 2.43 (deps exactas, `ResourceConfig`, `web.xml` `/api/*`) → Fase 1 JWT stateless (`JwtTokenService`/`JwtAuthenticationFilter`, `WebAuthConfig` STATELESS) → Fase 2 DTOs/HATEOAS/`ExceptionMapper`s (tabla contra las 26 reales, 2 dead-code a borrar)/paginación/arco Bean-Validation → Fase 3 rollout en 5 olas con tabla de endpoints **reconciliada a la consulta** (todo `PATCH`). Checkpoints `curl` por fase |
| [02-react-spa.md](../rest-migration/final/02-react-spa.md) | Feature | **⚠️ Degradado a referencia conceptual (2026-07-25, F0 · G-04): ante conflicto mandan 05/00/04.** SPA React escalonado y auto-chequeante. Fase A módulo Maven `frontend`+`frontend-maven-plugin 1.15.0`/node v20.11.0 (WAR integrado) → B Vite (`base`=context-path) → C cliente Axios+TanStack (interceptor: Bearer/`Accept-Language`/refresh-by-retry, parser de `Link`) → D auth (Basic base64, tokens de headers, reset token-temporal) → E routing+deep-linking (`web.xml` `/api/*`+`/assets/*`+catch-all `index.html`, estado-en-URL) → F migración pantalla-por-pantalla (JSP→ruta, olas espejo) → G i18n es/en/fr → H cache/file-revving → I tests Vitest obligatorios. Un ✅ checkpoint por fase |
| [03-frontend-design-system.md](../rest-migration/final/03-frontend-design-system.md) | Doc (SSOT) | **Design system del front actual verificado contra el código** (hardening 2026-07-03): tokens light+dark exactos de `colors.css`, los **54** tags → componentes React con props, patrones JS/UX de paridad (clipboard HTTP-safe, estado-en-URL, theme pre-paint), i18n (1774 claves ×3 locales, split SPA/backend), a11y, y fix-list de 28 ítems del front actual (NO aplicada). Hallazgo: Manrope se declara pero nunca se carga (resuelto en `04 §2 D-26`) |
| [04-frontend-transfer-spec.md](../rest-migration/final/04-frontend-transfer-spec.md) | Doc (spec) | **Transfer spec JSP→React pantalla por pantalla** (36 pantallas en 5 verticales, spotcheckeadas contra el repo): ruta, guard, componentes de `03 §4`, endpoints de `01 §5`, estado-en-URL con reglas de reset, forms→`ErrorDto`, i18n, paridad no obvia, tests. + 12 estándares React duros + **27 decisiones D-01..D-27** que cierran toda open question |
| [05-execution-runbook.md](../rest-migration/final/05-execution-runbook.md) | Runbook | **El punto de entrada del ejecutor (Opus): 141 pasos atómicos** en 4 partes (B0-B2 infra/JWT/mappers · B3.0-B3.3 rollout por ola · S-A-S-E andamiaje SPA · S-F0-FIN pantallas+i18n+cache+tests), cada paso con toca/qué-hacer/done-test ejecutable/dependencias/rollback. Verificado paso-a-paso (no muestreo) contra código y contrato; **cero decisiones abiertas** |
| [06-orquestacion-frontend-e2e.md](../rest-migration/final/06-orquestacion-frontend-e2e.md) | Doc (orquestación) | **Cómo ejecutar el tramo frontend del runbook multi-sesión/multi-modelo** (2026-07-25, Fable 5): estado verificado (código 0%, port `rts-react` 54 .tsx en verde pero presentacional y untracked), 9 gaps de Fase 0 (G-01 reconciliar port↔runbook — ningún doc del set conoce el port; G-07 archivos fantasma referenciados por este CATALOG que no existen), jerarquía Fable(N0)/Opus(N1 orquestador por ola)/Sonnet(N2 workers + verificador adversarial), pipeline F0-F7 mock-first (MSW, gates CHECK-mock/CHECK-real) con presupuestos en tokens (~17-18M), protocolo de autofeed (`EXEC_STATE.md` + `/handoff` + prompt de reanudación) y esqueleto de Workflow por ola |
| [_ANEXO-endpoints-inventory.md](../rest-migration/final/_ANEXO-endpoints-inventory.md) | Doc (anexo) | Inventario de los endpoints HTTP reales (controllers Spring MVC + Spring Security) cruzado fila-por-fila contra la tabla de rollout de `01 §5`. **Reconstruido 2026-07-25 (F0 · G-07)** — el original del hardening nunca llegó a commitearse. Nota histórica: los registros `SESSION_fable5-hardening.md` y `_CHANGELOG-fable5.md` de esa sesión también se perdieron; sus decisiones quedaron integradas en 00/04/05 |

### `rest-migration/plans/` + `swagger-ui/` — diseño previo (SUPERSEDED, histórico)

| Archivo | Tipo | Descripción |
|---|---|---|
| [00-index.md](rest-migration/plans/00-index.md) | Doc | Índice maestro de la entrega final: documento de consulta + 5 planes en orden de dependencia, orden de trabajo, decisiones abiertas |
| [API_DOCUMENTATION.md](rest-migration/plans/API_DOCUMENTATION.md) | Doc (consulta) | **El contrato y el doc para los profes.** Modelo de recursos REST (mapeo de los ~70 endpoints Spring MVC → REST), verbos/status/content-negotiation/versionado por media type, auth stateless JWT, paginación `Link`, mapeo de las ~26 excepciones → `ExceptionMapper`, DTOs, y **14 preguntas abiertas para la consulta** (§10) |
| [openapi.yaml](../rest-migration/swagger-ui/openapi.yaml) | Doc (spec) | **Spec OpenAPI 3.0 REGENERADA (2026-07-25, F0 · G-09) fiel al contrato final** `final/00` + `final/01 §5`: 30 paths · 49 operaciones · 35 schemas, cobertura 77/77 endpoints del rollout verificada por script. Insumo de las fixtures MSW del pipeline frontend. (La versión anterior, derivada del contrato superseded, queda en el historial git) |
| [index.html](../rest-migration/swagger-ui/index.html) | Doc (viewer) | **Distribución oficial de Swagger UI** (`swagger-ui-dist@5.17.14`) apuntada a `openapi.yaml`. Servir la carpeta **padre** (`cd 0_Plans/rest-migration && python3 -m http.server 9090`) y abrir `http://localhost:9090/swagger-ui/` (así resuelve el link al documento de diseño en `../plans/`). Descripción con tabla + link al doc; render verificado headless (59 operaciones, 8 tags) |
| [01-infra-jersey-setup.md](rest-migration/plans/01-infra-jersey-setup.md) | Feature/Refactor | Deps Jersey (pom padre, versión por property, exclusión de `validation-api`), `web.xml` (sacar `DispatcherServlet` → filtro Jersey detrás de OEMIV + Security, `forwardOn404`), beans de `WebConfig` que sobreviven, JSON provider (Jackson vs MOXy), coexistencia JSP↔API |
| [02-auth-jwt-stateless.md](rest-migration/plans/02-auth-jwt-stateless.md) | Feature/Refactor | Sesión → JWT stateless: `JwtTokenService` (`@Component`), filtro JWT que puebla el `SecurityContext`, `WebAuthConfig` STATELESS (entry point 401 JSON), `POST /auth` (login) + `PUT /auth` (refresh), reuso de los 5 access handlers + `@PreAuthorize`, locale por `Accept-Language` |
| [03-dtos-and-exception-mappers.md](rest-migration/plans/03-dtos-and-exception-mappers.md) | Feature/Refactor | DTOs con `fromEntity(UriInfo,…)`+`self` (oculta password/cbu/tokens, evita lazy), Bean Validation en el recurso (`jersey-bean-validation` + `ConstraintViolationMapper` localizado), `ExceptionMapper`s 1:1 del `GlobalExceptionHandler` (~6 por familia/status), multipart (base64) |
| [04-resource-rollout.md](rest-migration/plans/04-resource-rollout.md) | Feature | Rollout recurso-por-recurso en **5 olas** (auth/users → products → rents → mgmt/favorites → moderación/admin), esqueleto JAX-RS canónico, helper de paginación `Link`, decisión de transiciones de Rent (modelo A/B/C, recomienda híbrido B) |
| [05-spa-frontend.md](rest-migration/plans/05-spa-frontend.md) | Feature | SPA (React+Vite recomendado / Angular), build+hosting desde el WAR (`frontend-maven-plugin`, file revving, `Cache-Control`, deep links vía `forwardOn404`), auth por token (LocalStorage vs cookie), routing, i18n, testing, mapeo pantalla JSP → ruta |

---

## `demo-prep/` — Preparación de demo + meta-auditoría

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_fable5-demo-review-and-meta-audit.md](demo-prep/plan_fable5-demo-review-and-meta-audit.md) | Doc/Orquestación | Repaso feature-por-feature de todo el proyecto para la demo (énfasis Hibernate/JPA + Q&A anticipada del profe) → `DEMO_DOSSIER.md`, **y** meta-auditoría de cruce (re-verifica los 13 abiertos de `ESTADO.md` + los 47 de V6 con veredicto TP/FP/sesgo/stale, y caza net-new por trampa TP2) → DICTAMEN V7. Pensado para correr con **Fable 5**. No toca código |
| [GUION_DEMO.md](demo-prep/GUION_DEMO.md) | Doc (guion) | **Step-through de la demo en vivo**: preparación (3 ventanas renter/provider/admin, datos sembrados, gotchas), arco narrativo en 7 actos con qué clickear / qué decir / transiciones seamless, versión lightning (~7 min), recuperación ante fallos y mapa demo→dossier para el Q&A |
| [DEMO_DOSSIER.md](demo-prep/DEMO_DOSSIER.md) | Doc (índice) | **Ejecutado (2026-06-09, Fable 5).** Índice del respaldo técnico de demo; enlaza las 9 secciones en [`demo-prep/dossier/`](demo-prep/dossier/) + el índice de archivos |
| [dossier/](demo-prep/dossier/) | Doc | Guion de demo partido por tema: `00-hibernate-jpa` (8 temas transversales) + `01`–`08` (features de raíz a punta con Q&A del profe) + `archivos-referenciados` (índice clickeable de cada `.java`/`.sql`/`.jsp`). Todo verificado `archivo:línea` |

---

## `claude-harness/` — Tooling de Claude Code (meta)

| Archivo | Tipo | Descripción |
|---|---|---|
| [README.md](../claude-harness/README.md) | Doc (índice) | **Entrada de la carpeta**: resume las 3 etapas (auditoría → plan → ejecución 2026-07-04) y linkea cada archivo escrito (script de checks, 4 hooks, CLAUDE.md, skills nuevas/actualizadas, ADJUDICACIONES, archivadas) + chuleta de uso (bypasses `PAW_SKIP_SMOKE=1`/`PAW_ALLOW_DB=1`, flujos `/smoke`/`/bug`/`/handoff`) |
| [AUDIT_friccion-sesiones-claude.md](../claude-harness/AUDIT_friccion-sesiones-claude.md) | Doc (auditoría) | Meta-auditoría de ~113 sesiones de Claude Code (jun–jul 2026, 6 sub-agentes mineros): 12 clusters de fricción rankeados con evidencia + propuestas — skills nuevas (`/smoke`, `/handoff`, `/bug`, `/docs-export`), hooks (paridad i18n, gate de `git commit`, "comandos-no-ejecución", fix del auto-launch), sección "Reglas operativas de sesión" para CLAUDE.md, e higiene de skills muertas |
| [plan_harness-friction-fixes.md](../claude-harness/plan_harness-friction-fixes.md) | Feature (tooling) | Plan de implementación de TODO lo del audit: 6 fases / 15 ítems (S-01 script de checks → H-01..05 hooks → D-01 CLAUDE.md → K-01..03 skills nuevas → U-01..03 updates a skills → G-01/02 higiene + wiki), cada uno con archivos exactos, spec y done-test. **✅ Ejecutado (2026-07-04)** |
| [../BUGS.md](../BUGS.md) | Doc (vivo) | Ledger de bugs reportados (mantenido por la skill `/bug`): síntoma verbatim, superficie, intentos fallidos, estado. Un bug se describe una sola vez; toda sesión de fix lo consulta primero |

---

## `design-sync/` — Sync del design system a claude.ai/design (meta)

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_hallazgos-app-desde-design-sync.md](../design-sync/plan_hallazgos-app-desde-design-sync.md) | Bug Fix (backlog, **vivo**) | **Plan dedicado de fixes sugeridos: los 10 hallazgos del design-sync (estado actualizado 2026-07-25 — varios aplicados en `rest-migration` vía S-B.4b, pendiente cherry-pick a `main`) + tabla acumulativa S-01.. de los fixes sugeridos que van surgiendo de los verificadores del pipeline REST/SPA (F0-F7).** A-01 (alta, funcional): `RETURNED`/`RETURN_LATE` no tienen rama en `rent-action-panel.tag` → una reserva devuelta muestra "Reserva cancelada" a ambas partes. A-02 (a11y): copyright del footer a ~3.5:1 de contraste. A-03: `filter-checkbox.tag` emite su documentación como comentario HTML en cada página. A-04..A-10: `char-counter.js` duplicado en `head.jsp`, colisión de flag `__pcNavInit`, Manrope nunca cargada, `.text-h1--hero` muerta+invisible, `.btn-cyan-soft-custom` muerta, tokens `--btn-*` duplicados, carrusel con ids fijos. Cada uno con evidencia `archivo:línea`, fix propuesto y orden sugerido |
| [HANDOFF_2026-07-24_revision-fable5.md](../design-sync/HANDOFF_2026-07-24_revision-fable5.md) | Doc (handoff/auditoría) | Handover para que una sesión **Fable 5** verifique lo que produjo **Opus 5** en el sync a claude.ai/design (port React de los 54 custom tags en `.design-sync/rts-react/` reusando el CSS real del repo). Corte exacto Fable/Opus, checklist A→G (scope, cobertura de previews+grades, honestidad de grades contra screenshots, fidelidad vs los `.tag`, estado del bundle, estado del proyecto subido, validación del header de convenciones), 8 adjudicaciones a no re-litigar y prompt de reanudación |

---

## `cross-cutting/` — Refactors cross-módulo

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_error-handling-refactor.md](cross-cutting/plan_error-handling-refactor.md) | Refactor | Manejo de errores cross-capa (`@ControllerAdvice`, exception types, mensajes) |
| [plan_fix-mvn-build-warnings.md](cross-cutting/plan_fix-mvn-build-warnings.md) | Refactor | Eliminar 5 familias de warnings de `mvn clean package` |
| [plan_long-id-wrapper-migration.md](cross-cutting/plan_long-id-wrapper-migration.md) | Refactor | IDs primitivos `long` → wrapper `Long` en todos los módulos |
| [plan_domain-object-params-refactor.md](cross-cutting/plan_domain-object-params-refactor.md) | Refactor | `Long xyzId` FK params → objetos de dominio en DAOs/servicios/constructores |
| [plan_preauthorize-ownership-migration.md](cross-cutting/plan_preauthorize-ownership-migration.md) | Refactor | Ownership a `@PreAuthorize` (access handlers); quitar gates de services; `@EnableMethodSecurity` |
| [plan_email-service-async-boolean.md](cross-cutting/plan_email-service-async-boolean.md) | Refactor | `EmailService`: ~29 métodos `@Async void` → `@Async Boolean`; arregla leak de excepciones |
| [fix-static-asset-cache-busting.md](cross-cutting/fix-static-asset-cache-busting.md) | Bug Fix | Cache busting de `/css/**` y `/assets/**` por content-hash; markup `modal.tag`; borrar `styles.css` muerto |
| [fix-product-controller-advice-url-parsing.md](cross-cutting/fix-product-controller-advice-url-parsing.md) | Bug Fix | `ProductControllerAdvice`: split manual de URL → `URI_TEMPLATE_VARIABLES_ATTRIBUTE` |
| [BRANCH_SUMMARY.md](cross-cutting/BRANCH_SUMMARY.md) | Doc | Snapshot histórico (2026-05-16) merge `hibernate` vs `main`. ⚠️ Desactualizado — ver migration-audit |
| [plan_eliminate-enum-getdisplayname.md](cross-cutting/plan_eliminate-enum-getdisplayname.md) | Refactor | M-12: eliminar `getDisplayName()`; `AdminActionTargetType` solo `getMessageCode()`; `Location.getName()` en 4 vistas |
| [plan_email-disabled-recipient-guard.md](cross-cutting/plan_email-disabled-recipient-guard.md) | Refactor | R2: guard global en `EmailServiceImpl` — `enabled=false` no recibe mails. Helper + 33 métodos. Cubre A-INV2 |
| [fix-m-h3-02-ownership-preauthorize-favorite-report.md](cross-cutting/fix-m-h3-02-ownership-preauthorize-favorite-report.md) | Bug Fix | M-H3-02: ownership self-action a `@PreAuthorize` en Favorites/Report; quitar gates de los services |
| [fix-m-h3-03-services-pom-persistence-dep.md](cross-cutting/fix-m-h3-03-services-pom-persistence-dep.md) | Bug Fix | M-H3-03: quitar dep compile de `persistence` en `services/pom.xml` (solo `persistence-contracts`) |
| [fix-b-h3-01-htmlutils-spring-web.md](cross-cutting/fix-b-h3-01-htmlutils-spring-web.md) | Bug Fix | B-H3-01: `HtmlUtils.htmlEscape` → impl local en `EmailServiceImpl`; quitar `spring-web` de `services/pom.xml` |
| [fix-f23-hardcoded-spanish-in-forms.md](cross-cutting/fix-f23-hardcoded-spanish-in-forms.md) | Bug Fix | F-23: "Ocurrio un error..." hardcodeado en `PublishProductForm`+`ReviewForm` → `throw new ImageProcessingException(ex)` |
| [plan_pagination-clamp-helper.md](cross-cutting/plan_pagination-clamp-helper.md) | Refactor | `Pagination` util en `models` (SSOT de `lastPage`/`clamp`): dedup de la fórmula `ceil(total/size)` en 8 sitios + unifica los 5 spellings de clamp. 5 fases (0-3 behavior-identical sin tocar tests; 4 opcional = converge los 2 contratos de DAO + arregla el bug latente de `findByProvider`) |
| [plan_email-links-context-and-fallback.md](cross-cutting/plan_email-links-context-and-fallback.md) | Feature/Refactor | Links de mail protegidos van por `/login?next=<dest>` (stateless: sobrevive sesión expirada / detour de registro); `next` threadeado por login/register + `InvalidSessionStrategy` que preserva el query; success handler lee `next` antes del `SavedRequest`. Además `{FALLBACK_BLOCK}` (clave `email.fallback.prompt` es/en/fr) en los 29 templates con botón: "¿No ves el botón? copiá este enlace" siempre visible |
| [plan_uniform-multipart-upload-flow.md](cross-cutting/plan_uniform-multipart-upload-flow.md) | Refactor/Bug Fix | ✅ Tras sacar el `MultipartFilter` (`28fd1183`), unificar el flujo de 3 capas (JS guard + validador + 413) en los surfaces de upload. Servidor ya uniforme (413 vía dispatcher+`GlobalExceptionHandler`); el comprobante ya tenía guard inline → gap real = solo foto de perfil (`profile/index.jsp`), que recibió guard de tamaño inline (patrón del comprobante, no `upload-handler.js`). No re-agregar el filtro salvo que se re-habilite CSRF |

---

## `persistence/` — Migraciones JPA/Hibernate

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_migracion-block-hibernate.md](persistence/plan_migracion-block-hibernate.md) | Refactor | `BlockJdbcDao` → `BlockJpaDao`; fix `hbm2ddl.auto` update→validate |
| [plan_migracion-favorite-hibernate.md](persistence/plan_migracion-favorite-hibernate.md) | Refactor | `FavoriteJdbcDao` → `FavoriteJpaDao`; `@ManyToMany` lazy; writes native SQL |
| [plan_migracion-rent-hibernate.md](persistence/plan_migracion-rent-hibernate.md) | Refactor | `RentJdbcDao` → `RentJpaDao`; `@ManyToOne` a Product/Block; patrón 1+1 |
| [plan_migracion-block-product-ref.md](persistence/plan_migracion-block-product-ref.md) | Refactor | `Long productId` → `Product product` en `Block` y todas las capas |
| [plan_migracion-product-images-hibernate.md](persistence/plan_migracion-product-images-hibernate.md) | Refactor | `ProductImagesJdbcDao` → `ProductImagesJpaDao`; join table con `position`; `em.flush()` en writes |
| [plan_image-bytes-lazy.md](persistence/plan_image-bytes-lazy.md) | Refactor | `findByProductId` id-only para no materializar BLOBs; bytes solo en `ImageController` |
| [fix-m02-product-images-jpa-dao-batch.md](persistence/fix-m02-product-images-jpa-dao-batch.md) | Bug Fix | M-02: `addImages`/`setOrder` en loop → batch INSERT + UPDATE CASE WHEN |
| [fix-a01-product-delivery-spot-flush.md](persistence/fix-a01-product-delivery-spot-flush.md) | Bug Fix | A-01: `ProductDeliverySpotJpaDao.deactivate` — flush en test antes del assert, no en el DAO |
| [fix-a03-em-flush-in-tests-not-daos.md](persistence/fix-a03-em-flush-in-tests-not-daos.md) | Bug Fix | Quitar 21 `em.flush()` de 4 DAOs; agregarlos en 9 test files antes de cada `JdbcTestUtils` de escritura |
| [fix-m03-avg-rating-formula-single-source.md](persistence/fix-m03-avg-rating-formula-single-source.md) | Bug Fix | M-03: `AVG(rating*1.0)` duplicado en Product/Review JpaDao — extraer constante + comentario |
| [fix-m04-rent-findbyproduct-join-fetch.md](persistence/fix-m04-rent-findbyproduct-join-fetch.md) | Bug Fix | M-04: `RentJpaDao.findByProduct` — falso positivo (to-one); limpieza `DISTINCT` + comentario |
| [fix-a02-findByCriteria-cross-filter-coverage.md](persistence/fix-a02-findByCriteria-cross-filter-coverage.md) | Bug Fix | A-02: `findByCriteria` — 3 tests de combinación + refactor a named params |
| [fix-m05-identity-column-convention.md](persistence/fix-m05-identity-column-convention.md) | Bug Fix | M-05: convención forward-only `BIGINT GENERATED BY DEFAULT AS IDENTITY` (no editar migraciones aplicadas) |
| [fix-f79-stale-todo-imagejpadao.md](persistence/fix-f79-stale-todo-imagejpadao.md) | Bug Fix | F-79: TODO obsoleto en `ImageJpaDao` — verificar si ya fue eliminado (precondición cumplida) |

---

## `auth/` — Autenticación

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_auth-recovery-verification.md](auth/plan_auth-recovery-verification.md) | Feature | Forgot Password + verificación de email al registrarse |
| [plan_admin-role.md](auth/plan_admin-role.md) | Feature | Rol ADMIN: `user_roles`, `<sec:authorize>`, `/admin/**` con `hasRole("ADMIN")`, bootstrap por property |
| [fix-auth-flow.md](auth/fix-auth-flow.md) | Bug Fix | Reparar flujo de auth post-entrega (devolución TP1) |
| [plan_admin-invite-stub-pattern.md](auth/plan_admin-invite-stub-pattern.md) | Bug Fix | R5: `inviteAdmin` rechaza disabled, reissue token, `promoteToAdmin` guard, validator stub-aware, normaliza email |
| [plan_disable-token-flows-on-disabled-accounts.md](auth/plan_disable-token-flows-on-disabled-accounts.md) | Bug Fix | R3: reset/resend rechazan cuentas `enabled=false` silenciosamente (anti-enumeración intacta) |
| [fix-admin-invite-token-authoritative.md](auth/fix-admin-invite-token-authoritative.md) | Bug Fix | Invitación admin resuelta por **token** no por email editable; email `readonly`; `@NewUser` class-level token-aware |
| [fix-f25-pii-in-logs-auth-controllers.md](auth/fix-f25-pii-in-logs-auth-controllers.md) | Bug Fix | F-25: email+token logueados en `PasswordResetController`/`VerifyEmailController` → eliminar líneas |

---

## `prices/` — Precios

| Archivo | Tipo | Descripción |
|---|---|---|
| [fluctuating-prices.md](prices/fluctuating-prices.md) | Feature | Precio default + especiales por rango de fechas; total al crear la reserva |
| [plan_replace-is-special-with-nullable-price-to.md](prices/plan_replace-is-special-with-nullable-price-to.md) | Refactor | Eliminar `is_special` y centinela `9999-12-31`; usar `price_to` nullable |
| [plan_effective-price-optional-return.md](prices/plan_effective-price-optional-return.md) | Refactor | `findEffectivePriceAt` devuelve `Optional<Price>` |
| [fix-fluctuating-prices-is-special.md](prices/fix-fluctuating-prices-is-special.md) | Bug Fix | `is_special` no funcionaba en una transacción (misma `inserted_at`) |
| [fix-fluctuating-prices-bugs.md](prices/fix-fluctuating-prices-bugs.md) | Bug Fix | Dos bugs post-implementación de fluctuating prices |
| [plan_price-service-encapsulation.md](prices/plan_price-service-encapsulation.md) | Refactor | Encapsular `PriceService` en `ProductService`; `computeSegments` → `computeRentPrice` |
| [plan_quote-endpoint.md](prices/plan_quote-endpoint.md) | Feature | `GET /products/{id}/quote` con desglose por segmento; reemplaza cálculo JS en `detail.jsp` |

---

## `products/` — Productos e Imágenes

| Archivo | Tipo | Descripción |
|---|---|---|
| [publication.md](products/publication.md) | Refactor | Introducir `PublicationDao` y consolidar `Publication` como modelo central |
| [publication_fixes.md](products/publication_fixes.md) | Refactor | Renombrar `Publication` → `Product` en todas las capas |
| [plan_edit-product-images.md](products/plan_edit-product-images.md) | Feature | Edición de imágenes: reordenar, eliminar y agregar de forma atómica |
| [plan_async-image-management.md](products/plan_async-image-management.md) | Feature | Gestión asíncrona de imágenes en el form de edición |
| [plan_image-access-control.md](products/plan_image-access-control.md) | Feature | Control de acceso a imágenes con flag `protected` + tabla `image_access` |
| [plan_catalog-per-category-sizes.md](products/plan_catalog-per-category-sizes.md) | Feature | Filtros de talle por categoría en el catálogo (en vez de `size` global) |
| [plan_auto-deselect-sizes-on-category-deselect.md](products/plan_auto-deselect-sizes-on-category-deselect.md) | Bug Fix | Auto-deseleccionar talles al quitar categoría (evita HTTP 400) |
| [plan_fix-wf3-product-detail-script-data.md](products/plan_fix-wf3-product-detail-script-data.md) | Bug Fix | Mover datos de strings JS a `data-*` escapados en product detail |
| [plan_catalog-date-range-filter.md](products/plan_catalog-date-range-filter.md) | Feature | Filtro `dateFrom`/`dateTo` (excluye blocks solapados) + total estimado + sort `TOTAL_PRICE` USD |
| [plan_total-price-sort-sql.md](products/plan_total-price-sort-sql.md) | Feature | Sort `TOTAL_PRICE` en SQL (CTE `generate_series`, total de página en una query); excluyente con `PRICE`. PostgreSQL-only |
| [plan_catalog-rent-total-in-sql.md](products/plan_catalog-rent-total-in-sql.md) | Refactor | Mover cálculo `rentTotal` a SQL (`generate_series` + `ROW_NUMBER`). PostgreSQL-only. Prepara sort `TOTAL_PRICE` |
| [plan_product-views.md](products/plan_product-views.md) | Feature | Tracking de vistas (`product_views`, upsert por user/product, skip self) + `/my-history` |
| [plan_scheduled-pauses.md](products/plan_scheduled-pauses.md) | Feature | Pausas programadas: `scheduled_pauses` + calendario + validación en createRent + vista de gestión |
| [plan_provider-statistics.md](products/plan_provider-statistics.md) | Feature | Página `/products/{id}/stats` — plan maestro (ver `statistics/`) |
| [statistics/plan_01-persistence.md](products/statistics/plan_01-persistence.md) | Feature | Stats f1: agregaciones en RentDao/ProductViewDao/ReviewDao + tests |
| [statistics/plan_02-dtos-and-service-contracts.md](products/statistics/plan_02-dtos-and-service-contracts.md) | Feature | Stats f2: DTOs + interfaces de servicio |
| [statistics/plan_03-service-implementation.md](products/statistics/plan_03-service-implementation.md) | Feature | Stats f3: delegaciones + `ProductStatisticsServiceImpl` + tests |
| [statistics/plan_04-controller.md](products/statistics/plan_04-controller.md) | Feature | Stats f4: `ProductStatisticsController` (`GET /products/{id}/stats`) |
| [statistics/plan_05-view.md](products/statistics/plan_05-view.md) | Feature | Stats f5: JSP, CSS, `stat-card.tag`, i18n, link en product-card |
| [statistics/plan_06-frontend-refactor.md](products/statistics/plan_06-frontend-refactor.md) | Refactor | Stats f6: charts side-by-side, i18n FR, tooltips (draft) |
| [statistics/plan_07-design-system-alignment.md](products/statistics/plan_07-design-system-alignment.md) | Refactor | Stats f7: alinear a design-system (quitar HEX/rgba, `.surface-card`, empty states, dark mode) |
| [statistics/plan_08-recordview-layering-and-boolean.md](products/statistics/plan_08-recordview-layering-and-boolean.md) | Refactor | `recordView` → `Boolean`; `getProductDetailAndRecordView`; elimina ciclo ProductService↔ProductViewService |
| [statistics/plan_09-statistics-domain-model.md](products/statistics/plan_09-statistics-domain-model.md) | Refactor | Mover `ProductStatistics`/`MonthlyValue`/`DoughnutSlice` a `models`; modelo absorbe todo el cálculo |
| [plan_replicate-product.md](products/plan_replicate-product.md) | Feature | Replicar publicación: form pre-poblado crea producto nuevo; `@PreAuthorize`; `BaseProductFormController` |
| [fix-replicate-availability-delivery-spots.md](products/fix-replicate-availability-delivery-spots.md) | Bug Fix | La réplica perdía override horario + delivery spots; enhebrarlos form→contrato→`createProduct` |
| [plan_product-pickup-overrides.md](products/plan_product-pickup-overrides.md) | Feature | Override por publicación de pickup address + availability (V36); fallback en service; time-picker 12h |
| [plan_catalog-price-range-filter.md](products/plan_catalog-price-range-filter.md) | Feature | Filtro rango de precio por moneda (USD/ARS/EUR); `PriceRange` + `Map<Currency,PriceRange>`; validación GET |
| [plan_catalog-price-range-bean-validation.md](products/plan_catalog-price-range-bean-validation.md) | Refactor | Regla `min ≤ max` vía Bean Validation (`@ValidPriceRange`, contrato `PriceRangeBounds`); espeja `@ValidDateRange` |
| [plan_blocked-dates-json-cleanup.md](products/plan_blocked-dates-json-cleanup.md) | Refactor | Borrar endpoint muerto `/blocked-dates` + dedup `"[]"` con `JsonUtils.writeArrayOrEmpty` |
| [plan_product-availability-and-delivery.md](products/plan_product-availability-and-delivery.md) | Feature | Plan maestro (6 sub-planes): disponibilidad horaria por publicación + delivery spots texto libre |
| [product-availability-and-delivery/00-index.md](products/product-availability-and-delivery/00-index.md) | Doc | Índice de 6 sub-planes (schema V41 → modelo → servicio → forms → controller → soft delete) |
| [product-availability-and-delivery/soft-delete/00-index.md](products/product-availability-and-delivery/soft-delete/00-index.md) | Refactor | Soft delete de delivery spots (6 sub-planes): columna `active` (V42); DAO + `@Transient`; unicidad en validador |
| [product-availability-and-delivery/refactor-pickup-catalog/00-index.md](products/product-availability-and-delivery/refactor-pickup-catalog/00-index.md) | Refactor | Re-modelado (7 etapas): horario por pickup spot; catálogo `user_delivery_spots` (`PickupSpot`) + puente; V48/V49/V50 con backfill; soft-delete con guard; muro de onboarding (et.07) |
| [fix-replicate-image-blob-heap.md](products/fix-replicate-image-blob-heap.md) | Bug Fix | Replicar cargaba BLOBs al heap (~280 MB → OOM); `copyImage` in-DB; `createProductShell` |
| [fix-b-h3-03-productservice-dead-userservice.md](products/fix-b-h3-03-productservice-dead-userservice.md) | Bug Fix | B-H3-03: quitar `UserService` dead-injected de `ProductServiceImpl` |
| [plan_fix-stale-publication-30day-flag.md](products/plan_fix-stale-publication-30day-flag.md) | Bug Fix | Badge "30+ días sin reservas" se dispara para publicaciones nuevas. 4 opciones; A (guard `MIN(prices.inserted_at)`) |
| [plan_carry-catalog-date-range-to-detail.md](products/plan_carry-catalog-date-range-to-detail.md) | Feature | Rango de fechas del catálogo se traslada y pre-selecciona en el calendario del detalle |
| [plan_product-image-ids.md](products/plan_product-image-ids.md) | Refactor | `Product.images: List<Image>` → `imageIds: List<Long>`; borra `findByProductId`; el agregado nunca lleva bytes |
| [fix-pause-products-without-pickup-spot.md](products/fix-pause-products-without-pickup-spot.md) | Feature/Bug Fix | Nuevo estado `PAUSED_NO_PICKUP_SPOT`; V56 pasa `ACTIVE` sin pickup spot a ese estado (las `PAUSED` quedan); reactivación automática a `ACTIVE` al cargar el punto de retiro (`createFirstPickupSpotWithBackfill`); guards + `MissingPickupSpotException`/409 dedicado (defensa en profundidad). (Email de aviso fuera de alcance) |

---

## `rents/` — Reservas

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_rents-dashboard-tabs.md](rents/plan_rents-dashboard-tabs.md) | Feature | Dashboard con tabs accionables y sub-tabs en "Rechazadas" |
| [plan_rent-reminder-cron.md](rents/plan_rent-reminder-cron.md) | Feature | Cron: mail recordatorio 24hs antes del inicio de la reserva |
| [plan_rents-dashboard-refactor.md](rents/plan_rents-dashboard-refactor.md) | Refactor | Refactor de filtros y layout del dashboard (renter y provider) |
| [plan_disambiguate-expired-rent-status.md](rents/plan_disambiguate-expired-rent-status.md) | Refactor | Desambiguar `RentStatus.EXPIRED` (caducada vs. completada) en manage |
| [plan_rent-controller-preauthorize-cleanup.md](rents/plan_rent-controller-preauthorize-cleanup.md) | Refactor | Quitar checks de ownership en controller que duplican `@PreAuthorize` |
| [plan_fix-wb8-rent-response-form.md](rents/plan_fix-wb8-rent-response-form.md) | Bug Fix | `@RequestParam boolean accepted` → `@Valid RentResponseForm` |
| [fix-rents-audit-v5-findings.md](rents/fix-rents-audit-v5-findings.md) | Bug Fix | Audit V5: lock pesimista anti doble-reserva (M-R7); job `RETURN_PENDING→RETURN_LATE` (C-R10); XSS `data-*` (V-R12) |
| [plan_rent-payment-method-choice.md](rents/plan_rent-payment-method-choice.md) | Feature | Lado reserva del pago por método: detalle muestra métodos del producto; el renter elige cash/transferencia según el **snapshot** del rent (BOTH→elige); gate de aprobación por snapshot; invariante "no borrar CBU" con productos/reservas BT pendientes |
| [plan_rent-pickup-spot-selection.md](rents/plan_rent-pickup-spot-selection.md) | Feature | El renter elige un pickup spot al crear la reserva; se guarda en `rents.pickup_spot_id` (V57); se muestra en la vista de gestión |
| [plan_rent-lifecycle-stage-rename.md](rents/plan_rent-lifecycle-stage-rename.md) | Refactor | Saca ambigüedad Aprobada/Confirmada en la barra de progreso (Aprobada→Aceptada, Confirmada→En alquiler) + agrega 6º nodo "Finalizada" con reseña opcional. Display-only (sin tocar enum/BD); i18n es/en/fr |
| [plan_update-rent-stage-messages.md](rents/plan_update-rent-stage-messages.md) | Refactor | Actualiza mensajes desactualizados de la vista de gestión: título/subtítulo no son por-etapa (provider dice "aceptás o rechazás" siempre) + `action.info`/`accept`/`accepted.contact` saltean el paso de pago y predan pickup spots. Display-only; i18n es/en/fr. Coordinar con el rename de etapas |
| [fix-remove-duplicate-self-provider-validator.md](rents/fix-remove-duplicate-self-provider-validator.md) | Bug Fix | Elimina `@NotSelfProvider`/`NotSelfProviderValidator` (código muerto: `@PreAuthorize canCreateRent` ya deniega antes de que el controller lea el `BindingResult`); deja `RentAccessHandler.canCreateRent` como única fuente de verdad |

---

## `reviews/` — Reseñas

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_product-reviews.md](reviews/plan_product-reviews.md) | Feature | Vista de reseñas de producto (lectura — US1) |
| [plan_review-submission.md](reviews/plan_review-submission.md) | Feature | Envío de reseña por el renter al completar reserva (escritura — US2) |
| [plan_review-rent-association-refactor.md](reviews/plan_review-rent-association-refactor.md) | Refactor | `productId`+`reviewer`+`rentId` → `Rent rent` en `Review`; getters delegantes |
| [plan_product-card-rating.md](reviews/plan_product-card-rating.md) | Feature | Estrellas en `product-card.tag` con `rating`/`ratingCount` `@Formula` (sin migración/N+1/ciclo) |
| [plan_detail-rating-single-source.md](reviews/plan_detail-rating-single-source.md) | Refactor | Eliminar `getAverageRating`; `detail.jsp` usa `publication.rating`/`ratingCount` (`@Formula`) |
| [plan_catalog-rating-sort.md](reviews/plan_catalog-rating-sort.md) | Feature | Sort por avg rating + filtro "N★ o más"; `Integer minRating` en `CatalogCriteria`; SQL subquery |
| [plan_reviewview-temporal-types.md](reviews/plan_reviewview-temporal-types.md) | Refactor | `ReviewView` expone `LocalDateTime` en vez de `String`; formateo `dd/MM/yyyy` al JSP |
| [plan_review-provider-reply.md](reviews/plan_review-provider-reply.md) | Feature | Plan maestro (4 sub-planes): provider responde la reseña desde `manage.jsp` |
| [provider-reply/00-index.md](reviews/provider-reply/00-index.md) | Doc | Índice de los 4 sub-planes de "provider reply to review" |
| [plan_review-photos.md](reviews/plan_review-photos.md) | Feature | PAW20-215: fotos públicas en review; `review_images` (V41) `@ManyToMany @OrderColumn`; DAO 1+1; `@ValidReviewImages` |
| [provider-reply/01-model-and-contracts.md](reviews/provider-reply/01-model-and-contracts.md) | Feature | F1: `Review.addReply`, getters, `ReviewAlreadyRepliedException`, contratos DAO+Service |
| [provider-reply/02-persistence.md](reviews/provider-reply/02-persistence.md) | Feature | F2: V38, paridad schema HSQLDB, `ReviewJpaDao.addReply`, populator, 3 tests |
| [provider-reply/03-service.md](reviews/provider-reply/03-service.md) | Feature | F3: `replyToReview` con guards 404/409, logs, 3 tests sin `verify` |
| [provider-reply/04-controller-form-view.md](reviews/provider-reply/04-controller-form-view.md) | Feature | F4: `ReviewReplyForm`, `POST /rents/{rentId}/review/reply`, render en `manage.jsp`, i18n, handler 409 |

---

## `users/` — Usuarios

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_favourites.md](users/plan_favourites.md) | Feature | Favoritos: guardar publicaciones, vista `/favorites`, indicador en catálogo |
| [plan_availability-time-range.md](users/plan_availability-time-range.md) | Feature | `availabilityTime` → rango `from/to` con validación cross-field |
| [plan_pagination-user-views.md](users/plan_pagination-user-views.md) | Feature | Paginación server-side para `my-listings`, `favorites`, `my-rents`, `my-products-rents` |
| [plan_user-domain-methods-m3.md](users/plan_user-domain-methods-m3.md) | Refactor | Reducir mutación de `User`: 13 setters → 8 métodos de dominio (M3) |
| [plan_payment-method-profile.md](users/plan_payment-method-profile.md) | Feature | Métodos de pago **por publicación** (efectivo/transferencia/ambos): enum `PaymentPreference` + columna en `products` (V52) y snapshot en `rents` (V53); selección al publicar/editar/replicar; CBU del perfil opcional salvo que la publicación ofrezca transferencia. (Elección del inquilino al reservar = plan futuro) |

---

## `locations/` — Locations

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_add-location.md](locations/plan_add-location.md) | Feature | Alta de locations por admin y solicitud por usuario |
| [fix-b-cat-b06-requester-lazy-load.md](locations/fix-b-cat-b06-requester-lazy-load.md) | Bug Fix | B-CAT-B-06: `approve`/`reject` usan `findByIdWithRequester` (JOIN FETCH) para evitar lazy load |
| [fix-m-h3-01-location-conflict-exception.md](locations/fix-m-h3-01-location-conflict-exception.md) | Bug Fix | M-H3-01: `approve`/`reject` lanzan `ConflictException` (409) cuando location no está en PENDING |

---

## `moderation/` — Moderación, reports y audit log

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_admin-moderation-and-reports.md](moderation/plan_admin-moderation-and-reports.md) | Feature | Admin panel (deactivate/reactivate + audit log) + sistema de reports/moderación. Fase-a-fase con review gates |
| [plan_moderation-flow-improvements.md](moderation/plan_moderation-flow-improvements.md) | Feature | 3 mejoras: pausa `UNDER_REVIEW` con snapshot, back-and-forth admin↔provider, `/admin/reports/by-product/{id}`. V31/V32/V33 |
| [plan_account-lifecycle-and-admin-invites.md](moderation/plan_account-lifecycle-and-admin-invites.md) | Bug Fix | Plan maestro (audit admin-panel): R1 desactivación + R2 email guard + R3 token guards + R4 stub + R5 invite stub-row |
| [account-lifecycle/01-deactivation-ux-and-source-badge.md](moderation/account-lifecycle/01-deactivation-ux-and-source-badge.md) | Bug Fix | R1: reactivate envuelve Conflict/Forbidden (A-DEACT1), Demote+Deactivate independientes (M-USR1), badge SELF/ADMIN (M-USR2) |
| [plan_report-detail-investigation-resolve-refactor.md](moderation/plan_report-detail-investigation-resolve-refactor.md) | Refactor | Detalle de reporte: fusiona "Iniciar investigación" + "Resolver", elimina "Levantar", contexto truncado con `<paw:expandable-text>` |
| [fix-my-listings-report-respond-product-card-and-form-css.md](moderation/fix-my-listings-report-respond-product-card-and-form-css.md) | Bug Fix | report-respond: embeber `<paw:product-card>` + `form-control` al textarea (color de error fuera de scope) |
| [plan_admin-reports-date-filter-no-future.md](moderation/plan_admin-reports-date-filter-no-future.md) | Feature | Filtro de fechas `/admin/reports` sin futuras: `allowFuture` en `calendar.tag` + `@PastOrPresentDate` (`ReportFilterDateRangeForm`) |
| [plan_auto-conclude-reports-on-product-deletion.md](moderation/plan_auto-conclude-reports-on-product-deletion.md) | Bug Fix | Al borrar producto se auto-concluyen reportes PENDING; motivos `PROVIDER_DELETED_PRODUCT`/`PRODUCT_DELETED`; `@Lazy ReportService`; V51 |
| [plan_admin-actions-filters.md](moderation/plan_admin-actions-filters.md) | Feature | Filtros en `/admin/actions` (actionType + targetType + rango de fechas) con el estilo visual de `/admin/reports`; 4 pasos bottom-up (DAO→service→controller→JSP), cada uno compila y testea |
| [fix-f20-report-detail-date-formatting.md](moderation/fix-f20-report-detail-date-formatting.md) | Bug Fix | F-20: `fn:substring` de fechas en `report-detail.jsp` → `pawfn:fmtDateTime` (2 líneas: 422, 440) |
| [plan_report-criteria.md](moderation/plan_report-criteria.md) | Refactor | `ReportCriteria` (estilo `CatalogCriteria`): consolida filtros sueltos de `findAll`; agrega búsqueda por título de producto y email del reportante |
| [plan_admin-self-report-conflict-of-interest-guard.md](moderation/plan_admin-self-report-conflict-of-interest-guard.md) | Feature/Security | Un admin que es provider del producto reportado no puede resolver/preguntar/iniciar-revisión/bulk-resolve: `@PreAuthorize` negado (`isProviderOfReport`/`isOwner`) + defensa en profundidad (`ForbiddenException`) + botones deshabilitados con cartel de conflicto de interés en `report-detail.jsp` y `reports-by-product.jsp` |

---

## `ui-ux/` — UI / UX

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_ui-ux-overhaul.md](ui-ux/plan_ui-ux-overhaul.md) | Feature | Revisión integral de UI/UX para Sprint 2 |
| [plan_dark-mode.md](ui-ux/plan_dark-mode.md) | Feature | Modo claro/oscuro con toggle en navbar |
| [plan_implement-currency.md](ui-ux/plan_implement-currency.md) | Prompt | Display de moneda con símbolo ISO fusionado (AR$, US$, €) |
| [plan_view-headers-standardization.md](ui-ux/plan_view-headers-standardization.md) | Refactor | Estandarizar h1, back buttons y spacing; `<paw:back-link>` + `.page-header` |
| [fix-ui-improvements.md](ui-ux/fix-ui-improvements.md) | Bug Fix | 8 fixes UI: `lang=` faltante, hex en JS que rompen dark mode, `loading="lazy"`, dead code |
| [plan_listing-pages-standardization.md](ui-ux/plan_listing-pages-standardization.md) | Refactor | `<paw:empty-state>` unificado, count subtitle alineado, `min-width` de CTAs; catalog + 7 vistas |
| [plan_page-header-count-standardization.md](ui-ux/plan_page-header-count-standardization.md) | Refactor | Mover contador de resultados al `page-header` en 6 páginas; atributos `count`+`countLabel` |
| [plan_back-link-unification.md](ui-ux/plan_back-link-unification.md) | Refactor | Unificar los 4 patrones de "Volver a…": migrar huérfano, `iconClass`, reemplazar `history.back()` |
| [plan_admin-reports-standardization.md](ui-ux/plan_admin-reports-standardization.md) | Refactor | Unificar UI de reportes en 3 superficies: tag `admin-report-item`, `reason-chip`, cards alineadas |
| [plan_standardize-text-inputs.md](ui-ux/plan_standardize-text-inputs.md) | Refactor | Estandarizar text inputs/textareas/selects a `text-input.tag`/`dropdown.tag` con maxlength + placeholder + char counter |
| [plan_migrate-reservation-modal-to-bootstrap.md](ui-ux/plan_migrate-reservation-modal-to-bootstrap.md) | Refactor | Cierra H-44/C-03: migra el único modal legacy (`modal.tag`, reserva) de `.modal-overlay` casero a Bootstrap `.modal` (focus-trap/scroll-lock/Escape gratis); `openModal()` se preserva como API, lógica de sync a `show.bs.modal` |

---

## `tests/` — Mejoras y convenciones de testing

### `tests/persistence/` — DAOs + populator

| Archivo | Tipo | Descripción |
|---|---|---|
| [FOREIGN_KEY_HANDLING.md](tests/persistence/FOREIGN_KEY_HANDLING.md) | Doc | Patrón para tests de DAOs con `REFERENTIAL_INTEGRITY` activado |
| [plan_align-all-persistence-tests.md](tests/persistence/plan_align-all-persistence-tests.md) | Refactor | Alinear todos los tests al template AAA + constantes |
| [plan_align-test-schema-with-flyway.md](tests/persistence/plan_align-test-schema-with-flyway.md) | Refactor | Sincronizar `test/resources/schema.sql` con la última migración Flyway |
| [plan_block-status-fixture-tests.md](tests/persistence/plan_block-status-fixture-tests.md) | Tests | Fixtures + tests para `Block` por estado |
| [plan_complete-user-jdbc-dao-tests.md](tests/persistence/plan_complete-user-jdbc-dao-tests.md) | Tests | Cobertura completa de `UserJdbcDao` |
| [plan_dao-pagination-page-size-2.md](tests/persistence/plan_dao-pagination-page-size-2.md) | Refactor | `PAGE_SIZE = 2` en todos los tests de paginación |
| [plan_exact-collection-assertions-persistence.md](tests/persistence/plan_exact-collection-assertions-persistence.md) | Refactor | Asserts exactos sobre colecciones (no `size + contains`) |
| [plan_exact-page-content-assertions.md](tests/persistence/plan_exact-page-content-assertions.md) | Refactor | Asserts exactos sobre `Page.content` con orden determinístico |
| [plan_exact-reset-token-expiration-assert.md](tests/persistence/plan_exact-reset-token-expiration-assert.md) | Refactor | Asserts exactos para `reset_token_expiration` |
| [plan_exact-token-timestamp-asserts.md](tests/persistence/plan_exact-token-timestamp-asserts.md) | Refactor | Asserts exactos para timestamps de tokens (issued_at / expires_at) |
| [plan_fix-persistence-tests.md](tests/persistence/plan_fix-persistence-tests.md) | Bug Fix | Reparación general de tests rotos |
| [plan_page-size-test-constants.md](tests/persistence/plan_page-size-test-constants.md) | Refactor | Extraer page sizes a constantes de clase |
| [plan_persistence-test-sqlstring-findby-order.md](tests/persistence/plan_persistence-test-sqlstring-findby-order.md) | Refactor | Helper `sqlString()` y orden `WhenExists`/`WhenNotExists` |
| [plan_populator-default-price-invariant.md](tests/persistence/plan_populator-default-price-invariant.md) | Refactor | Invariante: todo `product` del populator tiene default `price` |
| [plan_populator-incremental-ids.md](tests/persistence/plan_populator-incremental-ids.md) | Refactor | IDs incrementales explícitos en `populator.sql` |
| [plan_populator-token-fixtures.md](tests/persistence/plan_populator-token-fixtures.md) | Refactor | Fixtures de tokens (verification + reset) en el populator |
| [plan_product-images-dao-tests.md](tests/persistence/plan_product-images-dao-tests.md) | Tests | Cobertura de `ProductImageDao` |
| [plan_rent-dao-count-status-tests.md](tests/persistence/plan_rent-dao-count-status-tests.md) | Tests | Tests de `countByStatus*` en `RentDao` |
| [plan_resolve-price-product-test-conflicts.md](tests/persistence/plan_resolve-price-product-test-conflicts.md) | Bug Fix | Conflictos cruzados entre tests de Price y Product |
| [plan_review-eligible-rent-negative-tests.md](tests/persistence/plan_review-eligible-rent-negative-tests.md) | Tests | Casos negativos de `findEligibleRentForReview` |
| [plan_review-pagination-test-conventions.md](tests/persistence/plan_review-pagination-test-conventions.md) | Refactor | Convenciones de paginación para tests de Review |
| [plan_test-arrange-value-conventions.md](tests/persistence/plan_test-arrange-value-conventions.md) | Refactor | Convenciones para valores en `Arrange` (placeholders + emails reales) |
| [plan_unit-test-boundaries.md](tests/persistence/plan_unit-test-boundaries.md) | Refactor | Una sola llamada al método bajo test en `Exercise` |
| [plan_user-find-by-ids-tests.md](tests/persistence/plan_user-find-by-ids-tests.md) | Tests | Tests para `UserDao.findByIds` |
| [plan_price-current-by-product-ids-none-match.md](tests/persistence/plan_price-current-by-product-ids-none-match.md) | Tests | `testFindCurrentByProductIdsWhenNoneMatch` con IDs inexistentes |
| [plan_price-find-by-product-id-fields.md](tests/persistence/plan_price-find-by-product-id-fields.md) | Tests | Asserts de fields exactos en `testFindByProductIdWhenExists` |
| [plan_product-find-by-provider-pagination-tests.md](tests/persistence/plan_product-find-by-provider-pagination-tests.md) | Tests | Paginación de `ProductJdbcDao.findByProvider` alineada a docs |
| [plan_reduce-product-populator-fixtures.md](tests/persistence/plan_reduce-product-populator-fixtures.md) | Refactor | Quitar fixtures redundantes de products y renumerar IDs |
| [plan_reorder-price-populator-fixtures.md](tests/persistence/plan_reorder-price-populator-fixtures.md) | Refactor | Reordenar `prices` por `product_id` con IDs incrementales |
| [fix-b01-rent-jdbc-dao-test-stub.md](tests/persistence/fix-b01-rent-jdbc-dao-test-stub.md) | Bug Fix | B-01: eliminar `RentJdbcDaoTest.java` — stub de 5 líneas, basura commiteada |

### `tests/services/` — Mockito

| Archivo | Tipo | Descripción |
|---|---|---|
| [prompt_service-tests-plan.md](tests/services/prompt_service-tests-plan.md) | Prompt | Prompt para producir el plan de tests de servicios |
| [plan_product-service-tests.md](tests/services/plan_product-service-tests.md) | Tests | Cleanup + cobertura de `ProductServiceImplTest` |
| [product-service-tests.md](tests/services/product-service-tests.md) | Doc | Qué cubre cada test de `ProductServiceImplTest` |

---

## `audits/` — Auditorías

> Detalle completo en [`audits/README.md`](../audits/README.md).

### Documentación

| Archivo | Tipo | Descripción |
|---|---|---|
| [audits/README.md](../audits/README.md) | Doc | Cómo navegar las auditorías |
| [audits/AUDIT_GUIDE.md](../audits/AUDIT_GUIDE.md) | Doc | Guía canónica de cómo escribir un dictamen / changelog |

### `audits/1eraEntrega/`

| Versión | Tipo | Reporte |
|---|---|---|
| **directives** | Doc | [`directives.md`](audits/1eraEntrega/directives.md) — directivas del corrector para TP1 |
| **V1** | Dictamen forense | [`V1/meta/TODO_1eraEntrega.md`](audits/1eraEntrega/V1/meta/TODO_1eraEntrega.md) (6 crít · 9 altos · 19 medios/bajos) |
| **V2** | Re-auditoría overseer | [`V2/TODO_1eraEntrega.md`](audits/1eraEntrega/V2/TODO_1eraEntrega.md) + [`CHANGELOG.md`](audits/1eraEntrega/V2/CHANGELOG.md) |
| **V3** | Re-auditoría + dynamic | [`V3/TODO_1eraEntrega.md`](audits/1eraEntrega/V3/TODO_1eraEntrega.md) |
| **corrector-runs/2026-05-03** | `/corrector-eyes` (5 capas) | [`consolidated.md`](audits/1eraEntrega/corrector-runs/2026-05-03/consolidated.md) — 21 graves · 40 código · 53 advertencias |

### `audits/2daEntrega/`

**Estado vivo:** [`ESTADO.md`](audits/2daEntrega/ESTADO.md) — 50 pendientes (0 crít · 3 altos · 34 medios · 13 bajos) + 15 cerrados. Dictámenes originales en [`archive/`](audits/2daEntrega/archive/).

| Doc | Tipo | Contenido |
|---|---|---|
| [`V8/TODO_2daEntrega.md`](audits/2daEntrega/V8/TODO_2daEntrega.md) | Dictamen general | **V8 (2026-06-10, doble pasada 9 vertical + 8 horizontal, 17 agentes):** auditoría general independiente sobre HEAD `8329f5a2`, foco reincidencias TP1 Grupo 10 + trampas TP2. Veredicto **listo para entregar**: lo grave dio limpio (0 XSS/ownership-en-service/N+1/verify/keys-i18n-faltantes/versiones-en-hijos). Único ALTO = `S1` (status sin whitelist, plan en `alta/plan_1_S1.md`). 7 medios (M-W1 409→error/400, T-DATE-01, M-PS-01, T-10, I-01 + N-04/M-R2) · ~15 bajos. Cierra S2/F-40/N-02/T1/T2/N-MOD-10. Descarta M-R1. Build verde (960 tests) |
| [`V7/TODO_2daEntrega.md`](audits/2daEntrega/V7/TODO_2daEntrega.md) | Meta-dictamen | **V7 (2026-06-09, Fable 5):** meta-auditoría de cruce. Re-verifica los 13 abiertos de `ESTADO.md` (**13/13 STALE**) + los 47+26 de V6 (ola de fixes cerró ~30; **único ALTO abierto = `S1`** status sin whitelist). Net-new: 0 crít · 0 alto · 4 medios · 6 bajos (trampas TP2 limpias). Top net-new: N-02 reservas rechazadas bloquean fechas, N-01 ACL imágenes en service, N-03/N-04 paridad schema. Build verde (911 tests) |
| [`V7-fixes/TESTING.md`](audits/2daEntrega/V7-fixes/TESTING.md) | Testing (vivo) | Guía acumulativa de testeo de los fixes H-xx (Tiers 0–3 sin asignar, bloques B/C/E/H/G/I/J/K/L/M): qué cambió por bloque, comandos de test, prueba manual, refutados con evidencia |
| [`V6/TODO_2daEntrega.md`](audits/2daEntrega/V6/TODO_2daEntrega.md) | Dictamen (vivo) | **V6 (2026-06-09):** verifica los 81 ítems del FIX-PLAN (52 OK · 26 abiertos · 3 ya-resueltos · **0 falsos-cierres**) + auditoría independiente (47 hallazgos nuevos: 1 ALTO `POST /products/{id}/status` arbitrario, 22 medios, 24 bajos). 24 agentes + verificación adversarial. Build verde (852 tests) |
| [`FIX-PLAN_PRE-ENTREGA.md`](audits/2daEntrega/FIX-PLAN_PRE-ENTREGA.md) | Fix-plan | 81 fixes (F-01…F-81) consolidados para pre-entrega; estado real verificado en V6 |
| [`V5/TODO_2daEntrega.md`](audits/2daEntrega/V5/TODO_2daEntrega.md) | Dictamen | V5 (2026-06-03): 9 verticales + 8 horizontales; base del FIX-PLAN |
| [`ESTADO.md`](audits/2daEntrega/ESTADO.md) | Audit (vivo) | Pendientes por severidad + cerrados; consolidación V1→V4 |
| [`plans/`](audits/2daEntrega/plans/) | Planes vigentes | Fixes pendientes paso-a-paso (A-14 `product_images`, L-01 `BlockJpaDao` cross-aggregate, F-07 `addImages` race) |
| [`archive/`](audits/2daEntrega/archive/) | Histórico | Dictámenes `V1_`–`V4_`, `V2_reverificacion`, `V3_inventario`, `plans-closed/` |

### `audits/ad-hoc/` — Auditorías one-off

| Archivo | Descripción |
|---|---|
| [commit_617aa238.md](audits/ad-hoc/commit_617aa238.md) | Audit del commit "Change Publication to Product" |
| [hibernate-jpa-migration-audit.md](audits/ad-hoc/hibernate-jpa-migration-audit.md) | Migración JDBC→JPA vs trampas TP2. 14/14 DAOs OK. 4 hallazgos: `H-OSIV`, `H-COUNT`, `C-STALETEST`, `C-STALETODO` |
| [css-end-to-end-audit.md](audits/ad-hoc/css-end-to-end-audit.md) | CSS end-to-end (2026-06-02). 3 críticos resueltos. Abiertos: C-03/C-04/A-01..A-05/M-01..M-06 (deuda de diseño) |
| [controllers_business-logic.md](audits/ad-hoc/controllers_business-logic.md) | Scan focalizado de lógica de negocio en controllers |
| [corrector-eyes-sprint2-DISCARDED.md](audits/ad-hoc/corrector-eyes-sprint2-DISCARDED.md) | `/corrector-eyes` asumiendo Sprint 2 — descartada (entrega activa era TP1) |
| [replicate-delete-slowness-solution.md](audits/ad-hoc/replicate-delete-slowness-solution.md) | Fix "duplicar/eliminar lentos": BLOBs al heap (~280 MB → OOM). `copyImage` in-DB + `findByProductId` id-only |
| [rent-lifecycle-backend-audit.md](audits/ad-hoc/rent-lifecycle-backend-audit.md) | Ciclo de vida de Rent: transiciones, race conditions, idempotencia del cron, estados huérfanos, gaps de tests |
| [admin-panel-and-deactivation-audit.md](audits/ad-hoc/admin-panel-and-deactivation-audit.md) | Admin panel + invites ADMIN + soft-delete. 22 hallazgos (0 crít · 5 altos · 11 medios · 6 bajos). `adminForce*` sin guard, CSRF disabled |
| [pickup-spots-flow/V1/TODO_pickup-spots-flow.md](audits/ad-hoc/pickup-spots-flow/V1/TODO_pickup-spots-flow.md) | Flujo pickup spots (refactor 01–09) + muro onboarding. 6 agentes. 0 crít · 0 alto · 5 medios · 13 bajos. Top: V-02, S-01, A-01 |
| [pickup-spots-flow/V2/TODO_pickup-spots-flow.md](audits/ad-hoc/pickup-spots-flow/V2/TODO_pickup-spots-flow.md) | V2 edge cases (6 agentes adversariales). 0 crít · 1 alto (CSRF) · 11 medios · 12 bajos. Top: A-02 0-spots reservable, A-03, A-01, F-01 unicidad |

### `audits/prompts/`

| Archivo | Descripción |
|---|---|
| [logging-audit.md](audits/prompts/logging-audit.md) | Prompt para auditar el logging del repo |
