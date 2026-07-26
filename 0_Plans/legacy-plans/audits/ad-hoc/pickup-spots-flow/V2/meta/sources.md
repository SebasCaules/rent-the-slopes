# Metodología — Auditoría pickup-spots-flow V2 (edge cases)

- **Skill:** `/forensic-audit` (El Auditor) — pasada V2, profundización de V1.
- **Branch / commit:** `product-views-locations` @ `6deca336` **+ working tree sin commitear** (rediseño del muro: `setup.jsp`, `onboarding.css`, `colors.css`, 10 i18n keys/bundle).
- **Foco:** edge cases y correctitud de flujo end-to-end (concurrencia, nulos/vacíos, soft-delete, migración, reserva↔spots, entrada límite/maliciosa). NO convenciones (cubiertas en V1).
- **6 agentes adversariales por flujo:**
  1. Publicar/Editar/Replicar + selección de spots
  2. Catálogo /profile (CRUD) + guard último spot + soft-delete
  3. **Muro de onboarding + migración/backfill (foco del usuario)**
  4. Reserva ↔ detalle ↔ consistencia de spots
  5. Persistencia: `syncOfferedSpots` diff + guard + concurrencia + SQL
  6. Validación/seguridad bajo entrada límite + i18n 3 bundles
- **Resultado:** 0 CRÍT · 1 ALTA (CSRF heredado) · 11 MEDIA · 12 BAJA · ~40 edge cases OK.
- **Build:** `mvn clean test` verde.
- **Nota de método:** resolví una contradicción cross-agente sobre `countProductsOfferingOnlySpot` (¿filtra DELETED?) leyendo la query directamente — no filtra (A-01); esto reduce la reachability del escape del muro (A-06 → hardening, no bug activo). Bajé honestamente A-01-muro de ALTA (propuesta de un agente) a MEDIA.
- **Top 4 fixes:** A-02 (producto 0-spots reservable), A-03 (manage sin punto de retiro), A-01 (guard cuenta DELETED), F-01 (unicidad perdida).
