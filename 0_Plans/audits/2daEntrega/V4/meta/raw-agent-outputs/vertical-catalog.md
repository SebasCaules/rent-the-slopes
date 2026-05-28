# Vertical Slice Audit — CATALOG

Commit: `0eb88155` · Branch: `main`
(Raw output persisted by orchestrator — agent's own Write was denied.)

## Resumen ejecutivo

| Severidad | Cantidad |
|---|---|
| CRÍTICA | 1 |
| ALTA | 5 |
| MEDIA | 6 |
| BAJA | 4 |
| Observaciones (⚠️) | 3 |

**TL;DR:**
- **1 CRÍTICA**: catálogo público lista productos de usuarios desactivados (`User.enabled=false`) — fuga de datos de cuentas baneadas/moderadas.
- **5 ALTAS**: form de búsqueda no preserva sort/fecha; falta clamp superior de `page`; `alt` hardcodeado en español; `findFeatured` con IDs mágicos `1L..4L`; falta `lang` dinámico en `<html>`.
- **MEDIAS**: lógica de mapeo slug→imagen hardcoded en `landing.jsp`; `LandingController` con `@RequestMapping` viejo; `CatalogOrderBy.TOTAL_PRICE` declarado pero ignorado en `buildOrderClause`; `totalCount - excluded` solo por página actual; count/ids queries con joins distintos; `<paw:h1 color="#ffffff">` genera clase CSS inválida.

---

## HALLAZGO [S][1] — Catálogo no filtra por `provider.enabled=true` (CRÍTICA)
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:346-385`
Catálogo público (`findByCriteria`) solo filtra `p.status='ACTIVE'`. Existe flujo de desactivación de usuarios (`UserServiceImpl.deactivateUser` invocado desde `ReportServiceImpl:260,:554`). Productos de usuario desactivado siguen visibles y reservables.
Fix: `AND EXISTS (SELECT 1 FROM users u WHERE u.id = p.provider_id AND u.enabled = TRUE)` o cascadear productos a PAUSED en deactivateUser.
Justif: docs/security.md (ownership/visibility), docs/pagination-and-search.md (catalog visibility), docs/correcciones-cohorte.md §3.1 #2.

## HALLAZGO [V][1] — Search form NO preserva orderBy/direction/dateFrom/dateTo (ALTA)
**Archivo:** `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:161-182`
Justif: docs/pagination-and-search.md State rules + hidden fields.

## HALLAZGO [V][2] — Falta clamp superior de page (ALTA)
**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:681-683` + `CatalogController.java:105`
normalizePageNumber solo clampea hacia abajo. ?page=999 → página vacía + paginador roto.
Justif: docs/pagination-and-search.md clamp + anti-patterns; correcciones-cohorte §3.2.

## HALLAZGO [V][3] — alt hardcodeado en español, reincidencia TP1 G10 (ALTA)
**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/product-card.tag:77`
Branch fallback hardcodea "Imagen del producto:". Clave i18n ya existe (productCard.imageAlt).
Justif: docs/views-and-jsp.md i18n alt/title/aria-label; correcciones-cohorte §2.1 (finding nominal G10 — REINCIDENCIA = doble penalización).

## HALLAZGO [L][1] — findFeatured con IDs mágicos 1L..4L (ALTA)
**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:107-122`
FEATURED_IDS={1L,2L,3L,4L} + filtra en memoria. Fix: columna featured BOOLEAN + LocationDao.findFeatured.
Justif: docs/guidelines.md magic numbers; correcciones-cohorte §3.1 #9; anti-patterns.

## HALLAZGO [V][4] — <html> sin lang dinámico (ALTA)
**Archivos:** `catalog/catalog.jsp:9`, `landing/landing.jsp:13`
Fix: `<html lang="${pageContext.response.locale}">`.
Justif: correcciones-cohorte §4.1 #13 (TP2 G7 corrector B); anti-patterns lang hardcoded.

## HALLAZGO [V][5] — Mapeo slug→asset-image hardcoded en JSP (MEDIA)
**Archivo:** `landing/landing.jsp:48-64` — c:choose con slugs bariloche/san-martin/mendoza/ushuaia.
Justif: docs/domain-and-layering.md (no business logic en views); views-and-jsp.md; correcciones-cohorte §3.1 #1.

## HALLAZGO [C][1] — CatalogOrderBy.TOTAL_PRICE declarado pero no soportado (MEDIA)
**Archivos:** `models/.../enums/CatalogOrderBy.java:7`, `ProductJpaDao.java:326-342` (cae a TITLE default silently).
Justif: docs/guidelines.md enums; anti-patterns.

## HALLAZGO [A][1] — searchCatalog decrementa totalCount solo por página actual (MEDIA)
**Archivo:** `ProductServiceImpl.java:592-608` — excluded solo cuenta página actual → totalPages oscila.
Justif: docs/domain-and-layering.md invariante price; pagination-and-search.md metadata.

## HALLAZGO [A][2] — Count y ids queries usan joins distintos (MEDIA)
**Archivo:** `ProductJpaDao.java:265-286` — idsQuery aplica EFFECTIVE_PRICE_JOIN, countQuery solo con currency filter.
Justif: pagination-and-search.md consistencia; guidelines.md data access.

## HALLAZGO [V][6] — <paw:h1 color="#ffffff"> genera clase CSS inválida (MEDIA)
**Archivos:** `landing/landing.jsp:32`, `h1.tag:13` → class text-color-#ffffff inválida.
Justif: docs/guidelines.md CSS guidelines.

## HALLAZGO [L][2] — LandingController usa @RequestMapping(method=GET) en vez de @GetMapping (MEDIA)
**Archivo:** `LandingController.java:20`.
Justif: correcciones-cohorte §2.1 (finding nominal G10 ErrorController).

## HALLAZGO [T][1] — Tests searchCatalog no cubren path NoPriceForRentRangeException (BAJA)
**Archivo:** `ProductServiceImplTest.java:747-777`.

## HALLAZGO [V][7] — spring:message arguments CSV puede romperse con comas (BAJA)
**Archivo:** `catalog/catalog.jsp:217-218`.

## HALLAZGO [B][1] — Page.getTotalPages() retorna 1 cuando totalCount==0 (BAJA)
**Archivo:** `models/.../Page.java:24`.

## HALLAZGO [B][2] — Hidden inputs duplicados filter form vs search form (BAJA)
**Archivos:** `catalog/catalog.jsp:36-153`, `:161-182`.

## OBSERVACIONES
- ⚠️ loadProducts JOIN FETCH provider+location pero NO images (1+1 batch correcto) — ProductJpaDao.java:288-302.
- ⚠️ Hidden inputs en search-bar usan value="${locSlug}" sin c:out (slugs de enum, no XSS real, pero inconsistente).
- ⚠️ FEATURED_IDS acoplado con switch hardcoded de landing.jsp.