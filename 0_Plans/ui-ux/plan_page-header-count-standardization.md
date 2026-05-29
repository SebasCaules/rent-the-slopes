# Plan: Estandarización del contador en `<paw:page-header>`

**Tipo:** Refactor  
**Carpeta:** `ui-ux/`  
**Estado:** En progreso — Step 1 completado

## Problema

El contador de resultados ("X productos encontrados", "N reservas en total") no es consistente entre páginas:

- `/my-history`, `/favorites`, `/my-publications`: contador en `subtitle` del `page-header`, texto pequeño gris, sin ícono ✓
- `/my-reservations`, `/my-products-rents`: contador en body slot del `page-header`, posición top-right, **con ícono** `bi-collection` ✗
- `/catalog`: contador dentro de la columna de resultados, debajo de la barra de búsqueda, **fuera del page-header** ✗

## Solución

Agregar atributos `count` (Integer) y `countLabel` (String) al tag `page-header.tag`. El tag renderiza `{count} {countLabel}` debajo del h1 como texto pequeño gris sin ícono. Migrar todas las páginas afectadas.

## Archivos involucrados

| Archivo | Cambio |
|---|---|
| `WEB-INF/tags/page-header.tag` | +2 atributos, +render del count |
| `css/typography.css` | +`.page-header__count`, -`.page-header__counter` |
| `i18n/messages.properties` | +4 claves `*.count.label.*`, -2 claves `catalog.count.*` |
| `i18n/messages_en.properties` | ídem |
| `i18n/messages_fr.properties` | ídem |
| `i18n/messages_es.properties` | ídem (puede quedar vacío, hereda) |
| `views/favorites/favorites.jsp` | subtitle → count+countLabel |
| `views/history/list.jsp` | subtitle → count+countLabel |
| `views/my-listings/products.jsp` | subtitle → count+countLabel, body slot intacto |
| `views/dashboard/rents-list.jsp` | quitar body slot counter + ícono, +count+countLabel, -vars muertas |
| `views/catalog/catalog.jsp` | mover counter inline al page-header, -vars muertas |

---

## Steps

### ✅ Step 1 — Agregar atributos `count` y `countLabel` a `page-header.tag`

Declarar dos nuevos atributos opcionales. El tag renderiza `${count} ${countLabel}` dentro de un `<p class="page-header__count">` debajo del subtitle (o debajo del h1 si no hay subtitle). Body slot sigue siendo el slot de acciones top-right.

### Step 2 — Agregar CSS `.page-header__count` a `typography.css`

```css
.page-header__count {
  margin: 0.15rem 0 0;
  font-size: 1rem;
  color: var(--color-text-muted);
  font-variant-numeric: tabular-nums;
}
```

Mismo color y tamaño que `.page-header__subtitle`. Eliminar `.page-header__counter` (dead code tras el Step 9).

### Step 3 — Agregar claves i18n para labels de count (sin número embebido)

Las claves actuales `catalog.count.single` y `catalog.count.many` embeben el número en el mensaje. Reemplazar con claves donde el número lo pone el tag:

**Agregar** en los 4 archivos de mensajes:
```properties
catalog.count.label.single=producto encontrado
catalog.count.label.many=productos encontrados
dashboard.count.label.single=reserva
dashboard.count.label.many=reservas
```

**Eliminar** (quedan sin consumidores tras Steps 5–9):
```properties
catalog.count.single=...
catalog.count.many=...
```

`messages_es.properties` puede heredar del default — agregar solo si la traducción difiere.

### Step 4 — Agregar claves en `messages_en.properties` y `messages_fr.properties`

```properties
# EN
catalog.count.label.single=product found
catalog.count.label.many=products found
dashboard.count.label.single=booking
dashboard.count.label.many=bookings
```

```properties
# FR — completar con traducción
catalog.count.label.single=produit trouvé
catalog.count.label.many=produits trouvés
dashboard.count.label.single=réservation
dashboard.count.label.many=réservations
```

### Step 5 — Migrar `favorites.jsp`

**Antes:**
```jsp
<spring:message code="catalog.count.single" var="favCountSingle"/>
<spring:message code="catalog.count.many"   var="favCountMany" arguments="${page.totalCount}"/>
<c:set var="favCountText" value="${page.totalCount == 1 ? favCountSingle : favCountMany}"/>
<paw:page-header title="${favTitle}" subtitle="${favCountText}"/>
```

**Después:**
```jsp
<spring:message code="catalog.count.label.single" var="favCountLabelS"/>
<spring:message code="catalog.count.label.many"   var="favCountLabelM"/>
<c:set var="favCountLabel" value="${page.totalCount == 1 ? favCountLabelS : favCountLabelM}"/>
<paw:page-header title="${favTitle}" count="${page.totalCount}" countLabel="${favCountLabel}"/>
```

