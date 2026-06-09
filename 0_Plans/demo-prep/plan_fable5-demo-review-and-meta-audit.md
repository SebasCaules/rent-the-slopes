# Plan — Repaso de features para la demo + Meta-auditoría de cruce (Fable 5)

> **Tipo:** Doc / orquestación (no toca código de la app — produce documentación).
> **Modelo de ejecución:** **Fable 5** (`claude-fable-5`).
> **Estado:** plan escrito, **no ejecutado** (decisión: "solo el plan").
> **Autor del plan:** Claude Opus 4.8 · **Fecha:** 2026-06-09 · branch `main`.
> **Alcance:** **todo el proyecto** (cada feature de raíz a punta).

---

## 0. Resumen ejecutivo

Este plan produce **dos entregables** corriendo con Fable 5:

1. **`DEMO_DOSSIER.md`** — un **único documento consolidado** que repasa **feature por feature** todo el proyecto. Por cada feature: cómo se implementa, qué pasa en el back, **fuerte énfasis en Hibernate/JPA**, y una batería de **preguntas-respuesta anticipadas** del profe para la demo. Explicaciones **breves y dirigidas** a contestar preguntas de implementación, no prosa larga.

2. **Meta-auditoría (DICTAMEN V7)** — una pasada de auditoría que **cruza todo lo ya encontrado** (ESTADO.md + V6 + ad-hoc) para: (a) **re-verificar los hallazgos abiertos** marcando cada uno `TRUE-POSITIVE` / `FALSE-POSITIVE` / `SESGO` / `STALE`, y (b) **cazar hallazgos net-new** que ninguna auditoría previa vio. Formato canónico de `AUDIT_GUIDE.md`.

Los dos entregables **comparten la lectura profunda por feature**: el agente que escribe el dossier de una feature ya tiene el contexto para alimentar la re-verificación y la caza de nuevos de esa misma feature. Por eso el orden recomendado es **dossier primero, meta-auditoría después** (o en el mismo pipeline por feature).

> **Dato de realidad que ancla el plan:** la migración JDBC→JPA **ya está terminada**. Los 5 `*JdbcDao` zombi (`Product/Rent/Review/Price/Favorite`) + `ImageJdbcDao` fueron borrados (ESTADO.md A-15 / M-15 cerrados). **Los 17 DAOs vivos son todos JPA/Hibernate** (`EntityManager`). El repaso NO debe hablar de "qué falta migrar"; debe explicar **qué hace cada DAO JPA** (fetch types, patrón 1+1, `@Transient`, CTEs nativas, `em.getReference`). Los `docs/*.md` que dicen "migración in flight" están desactualizados en ese punto.

---

## 1. Objetivo y alcance

**Objetivo de negocio:** llegar a la demo con (a) un guion técnico que nos deje responder cualquier "¿y esto cómo lo implementaron?" del profe — sobre todo en Hibernate/JPA, que es donde la cátedra pica más fuerte en TP2/TP3 — y (b) la tranquilidad de que las auditorías previas no nos dejaron ni un hallazgo real abierto ni nos inflaron falsos positivos.

**En alcance:**
- Todas las features funcionales del proyecto (ver §4.2 — inventario completo).
- Toda la capa de persistencia JPA (los 17 DAOs).
- Re-verificación de los **13 hallazgos abiertos** de `ESTADO.md` + los **47 de V6** + los ad-hoc relevantes.
- Caza de hallazgos nuevos, con foco en las **trampas TP2** de `docs/correcciones-cohorte.md §4`.

**Fuera de alcance:**
- **No se modifica código de la app.** Este plan solo genera documentación (`.md`). Cualquier fix que surja de la meta-auditoría se planifica aparte (un `fix-*.md` por hallazgo confirmado), no se aplica acá.
- No se corre `mvn` para cambiar nada; sí se puede correr `mvn test` en modo lectura para confirmar que el build sigue verde (852 tests según V6).

---

## 2. Entregables y ubicaciones

| # | Entregable | Ruta | Formato |
|---|---|---|---|
| A | Dossier de demo consolidado | `0_Plans/demo-prep/DEMO_DOSSIER.md` | Un solo `.md`, una sección `##` por feature (§4.3) |
| B | Meta-auditoría (DICTAMEN) | `0_Plans/audits/<entrega>/V7/TODO_<entrega>.md` | DICTAMEN forense (`AUDIT_GUIDE.md` §3) |
| B' | Veredictos de re-verificación | misma carpeta V7, tabla embebida o `reverificacion.md` | Tabla `ID · veredicto · evidencia` (§5.6) |

