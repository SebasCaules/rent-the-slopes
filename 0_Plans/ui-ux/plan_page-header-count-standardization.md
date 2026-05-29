# Plan: Estandarización del contador en `<paw:page-header>`

**Tipo:** Refactor  
**Carpeta:** `ui-ux/`  
**Estado:** En progreso — Steps 1–2, 5–10 completados

## Problema

El contador de resultados ("X productos encontrados", "N reservas en total") no es consistente entre páginas:

- `/my-history`, `/favorites`, `/my-publications`: contador en `subtitle` del `page-header`, texto pequeño gris, sin ícono ✓
- `/dashboard/my-rents`, `/dashboard/my-products-rents`: contador en body slot del `page-header`, posición top-right, **con ícono** `bi-collection` ✗
- `/catalog`: contador dentro de la columna de resultados, debajo de la barra de búsqueda, **fuera del page-header** ✗

## Solución

Agregar atributo `countText` (String) al tag `page-header.tag`. Cada JSP resuelve el texto completo mediante i18n (`"5 productos encontrados"`, `"Mostrando 12 de 40 reservas"`, etc.) y el tag solo estandariza ubicación/estilo: renderiza `countText` debajo del h1/subtitle como texto pequeño gris sin ícono. Migrar todas las páginas afectadas.

Rationale: el tag debe controlar la presentación, no construir frases. Esto mantiene pluralización, orden de palabras y mensajes con varios argumentos dentro de Spring i18n, donde ya viven las traducciones.

## Archivos involucrados

| Archivo | Cambio |
|---|---|
| `WEB-INF/tags/page-header.tag` | reemplazar/ajustar API de count a `countText`, render del count |
| `css/typography.css` | +`.page-header__count`, -`.page-header__counter` |
| `i18n/messages.properties` | mantener claves de texto completo existentes; revisar si hace falta renombrarlas |
| `i18n/messages_en.properties` | ídem |
| `i18n/messages_fr.properties` | ídem |
| `i18n/messages_es.properties` | ídem |
| `views/favorites/favorites.jsp` | subtitle → `countText` |
| `views/history/list.jsp` | subtitle → `countText` |
| `views/my-listings/products.jsp` | subtitle → `countText`, body slot intacto |
| `views/dashboard/rents-list.jsp` | quitar body slot counter + ícono, +`countText` conservando semántica all/filtered |
| `views/catalog/catalog.jsp` | mover counter inline al page-header, -vars muertas |

---

## Steps

### ✅ Step 1 — Agregar soporte de count a `page-header.tag`

Estado actual: ya existen atributos `count` y `countLabel`, y el tag renderiza `.page-header__count`.

Ajuste pendiente: reemplazar esa API por `countText` para que el tag no construya frases. El tag debe renderizar el texto completo dentro de un `<p class="page-header__count">` debajo del subtitle (o debajo del h1 si no hay subtitle). Body slot sigue siendo el slot de acciones top-right.

```jsp
<%@ attribute name="countText" required="false" type="java.lang.String" rtexprvalue="true" %>

<c:if test="${not empty countText}">
    <p class="page-header__count"><c:out value="${countText}"/></p>
</c:if>
```

Eliminar los atributos `count` y `countLabel` una vez migrados todos los consumidores.

### ✅ Step 2 — Agregar CSS `.page-header__count` a `typography.css`

```css
.page-header__count {
  margin: 0.15rem 0 0;
  font-size: 1rem;
  color: var(--color-text-muted);
  font-variant-numeric: tabular-nums;
}
```

Estado actual: `.page-header__count` ya existe en `typography.css`.

Nota: `.page-header__counter` se mantiene por ahora porque todavía lo usa `dashboard/rents-list.jsp`. Se elimina en Step 10, después de migrar ese JSP en Step 9.

### Step 3 — Mantener i18n como texto completo

No agregar claves `*.count.label.*`. Mantener los mensajes como textos completos con argumentos cuando sea necesario.

Ejemplos:
```properties
catalog.count.single=1 producto encontrado
catalog.count.many={0} productos encontrados
dashboard.counter.all={0} reservas en total
dashboard.counter.filtered=Mostrando {0} de {1} reservas
```

Esto permite que cada idioma controle pluralización, orden de palabras y frases con más de un número.

Regla de cero: usar siempre la variante plural/many para `0`.

### Step 4 — Revisar traducciones existentes

