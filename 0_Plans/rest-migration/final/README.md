# Entrega final — REST + SPA (set consolidado)

> Set **lean y post-consulta** para la migración a **API REST (Jersey) + SPA React**. **Supersede** a `../plans/` (que se escribió con 14 preguntas abiertas ya resueltas por la consulta del 2026-07-02). **Endurecido el 2026-07-03** por la sesión Fable 5: re-auditoría con verificación adversarial de `00`/`01`/`02`, creación de `03`/`04`/`05`, y todas las decisiones cerradas. *(Nota 2026-07-25 — F0 · G-07: los registros de esa sesión, `SESSION_fable5-hardening.md` y `_CHANGELOG-fable5.md`, nunca llegaron a commitearse y se perdieron; sus decisiones quedaron integradas en `00`/`04`/`05`.)*

## Los 7 documentos (+2 auxiliares)

| # | Documento | Qué es | Cuándo |
|---|---|---|---|
| **00** | [`00-decisiones-y-convenciones.md`](00-decisiones-y-convenciones.md) | **El contrato (SSOT).** Verbos/códigos, HATEOAS, paginación, auth stateless, reset token-temporal, reglas por recurso, CORS, cache, errores (+`errorCode`), testing. Orden de autoridad de fuentes y las preguntas cerradas (P1–P15) | **Leer primero.** Los demás lo citan (`00 §X`) y no lo repiten |
| **01** | [`01-backend-rest-api.md`](01-backend-rest-api.md) | **Backend** (teoría + pasos). Infra Jersey → JWT → DTOs/HATEOAS/ExceptionMappers → rollout de los **~96 endpoints reales** en 5 olas, reconciliado a la consulta y **cruzado contra el código** (firmas de servicios verificadas; cambios de servicio permitidos listados en §0) | Al construir la API |
| **02** | [`02-react-spa.md`](02-react-spa.md) | **⚠️ Referencia conceptual (degradado 2026-07-25, G-04 — ante conflicto mandan 05/00/04).** SPA React (fases A–I): la teoría de cada fase del andamiaje | Solo como explicación; los pasos van por `05` |
| **03** | [`03-frontend-design-system.md`](03-frontend-design-system.md) | **Design system del front actual (SSOT verificado):** tokens light+dark exactos, los 54 tags → componentes React con props, patrones JS/UX de paridad, i18n (1774 claves, split SPA/backend), a11y, y fix-list de 28 ítems del front actual (no aplicada) | La SPA reproduce el diseño desde acá, sin abrir JSPs |
| **04** | [`04-frontend-transfer-spec.md`](04-frontend-transfer-spec.md) | **Transfer spec pantalla por pantalla** (36 pantallas): JSP → ruta React → componentes → endpoints → estado-en-URL → forms → i18n → paridad no obvia → tests. + 12 estándares React duros + **27 decisiones de integración (D-01..D-27)** que cierran toda open question | El contenido de cada pantalla de la SPA |
| **05** | [`05-execution-runbook.md`](05-execution-runbook.md) | **Runbook del ejecutor:** 141 pasos atómicos en 4 partes (infra/JWT/mappers · rollout por ola · andamiaje SPA · pantallas+i18n+cache+tests), cada uno con done-test ejecutable, dependencias y rollback. **Cero decisiones abiertas** | **El punto de entrada del ejecutor (Opus).** Los demás docs son su material de referencia |
| **06** | [`06-orquestacion-frontend-e2e.md`](06-orquestacion-frontend-e2e.md) | **Orquestación E2E del tramo frontend** multi-sesión/multi-modelo: gaps de Fase 0 (G-01..G-09), jerarquía de modelos, pipeline F0–F7 mock-first (MSW), protocolo de autofeed (`EXEC_STATE.md` + handoffs) | Para ejecutar el tramo frontend del runbook |
| — | [`_ANEXO-reconciliacion-port.md`](_ANEXO-reconciliacion-port.md) | Reconciliación port `rts-react` ↔ runbook (G-01): por componente, el delta para adaptarlo a producción (i18n, `<Link>`, `ErrorDto`, `domain.ts`) | Al ejecutar S-F*.0 |
| — | [`_ANEXO-endpoints-inventory.md`](_ANEXO-endpoints-inventory.md) | Inventario de los endpoints reales del repo cruzado contra la tabla de rollout de `01 §5` (reconstruido 2026-07-25) | Referencia de cobertura |
| — | [`EXEC_STATE.md`](EXEC_STATE.md) | Estado vivo del pipeline: una fila por paso del runbook (TODO/DOING/DONE/BLOCKED + commit) | Leer ANTES de tocar nada; actualizar al cerrar cada paso |

## Orden de trabajo

```
Ejecutor:   05 (runbook) de punta a punta — Parte I → II → III → IV, checkpoint a checkpoint.
Referencia: 00 (contrato) · 01 §5 (endpoints) · 03 (diseño) · 04 (pantallas) — según lo cite cada paso.
```

1. El ejecutor arranca por **`05`** y no sale de ahí: cada paso cita la sección de referencia exacta.
2. Backend y SPA se intercalan por ola (terminar `B3.n` → construir `S-Fn`) — cada vertical queda demostrable de punta a punta.
3. **Corte mínimo demostrable = olas 0–3** (auth + catálogo + reserva + moderación). Paridad total = todas las filas (`00 §12 P14`).

## Decisiones de trabajo (tomadas)

- **Supersede** los planes viejos (`../plans/` + `../swagger-ui/` — no se borran; quedan como histórico; sus decisiones de `PUT`/`forwardOn404` están superadas).
- **Fuente canónica ante conflicto:** nuestra consulta (`sources/consulta-api-rest-entrega-final.md`); el corpus de correcciones como nota de defensa. Todos los conflictos están anotados inline con "⚠ Conflicto de fuentes" y su reconciliación.
- **Tail (cerrado en F0, 2026-07-25):** la fix-list del front (`03 §8`) quedó triageada en [`_ANEXO-reconciliacion-port.md` §5](_ANEXO-reconciliacion-port.md) (paquete CSS `S-B.4b` + guidance; el resto muere con la SPA o ya está resuelto en el port). El OpenAPI fue **regenerado fiel al contrato** desde `01 §5`: [`../swagger-ui/openapi.yaml`](../swagger-ui/openapi.yaml) (30 paths · 49 operaciones · 35 schemas, cobertura 77/77 verificada).

## Material de apoyo (no se re-genera acá)
- `../swagger-ui/` + `../plans/API_DOCUMENTATION.md` — OpenAPI + contrato viejo (superseded; útil solo como referencia del mapeo old→new).
- Fuentes wiki: `sources/consulta-api-rest-entrega-final.md`, `sources/correcciones-finales-defensa.md`, `concepts/rest-api-jersey.md`, `concepts/spa-frontend.md`, `analyses/estado-api-rest-repo.md`.
