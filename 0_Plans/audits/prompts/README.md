# prompts/ — Prompts reutilizables para auditorías

Prompts ya usados como base para invocar agentes auditores. Útiles como template para futuras pasadas o para reproducir auditorías anteriores.

## Inventario

| Archivo | Descripción |
|---|---|
| [`logging-audit.md`](logging-audit.md) | Audit completo del logging del repo (niveles, PII, formato SLF4J) |

## Convención

- Nombre: descriptivo, sin prefijo `prompt_` (ya está en la carpeta).
- Cada prompt debe ser **autocontenido**: el agente que lo recibe no tiene contexto previo.
