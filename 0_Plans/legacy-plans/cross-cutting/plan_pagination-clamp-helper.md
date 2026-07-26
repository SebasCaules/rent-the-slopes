# Plan — `Pagination` helper: SSOT del clamp de página

**Tipo:** Refactor (cross-módulo: `models` → `persistence` → `services`)
**Slug:** `pagination-clamp-helper`
**Estado:** ✅ implementado (fases 0-4 + convergencia total). Build verde: persistence 531, services 557.

> **Resultado (2026-06-10).** Se eligió la **convergencia total**: todo método paginado del DAO
> clampea internamente (count + clamp + fetch en una pasada, como `findByCriteria`); services y
> controllers nunca clampean ni re-consultan. Regla documentada en `docs/pagination-and-search.md`
> ("Where the page clamp lives — one rule") y `docs/testing.md` (escenarios 4/8 → "clamps to last page").
> DAOs convergidos: `FavoriteJpaDao`, `ReviewJpaDao`, `ProductViewJpaDao`, `RentJpaDao` (2 dashboards),
> `ProductJpaDao.findByProvider` (2 overloads, arregla el bug latente del Grupo D). Se eliminó el
> doble-count de `getViewHistory` y los lower-clamp redundantes de los dashboards de Rent. Tests de
> escenario 4/8 actualizados a "ClampsToLastPage"; tests de service de clamp/normalize borrados como
> delegaciones redundantes (la regla la cubre el test del DAO).

---

## 1. Problema

La normalización de `pageNumber` (lower clamp `page<1 → 1`, upper clamp `page>last → last`) y la
fórmula de la última página `ceil(totalCount / pageSize)` están **duplicadas y escritas de formas
distintas** por todo el proyecto, y peor: **viven en capas distintas según el método**, con **dos
contratos de DAO incompatibles**.

### 1.1 La fórmula `ceil(total/size)` está duplicada en 8 lugares

| # | Sitio | Línea |
|---|---|---|
| 1 | `models/Page.getTotalPages()` | `Page.java:25` |
| 2 | `persistence/AdminActionJpaDao.findByCriteria` | `:82-84` |
| 3 | `persistence/ProductJpaDao.findByCriteria(AdminProductCriteria)` | `:264-266` |
| 4 | `persistence/ProductJpaDao.clampPage(CatalogCriteria)` (usado por `findByCriteria(CatalogCriteria)` `:427` y `findPagedRentTotalsByCriteria` `:508`) | `:582-584` |
| 5 | `persistence/UserJpaDao.searchPaginated` | `:184-185` |
| 6 | `persistence/ReportJpaDao` (×3: `findByCriteria`, `findByProductId`, `findReportsAwaitingProviderResponse`) | `:93-94`, `:134-135`, `:257-258` |
| 7 | `services/ProductViewServiceImpl.getViewHistory` | `:108-110` |
| 8 | `services/RentServiceImpl.clampPageToLast` | `:677-679` |

### 1.2 El clamp se hace de 5 formas distintas

`pageNumber < 1 ? 1 : pageNumber` · `Math.max(pageNumber, 1)` · `pageNumber >= 1 ? pageNumber : 1`
· `Math.min(Math.max(pageNumber, 1), lastPage)` · `normalizePageNumber(...)` privado.

### 1.3 Hay DOS contratos de DAO incompatibles (la raíz del desorden)

- **DAOs que clampean el upper bound adentro** (overshoot → última página):
  `UserJpaDao:185`, `ReportJpaDao:94/135/258`, `AdminActionJpaDao:84`, `ProductJpaDao:266` y `:584`.
  El servicio solo hace lower clamp (redundante con el del DAO en la práctica).
- **DAOs que NO clampean** (overshoot → contenido vacío) y el **servicio corrige con un re-fetch**:
  `FavoriteJpaDao.findProductIdsByUser` + `ReviewJpaDao.findByProductId`.
  El re-query vive en `FavoriteServiceImpl:80-83` y `ReviewServiceImpl:70-72` (doble fetch de contenido).
  El test `FavoriteJpaDaoTest:217` (`...SecondPageAndTotalLessThanOrEqualToPageSizeReturnsEmptyContent`)
  fija este contrato a nivel DAO (escenario 4 de `docs/testing.md`).
- **DAOs sin upper clamp en ninguna capa** (bug latente, `?page=999` → página vacía):
  `ProductJpaDao.findByProvider` (`:170`, `:206`) ← detrás de `ProductServiceImpl.getProductsByProvider`.
- **Métodos count-first ya óptimos** (cuentan aparte y clampean en una sola query):
  `ProductViewServiceImpl.getViewHistory`, `RentServiceImpl.build{Renter,Provider}DashboardView`.