> **DECISIÓN ABIERTA — nombre de la `<entrega>` (resolver al ejecutar):** las auditorías viven bajo `audits/1eraEntrega/` y `audits/2daEntrega/`. La última pasada fue **V6 bajo `2daEntrega/`**. Si esta demo sigue siendo de la **2da entrega**, la meta-auditoría es `audits/2daEntrega/V7/` (continúa la serie V). Si es de una **3ra entrega nueva**, crear `audits/3eraEntrega/V1/`. **Por defecto: `2daEntrega/V7/`** (continuidad con V6) salvo que Sebas indique que arrancó una entrega nueva. No tocar V1–V6: son registro inmutable.

---

## 3. Cómo se corre (Fable 5)

Dos formas; elegir una al ejecutar.

### Opción 1 — Sesión en Fable 5, agentes secuenciales (simple, recomendada para empezar)
1. Cambiar el modelo de la sesión a Fable 5 (`/model` → Fable 5, o arrancar la sesión con `claude-fable-5`).
2. Lanzar la **Fase 1 (dossier)** feature por feature: por cada grupo de features (§4.2), un agente `Explore`/`general-purpose` que lee model→DAO→service→controller→JSP de esa feature y escribe su sección del `DEMO_DOSSIER.md`.
3. Lanzar la **Fase 2 (meta-auditoría)**: agentes de re-verificación (§5.3–5.5) + síntesis del DICTAMEN.

### Opción 2 — Workflow determinístico con `model: 'fable'` (más paralelo y exhaustivo)
Esqueleto orientativo (NO ejecutar como parte de este plan; requiere opt-in explícito a `Workflow`):

```js
export const meta = {
  name: 'fable5-demo-and-meta-audit',
  description: 'Dossier de demo por feature + meta-auditoría de cruce',
  phases: [
    { title: 'Dossier',  detail: 'una sección por feature (énfasis Hibernate/JPA)', model: 'fable' },
    { title: 'Reverify', detail: 're-verificar hallazgos abiertos (TP/FP/sesgo/stale)', model: 'fable' },
    { title: 'NetNew',   detail: 'caza de hallazgos nuevos por trampa TP2', model: 'fable' },
    { title: 'Synth',    detail: 'consolidar dossier + DICTAMEN V7', model: 'fable' },
  ],
}

const FEATURES = [ /* §4.2 — lista de features con sus controllers/services/entidad/DAO */ ]
const OPEN_FINDINGS = [ /* §5.3 + V6 — id, archivo:línea, descripción */ ]
const TP2_TRAPS = [ /* §5.5 — async-lazy, EAGER cascada, 1+1, precedencia OR/AND, flush en tests, ... */ ]

// Fase 1: una sección de dossier por feature (pipeline, sin barrera)
const dossierSections = await pipeline(FEATURES,
  f => agent(DOSSIER_PROMPT(f), { phase: 'Dossier', model: 'fable', schema: DOSSIER_SCHEMA }))

// Fase 2: re-verificar cada hallazgo abierto, con verificación adversarial (¿es real hoy?)
const verdicts = await parallel(OPEN_FINDINGS.map(h => () =>
  agent(REVERIFY_PROMPT(h), { phase: 'Reverify', model: 'fable', schema: VERDICT_SCHEMA })))

// Fase 3: caza de nuevos por trampa, cruzada contra lo ya conocido (dedup vs seen)
const fresh = await parallel(TP2_TRAPS.map(t => () =>
  agent(HUNT_PROMPT(t), { phase: 'NetNew', model: 'fable', schema: FINDINGS_SCHEMA })))

// Fase 4: síntesis → escribir DEMO_DOSSIER.md + DICTAMEN V7
return { dossierSections, verdicts, fresh: fresh.filter(Boolean) }
```

> Si se usa Opción 2, **filtrar net-new contra los hallazgos ya conocidos** (ESTADO.md + V6) antes de reportarlos como "nuevos" — un hallazgo ya nominado no es net-new.

---

## 4. Entregable A — `DEMO_DOSSIER.md`

