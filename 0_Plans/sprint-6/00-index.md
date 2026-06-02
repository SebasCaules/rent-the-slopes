# Sprint 5 — Índice Maestro de Planes

> Índice consolidado de los 7 planes de feature del Sprint 5 (A–G). Cada plan es **solo planificación**
> (overseer mode): describe qué/por qué/dónde, alternativas con tradeoffs, archivos a tocar, schema, tests,
> riesgos y verificación manual — **sin tocar código fuente**. Para implementar, pasar cada plan por `/implementation`.
>
> Generado con 7 agentes de planificación en paralelo, cada uno auditando el código real (no los planes viejos).

---

## 1. Features → archivo de plan → stories → puntos

| Feature | Archivo | Stories (ID · pts) | Σ pts | Estado base en el repo |
|---|---|---|---|---|
| **A — Catalogue** | [`A-catalogue.md`](A-catalogue.md) | PAW20-244 (2), PAW20-243 (2) | **4** | Solo vista. Infra ya existe (Bootstrap Icons, toast, clipboard). **Cero schema.** |
| **B — Filters** | [`B-filters.md`](B-filters.md) | PAW20-221 (5), PAW20-212 (3), PAW20-211 (5), PAW20-206 (13), PAW20-21 (3) | **29** | Date-range filter ya completo; `TOTAL_PRICE` enum existe pero el DAO lo ignora. **Cero schema.** |
| **C — Pickup & Return** | [`C-pickup-return-experience.md`](C-pickup-return-experience.md) | PAW20-235 (5), PAW20-234 (3), PAW20-233 (3), ~~PAW20-232 (3)~~, PAW20-210 (3), PAW20-209 (3), PAW20-208 (5) | **22** (–3 dup) | **PAW20-233 YA implementado** (cron pickup reminder). 208/209/210 se solapan con `plan_product-pickup-overrides.md`. **Schema ⚠️.** |
| **D — Provider Discovery** | [`D-provider-discovery.md`](D-provider-discovery.md) | PAW20-242 (5), PAW20-241 (3), PAW20-240 (3) | **11** | Rating por-producto ya existe; perfil público de provider **no existe** (crear). **Cero schema** (recomendación conservadora). |
| **E — Provider Product Mgmt** | [`E-provider-product-management.md`](E-provider-product-management.md) | PAW20-222 (2), PAW20-218 (8) | **10** | Contador de review ya existe (con `maxlength` hardcodeado a corregir). Alerta 30 días nueva. **Schema ⚠️ solo si PUSH.** |
| **F — Reviews & Reputation** | [`F-reviews-and-reputation.md`](F-reviews-and-reputation.md) | PAW20-216 (5), PAW20-215 (8), PAW20-214 (5), PAW20-213 (3) | **21** | Infra de reviews muy avanzada (JPA, JOIN FETCH, avg/count). **BASE de B y D.** **Schema ⚠️ (×2).** |
| **G — Account Management** | [`G-user-account-management.md`](G-user-account-management.md) | PAW20-219 (13) | **13** | Infra de deactivation admin (V24) ya existe; falta self-service + recuperación. **Schema ⚠️.** |

**Total Sprint 5: ~110 pts** (descontando el duplicado PAW20-232). Stories netas a implementar: **18** (19 menos el duplicado).

---

## 2. Mapa de dependencias cross-feature

```
                ┌───────────────────────────────────────────────┐
                │  F:PAW20-213  (rating agregado por producto)   │
                │  expone el CONTRATO de reputación:             │
                │   · DTO RatingSummary (average:Double? + count)│
                │   · batch getRatingsByProductIds(ids): Map     │
                │   · regla: filtro/orden por rating EN SQL       │
                └───────────────┬───────────────────────────────┘
                                │  (lo consumen, no recalculan)
            ┌───────────────────┼────────────────────────┐
            ▼                   ▼                         ▼
   B:PAW20-212 (sort)   B:PAW20-211 (min rating)   D:PAW20-242 (rating provider)
   B/D agregan su propio predicado/JOIN en SQL paginado, sobre el contrato de F.

   C:PAW20-208 ─┐
   C:PAW20-209 ─┴─► C:PAW20-210 (renter VE pickup/schedule)   [210 depende de 208+209]

   G:PAW20-219 (soft delete)
      ├─ catálogo: YA filtra enabled=TRUE (fix C-01) → impacto gratis
      └─► D:PAW20-240/242 deben filtrar enabled=TRUE en sus queries NUEVAS de provider
          (no exponer providers dados de baja) ── dependencia dura G→D
```

