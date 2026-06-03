# ad-hoc/ — Auditorías one-off

Auditorías que no corresponden a una entrega completa: revisiones de un commit puntual, refactor aislado, scan focalizado, o reportes descartados.

## Inventario

| Archivo | Tipo | Descripción |
|---|---|---|
| [`commit_617aa238.md`](commit_617aa238.md) | Audit de commit | Revisión exhaustiva del commit "Change Publication to Product" |
| [`controllers_business-logic.md`](controllers_business-logic.md) | Scan focalizado | Audit de lógica de negocio dentro de controllers |
| [`corrector-eyes-sprint2-DISCARDED.md`](corrector-eyes-sprint2-DISCARDED.md) | **Descartada** | Pasada inicial de `/corrector-eyes` asumiendo Sprint 2 — descartada porque la entrega activa es TP1. Reemplazada por [`../1eraEntrega/corrector-runs/2026-05-03/`](../1eraEntrega/corrector-runs/2026-05-03/) |
| [`hibernate-jpa-migration-audit.md`](hibernate-jpa-migration-audit.md) | Scan focalizado | DICTAMEN forense de toda la migración JDBC→JPA/Hibernate cruzado con `docs/correcciones-cohorte.md §4`. Veredicto: migración completa (14/14 DAOs) y de calidad alta — evita todas las trampas TP2 (cero EAGER, modelo 1+1, `@Async`/cron sin lazy, OR parentizado, FK como entidad, `em.flush` en DAO, `hbm2ddl=validate`, paridad de schema). 4 hallazgos (0 crít · 0 alto · 2 medios · 2 bajos): H-OSIV (`OpenEntityManagerInViewFilter` enmascara N+1), H-COUNT (`ProductJpaDao.findByCriteria` infla `totalCount` con filtro de moneda), C-STALETEST (`RentJdbcDaoTest` stub muerto), C-STALETODO (TODO obsoleto en `ImageJpaDao`) |

## Convención

- Nombre del archivo: descriptivo, sin prefijo `audit_` (ya está en la carpeta).
- Audits descartadas: sufijo `-DISCARDED` y nota en este README explicando por qué.