### 4.1 Formato general
- **Un solo archivo.** Encabezado con índice (tabla de features → ancla). Una sección `##` por feature.
- **Idioma:** español (es como vamos a hablar en la demo).
- **Tono:** notas de guion, no ensayo. Bullets cortos. Cada explicación debe poder leerse en 30–60 s.
- **Código:** citar `Archivo.java:línea` (clickeable) en vez de pegar bloques largos. Pegar solo el snippet JPA puntual cuando aclara (una query JPQL, un `@ManyToOne(fetch=LAZY)`, el patrón 1+1).
- **Cada feature cierra con Q&A** (lo más valioso para la demo).

### 4.2 Inventario de features a cubrir (todas)

Agrupadas. Cada una debe tener su sección en el dossier. Entre paréntesis: controller(s) → service(s) principales y la entidad/DAO JPA que la respalda.

**Catálogo y búsqueda**
- Catálogo con filtros + paginación + orden (`CatalogController` → `ProductService`/`LocationService`/`FavoriteService`; `ProductJpaDao` — **CTEs nativas PostgreSQL** para precio efectivo/total por rango de fechas, subqueries de rating/views, `FetchType.LAZY` en `provider`/`location`).
- Rango de fechas del catálogo → se traslada al detalle (`carry-catalog-date-range-to-detail`).
- Filtro de rango de precio por moneda + validación de GET (`@ValidPriceRange`).

**Publicación y gestión de productos**
- Publicar (`PublishProductController` → `ProductService`/`PickupSpotService`; prerequisitos: foto, email verificado, pickup spot).
- Editar (`EditProductController`).
- Replicar (`ReplicateProductController` → `copyImage` in-DB, `createProductShell`).
- Detalle de producto (`ProductController` → `ProductService`/`ReviewService`/`ProductStatisticsService`/`ProductViewService`).
- Disponibilidad horaria + override por publicación (`ProductAvailabilityController`).
- Pausas programadas + estado `PAUSED_NO_PICKUP_SPOT` (`PausesController` → `BlockService`; reactivación automática al cargar pickup spot).
- Métodos de pago por publicación + CBU (`PaymentPreference`, snapshot en rent).

**Ciclo de vida de la reserva (Rent)**
- Crear request (`RentRequestController` → `RentService`; elección de pickup spot, método de pago, lock anti doble-reserva, `hasConflictingRent`).
- Aceptar/rechazar, pagar (subir comprobante), confirmar pago (máquina de estados `RentStatus`).
- Dashboard de reservas con tabs (`DashboardController`).
- Cron recordatorio 24 h + `reminderSent` idempotente; cron `RETURN_PENDING→RETURN_LATE`.

**Reseñas y reputación**
- Ver reseñas + rating del producto (`@Formula` reemplazada por hidratación en service; `ReviewJpaDao` patrón **1+1** + 3ª query para inicializar `images`).
- Enviar reseña con fotos (`review_images` `@ManyToMany @OrderColumn @ListIndexBase(1)`).
- Respuesta del provider (`replyToReview` con UPDATE condicional `WHERE reply IS NULL`).

**Precios**
- Precio default + especiales por rango; selección de precio efectivo (`PriceService`/`PriceJpaDao`; comparador `Price.EFFECTIVE_ORDER` con tiebreaker `getId`).
- Endpoint quote (desglose por segmento).

**Favoritos / historial / discovery**
- Favoritos (`FavoritesController` → `FavoriteJpaDao`, `User.favorites` `@ManyToMany`).
- Historial de vistas (`HistoryController` → `ProductViewJpaDao`; upsert por user/product, skip self).
- Perfil público de provider + otros productos + rating.

**Pickup spots / delivery**
- Catálogo de pickup spots por usuario + puente producto↔spot (`PickupSpotSetupController` → `PickupSpotService`/`ProductPickupSpotService`; `ProductPickupSpot` con `@IdClass` y `active` soft-delete).
- Muro de onboarding (no se puede publicar sin pickup spot).

**Auth / cuenta**
- Registro + verificación de email (`VerifyEmailController` → `EmailVerificationService`, tokens).
- Login (`LoginController`); logout lo maneja Spring Security.
- Recuperar contraseña (`PasswordResetController`).
- Perfil (`ProfileController`); soft-delete recuperable de cuenta (`AccountReactivateController`, `DeactivationSource`).
- Invitación de admin por token (stub-row, `@NewUser` token-aware).