### Dependencias explícitas

| Origen | Depende de | Naturaleza | Cómo se maneja |
|---|---|---|---|
| B:PAW20-211, B:PAW20-212 | F:PAW20-213 | Contrato de rating (DTO + agregación SQL) | F define el contrato/DTO primero; B agrega filtro (`minRating` en `CatalogCriteria`) y orden (`CatalogOrderBy.RATING`) **en SQL paginado** (`ProductJpaDao.findByCriteria`/`buildOrderBy`), nunca en Java sobre el mapa. |
| D:PAW20-242 | F:PAW20-213 (parcial) | Comparte agregación de rating | La agregación por-producto **ya existe**; D solo suma `getProviderRating(providerId)` (query nueva). Acoplamiento bajo, pero conviene **unificar el DTO `RatingSummary`** entre F (213/214) y D (242) — ver ❓. |
| C:PAW20-210 | C:PAW20-208 + C:PAW20-209 | Funcional (muestra lo que 208/209 definen) | Implementar 208/209 antes; 210 cambia la fuente de datos en `buildRentManageView` a `resolveEffectivePickupDetails`. |
| D:PAW20-240/242 | G:PAW20-219 | Visibilidad (no mostrar cuentas dadas de baja) | Las queries **nuevas** de provider (perfil público, rating) deben filtrar `u.enabled = TRUE`. Si G se implementa después, D debe dejar el filtro previsto desde el inicio. |
| F:PAW20-216 (ownership) | F:PAW20-213 (efecto colateral) | **Ciclo de inyección** | 213 hace que `ProductServiceImpl` inyecte `ReviewService`. 216 **NO** debe inyectar `ProductService` en `ReviewServiceImpl` (crearía ciclo). Resolver ownership navegando `review.getRent().getProduct().getProvider()` dentro de la transacción. Ver §4. |
| B (PAW20-21, 211) | — (interno) | `CatalogCriteria` crece | Extender los constructores de `CatalogCriteria` rompe ~30 call sites de tests → **barrido mecánico en un solo PR**, coordinando PAW20-21 + PAW20-211 juntos. |
| C:PAW20-208/209 | `plan_product-pickup-overrides.md` | Solape de diseño | Decidir per-publicación (reusa ese plan) vs per-reserva (nuevo). Coordinar número de migración (ese plan reclama V36 pero no está implementado). |

---

## 3. ⚠️ Coordinación de migraciones Flyway (BLOQUEANTE — leer antes de implementar schema)

La última migración aplicada es **V35** (`V35__admin_invite_token.sql`). La próxima libre es **V36**.
**6 stories + 1 plan viejo reclaman V36/V37 en paralelo** → colisión garantizada si no se coordina.
Flyway exige números **únicos y crecientes**; el número se asigna **en el orden en que se mergea cada PR**, no por feature.

### Asignación canónica recomendada (cada una sigue siendo ⚠️ pendiente de OK del equipo)

| Versión sugerida | Feature · Story | Cambio de schema | Condición |
|---|---|---|---|
| **V36** | (aplicada) | índice único `product_views (user, product)` | ✅ `V36__product_views_user_product_unique.sql` |
| **V37** | (aplicada) | índice único `reports (product, reporter)` | ✅ `V37__reports_product_reporter_unique.sql` |
| **V38** | F:PAW20-216 | `reply TEXT`, `replied_at TIMESTAMP` en `reviews` | ✅ `V38__add_review_reply.sql` (committed) |
| **V39** | G:PAW20-219 | `deactivation_source VARCHAR(20)` en `users` (`SELF`/`ADMIN`, backfill `'ADMIN'`) | En curso → `V39__add_user_deactivation_source.sql` (renumerada desde V38 para resolver la colisión con `add_review_reply`) |
| **V40** | C:PAW20-234 | `return_reminder_sent BOOLEAN NOT NULL DEFAULT FALSE` en `rents` | Implementada (worktree) |
| **V41** | C:PAW20-208/209 | meeting point + schedules (per-publicación: coordinar con `plan_product-pickup-overrides.md`) | Tras decisión de diseño |
| **V42** | E:PAW20-218 | `stale_alert_sent` (o ventana temporal) en `products` | **Solo si se elige PUSH/cron** (PULL no necesita schema) |

