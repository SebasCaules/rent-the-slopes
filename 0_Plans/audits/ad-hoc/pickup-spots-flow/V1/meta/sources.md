# Metodología — Auditoría pickup-spots-flow V1

- **Skill:** `/forensic-audit` (El Auditor)
- **Branch / commit:** `product-views-locations` @ `6deca336`
- **Scope:** flujo nuevo de pickup spots (refactor `refactor-pickup-catalog/` etapas 01–09) + chequeo de onboarding "usuario sin pickup spot pero con publicaciones anteriores" (plan 09). Diff vs `main`.
- **Agentes:** 6 verticales en paralelo
  1. Schema & Migrations (V48/V49/V50, schema.sql, populator)
  2. Model & Persistence (PickupSpot/ProductPickupSpot/@IdClass, DAOs, tests JPA)
  3. Services (PickupSpotService, ProductPickupSpotService, ProductService backfill/gate, tests Mockito)
  4. **Onboarding Wall (foco del usuario)** — policy/interceptor/setup controller, predicado, lockout, IDOR
  5. Controllers, Forms & Validation (ownership @PreAuthorize, validators, GlobalExceptionHandler)
  6. Views, i18n & Assets (XSS, c:out/c:url/spring:message, dark mode, 3 bundles)
- **Build:** `mvn clean test` → BUILD SUCCESS (exit 0).
- **Resultado:** 0 CRÍTICA · 0 ALTA · 5 MEDIA · 13 BAJA. Sin planes en `critica/`/`alta/` (no aplican).
- **Canon consultado:** `docs/*.md` (importados en CLAUDE.md), `docs/hibernate-migration.md`, `docs/design-system.md`, planes 00-index/07/09 del refactor.