**Admin / moderación**
- Panel admin: desactivar usuarios, invitar admins (`AdminController` → `AdminActionService`/`UserService`/`ReportService`).
- Reports: file/resolve/bulk/back-and-forth admin↔provider (`ReportController`/`MyListingsReportsController`/`MyListingsProductReportsController` → `ReportService`; `ReportJpaDao` 1+1 + filtros dinámicos + escape LIKE).
- Audit log (`AdminAction`, `findByTargets` 1 query con `JOIN FETCH`).
- Filtros de `/admin/reports` y `/admin/actions` (sin fechas futuras, `@PastOrPresentDate`).
- Alta/aprobación de locations (`RequestLocationController`/`AdminLocationController` → `LocationService`; `findByIdWithRequester` JOIN FETCH).

**Estadísticas**
- Stats por producto (`ProductStatisticsController` → `ProductStatisticsService`; doughnut de estados, barras mensuales de vistas/ingresos, heatmap).

**Infra transversal (una sección corta cada una)**
- Manejo de imágenes (`ImageController` → `ProductImageService`; blobs en `images`, ACL `isProtected`, `ImageJpaDao`).
- Errores (`ErrorController` + `GlobalExceptionHandler`; mapeo 400/403/404/409/413/500).
- i18n (es/en/fr, `choice` de `MessageFormat`, no ICU).
- Seguridad declarativa (`WebAuthConfig` + `@PreAuthorize` con access-handlers; CSRF deshabilitado **a propósito**).
- Logging (Logback, rolling, sin PII, `@Async` try/catch).

### 4.3 Template por feature (usar tal cual en el dossier)

```markdown
## <Feature> — <una línea de qué hace para el usuario>

**Endpoints / capas:** `XController` (`GET/POST /ruta`) → `XService` → `XJpaDao` → entidad `X`.

**Qué pasa en el back (flujo, 4–7 bullets):**
- <request → validación (form/validator) → service → DAO → vista/redirect>
- <regla de negocio clave y dónde vive (service), no en controller>
- <transacción: @Transactional / readOnly>

**Hibernate / JPA (lo que el profe va a picar):**
- **Entidad y relaciones:** `@ManyToOne(fetch=LAZY)` a …, `@ManyToMany` …, `@Transient` …
- **Query:** JPQL vs nativa; si es paginada → **patrón 1+1** (query de IDs + `JOIN FETCH WHERE id IN (:ids)`). Citar `XJpaDao.java:NN`.
- **Por qué LAZY / cómo evitamos el N+1 / cómo se hidrata lo `@Transient`.**
- **Transacción y flush:** quién abre la tx, si hay `em.getReference`, dirty checking.

**Preguntas anticipadas del profe → respuesta corta:**
- *P: ¿Por qué LAZY y no EAGER acá?* → R: …
- *P: ¿Cómo paginan sin traer la tabla entera?* → R: … (1+1)
- *P: ¿Dónde está la regla X, no en el controller?* → R: en `XService.metodo()` …
- *P: ¿Cómo evitan el N+1 al listar?* → R: …
```

### 4.4 Temas transversales de Hibernate/JPA (sección única al inicio del dossier, antes de las features)

Explicar **una sola vez** y referenciar desde cada feature:
1. **Por qué todo es LAZY por default** y dónde se materializa (trampa TP2 EAGER cascada — `correcciones-cohorte.md §4.1#3`).
2. **Patrón de paginación 1+1** (IDs nativos → JPQL `JOIN FETCH ... WHERE id IN (:ids)`): qué DAOs lo usan (`AdminAction`, `Report`, `Review`) y por qué (trampa TP2 `§4.1#2`).
3. **`@Transient` + hidratación en service** (`Product.imageIds/effectivePrice/rating/...`): por qué no `@Formula`/`@OneToMany` EAGER.
4. **`em.getReference` vs `em.find`**: FK por referencia sin cargar la entidad (contratos DAO reciben `Long id`, el impl crea la referencia).
5. **`@Transactional` solo en services** (write sin flags, read `readOnly`); por qué `@Async` no propaga la tx ni el `SecurityContext`/`Locale`.
6. **`ProductJpaDao` CTEs nativas PostgreSQL** (precio efectivo/total por rango con `generate_series`/`ROW_NUMBER`): por qué nativa y no JPQL, y qué implica para los tests (HSQLDB no las cubre → riesgo de paridad de schema, ver §5.5).
7. **Precedencia `OR`/`AND` con paréntesis** en queries dinámicas (trampa TP2 `§4.1#7`).
8. **`em.flush()` en los tests** antes de los asserts de `JdbcTestUtils` (trampa TP2 `§4.1#8`).

