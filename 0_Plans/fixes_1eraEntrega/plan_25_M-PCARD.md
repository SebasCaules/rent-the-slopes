# [M-PCARD] `product-card.tag`: onclick + form action sin sanitizar — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 30-45 min.
> Dependencias: coordina con plan_4_C-CSRF (los forms ya tienen el CSRF token agregado en este archivo, líneas 125 y 142 — bien). Coordina con plan_9_A3 (mismo patrón "EL en JS context").

---

## 1. ANÁLISIS DE FALLA

`product-card.tag` repite el patrón de A3 (XSS por interpolación EL en JS) con `onclick="pcNav(event,'${resolvedId}',-1)"` (líneas 66 y 72) y construye URL de form actions con `${pageContext.request.contextPath}/products/${resolvedId}/status` en lugar de `<c:url>` (líneas 122-123 y 139-140).

`${resolvedId}` viene de `publication.id` (Long, controlado). Hoy no rompe. Pero:

1. **Patrón inseguro** que se va a copy-paste al próximo lugar donde la fuente sí sea string-derivada → XSS.
2. **`${pageContext.request.contextPath}/products/${resolvedId}/status`** es el patrón "construir URL a mano". `<c:url>` es el wrapper canónico que aplica URL encoding y respeta el contextPath. Si mañana se agrega `?foo=bar` con un valor controlado por user, la concatenación rompe; `<c:url>` lo encodea correctamente.

PAW_Directives §6:
> *En atributos `on*`, jamás interpolar EL. Usar `data-*` con `<c:out>` y leer en JS con `el.dataset.x`. Para URLs en JSPs, siempre `<c:url>`.*

Encima, hay **2 forms** flagged (no 1 como decía el TODO): el form `toggle-status-form-${resolvedId}` (líneas 122-134) y el form `delete-product-form-${resolvedId}` (líneas 139-145). Ambos usan el mismo patrón inseguro.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/webapp/WEB-INF/tags/product-card.tag` (líneas 64-76)
```jsp
<c:if test="${hasMultiple}">
    <button class="product-card__arrow product-card__arrow--prev"
            type="button"
            onclick="pcNav(event,'${resolvedId}',-1)"        <!-- línea 66 -->
            aria-label="${pcPrevText}">
        <i class="bi bi-chevron-left"></i>
    </button>
    <button class="product-card__arrow product-card__arrow--next"
            type="button"
            onclick="pcNav(event,'${resolvedId}',1)"         <!-- línea 72 -->
            aria-label="${pcNextText}">
        <i class="bi bi-chevron-right"></i>
    </button>
</c:if>
```

Líneas 122-134 (toggle status form):
```jsp
<form id="toggle-status-form-${resolvedId}" method="post"
      action="${pageContext.request.contextPath}/products/${resolvedId}/status"
      style="display:none;">
    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
    <c:choose>
        <c:when test="${publication.status.name() == 'ACTIVE'}">
            <input type="hidden" name="status" value="PAUSED" />
        </c:when>
        <c:otherwise>
            <input type="hidden" name="status" value="ACTIVE" />
        </c:otherwise>
    </c:choose>
</form>
```

Líneas 138-145 (delete form):
```jsp
<c:if test="${publication.status.name() != 'DELETED'}">
    <form id="delete-product-form-${resolvedId}" method="post"
          action="${pageContext.request.contextPath}/products/${resolvedId}/status"
          style="display:none;">
        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
        <input type="hidden" name="status" value="DELETED" />
    </form>