> Nota de eficiencia (no bloqueante): `getViewHistory` y los dashboards de Rent hoy **cuentan dos
> veces** (un `count` propio en el servicio + el `count` interno del método paginado del DAO). Se
> documenta acá pero **no** se aborda en este plan (lo resolvería la convergencia de contrato — ver
> Fase 5, opcional).

---

## 2. Diseño de la solución

Una **utility no instanciable** en `models` (capa correcta: matemática pura JDK-only; `Page` ya vive
ahí y tanto `persistence` como `services` dependen de `models`). Cumple la convención cátedra de
clase utilitaria (`final` + constructor `private`, ver `docs/guidelines.md`).

```java
package ar.edu.itba.paw.models;

public final class Pagination {

    private Pagination() {
        // utility class — not instantiable
    }

    /** Última página válida (1-based). Total 0 ⇒ 1 (nunca 0, para no producir offset negativo). */
    public static int lastPage(final long totalCount, final int pageSize) {
        return totalCount == 0L ? 1 : (int) Math.ceil((double) totalCount / pageSize);
    }

    /** Clampea la página pedida a [1, lastPage]. */
    public static int clamp(final int requestedPage, final long totalCount, final int pageSize) {
        return Math.min(Math.max(requestedPage, 1), lastPage(totalCount, pageSize));
    }
}
```

**Por qué `clamp` reemplaza todo sin cambiar comportamiento:**

- DAOs que hoy hacen `Math.min(pageNumber, lastPage)` (sin lower clamp, confiando en el servicio):
  `clamp` agrega `Math.max(...,1)`, que es **estrictamente más seguro** y da el mismo resultado para
  los callers actuales (que ya pasan `page≥1`).
- `ProductViewServiceImpl:110` `Math.min(Math.max(pageNumber,1), lastPage)` ≡ `clamp(...)` exacto.
- `RentServiceImpl.clampPageToLast` ≡ `clamp(requestedPage, count, DASHBOARD_PAGE_SIZE)` exacto.

**No se agrega** un helper de orden superior (`clamped(page, IntFunction<Page>)`): como el camino
elegido deja el clamp en cada DAO/método existente, no hace falta. Mantiene la API mínima.

---

## 3. Fases (cada una compila y los tests pasan)

### Fase 0 — Fundación (`models`)

1. Crear `models/src/main/java/ar/edu/itba/paw/models/Pagination.java` (sección 2).
2. `Page.getTotalPages()` delega: `return Pagination.lastPage(totalCount, pageSize);` (SSOT de la fórmula).
3. Test `models`… ⚠️ **OJO:** los docs prohíben tests en `models/`. `Pagination` se testea **indirecto**
   vía los tests de DAO existentes (que ya cubren los 8 escenarios de paginación) y los de servicio.
   No crear `PaginationTest` en `models/`.

**Verificación:** `mvn -q clean test` (todo el proyecto). Sin cambios de comportamiento; `getTotalPages`
es idéntico. ✅ compila, ✅ verde.

---

### Fase 1 — Dedup en DAOs que ya clampean (`persistence`)

Reemplazar la fórmula + `Math.min` inline por `Pagination.lastPage` / `Pagination.clamp`. Comportamiento
idéntico → **cero cambios de test**.

- `UserJpaDao.searchPaginated` (`:184-185`) → `final int clampedPage = Pagination.clamp(pageNumber, totalCount, pageSize);`
- `ReportJpaDao` ×3 (`:93-94`, `:134-135`, `:257-258`) → idem por método.
- `AdminActionJpaDao.findByCriteria` (`:82-84`) → idem.
- `ProductJpaDao`:
  - `findByCriteria(AdminProductCriteria)` (`:264-266`) → `Pagination.clamp(criteria.getPageNumber(), total, pageSize)`.
  - `clampPage(CatalogCriteria, total)` (`:582-584`) → cuerpo pasa a `return Pagination.clamp(criteria.getPageNumber(), total, criteria.getPageSize());` (mantener el método privado como adaptador, o inline en los 2 call-sites `:427`/`:508`).

**Verificación:** `mvn -q test -pl persistence`. ✅ los 8-escenario tests de `User/Report/AdminAction/Product` pasan sin tocarse.

---

### Fase 2 — Dedup en servicios count-first (`services`)

Comportamiento idéntico → **cero cambios de test**.

- `ProductViewServiceImpl.getViewHistory` (`:107-110`): el `lastPage`/`Math.min(Math.max(...))` →
  `final int page = Pagination.clamp(pageNumber, totalCount, HISTORY_PAGE_SIZE);` (mantiene el `countByUser` previo).
- `RentServiceImpl`: borrar `clampPageToLast` (`:676-680`) y en `build{Renter,Provider}DashboardView`
  (`:651`, `:664`) usar `Pagination.clamp(pageNumber, counts.getOrDefault(category, 0L), DASHBOARD_PAGE_SIZE)`.