### 4.5 Reglas de calidad del dossier
- **SÍ:** breve, citando `archivo:línea`, con la respuesta lista para decir en voz alta.
- **NO:** copiar el código entero de un DAO; explicar features que no existen; inventar fetch types — **verificar en el código** cada afirmación JPA antes de escribirla (si una memoria recordada nombra un campo/flag, confirmarlo en el código actual).
- Si una feature tiene una **decisión polémica** que el profe podría cuestionar (CSRF off, CTEs nativas, soft-delete por inserción), incluir el **"por qué"** con la cita de `docs/` que lo respalda.

---

## 5. Entregable B — Meta-auditoría (DICTAMEN V7)

### 5.1 Objetivo
Cerrar dos preguntas:
- **(a) Re-verificación:** ¿los hallazgos **abiertos** siguen siendo reales hoy? ¿o ya se arreglaron (`STALE`), nunca fueron reales (`FALSE-POSITIVE`), o son sesgo de confirmación de auditorías previas (`SESGO`)?
- **(b) Caza:** ¿hay algo **que ninguna auditoría vio**, sobre todo en las trampas TP2 y en las features nuevas del último sprint (pickup spots V48–V57, payment preference V52/V53, `PAUSED_NO_PICKUP_SPOT` V56)?

### 5.2 Inputs a cruzar (leer antes de empezar)
- `0_Plans/audits/2daEntrega/ESTADO.md` — fuente única de pendientes (13 abiertos).
- `0_Plans/audits/2daEntrega/V6/TODO_2daEntrega.md` — los 47 hallazgos nuevos de V6 (1 ALTO + 22 medios + 24 bajos).
- `0_Plans/audits/2daEntrega/FIX-PLAN_PRE-ENTREGA.md` — los 81 F-xx (estado verificado en V6).
- `0_Plans/audits/ad-hoc/` — pickup-spots-flow V1/V2, admin-panel, hibernate-jpa-migration, rent-lifecycle.
- `docs/correcciones-cohorte.md` §4 (trampas TP2) y §5 (checklist) — calibración de qué busca el corrector.
- `docs/security.md` — **lista de falsos positivos conocidos** (CSRF off = decisión aprobada).

### 5.3 Lote 1 — Re-verificar los 13 abiertos de ESTADO.md
Por cada uno: leer el `archivo:línea`, decidir veredicto (§5.6) con evidencia. Lista:

| ID | Sev | Hallazgo | Archivo |
|---|---|---|---|
| **A-PMG-01** | ALTO | IDOR en `replicateProduct`: `copyImages(sourceImageIds)` sin validar pertenencia al `sourceProductId` | `ProductServiceImpl` (replicateProduct) |
| M-MOD-10 | MEDIO | N+1 en `LocationJpaDao.findByStatus` (sin JOIN FETCH `requester`) | `LocationJpaDao.java:65-69` |
| M-T-PAUSE-01 | MEDIO | Cobertura insuficiente `BlockServiceImplTest` (sin unhappy paths) | `BlockServiceImplTest.java` |
| M-PAUSE-06 | MEDIO | `createManualBlock` sin detección de solapamiento con reservas/bloques | `BlockServiceImpl.java:72-80` |
| L-PAUSE-04 | BAJO | `getBlockedDateRanges` devuelve lista mutable | `BlockServiceImpl.java:60-70` |
| T-PAUSE-03 | BAJO | `BlockJpaDaoTest` sin tests para `findManualByProduct`/`deleteBlock` | `BlockJpaDaoTest.java` |
| B-06 | BAJO | `@PathVariable` sin nombre explícito | `FavoritesController.java:45,56` |
| B-07 | BAJO | Dead code `dto/TotalPriceSummary` + `final` inconsistente en interfaces DAO | `persistence-contracts/` |
| B-I-STATS-01 | BAJO | Abreviaciones de mes en inglés (`fn:substring`) | `statistics/product.jsp:239,…` |
| B-T-STATS-01 | BAJO | `ProductViewJpaDaoTest` llama el método bajo test 2 veces en el Exercise | `ProductViewJpaDaoTest.java:330-331` |
| B-STATS-01 | BAJO | `HistoryController` doble query cuando `page > totalPages` | `HistoryController.java:37-40` |
| B-L-STATS-01 | BAJO | `avgRentDurationDaysByProduct` calcula AVG en Java | `RentJpaDao.java:440-454` |
| B-L-STATS-02 | BAJO | `countRepeatRenters` materializa `List` para `.size()` | `RentJpaDao.java:490-499` |