> **Regla operativa:** el número definitivo se fija al abrir el PR (siguiente libre en ese momento). La tabla
> de arriba es el **orden de prioridad sugerido**, no una reserva fija. Cada migración debe actualizar también
> `persistence/src/test/resources/schema.sql` (parity HSQLDB) y, si toca lectura, `populator.sql`.
> **No** dejar que dos PRs distintos tomen el mismo número.

### Features SIN schema (se pueden implementar en cualquier momento)
- **A** (completa), **B** (las 5 stories), **D** (con recomendaciones conservadoras), **E:PAW20-222**, **E:PAW20-218 en modo PULL**.

---

## 4. Riesgo arquitectónico transversal: ciclo `ProductService ↔ ReviewService`

F:PAW20-213 obliga a `ProductServiceImpl` a inyectar `ReviewService` (para enriquecer el catálogo con rating).
Hoy `ReviewServiceImpl` inyecta `RentService` (acíclico). Pero F:PAW20-216 (ownership de la respuesta) tentaría a
inyectar `ProductService` en `ReviewServiceImpl` → **ciclo `ProductService → ReviewService → ProductService`**.

**Resolución acordada (documentada en F):** en 216, resolver el provider **navegando la entidad**
`review.getRent().getProduct().getProvider()` dentro de la transacción (con JOIN FETCH en el `findById`),
**sin** inyectar `ProductService`. Mantiene el grafo de dependencias acíclico. Cualquier implementador de F debe
respetar esto. (Alternativa de emergencia: `@Lazy`, pero es peor — preferir la navegación de entidad.)

---

## 5. Orden de ejecución sugerido

Agrupado en olas por dependencia, riesgo y necesidad de decisión previa. Dentro de cada ola, paralelizable entre personas.

### 🌊 Ola 0 — Quick wins, cero schema, cero dependencias (arrancar ya)
- **A:PAW20-244** (iconos size/gender) · **A:PAW20-243** (compartir link)
- **B:PAW20-221** (fix: search-bar borra fechas → hidden inputs)
- **E:PAW20-222** (contador de chars: dedup `maxlength` ↔ `@Size`, sumarlo a `description`)

*Por qué primero:* todos UI/vista, sin schema, sin tocar el grafo de servicios. Bajan el riesgo y dan demo temprana.

### 🌊 Ola 1 — Fundación de reputación (desbloquea B y D)
- **F:PAW20-213** (rating batch + contrato `RatingSummary` + estrellas en cards) ← **empezar acá, define el contrato**
- **F:PAW20-214** (breakdown de distribución)

*Por qué:* 213 es la piedra angular. Hasta que el contrato no exista, B:211/212 y D:242 no deberían empezar.

### 🌊 Ola 2 — Consumidores del rating
- **B:PAW20-212** (sort por rating) · **B:PAW20-211** (filtro min rating) — coordinar el barrido de `CatalogCriteria`
- **D:PAW20-242** (rating del provider)

### 🌊 Ola 3 — Features independientes de mediano tamaño
- **B:PAW20-206** (sort por precio total — CTE recursivo en SQL; el más pesado de B) · **B:PAW20-21** (rango de precio)
- **D:PAW20-240** (perfil público de provider) · **D:PAW20-241** (otros productos del provider)
- **E:PAW20-218** (alerta 30 días — recomendado PULL en MyListings)

### 🌊 Ola 4 — Schema-heavy / requieren decisión previa del equipo
- **G:PAW20-219** (soft delete — V39; coordinar con D para el filtro `enabled=TRUE`)
- **F:PAW20-216** (responder reviews — V37; cuidar el ciclo) · **F:PAW20-215** (foto en review — V38; multipart)
- **C:PAW20-234** (return reminder — V40) · **C:PAW20-208/209/210** (pickup/return per-reserva vs per-publicación — V41, decisión)
- **C:PAW20-235** (contactar provider — sin schema si es `mailto:`)
- **C:PAW20-233** (pickup reminder — **solo verificar**, ya implementado)

---

## 6. ⚠️ Bloqueantes consolidados (requieren OK antes de implementar)

1. **Migraciones V36–V41** (§3): asignación de números + aprobación de cada cambio de schema.
2. **C:PAW20-208/209** — decisión de diseño per-publicación vs per-reserva + coordinación con `plan_product-pickup-overrides.md`.
3. **E:PAW20-218** — elegir PULL (sin schema) vs PUSH (schema + cron idempotente) antes de tocar nada.
4. **Ciclo `ProductService ↔ ReviewService`** (§4) — respetar la resolución por navegación de entidad en F:216.