</c:if>
```

Líneas 156, 168, 199 (otros `onclick` con `${resolvedId}`):
```jsp
onchange="window.confirmPauseProduct('${resolvedId}')"
onchange="document.getElementById('toggle-status-form-${resolvedId}').submit();"
onclick="window.confirmDeleteProduct('${resolvedId}')"
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/webapp/WEB-INF/tags/product-card.tag` —
  - Cambiar los 2 `onclick="pcNav(event,'${resolvedId}',±1)"` a `data-card-id="${resolvedId}" data-direction="±1" onclick="pcNavFromButton(event)"`.
  - Cambiar los 2 form `action="${pageContext.request.contextPath}/.../${resolvedId}/status"` a `<c:url>`.
  - Cambiar los 3 `onchange/onclick` que pasan `'${resolvedId}'` a JS handlers a usar `data-product-id` + función que lee del DOM.
  - Adaptar `pcNav` para leer `data-card-id` en lugar de recibir el id por parámetro.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Cambiar los `onclick="pcNav(...)"` a data-attributes

Archivo: `webapp/src/main/webapp/WEB-INF/tags/product-card.tag`

ANTES (líneas 64-76):
```jsp
<c:if test="${hasMultiple}">
    <button class="product-card__arrow product-card__arrow--prev"
            type="button"
            onclick="pcNav(event,'${resolvedId}',-1)"
            aria-label="${pcPrevText}">
        <i class="bi bi-chevron-left"></i>
    </button>
    <button class="product-card__arrow product-card__arrow--next"
            type="button"
            onclick="pcNav(event,'${resolvedId}',1)"
            aria-label="${pcNextText}">
        <i class="bi bi-chevron-right"></i>
    </button>
</c:if>
```

DESPUÉS:
```jsp
<c:if test="${hasMultiple}">
    <button class="product-card__arrow product-card__arrow--prev"
            type="button"
            data-pc-card-id="${resolvedId}" data-pc-direction="-1"
            onclick="pcNavFromButton(event)"
            aria-label="${pcPrevText}">
        <i class="bi bi-chevron-left"></i>
    </button>
    <button class="product-card__arrow product-card__arrow--next"
            type="button"
            data-pc-card-id="${resolvedId}" data-pc-direction="1"
            onclick="pcNavFromButton(event)"
            aria-label="${pcNextText}">
        <i class="bi bi-chevron-right"></i>
    </button>
</c:if>
```

### Paso 4.2 — Cambiar los form `action` a `<c:url>`

ANTES (líneas 121-134):
```jsp
<c:if test="${publication.status.name() != 'DELETED'}">
    <form id="toggle-status-form-${resolvedId}" method="post"
          action="${pageContext.request.contextPath}/products/${resolvedId}/status"
          style="display:none;">
        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
        ...
    </form>
</c:if>
```

DESPUÉS:
```jsp
<c:url var="statusActionUrl" value="/products/${resolvedId}/status" />
<c:if test="${publication.status.name() != 'DELETED'}">
    <form id="toggle-status-form-${resolvedId}" method="post"
          action="${statusActionUrl}"
          style="display:none;">
        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
        ...
    </form>
</c:if>
```

ANTES (líneas 138-145, segundo form):
```jsp
<c:if test="${publication.status.name() != 'DELETED'}">
    <form id="delete-product-form-${resolvedId}" method="post"
          action="${pageContext.request.contextPath}/products/${resolvedId}/status"
          style="display:none;">
        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
        <input type="hidden" name="status" value="DELETED" />
    </form>
</c:if>
```

DESPUÉS — reusar `${statusActionUrl}`:
```jsp
<c:if test="${publication.status.name() != 'DELETED'}">
    <form id="delete-product-form-${resolvedId}" method="post"
          action="${statusActionUrl}"
          style="display:none;">
        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
        <input type="hidden" name="status" value="DELETED" />
    </form>
</c:if>
```

### Paso 4.3 — Cambiar `onchange/onclick` con `${resolvedId}` a data-attributes

ANTES (líneas 152-162):
```jsp
<input class="form-check-input" type="checkbox" role="switch"
       id="status-toggle-${resolvedId}"
       checked
       onchange="window.confirmPauseProduct('${resolvedId}')"
       style="cursor:pointer;width:2.2em;height:1.15em;margin:0;flex-shrink:0;" />