### Step 6 — Migrar `history/list.jsp`

Misma migración que Step 5 con variables `histCountLabelS/M`.

### Step 7 — Migrar `my-listings/products.jsp`

Migración del subtitle al count+countLabel. El body slot (moderation inbox link) **no cambia**.

```jsp
<spring:message code="catalog.count.label.single" var="mlCountLabelS"/>
<spring:message code="catalog.count.label.many"   var="mlCountLabelM"/>
<c:set var="mlCountLabel" value="${page.totalCount == 1 ? mlCountLabelS : mlCountLabelM}"/>
<paw:page-header title="${myListingsTitle}" count="${page.totalCount}" countLabel="${mlCountLabel}">
    <a href="${moderationInboxUrl}" class="my-listings-inbox-link">...</a>
</paw:page-header>
```

### Step 8 — Migrar `catalog.jsp`

1. Reemplazar variables de messages:
```jsp
<%-- Eliminar --%>
<spring:message code="catalog.count.single" var="catalogCountSingle"/>
<spring:message code="catalog.count.many"   var="catalogCountMany" arguments="${page.totalCount}"/>

<%-- Agregar --%>
<spring:message code="catalog.count.label.single" var="catalogCountLabelS"/>
<spring:message code="catalog.count.label.many"   var="catalogCountLabelM"/>
<c:set var="catalogCountLabel" value="${page.totalCount == 1 ? catalogCountLabelS : catalogCountLabelM}"/>
```

2. Agregar count al page-header:
```jsp
<paw:page-header title="${catalogHeading}"
                 count="${page.totalCount}"
                 countLabel="${catalogCountLabel}"/>
```

3. Eliminar el bloque `<div>` con el contador inline (dentro de `.catalog-header`):
```jsp
<%-- Eliminar --%>
<div>
    <c:choose>
        <c:when test="${page.totalCount == 1}">
            <paw:p text="${catalogCountSingle}" cssClass="mb-0" />
        </c:when>
        <c:otherwise>
            <paw:p text="${catalogCountMany}" cssClass="mb-0" />
        </c:otherwise>
    </c:choose>
</div>
```

4. Si el `<div class="mb-3 catalog-header">` queda vacío o sin el contenido count pierde su `mb-3`, ajustar el CSS/estructura del bloque.

### Step 9 — Migrar `rents-list.jsp`

1. Agregar variables de labels antes del page-header:
```jsp
<spring:message code="dashboard.count.label.single" var="dashCountLabelS"/>
<spring:message code="dashboard.count.label.many"   var="dashCountLabelM"/>
<c:set var="dashCountLabel" value="${totalCount == 1 ? dashCountLabelS : dashCountLabelM}"/>
```

2. Quitar body slot counter — eliminar el bloque:
```jsp
<p class="page-header__counter mb-0">
    <i class="bi bi-collection" aria-hidden="true"></i>
    <c:choose>
        <c:when test="${isActivasTab}">
            <span><c:out value="${counterAll}" /></span>
        </c:when>
        <c:otherwise>
            <span><c:out value="${counterFiltered}" /></span>
        </c:otherwise>
    </c:choose>
</p>
```

3. Actualizar el tag:
```jsp
<paw:page-header title="${pageTitle}" subtitle="${subtitle}"
                 count="${totalCount}" countLabel="${dashCountLabel}"/>
```

4. Eliminar variables muertas:
```jsp
<%-- Eliminar --%>
<spring:message code="dashboard.counter.all"      var="counterAll"      arguments="${totalCount}" />
<spring:message code="dashboard.counter.filtered" var="counterFiltered" arguments="${shownCount},${totalCount}" />
```

### Step 10 — Eliminar `.page-header__counter` de `typography.css`

CSS dead code tras el Step 9. Eliminar el bloque completo.

### Step 11 — Eliminar `catalog.count.single` y `catalog.count.many` de los 4 archivos i18n

Verificar con grep que ningún JSP o tag las referencia. Luego eliminar de `messages.properties`, `messages_en.properties`, `messages_fr.properties`.

### Step 12 — Smoke test visual (6 páginas)

Para cada página verificar:
- Contador aparece **debajo del h1**, texto pequeño gris, sin ícono
- `/catalog`: contador arriba (en page-header), no en la columna de resultados
- `/my-publications`: link de moderación sigue top-right (body slot intacto)
- `/my-reservations` y `/my-products-rents`: descripción del rol en subtitle, contador debajo
- Paginación: el contador se actualiza al cambiar de página
