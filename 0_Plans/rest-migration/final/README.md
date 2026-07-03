# Entrega final — REST + SPA (set consolidado)

> Set **lean y post-consulta** para la migración a **API REST (Jersey) + SPA React**. **Supersede** a `../plans/` (que se escribió con 14 preguntas abiertas ya resueltas por la consulta del 2026-07-02). Empezar por acá.

## Los 3 documentos

| # | Documento | Qué es | Cuándo |
|---|---|---|---|
| **00** | [`00-decisiones-y-convenciones.md`](00-decisiones-y-convenciones.md) | **El contrato (SSOT).** Todas las reglas resueltas: verbos/códigos, HATEOAS, paginación, auth stateless, reset token-temporal, reglas por recurso, cache, errores, testing + orden de autoridad de fuentes y las 14 preguntas ya cerradas. | **Leer primero.** Los otros dos lo citan (`00 §X`) y no lo repiten. |
| **01** | [`01-backend-rest-api.md`](01-backend-rest-api.md) | **Backend** (teoría + pasos). Infra Jersey → JWT stateless → DTOs/HATEOAS/ExceptionMappers → rollout de recursos en 5 olas. Tabla de endpoints **reconciliada a la consulta** (todo `PATCH`). Refs reales del repo. Checkpoints con `curl`. | Al construir la API. |
| **02** | [`02-react-spa.md`](02-react-spa.md) | **SPA React** (pasos auto-chequeantes). Módulo Maven + `frontend-maven-plugin` → Vite → cliente TanStack → auth → routing/deep-linking → migración pantalla por pantalla → i18n → cache → tests. Un ✅ checkpoint por fase. | Al construir el front (olas espejo del backend). |

## Próximo paso planificado

- [`SESSION_fable5-hardening.md`](SESSION_fable5-hardening.md) — **plan de sesión (5h, Fable 5)** para endurecer este set: re-auditar+corregir `00`/`01`/`02`, blindar el frontend (crea `03` design-system + `04` transfer-spec JSP→React) y producir `05` runbook de "soldado ciego" para el ejecutor Opus. Pegarlo entero al iniciar una sesión fresca. Regla del 95%: F0-F5 = core, el resto es tail descartable.

## Orden de trabajo

```
00 (contrato) → 01 Fase 0 infra → 01 Fase 1 auth → 01 Fase 2 DTOs/mappers
            → [01 Ola N  ⇄  02 Fase F pantalla N]  (backend y front de cada vertical, en espejo)
```
1. Leer `00` entero (es el contrato; fija las decisiones que condicionan todo).
2. Backend Fases 0–2 (infra/auth/DTOs) **antes** de cualquier pantalla.
3. Por vertical: migrar la ola del backend (`01 §5`) y **después** su pantalla en el SPA (`02 §F`). No construir una pantalla cuya API no esté lista.
4. **Corte mínimo demostrable = olas 0–3** (auth + catálogo + reserva + moderación). Paridad total = todas las filas.

## Decisiones de trabajo (defaults tomados — confirmar con el equipo)

- **Supersede** los planes viejos (no se borran; quedan como histórico).
- **Alcance:** olas 0–3 como mínimo; el modelo cubre el 100% y se ordena por dependencia.
- **Fuente canónica ante conflicto:** nuestra consulta (`sources/consulta-api-rest-entrega-final.md`); el corpus de correcciones se cita como nota de defensa. Único conflicto real: mecanismo de disparo del reset de password (`00 §7`).

## Material de apoyo (no se re-genera acá)
- `../swagger-ui/` + `../plans/API_DOCUMENTATION.md` — OpenAPI + contrato viejo. Útil como referencia del mapeo old→new, **pero** sus decisiones de `PUT`/`forwardOn404`/preguntas-abiertas están superadas por `00`. Si se quiere un OpenAPI fiel al contrato nuevo, regenerarlo desde `01 §5` (fuera de alcance de este set).
- Fuentes wiki: `sources/consulta-api-rest-entrega-final.md`, `sources/correcciones-finales-defensa.md`, `concepts/rest-api-jersey.md`, `concepts/spa-frontend.md`, `analyses/estado-api-rest-repo.md`.