> **Prioridad:** A-PMG-01 primero (es el único ALTO abierto y es seguridad/IDOR — reincidente del patrón ownership). Confirmar el vector y, si es real, derivar un `fix-*.md` aparte.

### 5.4 Lote 2 — Re-verificar los 47 hallazgos de V6
Abrir `V6/TODO_2daEntrega.md` y re-verificar cada hallazgo (especialmente el **ALTO**: `POST /products/{id}/status` acepta estado destino arbitrario sin whitelist). Para cada uno: ¿sigue abierto? ¿se arregló desde V6? ¿es sesgo? Misma matriz de veredictos.

### 5.5 Lote 3 — Caza de net-new (cruzar trampas TP2 + features nuevas)
Por cada eje, un agente que busca el patrón en TODO el repo y reporta solo lo **no nominado antes** (dedup contra ESTADO.md + V6):

1. **`@Async` accediendo a relaciones lazy sin materializar** (`§4.1#1`) — barrer `EmailServiceImpl` + cualquier `@Async`/`@Scheduled` que toque entidades.
2. **`FetchType.EAGER` en cascada** (`§4.1#3`) — grep de `EAGER` en `models/`; confirmar que cada uno está justificado.
3. **Paginación sin patrón 1+1** — DAOs paginados que no usen IDs+`JOIN FETCH` y puedan paginar in-memory.
4. **Precedencia `OR`/`AND` sin paréntesis** en queries dinámicas (`ReportJpaDao`, `ProductJpaDao`, `AdminActionJpaDao` arman WHERE con `ParamMap`).
5. **Paridad de schema HSQLDB vs Flyway** — `ProductJpaDao` usa CTEs PostgreSQL no testeadas en HSQLDB; confirmar que `schema.sql` de test refleja V41–V57 (V46 drop unique, V50 drop columns, V52/V53/V56/V57).
6. **`.size()` sobre colección lazy** / `COUNT` en Java (ya hay 2 abiertos en stats; buscar más).
7. **Máquina de estados nueva `PAUSED_NO_PICKUP_SPOT`** (V56) — transiciones válidas, reactivación automática, guards `MissingPickupSpotException`/409.
8. **Snapshot de `PaymentPreference` en `rents`** (V52/V53) — consistencia entre preferencia del producto al reservar y la guardada; invariante "no borrar CBU con BT pendientes".
9. **Pickup spots refactor** (V48–V57) — soft-delete por inserción sin UNIQUE (validador no ve `userId`), `ProductPickupSpot` `@IdClass`, unicidad catalog-level en `PickupSpotServiceImpl.addSpot`. Cruzar con `ad-hoc/pickup-spots-flow/V2` (A-02 "0 spots reservable").
10. **Ownership / IDOR** más allá de A-PMG-01 — todo endpoint con ID de recurso debe tener `@PreAuthorize` con access-handler; buscar IDs de sub-recursos (imágenes, pickup spots, blocks) que escapen al gate del recurso padre.

### 5.6 Matriz de veredictos (para Lotes 1 y 2)

| Veredicto | Significado | Qué hacer |
|---|---|---|
| `TRUE-POSITIVE` | El hallazgo es real **hoy** en el código | Mantener abierto; derivar `fix-*.md` si no existe |
| `STALE` | Era real pero **ya se arregló** desde que se reportó | Cerrar con cita del commit/código actual |
| `FALSE-POSITIVE` | **Nunca** fue real (lectura equivocada, patrón correcto) | Descartar con evidencia de por qué el patrón es correcto |
| `SESGO` | Sesgo de confirmación: re-flag de una **decisión deliberada/aprobada** | Descartar citando `docs/` que lo aprueba |
| `PARCIAL` | Parte real, parte no | Acotar el hallazgo a lo que realmente queda |