---

## 7. ❓ Preguntas abiertas para el equipo (consolidadas de los 7 planes)

### Catalogue (A)
1. ¿Iconos `bi-rulers`/`bi-people` (consistencia con el detalle) u otro set?
2. Compartir = copiar al portapapeles (recomendado) vs Web Share API. ¿Solo en detalle o también en cards?
3. Botones/badges: ¿texto+icono o icon-only (define si hace falta `aria-label` i18n)?
4. Link compartido: `window.location` (simple) vs forzar `app.base-url` (dominio de prod)?

### Filters (B)
5. Rango de precio: ¿en USD normalizado o en moneda nominal?
6. Con fechas activas, ¿swap automático del sort a "precio total" o mostrar ambas opciones?
7. Productos sin reseñas: ¿al final del sort / excluidos del filtro `minRating`, o `COALESCE(avg,0)` = tratar como 0? (recomendado: como 0)
8. ¿Extender `CatalogCriteria` (PAW20-21 + 211) en un único PR con barrido mecánico de ~30 call sites?

### Pickup & Return (C)
9. **PAW20-232 es duplicado idéntico de PAW20-233 (pickup reminder).** ¿Se descarta, o el ticket debía decir "return date" y se fusiona con 234?
10. PAW20-208/209: ¿meeting point/schedule **per-publicación** (reusa el plan existente) o **per-reserva** (nuevo, más caro)?
11. ¿Una franja horaria única o dos (pickup vs return)?
12. PAW20-235 "contactar": ¿`mailto:` (conservador, casi hecho) o mensajería in-app (gran scope, no pedido)?
13. ¿Extender el cron existente o un `@Scheduled` separado para el return reminder?

### Provider Discovery (D)
14. ¿Qué campos del provider son públicos? (¿solo nombre+foto+rating+productos, o también address/availability?)
15. Orden y cantidad del teaser "otros productos del provider".
16. Rating del provider: ¿AVG global sobre todas las reviews (recomendado) o promedio de promedios por producto?
17. ¿Unificar un único DTO `RatingSummary` compartido entre F (213/214) y D (242)?

### Provider Product Mgmt (E)
18. Alerta de productos stale: ¿PULL (MyListings, recomendado), PUSH (mail/cron) o ambos?
19. Si PUSH: frecuencia del cron y reset de la flag.
20. ¿Qué cuenta como "reserva" y con qué fecha? **`rents` no parece tener `created_at`** → anclar en `block.blockFrom/blockTo` o requeriría otra migración.
21. ¿El contador de caracteres aplica también a `title`/`brand`, o solo a description + review comment?

### Reviews & Reputation (F)
22. Respuesta del provider: ¿1 sola por review? ¿editable/borrable? ¿hace falta hilo (back-and-forth)?
23. Foto de review: ¿1 sola o varias? ¿obligatoria u opcional (recomendado opcional)? ¿pública o restringida (recomendado pública)?
24. ¿Dónde responde el provider: inline en `detail.jsp` (recomendado) o desde el dashboard? ¿`ReviewController` nuevo?

### Account Management (G)
25. Mecanismo de recuperación: ¿reactivar logueando + verificar password (recomendado, sin tokens/mails) o token por mail + ventana de gracia/purga?
26. ¿Se puede dar de baja con reservas activas? (recomendado: bloquear vía `RentDao.hasActiveRents`)
27. Reviews de una cuenta dada de baja: ¿se mantienen como histórico (recomendado), se anonimizan o se ocultan?
28. ¿Mail de confirmación de baja sí/no? ¿"Olvidé contraseña" debería reactivar la cuenta?
29. Mensaje de login para cuenta inactiva: ¿genérico o diferenciado (SELF vs ADMIN vs no-verificado)?

---

## 8. Notas de proceso

- Todos los planes respetan: i18n **es/en/fr + default**, `<c:out>`/`<c:url>`/`<spring:message>`/`<sec:authorize>` en JSP,
  lógica de negocio solo en services, ownership en services, tests sin `Mockito.verify`/`spy`, DAO write tests con
  `JdbcTestUtils.countRowsInTableWhere`, paginación 1+1 para relaciones.
- **Anti-reincidencia TP1/TP2 (Grupo 10):** ningún plan mete lógica de dominio en controllers ni JSP; el cálculo de
  rating/breakdown/percentages, elegibilidad y ownership van al service.
- Cada plan registrado en `0_Plans/CATALOG.md` bajo la sección `sprint-5/`.
