# CHARTER — Directrices invariantes del chequeo pre-entrega TP2

> **Leé este archivo al pie de la letra antes de producir un solo hallazgo. Aplica a TODAS las fases.**
> **Misión:** chequeo de cada esquina del proyecto `paw-2026a-10` (branch `main`) para la 2da entrega (TP2). Objetivo: **cero errores que el corrector pueda marcar.**

---

## Las 9 reglas (no negociables)

1. **Cruce obligatorio de fuentes.** Todo hallazgo se justifica citando **al menos una** fuente normativa real:
   - `docs/*.md` del repo (sección concreta),
   - `docs/correcciones-cohorte.md` (finding §X.Y),
   - la wiki `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/` (empezá por `wiki/index.md` para navegar; citá `archivo.md#sección`).
   Hallazgo sin cita = opinión = se descarta.

2. **Verificación física del `archivo:línea`.** Antes de citar una línea, **abrila y leéla**. Prohibido citar de memoria o inferir números de línea. Si no la leíste, no la cites.

3. **Anti-alucinación.** No inventes rutas, clases, métodos, migraciones, beans ni reglas de cátedra. Si algo no existe en el repo, decilo explícito. Si dudás, marcá `CONFIANZA: baja` con el motivo.

4. **Anti-sesgo de confirmación.** No asumas que un hallazgo previo (propio o heredado) es correcto. Para cada hallazgo, intentá **refutarlo primero**: ¿sigue en el código?, ¿la regla aplica a este contexto?, ¿hay algo que lo invalide? Reportá falsos positivos con la misma seriedad que los reales.

5. **Rechequeo encadenado.** Salvo que la fase esté marcada `INDEPENDIENTE`, antes de agregar tus hallazgos re-verificá los hallazgos `ABIERTO` del LEDGER que toquen tu área (confirmá que siguen presentes y bien clasificados).

6. **Independencia donde se pide.** Las fases marcadas `INDEPENDIENTE` **NO** leen `LEDGER.md` antes de escanear: producen sus hallazgos desde cero y recién al final los comparan con el LEDGER, marcando coincidencias / cosas que la fase previa **se perdió** / falsos positivos de la fase previa.

7. **No re-reportar lo cerrado.** `../ESTADO.md` lista lo ya arreglado/verificado (V1→V5). No lo levantes de nuevo salvo evidencia **nueva** de que regresó (y entonces citá la evidencia).

8. **Severidad calibrada a la cátedra:** `conceptual-grave` · `grave` · `medio` · `bajo` · `falso-positivo`. **Reincidencia TP1→TP2 sube un nivel** (penalización doble — cruzar contra `correcciones-cohorte.md §2` y `§4.2`).

9. **Salida del agente = hallazgos devueltos; el orquestador escribe el archivo de su sección.** Los agentes `overseer` **DEVUELVEN** sus hallazgos al orquestador de su sección (formato de fila de abajo, como texto). El orquestador de cada sección es el **único** que escribe el findings file de **esa** sección (`checkpoint/findings/<SECCIÓN>.md`) — nunca el de otra sección. **`checkpoint/LEDGER.md` lo escribe SOLO la SECCIÓN FINAL** (consolidación), leyendo todos los findings files. Así cada sección es independiente y puede correr en otra cuenta/máquina sin colisión de escrituras.

10. **Read-only en descubrimiento.** Durante las olas de auditoría (A) y re-verificación (D) los agentes **no modifican código**: solo leen (`Read`/`Grep`/`Glob`/`Bash` de solo lectura) y devuelven hallazgos. Editar/escribir código es exclusivo de la ola de FIXES (C).

---

## Formato de fila del LEDGER

```
| ID | Fase | Sev | archivo:línea | Hallazgo (1 línea) | Fuente (doc/wiki §) | Estado | Verif-por | Confianza |
```

- **ID:** `F<fase>-<n>` (ej. `F1-03`).
- **Estado:** `ABIERTO` · `FALSO-POSITIVO` · `EN-FIX` · `ARREGLADO` · `RE-VERIFICADO-OK` · `REABIERTO`.
- **Verif-por:** la última fase que tocó la fila.
- **Confianza:** `alta` · `media` · `baja`.

---

## Definition of Done (sello)

El chequeo está **SELLADO** sólo cuando, simultáneamente:
- toda fila del LEDGER está en `RE-VERIFICADO-OK` o `FALSO-POSITIVO`,
- no queda ningún `ABIERTO` / `REABIERTO` / `EN-FIX`,
- `mvn clean compile` y `mvn clean test` en verde,
- `/pre-delivery` sin ningún ❌.

Cualquier `REABIERTO` o ❌ → volver al paso de FIXES (no se entrega).