```

DESPUÉS:
```jsp
<input class="form-check-input" type="checkbox" role="switch"
       id="status-toggle-${resolvedId}"
       checked
       data-pc-product-id="${resolvedId}"
       onchange="window.confirmPauseProductFromInput(event)"
       style="cursor:pointer;width:2.2em;height:1.15em;margin:0;flex-shrink:0;" />
```

ANTES (líneas 165-173, segundo `onchange` para PAUSED):
```jsp
<input class="form-check-input" type="checkbox" role="switch"
       id="status-toggle-${resolvedId}"
       onchange="document.getElementById('toggle-status-form-${resolvedId}').submit();"
       ...
```

DESPUÉS:
```jsp
<input class="form-check-input" type="checkbox" role="switch"
       id="status-toggle-${resolvedId}"
       data-pc-product-id="${resolvedId}"
       onchange="pcSubmitToggleForm(event)"
       ...
```

ANTES (líneas 198-201, delete button):
```jsp
<button class="dropdown-item dropdown-item--danger" type="button"
        onclick="window.confirmDeleteProduct('${resolvedId}')">
    <i class="bi bi-trash me-2"></i><c:out value="${pcDeleteText}"/>
</button>
```

DESPUÉS:
```jsp
<button class="dropdown-item dropdown-item--danger" type="button"
        data-pc-product-id="${resolvedId}"
        onclick="window.confirmDeleteProductFromButton(event)">
    <i class="bi bi-trash me-2"></i><c:out value="${pcDeleteText}"/>