> **Calibradores obligatorios (no re-caer en estos):**
> - **CSRF deshabilitado = `SESGO`/`FALSE-POSITIVE`.** Es decisión aprobada (`docs/security.md` "CSRF — disabled on purpose"). Cualquier "habilitar CSRF" se cierra citando esa sección. (A-SEC1 de admin-panel ya fue descartado por esto.)
> - **`services`→`persistence` en compile = `FALSE-POSITIVE`** (ya está en `runtime` vía `dependencyManagement`, ESTADO.md A-08).
> - **`GENERATED BY DEFAULT AS IDENTITY` en Flyway = `FALSE-POSITIVE`** (es ISO SQL válido en PostgreSQL, ESTADO.md B-04).
> - **Setters residuales en `User`/`Rent` solo para fixtures de test = no es hallazgo** (decisión Sebas, M-13).
> Si un agente "encuentra" uno de estos como nuevo, es señal de que está sesgado — descartarlo.

### 5.7 Formato de salida del DICTAMEN
Seguir `AUDIT_GUIDE.md §3`:
- Header con **veredicto** (estado general + conteo `N hallazgos: X CRÍTICOS, Y ALTOS, Z MEDIOS, W BAJOS`, separando **re-verificados** de **net-new**).
- Tabla de hallazgos (`ID · Severidad · Área · Descripción · Archivo:línea`).
- Sección detallada por hallazgo net-new (densidad según severidad).
- Tabla de **re-verificación** (`ID · veredicto · evidencia`) para Lotes 1 y 2.
- Cada hallazgo justificado contra `PAW_Directives.md` / `CLAUDE.md`(`docs/*`) / wiki (ALTO/CRÍTICO ≥2 refs).
- Apéndices: A (no cerrados), B (build verde — `mvn test`), C (glosario de refs).
- Al cerrar, actualizar `ESTADO.md` (mover cerrados, agregar net-new) y registrar V7 en su header.

---

## 6. Orden de ejecución (fases)

1. **Fase 0 — Setup.** Cambiar a Fable 5. Leer `PAW_Directives.md`, `CLAUDE.md`+`docs/*`, `ESTADO.md`, `V6`, `correcciones-cohorte.md §4–5`. Resolver la DECISIÓN ABIERTA de `<entrega>` (§2).
2. **Fase 1 — Dossier.** Una sección por feature (§4.2/§4.3). Escribir primero la sección transversal de Hibernate/JPA (§4.4). Output: `DEMO_DOSSIER.md`.
3. **Fase 2 — Re-verificación** (Lotes 1 y 2, §5.3/§5.4). Output: tabla de veredictos.
4. **Fase 3 — Caza net-new** (§5.5), dedup contra lo conocido. Output: hallazgos nuevos.
5. **Fase 4 — Síntesis.** Escribir el DICTAMEN V7 (§5.7), actualizar `ESTADO.md`, registrar en CATALOG si corresponde.

> El dossier (Fase 1) y la re-verificación/caza (Fases 2–3) **comparten lectura por feature**: conviene que el mismo agente que escribe el dossier de una feature deje anotado cualquier olor a hallazgo, que alimenta la Fase 3.

---

## 7. Supuestos y decisiones abiertas

- **`<entrega>` de la meta-auditoría:** por defecto `2daEntrega/V7/` (continúa V6). Cambiar a `3eraEntrega/V1/` si arrancó una entrega nueva. (§2)
- **No se aplican fixes acá.** Los `TRUE-POSITIVE` confirmados generan `fix-*.md` aparte, no parches en esta corrida.
- **Verificar, no confiar en los docs:** `docs/architecture.md`/`persistence` dicen "migración in flight" — está desactualizado (todo es JPA). El dossier debe reflejar el **código actual**, no los docs.
- **Sin PII en el dossier ni en el DICTAMEN** (mismas reglas de logging del proyecto).

## 8. Definición de hecho

- [ ] `DEMO_DOSSIER.md` existe, cubre **todas** las features de §4.2, cada una con su bloque Hibernate/JPA + Q&A, y abre con la sección transversal §4.4.
- [ ] Cada afirmación JPA del dossier está verificada contra el código (fetch type, query, 1+1) — cero invenciones.
- [ ] DICTAMEN V7 con: re-verificación de los 13 abiertos + los 47 de V6 (veredicto + evidencia por ID), y los net-new con justificación.
- [ ] Los calibradores de §5.6 respetados (cero re-flag de CSRF/A-08/B-04).
- [ ] `ESTADO.md` actualizado (cerrados movidos, net-new agregados) y header V7 escrito.
- [ ] `mvn test` corrido en lectura → build sigue verde (registrar conteo en Apéndice B).
```

