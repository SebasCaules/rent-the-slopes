# ad-hoc/ — Auditorías one-off

Auditorías que no corresponden a una entrega completa: revisiones de un commit puntual, refactor aislado, scan focalizado, o reportes descartados.

## Inventario

| Archivo | Tipo | Descripción |
|---|---|---|
| [`commit_617aa238.md`](commit_617aa238.md) | Audit de commit | Revisión exhaustiva del commit "Change Publication to Product" |
| [`controllers_business-logic.md`](controllers_business-logic.md) | Scan focalizado | Audit de lógica de negocio dentro de controllers |
| [`corrector-eyes-sprint2-DISCARDED.md`](corrector-eyes-sprint2-DISCARDED.md) | **Descartada** | Pasada inicial de `/corrector-eyes` asumiendo Sprint 2 — descartada porque la entrega activa es TP1. Reemplazada por [`../1eraEntrega/corrector-runs/2026-05-03/`](../1eraEntrega/corrector-runs/2026-05-03/) |
| [`hibernate-jpa-migration-audit.md`](hibernate-jpa-migration-audit.md) | Scan focalizado | DICTAMEN forense de toda la migración JDBC→JPA/Hibernate cruzado con `docs/correcciones-cohorte.md §4`. Veredicto: migración completa (14/14 DAOs) y de calidad alta — evita todas las trampas TP2 (cero EAGER, modelo 1+1, `@Async`/cron sin lazy, OR parentizado, FK como entidad, `em.flush` en DAO, `hbm2ddl=validate`, paridad de schema). 4 hallazgos (0 crít · 0 alto · 2 medios · 2 bajos): H-OSIV (`OpenEntityManagerInViewFilter` enmascara N+1), H-COUNT (`ProductJpaDao.findByCriteria` infla `totalCount` con filtro de moneda), C-STALETEST (`RentJdbcDaoTest` stub muerto), C-STALETODO (TODO obsoleto en `ImageJpaDao`) |
| [`css-end-to-end-audit.md`](css-end-to-end-audit.md) | Scan focalizado | Auditoría CSS end-to-end (Lyra, 2026-06-02) de los 28 archivos `css/`, 49 `.tag` y vistas. Diagnostica los 3 síntomas reportados (cache, modales, render inconsistente). **3 críticos YA resueltos** (C-01 cache busting, C-02 markup de `modal.tag`, A-03 borrado de `styles.css`) vía [`../../cross-cutting/fix-static-asset-cache-busting.md`](../../cross-cutting/fix-static-asset-cache-busting.md). **Quedan abiertos**: C-03 (dual modal legacy/Bootstrap), C-04 (orden de carga no determinístico), A-01 (rgba/HEX hardcoded fuera de `colors.css`), A-02/M-06 (escala de z-index + `calendar.tag` seteando z-index por JS), A-04 (Bootstrap CDN sin SRI), A-05 (patrón "dos pasadas"), M-01..M-05. Movida del root del repo (era huérfana) |

## Convención

- Nombre del archivo: descriptivo, sin prefijo `audit_` (ya está en la carpeta).
- Audits descartadas: sufijo `-DISCARDED` y nota en este README explicando por qué.
