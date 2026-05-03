# Guía de Auditorías — Rent The Slopes

> Referencia canónica para crear y mantener auditorías del proyecto `paw-2026a-10`.
> Leer antes de encargar o escribir cualquier DICTAMEN o CHANGELOG de auditoría.

---

## Índice

1. [Estructura de directorios](#1-estructura-de-directorios)
2. [Niveles de auditoría](#2-niveles-de-auditoría)
3. [DICTAMEN FORENSE (TODO)](#3-dictamen-forense-todo)
   - [3.1 Header block](#31-header-block)
   - [3.2 Contexto y metodología](#32-contexto-y-metodología)
   - [3.3 TREE del proyecto](#33-tree-del-proyecto)
   - [3.4 Tabla de hallazgos](#34-tabla-de-hallazgos)
   - [3.5 Secciones detalladas por hallazgo](#35-secciones-detalladas-por-hallazgo)
   - [3.6 Apéndices obligatorios](#36-apéndices-obligatorios)
4. [CHANGELOG (post-implementación)](#4-changelog-post-implementación)
5. [Planes individuales (estilo V1)](#5-planes-individuales-estilo-v1)
6. [Convenciones de IDs](#6-convenciones-de-ids)
7. [Severidades](#7-severidades)
8. [Intra-links](#8-intra-links)
9. [Cómo justificar hallazgos](#9-cómo-justificar-hallazgos)
10. [Páginas de wiki disponibles](#10-páginas-de-wiki-disponibles)
11. [Checklist de calidad antes de entregar una auditoría](#11-checklist-de-calidad-antes-de-entregar-una-auditoría)

---

## 1. Estructura de directorios

```
0_Plans/audits/
├── AUDIT_GUIDE.md          ← este archivo
├── prompt_logging-audit.md ← prompts de auditorías pasadas (referencia de estilo)
└── <entrega>/              ← ej: 1eraEntrega, 2daEntrega
    ├── V1/                 ← primera pasada
    │   ├── TODO_<entrega>.md       ← DICTAMEN FORENSE (tabla resumen + detalle por hallazgo)
    │   ├── CHANGELOG.md            ← qué se cerró y cómo (se rellena después de implementar)
    │   ├── critica/                ← planes individuales de hallazgos CRÍTICOS
    │   │   └── plan_N_<ID>.md
    │   ├── alta/                   ← ídem ALTOS
    │   ├── media-baja/             ← ídem MEDIOS y BAJOS
    │   └── meta/                   ← documentos de análisis (warnings, resumen de fixes)
    └── V2/                 ← segunda pasada independiente (misma estructura)
        ├── TODO_<entrega>.md
        └── CHANGELOG.md
```

**Regla de versionado:** cada pasada de auditoría independiente es una versión nueva (`V1`, `V2`, …). V2 no es "V1 corregido" — es una auditoría completamente nueva sobre el estado actual del código. Las versiones previas **no se tocan** una vez publicadas; son registro histórico inmutable.

---

## 2. Niveles de auditoría

| Nivel | Cuándo usar |
|-------|-------------|
| **DICTAMEN completo** (TODO + CHANGELOG) | Auditoría de entrega; análisis exhaustivo de todos los módulos |
| **Planes individuales** (estilo V1) | Hallazgos que requieren > 2 h de implementación o tienen dependencias complejas entre archivos |
| **CHANGELOG puro** | Cuando se hace una pasada `/good-practice` o `/corrector-eyes` que no genera DICTAMEN previo |

---

## 3. DICTAMEN FORENSE (TODO)

El DICTAMEN es el output del auditor **antes** de implementar. Documenta qué está roto y cómo arreglarlo, con localizaciones exactas.

### 3.1 Header block

```markdown
# DICTAMEN FORENSE — AUDITORÍA INDEPENDIENTE PAW Rent The Slopes (<ID>)

> **Auditor:** <nombre/rol>
> **Caso:** `paw-2026a-10` · branch `<branch>` · commit `<hash7>`
> **Fecha:** YYYY-MM-DD
> **Veredicto:** <resumen ejecutivo en 2-3 frases: estado general + categorías de hallazgos + número total>
```

El **veredicto** es el párrafo más importante: debe dar al lector toda la información en 30 segundos. Incluir:
- Evaluación general del sistema ("funcional con deuda significativa de X")
- Categorías de problemas encontrados (layering, seguridad, testing, CSS, etc.)
- Conteo total: `N hallazgos: X CRÍTICOS, Y ALTOS, Z MEDIOS, W BAJOS`

### 3.2 Contexto y metodología

Sección breve que explica:
- Si la auditoría es independiente o basada en otra (y en qué medida)
- Metodología: qué archivos se revisaron, qué búsquedas dirigidas se hicieron
- Número total de archivos fuente revisados

```markdown
## CONTEXTO

Esta es una auditoría [completamente nueva / basada en V1 para verificación].

Metodología:
1. Lectura de `PAW_Directives.md` + `CLAUDE.md` para fijar regla canónica.
2. Inventario: N archivos fuente (`*.java`, `*.jsp`, `*.tag`, `*.css`, `*.js`, `*.properties`, `*.sql`).
3. Búsquedas dirigidas: `Mockito.verify`, `System.out`, `<%`, `<style`, `!important`,
   `onclick=`, `try.*catch.*ignored`, `e.printStackTrace`, etc.
4. Cada hallazgo está respaldado por archivo + línea. Nada es presumido.
```

### 3.3 TREE del proyecto

El TREE es el inventario visual de la auditoría. Cada archivo revisado tiene un ícono:

| Ícono | Significado |
|-------|-------------|
| ✅ | Verificado, sin issues relevantes (o solo cosméticos menores) |
| ❌ | Requiere cambios; referenciar el ID del hallazgo entre paréntesis |
| ⚠️ | Observación menor que no requiere acción pero vale la pena anotar |

Formato:
```html
<pre>
paw-2026a-10/
├── <a href="../../pom.xml">pom.xml</a>                          ✅ versiones centralizadas, scopes correctos
├── models/
│   └── src/main/java/.../models/
│       ├── <a href="../../models/src/main/java/.../Product.java">Product.java</a>              ❌ M1 (getCurrentPrice), M2 (colecciones mutables)
│       └── <a href="../../models/src/main/java/.../User.java">User.java</a>                 ⚠️ falta equals/hashCode (no bloqueante)
...
</pre>
```

**Reglas para los links en el TREE:**
- Usar links HTML `<a href="...">` dentro de `<pre>` para que sean clickeables en Obsidian/GitHub.
- Las rutas son **relativas desde la ubicación del DICTAMEN** (ej: si el DICTAMEN está en `0_Plans/audits/1eraEntrega/V2/`, los links apuntan con `../../../` hacia la raíz del repo).
- El texto del link es solo el nombre del archivo, sin path.

### 3.4 Tabla de hallazgos

Inmediatamente después del TREE, una tabla resumen:

```markdown
## TABLA DE HALLAZGOS

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| S1 | CRÍTICA | Seguridad | Open redirect post-login | `WebAuthConfig.java:62` |
| A1 | ALTA | Atomicidad | Usuario zombi si issueToken falla | `LoginController.java:93` |
| L1 | ALTA | Layering | UserServiceImpl inyecta ImageDao | `UserServiceImpl.java:24` |
| M1 | MEDIA | Modelo | getCurrentPrice() con LocalDate.now() | `Product.java:88` |
| T1 | BAJA | Testing | Email sin placeholder en fixture | `PriceJdbcDaoTest.java:60` |
```

### 3.5 Secciones detalladas por hallazgo

Cada hallazgo tiene su propia sección `##` con el formato siguiente. La **densidad de detalle** escala con la severidad:

```markdown
## <ID> — <Descripción concisa>

**Severidad:** <CRÍTICA|ALTA|MEDIA|BAJA>
**Estado:** ⬜ pendiente  (o ✓ cerrado, o ✗ descartado)

**Localización:** [`Archivo.java:N`](<link relativo al archivo>)

**Problema:**
<Descripción del problema. Para severidad CRÍTICA/ALTA: detallada, con vector de ataque concreto
si aplica y por qué el corrector lo marca. Para MEDIA/BAJA: breve.>

**Código actual:**
```java
// líneas N-M (citar solo las líneas relevantes)
el código problemático tal como está hoy
```

**Fix propuesto:**
```java
// descripción de qué cambiar
el código corregido
```

**Archivos a modificar:**
- [`Módulo/Clase.java`](<link>) — qué hacer en ese archivo

**Justificación:**
- **PAW_Directives.md §N** — cita exacta o paráfrasis de la regla aplicable.
- **CLAUDE.md §Sección** — cita exacta de la convención del equipo.
- **Wiki:** [`nombre-articulo.md`](<link a wiki>) — sección relevante.
```

**Densidad por severidad:**

| Severidad | Código actual | Vector de ataque | Archivos a modificar | Justificación |
|-----------|--------------|-----------------|----------------------|---------------|
| CRÍTICA | Sí, completo | Sí, ejecutable | Sí, detallado | 3+ refs |
| ALTA | Sí, fragmento | Si aplica | Sí | 2+ refs |
| MEDIA | Opcional | No | Sí | 1-2 refs |
| BAJA | No necesario | No | Sí | 1 ref |

### 3.6 Apéndices obligatorios

#### Apéndice A — Hallazgos NO cerrados

Si al terminar la implementación hay hallazgos que se decidió **no aplicar**, documentarlos con justificación:

```markdown
## Apéndice A — Hallazgos NO cerrados

| ID | Severidad | Hallazgo | Razón de no aplicar |
|----|-----------|----------|---------------------|
| V5 | ALTA | Lógica de precio en JS | Requiere endpoint async; refactor mayor fuera de scope |
| B1 | MEDIA | HSQLDB schema sin FK | Sincronizar con Flyway rompe tests; trabajo extenso |
```

#### Apéndice B — Verificación de build

```markdown
## Apéndice B — Verificación de build

```text
mvn clean install -DskipTests → BUILD SUCCESS
mvn test                      → N tests, 0 failures, 0 errors
```
```

#### Apéndice C — Glosario de referencias

Links a los tres documentos canónicos y a las páginas de wiki citadas en el DICTAMEN:

```markdown
## Apéndice C — Glosario de referencias

- **`PAW_Directives.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md`
- **`CLAUDE.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/CLAUDE.md`
- **Wiki** — `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/`:
  - [`concepts/nombre-articulo.md`](<path relativo>) — breve descripción
```

---

## 4. CHANGELOG (post-implementación)

El CHANGELOG se rellena **después** de implementar los fixes del DICTAMEN. Su función es ser el registro definitivo de qué se cambió, cómo y por qué — sirve de referencia para el corrector y para futuras auditorías.

### Header block

```markdown
# CHANGELOG — <Entrega>, <Versión> (Fixes Aplicados)

> **Proyecto:** Rent The Slopes · `paw-2026a-10`
> **Branch:** `<branch>`
> **Fecha:** YYYY-MM-DD
> **Auditoría base:** [`TODO_<entrega>.md`](TODO_<entrega>.md) (VN, N hallazgos)
> **Build status:** `mvn test` → N tests · **0 failures, 0 errors**

<Descripción de una línea de qué se cerró y a qué se renunció>
```

### Índice con tabla de contenidos

```markdown
## Índice

| Bloque | Descripción | IDs |
|--------|-------------|-----|
| [§1 Seguridad](#1-seguridad) | Open redirect, IDOR | S1, S2 |
| [§2 Layering](#2-layering) | DAOs ajenos en services | L1, L2 |
...
```

### Cada fix documenta:

```markdown
## §N — <Nombre del bloque>

### <ID> — <Descripción del hallazgo>

**Severidad original:** <CRÍTICA|ALTA|MEDIA|BAJA> · **Estado:** ✓ cerrado

**Archivos modificados:**
- [`ruta/relativa/Archivo.java`](<link>) líneas N-M — qué se hizo
- [`ruta/relativa/OtroArchivo.java`](<link>) — qué se hizo

**Problema previo:**
```java
// código problemático (si es útil para entender el fix)
```

**Fix aplicado:**
```java
// código nuevo
```

**Justificación:**
- **PAW_Directives.md §N** — por qué este fix cumple la regla.
- **CLAUDE.md §Sección** — convención del equipo aplicada.
- **Wiki:** [`nombre.md`](<link>) — sección referenciada.
```

**Reglas del CHANGELOG:**
- Los links a archivos fuente son **relativos desde la ubicación del CHANGELOG**.
- Nunca mencionar "el usuario me pidió X" o "en la sesión anterior". El CHANGELOG es un documento técnico, no una bitácora de conversación.
- Si el fix fue más amplio que el hallazgo original (e.g., refactor adicional detectado durante la implementación), documentar la razón.
- Si un fix no pudo aplicarse (scope, riesgo, dependencias), moverlo al Apéndice A del DICTAMEN (no del CHANGELOG).

---

## 5. Planes individuales (estilo V1)

Para hallazgos de severidad CRÍTICA o ALTA que requieren > 2 h de implementación y tienen dependencias entre archivos, crear un plan individual en `critica/` o `alta/`.

**Nombre de archivo:** `plan_N_<ID>.md` (N = orden de implementación sugerido)

### Estructura del plan individual

```markdown
# [<ID>] <Descripción> — <SEVERIDAD>

> Auditor: <nombre>. Severidad: **<SEVERIDAD>**. Tiempo estimado: N h.
> Dependencias: **plan_X_<ID>.md** (razón de la dependencia).

---

## 1. ANÁLISIS DE FALLA

<Descripción detallada, opinionada. Por qué este bug es grave. Vector de ataque si aplica.
Referencia a PAW_Directives y al historial de devoluciones del corrector.>

## 2. CONTEXTO DEL CÓDIGO ACTUAL

<Path completo del archivo problemático. Código actual completo o fragmento relevante con
número de línea.>

## 3. OBJETIVOS DE INTERVENCIÓN

<Lista de archivos a modificar con descripción de qué hace cada uno.>

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — <Nombre>

<Archivo: path completo>
ANTES:
```java
// código actual
```
DESPUÉS:
```java
// código nuevo
```

### Paso 4.2 — ...

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos
```bash
# comandos para verificar que el fix está aplicado (grep, mvn test, etc.)
```

### 5.2 Pruebas manuales
| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|

### 5.3 Tests a agregar
```java
// tests AAA con naming testXWhenY
```

## 6. RIESGOS Y EDGE CASES

<Qué puede romperse, qué hay que coordinar con otros planes, qué asume este fix.>

## 7. DEFINICIÓN DE HECHO

- [ ] Verificación 1
- [ ] Verificación 2
- [ ] `mvn clean compile` pasa
- [ ] `mvn test` pasa
```

---

## 6. Convenciones de IDs

Los IDs de hallazgos tienen un **prefijo categórico** y un número o código corto:

| Prefijo | Categoría | Ejemplos |
|---------|-----------|---------|
| `S` | Seguridad (auth, IDOR, redirect, CSRF, PII) | S1, S2 |
| `L` | Layering (DAOs ajenos en services, lógica en controllers/views) | L1, L2 |
| `A` | Atomicidad / robustez (transacciones, swallow de excepciones, estado inconsistente) | A1, A2 |
| `M` | Modelo (inmutabilidad, lógica de negocio en model) | M1, M2 |
| `V` | Vistas / JSP / CSS (style inline, !important, XSS, hardcoded hex) | V1, V2 |
| `T` | Testing (falta cobertura, placeholders, verify prohibido) | T1, T2 |
| `B` | Build / configuración (límites multipart, properties externalizadas, schema HSQLDB) | B1, B2 |
| `C` | Calidad de código (dead code, convenciones, acceso modifiers, leftovers) | C1, C2 |
| `I` | i18n (keys huérfanas, bundles desync, textos hardcodeados) | I1, I2 |

En los planes individuales del estilo V1, el prefijo es más descriptivo: `C-IDOR`, `C-REDIR`, `A-DASH`, `M-PERF`, etc.

---

## 7. Severidades

| Severidad | Criterio | ¿Bloquea entrega? |
|-----------|----------|------------------|
| **CRÍTICA** | Vulnerabilidad de seguridad explotable hoy (IDOR, open redirect, XSS activo, CSRF); pérdida de datos; crash irrecuperable en flujo principal. | Sí |
| **ALTA** | Estado inconsistente posible (zombie state, swallow de exception en registro/pago); violación de CLAUDE.md que el corrector descontará; layering roto en flujo principal. | Depende |
| **MEDIA** | Violación de convención (layering en flujo secundario, lógica en controller/model, colecciones mutables, CSS inline); desync de i18n. | No |
| **BAJA** | Higiene (dead code, magic numbers, placeholders de test, `public` redundante en interfaz, comentarios zombi). | No |

**Sobre ALTA vs MEDIA:** un hallazgo de layering en un flujo **que se usa en todos los tests** es ALTA. El mismo pattern en una feature usada por pocos usuarios es MEDIA.

---

## 8. Intra-links

### Links en el TREE (HTML dentro de `<pre>`)

```html
<a href="../../../models/src/main/java/ar/edu/itba/paw/models/Product.java">Product.java</a>
```

La ruta es **relativa desde el directorio del DICTAMEN**. Si el DICTAMEN está en:
```
0_Plans/audits/1eraEntrega/V2/TODO_1eraEntrega.md
```
Para llegar a la raíz del repo hay que subir 4 niveles (`../../../../`).

### Links en secciones Markdown normales

Para los links en secciones de hallazgos y CHANGELOG, usar Markdown estándar:
```markdown
[`webapp/.../ImageController.java`](../../../webapp/src/main/java/.../ImageController.java)
```

### Links a la wiki

La wiki está en `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/`.
Desde `0_Plans/audits/1eraEntrega/V2/`, la ruta relativa es:
```markdown
[`concepts/spring-security.md`](../../../../PAW_Obsidian/wiki/concepts/spring-security.md)
```

### Links a otros planes de la misma auditoría

```markdown
[`plan_3_C-NEW.md`](../alta/plan_3_C-NEW.md)
```

### Links entre secciones del mismo documento

Usar anchors Markdown estándar (GitHub/Obsidian compatibles):
```markdown
Ver [§6 A2](#a2--persistinglocalechangeinterceptor-persistía-cualquier-lang-sin-validar)
```
El anchor se genera automáticamente: minúsculas, espacios → `-`, caracteres especiales → omitidos.

---

## 9. Cómo justificar hallazgos

Cada hallazgo **debe tener al menos una justificación** contra uno de estos tres documentos canónicos. Los hallazgos CRÍTICOS/ALTOS deben tener dos o más.

### Orden de referencia preferido

1. **`PAW_Directives.md §N`** — reglas vigentes de la cátedra. Citar el número de sección y parafrasear o citar textualmente la regla. Si el corrector lo menciona explícitamente en devoluciones anteriores, decirlo.

2. **`CLAUDE.md §Sección`** — convenciones del equipo. Citar la sección exacta (`§Controllers`, `§Services`, `§Logging`, `§CSS Guidelines`, `§Testing Practices`, etc.) y la cita textual si es breve.

3. **Wiki `PAW_Obsidian/wiki/`** — artículos con detalle técnico. Ver [§10](#10-páginas-de-wiki-disponibles) para el índice de páginas disponibles.

### Formato de justificación

```markdown
**Justificación:**
- **PAW_Directives.md §8** — el corrector evalúa explícitamente open-redirect en devoluciones del TP1.
- **CLAUDE.md §Single Source of Truth** — *"Every business rule must have a single authoritative implementation."* Antes había dos implementaciones del mismo check; la del config era castrada y vulnerable.
- **Wiki:** [`spring-security.md`](../../../../PAW_Obsidian/wiki/concepts/spring-security.md) — sección de safe redirect post-login.
```

### Qué NO es una justificación válida

- "Es una mala práctica en general" — sin ancla en PAW_Directives, CLAUDE.md o wiki.
- "Es feo" — no es un argumento técnico.
- Referencias a libros o fuentes externas sin conectar con las reglas del proyecto.

---

## 10. Páginas de wiki disponibles

Ubicación base: `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/`

### `concepts/`

| Archivo | Qué cubre | IDs típicos que justifica |
|---------|-----------|--------------------------|
| `spring-security.md` | Auth, ownership, CSRF, safe redirect, Spring Security config | S1, S2, C-IDOR |
| `jsp-views.md` | Reglas JSP: no scriptlets, `<c:out>`, `<c:url>`, no lógica de negocio | V1–V6 |
| `dependency-injection.md` | Single-DAO-ownership, DI por constructor, no cross-DAO en services | L1–L6 |
| `controllers-and-validation.md` | Forms, `BindingResult`, validators, lógica en controller prohibida | L5, L6, A2 |
| `testing-practices.md` | JUnit 5, Mockito (sin `verify`), AAA, placeholders `[NAME]`/`[EMAIL]` | T1–T3 |
| `persistence-spring-jdbc.md` | JdbcTemplate, SimpleJdbcInsert, N+1, batch queries | C2, C3, M-PERF |
| `aop-transactions.md` | `@Transactional` solo en services, no en DAOs ni controllers | A1, L-services |
| `logging-logback.md` | Niveles INFO/WARN/ERROR/DEBUG, PII prohibido, formato SLF4J | S3, S5, C-LOG |
| `spring-configuration.md` | `@Value`, properties externalizadas, `@Configuration` | B1, B2 |

### `analyses/`

| Archivo | Qué cubre |
|---------|-----------|
| `errores-comunes-tp1.md` | Los 30 errores recurrentes que el corrector busca y descuenta |
| `sprint-2-roadmap.md` | Alcance y nuevas reglas del Sprint 2 |

### Cómo navegar la wiki

Leer `wiki/index.md` primero para ver el índice completo. Si se necesita justificar un hallazgo y no aparece en la tabla de arriba, buscar en `index.md` antes de asumir que no existe.

---

## 11. Checklist de calidad antes de entregar una auditoría

Verificar que el DICTAMEN cumple todos estos puntos antes de compartirlo:

### Completitud
- [ ] Todos los archivos del proyecto tienen entrada en el TREE (✅/❌/⚠️).
- [ ] Cada ❌ en el TREE tiene un ID de hallazgo que aparece en la tabla de hallazgos.
- [ ] Cada hallazgo en la tabla tiene su sección detallada.
- [ ] Ningún hallazgo dice "revisar X" sin especificar archivo + número de línea.

### Justificaciones
- [ ] Todos los hallazgos CRÍTICOS y ALTOS tienen ≥ 2 referencias (PAW_Directives + CLAUDE.md o wiki).
- [ ] Todos los hallazgos MEDIOS y BAJOS tienen ≥ 1 referencia.
- [ ] Las citas de CLAUDE.md usan el nombre exacto de la sección (`§Controllers`, `§Services`, etc.).

### Links
- [ ] Todos los links del TREE son HTML `<a href>` dentro de `<pre>`.
- [ ] Todos los links en secciones son Markdown `[texto](ruta)`.
- [ ] Las rutas relativas son correctas desde la ubicación del archivo (verificar con `ls` si hay duda).
- [ ] Los links a la wiki apuntan a `PAW_Obsidian/wiki/`, no a URLs externas.

### Código citado
- [ ] Los fragmentos de código tienen número de línea en el comentario o en la descripción.
- [ ] El código "ANTES" es el código real del repositorio en ese momento (no aproximado).
- [ ] Los fix propuestos son código ejecutable, no pseudocódigo.

### Severidades
- [ ] No hay más de 1-2 CRÍTICOS por entrega (si hay más, reconsiderar la escala).
- [ ] Los ALTOS son realmente graves según el criterio de la sección §7, no inflados.
- [ ] Los BAJOS son genuinamente de baja prioridad, no "me olvidé de clasificar".

### Apéndices
- [ ] El Apéndice A lista todos los hallazgos identificados que se decidió no cerrar.
- [ ] El Apéndice C tiene links a todas las páginas de wiki citadas en el cuerpo.

---

*Última actualización: 2026-05-03*
