# legacy-plans/ — Archivo de planes (congelado)

**Archivado el 2026-07-25.** Acá viven los planes, auditorías y documentos de la aplicación
**Spring MVC + JSP** que se entregó en TP1/TP2 y que hoy vive congelada en la rama `legacy-jsp`
del repo. Se conservan por **trazabilidad y para la defensa** — muestran el diseño, las decisiones
y las correcciones de cada feature.

## Reglas

1. **Esta carpeta no recibe planes nuevos.** Todo plan nuevo va en una carpeta viva del root de
   `0_Plans/` y se registra en [`../CATALOG.md`](../CATALOG.md).
2. **Estos documentos no se actualizan.** Si un plan viejo necesita continuación, se escribe uno
   nuevo bajo una carpeta viva que lo referencie.
3. Son **solo lectura**: describen el estado del código al momento de escribirse, no el actual.

## Índice

[`CATALOG-legacy.md`](CATALOG-legacy.md) — el catálogo histórico completo, con una fila por plan.
Es la foto del `CATALOG.md` del root justo antes del archivado, con los links ya reapuntados.

## Contenido

| Carpeta | Qué hay |
|---|---|
| [`audits/`](audits/) | Dictámenes TP1 (`1eraEntrega/` V1–V3 + corrector-runs) y TP2 (`2daEntrega/` V5–V8 + `ESTADO.md`), auditorías `ad-hoc/` y `prompts/` de auditoría |
| [`products/`](products/) | Publicaciones, imágenes, catálogo, filtros, estadísticas, pickup spots, réplica |
| [`rents/`](rents/) | Reservas: dashboard, ciclo de vida, recordatorios, métodos de pago |
| [`reviews/`](reviews/) | Reseñas: lectura, envío, rating en cards, respuesta del provider, fotos |
| [`prices/`](prices/) | Precios fluctuantes, precio efectivo, endpoint de cotización |
| [`users/`](users/) · [`auth/`](auth/) | Favoritos, paginación de vistas de usuario, métodos de pago; autenticación, recuperación, rol admin |
| [`locations/`](locations/) · [`moderation/`](moderation/) | Alta de locations; panel admin, reports, audit log |
| [`persistence/`](persistence/) | Migraciones JDBC → JPA/Hibernate DAO por DAO |
| [`cross-cutting/`](cross-cutting/) | Refactors cross-módulo: error handling, `@PreAuthorize`, email async, paginación |
| [`tests/`](tests/) | Convenciones y planes de tests de persistencia y servicios |
| [`ui-ux/`](ui-ux/) | Dark mode, estandarización de headers, listados, inputs, modales |
| [`sprint-6/`](sprint-6/) | Sprint 6 agrupado por feature (A–G) con el índice maestro |
| [`demo-prep/`](demo-prep/) | Guion de demo + dossier técnico por feature para el Q&A |
| [`rest-migration/plans/`](rest-migration/plans/00-index.md) | Diseño previo de la migración REST — **superseded** el 2026-07-02 por [`../rest-migration/PLAN_MAESTRO.md`](../rest-migration/PLAN_MAESTRO.md) |

## Qué NO está acá (sigue vivo en el root)

- [`../rest-migration/`](../rest-migration/PLAN_MAESTRO.md) — la migración final en curso (`final/`, `swagger-ui/`, operativa del repo)
- [`../audits/`](../audits/README.md) — `ADJUDICACIONES.md` + `AUDIT_GUIDE.md`, y los dictámenes nuevos
- [`../design-sync/`](../design-sync/plan_hallazgos-app-desde-design-sync.md) — el backlog vivo de fixes sugeridos (tabla `S-nn`)
- [`../claude-harness/`](../claude-harness/README.md) — tooling y reglas operativas de sesión
- [`../BUGS.md`](../BUGS.md) — ledger de bugs