**Verificación:** `mvn -q test -pl services`. ✅ verde.

---

### Fase 3 — Limpiar lower clamps redundantes en servicios criteria (`services`) — opcional, behavior-identical

Ahora que el DAO clampea ambos bounds (Fase 1), el `pageNumber<1?1` del servicio es redundante.
Quitarlo (o dejar que el DAO reciba el `pageNumber` crudo). Behavior-identical.

- `ProductServiceImpl.findByCriteria` (`:272`), `getProductsByProvider` (`:305`), `searchCatalog`/`normalizePageNumber` (`:854`, `:1082-1083`).
- `ReportServiceImpl` (`:141`, `:163`, `:516`).
- `AdminActionServiceImpl.findByCriteria` (`:64`) + actualizar el comentario `:63`.

> Si una de estas firmas rearma un `Criteria` con `.pageNumber(normalizedPage)`, pasar el `pageNumber`
> crudo y dejar el clamp al DAO. Revisar que el `Page` devuelto siga reflejando el `getPageNumber()`
> del DAO (clampeado), que es lo que ya hace.

**Verificación:** `mvn -q test`. ✅ verde.

---

### Fase 4 — ⚠️ CAMBIO DE CONTRATO (opcional, requiere tocar tests + doc): convergencia a "el DAO siempre clampea"

> **Decisión de la usuaria.** Unifica los outliers al contrato único *"todo DAO paginado clampea
> internamente; overshoot → última página; el servicio nunca re-consulta ni cuenta aparte"*. Es la
> arquitectura más limpia (single fetch + single count en todos lados) y arregla el bug latente del
> Grupo D, pero **cambia comportamiento observable a nivel DAO** y por ende algunos tests + un párrafo
> de `docs/testing.md`.

**4a — Favorite/Review (eliminar el re-query del servicio):**
- `FavoriteJpaDao.findProductIdsByUser`: clampear con `Pagination.clamp` (hoy no clampea).
- `ReviewJpaDao.findByProductId`: idem.
- Borrar el bloque de re-fetch en `FavoriteServiceImpl:78-86` y `ReviewServiceImpl:69-73` (queda una sola llamada).
- **Tests a actualizar:** `FavoriteJpaDaoTest:217` y el equivalente en `ReviewJpaDaoTest`
  (`...SecondPage...TotalLessThanOrEqualToPageSize...`) pasan de esperar **contenido vacío** a esperar
  la **última página** + `getPageNumber() == lastPage`.
- **Doc a actualizar:** `docs/testing.md` escenario 4 — aclarar que para DAOs con clamp, "segunda página
  fuera de rango" devuelve la última página (no vacío). (O dejar el escenario 4 solo para métodos sin clamp,
  si quedara alguno.)

**4b — Grupo D (bug latente):**
- `ProductJpaDao.findByProvider` (`:170`, `:206`): agregar `Pagination.clamp` para que `?page=999` rinda
  la última página en vez de vacío.
- **Test a agregar:** escenario overshoot para `findByProvider` en `ProductJpaDaoTest`.

**Verificación:** `mvn -q test`. ✅ verde tras actualizar los tests citados.

---

## 4. Orden recomendado y riesgo

| Fase | Módulos | Cambia comportamiento | Toca tests | Recomendado |
|---|---|---|---|---|
| 0 | models | No | No | ✅ sí |
| 1 | persistence | No | No | ✅ sí |
| 2 | services | No | No | ✅ sí |
| 3 | services | No (limpieza) | No | ✅ sí |
| 4 | persistence + services + docs | **Sí (contrato DAO)** | Sí | ⚠️ decidir |

**Las Fases 0–3 logran el objetivo de la usuaria** (un único `lastPage` + un único `clamp`, sin
fórmula duplicada, clamp uniforme) **sin riesgo y sin tocar un solo test**. La Fase 4 es la
convergencia arquitectónica (un solo contrato de DAO + arreglo del bug latente); hacerla solo si se
acepta editar los ~3 tests y el párrafo de `docs/testing.md`.

## 5. Checklist cátedra

- [ ] `Pagination` es `final` + constructor `private` (utility no instanciable).
- [ ] Sin tests en `models/` (los DAO/service tests cubren `Pagination` indirecto).
- [ ] Sin magic numbers nuevos; page sizes siguen siendo constantes existentes.
- [ ] `import` de `Pagination` en `persistence` y `services` (ambos ya dependen de `models`).
- [ ] Fase 4: tests de write/paginación con su assert exacto de `getContent()` + metadata (no `size+contains`).
- [ ] Registrar este plan en `0_Plans/CATALOG.md` (sección `cross-cutting/`).
