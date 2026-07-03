# Entrega final — REST + SPA (set consolidado)

> Set **lean y post-consulta** para la migración a **API REST (Jersey) + SPA React**. **Supersede** a `../plans/` (que se escribió con 14 preguntas abiertas ya resueltas por la consulta del 2026-07-02). **Endurecido el 2026-07-03** por la sesión Fable 5 ([`SESSION_fable5-hardening.md`](SESSION_fable5-hardening.md)): re-auditoría con verificación adversarial de `00`/`01`/`02`, creación de `03`/`04`/`05`, y todas las decisiones cerradas — ver [`_CHANGELOG-fable5.md`](_CHANGELOG-fable5.md).

## Los 6 documentos (+2 auxiliares)

| # | Documento | Qué es | Cuándo |
|---|---|---|---|
| **00** | [`00-decisiones-y-convenciones.md`](00-decisiones-y-convenciones.md) | **El contrato (SSOT).** Verbos/códigos, HATEOAS, paginación, auth stateless, reset token-temporal, reglas por recurso, CORS, cache, errores (+`errorCode`), testing. Orden de autoridad de fuentes y las preguntas cerradas (P1–P15) | **Leer primero.** Los demás lo citan (`00 §X`) y no lo repiten |
| **01** | [`01-backend-rest-api.md`](01-backend-rest-api.md) | **Backend** (teoría + pasos). Infra Jersey → JWT → DTOs/HATEOAS/ExceptionMappers → rollout de los **~96 endpoints reales** en 5 olas, reconciliado a la consulta y **cruzado contra el código** (firmas de servicios verificadas; cambios de servicio permitidos listados en §0) | Al construir la API |
| **02** | [`02-react-spa.md`](02-react-spa.md) | **SPA React** (fases A–I auto-chequeantes): módulo Maven → Vite → cliente TanStack → auth → routing/deep-linking → pantallas → i18n → cache → tests | El andamiaje del front |
| **03** | [`03-frontend-design-system.md`](03-frontend-design-system.md) | **Design system del front actual (SSOT verificado):** tokens light+dark exactos, los 54 tags → componentes React con props, patrones JS/UX de paridad, i18n (1774 claves, split SPA/backend), a11y, y fix-list de 28 ítems del front actual (no aplicada) | La SPA reproduce el diseño desde acá, sin abrir JSPs |
| **04** | [`04-frontend-transfer-spec.md`](04-frontend-transfer-spec.md) | **Transfer spec pantalla por pantalla** (36 pantallas): JSP → ruta React → componentes → endpoints → estado-en-URL → forms → i18n → paridad no obvia → tests. + 12 estándares React duros + **27 decisiones de integración (D-01..D-27)** que cierran toda open question | El contenido de cada pantalla de la SPA |
| **05** | [`05-execution-runbook.md`](05-execution-runbook.md) | **Runbook del ejecutor:** 141 pasos atómicos en 4 partes (infra/JWT/mappers · rollout por ola · andamiaje SPA · pantallas+i18n+cache+tests), cada uno con done-test ejecutable, dependencias y rollback. **Cero decisiones abiertas** | **El punto de entrada del ejecutor (Opus).** Los demás docs son su material de referencia |
| — | [`_ANEXO-endpoints-inventory.md`](_ANEXO-endpoints-inventory.md) | Inventario de los 96 endpoints reales del repo cruzado contra la tabla de rollout de `01 §5` | Referencia de cobertura |
| — | [`_CHANGELOG-fable5.md`](_CHANGELOG-fable5.md) | Registro de la sesión de hardening: cada fix con su fuente, las re-decisiones (favoritos patrón-conexión, start-review, Manrope, context path) y qué quedó como tail | Trazabilidad |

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
- **Tail pendiente (opcional, no bloquea):** aplicar la fix-list del front actual (`03 §8`, 28 ítems) y regenerar el OpenAPI fiel al contrato nuevo desde `01 §5`.

## Material de apoyo (no se re-genera acá)
- `../swagger-ui/` + `../plans/API_DOCUMENTATION.md` — OpenAPI + contrato viejo (superseded; útil solo como referencia del mapeo old→new).
- Fuentes wiki: `sources/consulta-api-rest-entrega-final.md`, `sources/correcciones-finales-defensa.md`, `concepts/rest-api-jersey.md`, `concepts/spa-frontend.md`, `analyses/estado-api-rest-repo.md`.