</button>
```

### Paso 4.4 — Actualizar el script inline `pcNav`

ANTES (líneas 209-227):
```jsp
<script>
(function () {
    if (window.__pcNavInit) return;
    window.__pcNavInit = true;
    window.pcNav = function (e, cardId, dir) {
        e.preventDefault();
        e.stopPropagation();
        var wrapper = document.querySelector('[data-pc-id="' + cardId + '"]');
        if (!wrapper) return;
        var imgs = wrapper.querySelectorAll('.product-card__image');
        if (imgs.length < 2) return;
        var active = wrapper.querySelector('.product-card__image--active');
        var idx = Array.prototype.indexOf.call(imgs, active);
        var next = (idx + dir + imgs.length) % imgs.length;
        active.classList.remove('product-card__image--active');
        imgs[next].classList.add('product-card__image--active');
    };
}());
</script>
```

DESPUÉS:
```jsp
<script>
(function () {
    if (window.__pcNavInit) return;
    window.__pcNavInit = true;

    window.pcNavFromButton = function (e) {
        e.preventDefault();
        e.stopPropagation();
        var btn = e.currentTarget;
        var cardId = btn.getAttribute('data-pc-card-id');
        var dir = parseInt(btn.getAttribute('data-pc-direction'), 10);
        if (!cardId || !dir) return;
        var wrapper = document.querySelector('[data-pc-id="' + cardId + '"]');
        if (!wrapper) return;
        var imgs = wrapper.querySelectorAll('.product-card__image');
        if (imgs.length < 2) return;
        var active = wrapper.querySelector('.product-card__image--active');
        var idx = Array.prototype.indexOf.call(imgs, active);
        var next = (idx + dir + imgs.length) % imgs.length;
        active.classList.remove('product-card__image--active');
        imgs[next].classList.add('product-card__image--active');
    };

    window.pcSubmitToggleForm = function (e) {
        var productId = e.currentTarget.getAttribute('data-pc-product-id');
        var form = document.getElementById('toggle-status-form-' + productId);
        if (form) form.submit();
    };

    window.confirmPauseProductFromInput = function (e) {
        var productId = e.currentTarget.getAttribute('data-pc-product-id');
        if (typeof window.confirmPauseProduct === 'function') {
            window.confirmPauseProduct(productId);
        }
    };

    window.confirmDeleteProductFromButton = function (e) {
        var productId = e.currentTarget.getAttribute('data-pc-product-id');
        if (typeof window.confirmDeleteProduct === 'function') {
            window.confirmDeleteProduct(productId);
        }
    };
}());
</script>
```

(Las funciones globales `window.confirmPauseProduct` y `window.confirmDeleteProduct` están definidas en algún `.js` aparte — buscar y verificar que sigan funcionando con el nuevo wrapper.)

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero `${resolvedId}` dentro de atributo on*
grep -nE "on[a-z]+=\"[^\"]*\\\$\{resolvedId\}" webapp/src/main/webapp/WEB-INF/tags/product-card.tag
# Esperado: 0 matches

# B. Cero ${pageContext.request.contextPath}/.../${resolvedId} en form action
grep -n "action=\"\${pageContext\.request\.contextPath}" webapp/src/main/webapp/WEB-INF/tags/product-card.tag
# Esperado: 0 matches

# C. Existe <c:url var="statusActionUrl" ...>
grep -n "<c:url.*statusActionUrl" webapp/src/main/webapp/WEB-INF/tags/product-card.tag
# Esperado: 1 match

# D. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Abrir `/my-listings` con publicación con > 1 imagen | OK + arrows funcionan | OK + arrows funcionan |
| 2 | Click en arrow prev/next del product-card | imagen cambia | imagen cambia |
| 3 | Toggle ACTIVE → PAUSED desde my-listings | confirma + cambia status | confirma + cambia status |
| 4 | Toggle PAUSED → ACTIVE | submit del form | submit del form |
| 5 | Click en delete desde dropdown | confirma + DELETED | confirma + DELETED |
| 6 | View source HTML del card | `onclick="pcNav(event,'1',-1)"` | `data-pc-card-id="1" data-pc-direction="-1" onclick="pcNavFromButton(event)"` |

### 5.3 Tests a agregar

No aplica directamente — son cambios de view/UI. Si se quiere garantizar el patrón "no EL en `on*`" como invariante, agregar plugin maven que falle si grep encuentra patrones ofensivos.

## 6. RIESGOS Y EDGE CASES

- **`window.confirmPauseProduct` y `window.confirmDeleteProduct`** ya existen en algún `.js` externo. Los wrappers nuevos los invocan con el productId leído del DOM. Verificar que esas funciones aceptan `productId` como string (lo natural).
- **Conflicto con plan_4_C-CSRF.** C-CSRF también propone agregar `<c:url>` y CSRF token. Este plan ya tiene el CSRF token agregado (líneas 125 y 142 actuales) — perfecto. Aplicar M-PCARD después de C-CSRF para evitar merge conflicts.
- **Conflicto con plan_9_A3.** Patrón análogo (data-* + handler JS). Aplicar ambos planes en el mismo PR.
- **`data-pc-card-id` vs `data-pc-id` (existente).** El wrapper ya tiene `data-pc-id="${resolvedId}"` en línea 46. Usar nombres distintos (`data-pc-card-id` para el botón) para evitar confusión.
- **Otros tags/JSPs que invocan `pcNav` directamente**. Buscar `grep -rn "pcNav(" webapp/src/main/webapp/`. Si hay más callers fuera de este tag, mantener `window.pcNav` como deprecated wrapper o migrarlos también.

## 7. DEFINICIÓN DE HECHO

- [ ] Cero `onclick="...'${...}'..."` en `product-card.tag`.
- [ ] Cero `action="${pageContext.request.contextPath}..."` — usa `<c:url>`.
- [ ] Los handlers JS leen `data-*` attributes en lugar de recibir el id como parámetro de string interpolado.
- [ ] Carrusel del card sigue funcionando.
- [ ] Toggle ACTIVE/PAUSED sigue funcionando.
- [ ] Delete sigue funcionando.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: View source muestra `data-pc-card-id` en lugar de `'${resolvedId}'`.