No crear claves nuevas si las actuales ya expresan correctamente el texto final. Revisar:

```properties
catalog.count.single
catalog.count.many
dashboard.counter.all
dashboard.counter.filtered
```

Nota: `messages_fr.properties` tiene actualmente `catalog.count.single=1 produit trouvés`; corregir a singular: `1 produit trouvé`.

### ✅ Step 5 — Migrar `favorites.jsp`

**Antes:**
```jsp
<spring:message code="catalog.count.single" var="favCountSingle"/>
<spring:message code="catalog.count.many"   var="favCountMany" arguments="${page.totalCount}"/>
<c:set var="favCountText" value="${page.totalCount == 1 ? favCountSingle : favCountMany}"/>
<paw:page-header title="${favTitle}" subtitle="${favCountText}"/>
```

**Después:**
```jsp
<spring:message code="catalog.count.single" var="favCountSingle"/>
<spring:message code="catalog.count.many"   var="favCountMany" arguments="${page.totalCount}"/>
<c:set var="favCountText" value="${page.totalCount == 1 ? favCountSingle : favCountMany}"/>
<paw:page-header title="${favTitle}" countText="${favCountText}"/>
```

### ✅ Step 6 — Migrar `history/list.jsp`

Misma migración que Step 5 con variables `histCountText`.

### ✅ Step 7 — Migrar `my-listings/products.jsp`

Migración del subtitle a `countText`. El body slot (moderation inbox link) **no cambia**.

```jsp
<spring:message code="catalog.count.single" var="mlCountSingle"/>
<spring:message code="catalog.count.many"   var="mlCountMany" arguments="${page.totalCount}"/>
<c:set var="mlCountText" value="${page.totalCount == 1 ? mlCountSingle : mlCountMany}"/>
<paw:page-header title="${myListingsTitle}" countText="${mlCountText}">
    <a href="${moderationInboxUrl}" class="my-listings-inbox-link">...</a>
</paw:page-header>
```

### ✅ Step 8 — Migrar `catalog.jsp`

1. Mantener las variables de mensajes existentes y agregar `catalogCountText`:
```jsp
<spring:message code="catalog.count.single" var="catalogCountSingle"/>
<spring:message code="catalog.count.many"   var="catalogCountMany" arguments="${page.totalCount}"/>
<c:set var="catalogCountText" value="${page.totalCount == 1 ? catalogCountSingle : catalogCountMany}"/>
```

2. Agregar count al page-header:
```jsp
<paw:page-header title="${catalogHeading}"
                 countText="${catalogCountText}"/>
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

### ✅ Step 9 — Migrar `rents-list.jsp`

1. Agregar variable `dashCountText` antes del page-header, conservando la semántica actual:

- tab `activas`: mostrar total general (`dashboard.counter.all`)
- otras tabs filtradas/paginadas: mostrar `shownCount` sobre `totalCount` (`dashboard.counter.filtered`)

```jsp
<c:choose>
    <c:when test="${isActivasTab}">
        <c:set var="dashCountText" value="${counterAll}"/>
    </c:when>
    <c:otherwise>
        <c:set var="dashCountText" value="${counterFiltered}"/>
    </c:otherwise>
</c:choose>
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
                 countText="${dashCountText}"/>
```

4. Mantener `counterAll` y `counterFiltered`; ya no son variables muertas porque alimentan `dashCountText`.

### ✅ Step 10 — Eliminar `.page-header__counter` de `typography.css`

CSS dead code tras el Step 9. Eliminar el bloque completo.

### Step 11 — Limpiar claves i18n obsoletas

Si durante una implementación anterior se agregaron claves `catalog.count.label.*` o `dashboard.count.label.*`, eliminarlas cuando no tengan consumidores. Mantener `catalog.count.single`, `catalog.count.many`, `dashboard.counter.all` y `dashboard.counter.filtered`.

### Step 12 — Smoke test visual (6 páginas)

Para cada página verificar:
- Contador aparece **debajo del h1**, texto pequeño gris, sin ícono
- `/catalog`: contador arriba (en page-header), no en la columna de resultados
- `/my-publications`: link de moderación sigue top-right (body slot intacto)
- `/dashboard/my-rents` y `/dashboard/my-products-rents`: descripción del rol en subtitle, contador debajo
- Dashboard: `activas` mantiene el texto de total general; tabs filtradas mantienen "Mostrando X de Y"
- Paginación: el contador se actualiza al cambiar de página
