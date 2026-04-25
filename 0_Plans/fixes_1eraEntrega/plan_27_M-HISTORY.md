# [M-HISTORY] `history.replaceState` con `${pageContext.request.contextPath}` interpolado en JS — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 15-30 min.
> Dependencias: ninguna. Coordina con plan_9_A3 y plan_25_M-PCARD (mismo patrón).
>
> **Nota**: el TODO original menciona `rent/manage.jsp:232,241,252` pero **el archivo actual NO tiene esos `history.replaceState`**. Las llamadas vivas que coinciden con la descripción están en `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:232, 241, 252`. Este plan trata el archivo correcto.

---

## 1. ANÁLISIS DE FALLA

`products/detail.jsp` invoca `history.replaceState` 3 veces interpolando `${pageContext.request.contextPath}/products/${publication.id}` directamente en JS:

```jsp
<script>
    history.replaceState(null, '', '${pageContext.request.contextPath}/products/${publication.id}');
    ...
</script>
```

`publication.id` es Long (controlado), pero el patrón es el mismo que viene flagged en otros archivos: **construir URL en JSP via concatenación de strings dentro de `<script>` en lugar de `<c:url>`**.

PAW_Directives §6:
> *Para URLs en JSPs, siempre `<c:url>`. Para JS, definir variables con `<c:url>` arriba del `<script>` o emitir como `data-*`.*

¿Por qué importa?

1. **Patrón replicable inseguro**. Si mañana alguien copia este snippet a un JSP donde `publication.id` se reemplaza por algo string-derivado, hay XSS por construcción.
2. **`<c:url>` aplica URL encoding**. Hoy un id numérico no necesita encoding, pero si alguna vez la URL incluye un parámetro string, el patrón actual lo rompe (espacios, `?`, `&`, etc.).
3. **Triple repetición** del mismo string interpolado. Si cambia el path, hay que cambiarlo en 3 lugares — bug por inconsistencia es trivial.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp` (líneas 229-257)
```jsp
<c:choose>
    <c:when test="${selfProviderError eq true}">
        <script>
            history.replaceState(null, '', '${pageContext.request.contextPath}/products/${publication.id}');
            document.addEventListener('DOMContentLoaded', function() {
                new bootstrap.Modal(document.getElementById('selfRentModal')).show();
            });
        </script>
    </c:when>
    <c:otherwise>
        <spring:hasBindErrors name="rentForm">
            <script>
                history.replaceState(null, '', '${pageContext.request.contextPath}/products/${publication.id}');
                document.addEventListener('DOMContentLoaded', function() {
                    openModal();
                });
            </script>
        </spring:hasBindErrors>
    </c:otherwise>
</c:choose>

<c:if test="${not empty rentSent}">
    <script>
        history.replaceState(null, '', '${pageContext.request.contextPath}/products/${publication.id}');
        document.addEventListener('DOMContentLoaded', function() {
            new bootstrap.Modal(document.getElementById('rentSentModal')).show();
        });
    </script>
</c:if>
```

Adicional (línea 262, otro patrón EL en script — ya cubierto por plan_9_A3 pero idéntica preocupación):
```jsp
<script>
(function () {
    var pricePerDay    = ${not empty publication.currentPrice.amount ? publication.currentPrice.amount : 0};
    var currencySymbol = '<c:out value="${publication.currentPrice.currency.symbol}" />';
    ...
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp` — declarar `<c:url var="productCanonicalUrl" .../>` una sola vez y reusarlo en los 3 `history.replaceState`.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Declarar la URL canónica una sola vez

Archivo: `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp`

ANTES (línea 229 — antes del primer `<c:choose>`): no existe declaración.

DESPUÉS — insertar antes del `<c:choose>`:
```jsp
<c:url var="productCanonicalUrl" value="/products/${publication.id}" />

<c:choose>
    ...
```

### Paso 4.2 — Reemplazar las 3 interpolaciones en `history.replaceState`

ANTES (línea 232):
```jsp
history.replaceState(null, '', '${pageContext.request.contextPath}/products/${publication.id}');
```

DESPUÉS:
```jsp
history.replaceState(null, '', '${productCanonicalUrl}');
```

ANTES (línea 241):
```jsp
history.replaceState(null, '', '${pageContext.request.contextPath}/products/${publication.id}');
```

DESPUÉS:
```jsp
history.replaceState(null, '', '${productCanonicalUrl}');
```

ANTES (línea 252):
```jsp
history.replaceState(null, '', '${pageContext.request.contextPath}/products/${publication.id}');
```

DESPUÉS:
```jsp
history.replaceState(null, '', '${productCanonicalUrl}');
```

(El `<c:url>` produce un string ya con context path aplicado y URL-encoded. Como `${productCanonicalUrl}` está dentro de un string literal JS y `<c:url>` no produce caracteres especiales con un `Long` id, queda seguro. Si el día de mañana se agregan query params al `<c:url>`, se mantiene seguro.)

### Paso 4.3 — Bonus: extraer las 3 invocaciones a una función JS común

Para evitar el triple-script con la misma cabecera, refactorizar:

```jsp
<c:url var="productCanonicalUrl" value="/products/${publication.id}" />

<script>
    (function () {
        // Always normalize the URL to the canonical product page.
        history.replaceState(null, '', '${productCanonicalUrl}');
    })();
</script>

<c:if test="${selfProviderError eq true}">
    <script>
        document.addEventListener('DOMContentLoaded', function () {
            new bootstrap.Modal(document.getElementById('selfRentModal')).show();
        });
    </script>
</c:if>

<spring:hasBindErrors name="rentForm">
    <c:if test="${not (selfProviderError eq true)}">
        <script>
            document.addEventListener('DOMContentLoaded', function () {
                openModal();
            });
        </script>
    </c:if>
</spring:hasBindErrors>

<c:if test="${not empty rentSent}">
    <script>
        document.addEventListener('DOMContentLoaded', function () {
            new bootstrap.Modal(document.getElementById('rentSentModal')).show();
        });
    </script>
</c:if>
```

(Ahora el `replaceState` corre siempre — comportamiento equivalente a "siempre que se haya re-renderizado por error/rentSent". Verificar si se quiere mantener la semántica condicional.)

**Recomendación**: hacer **solo** Paso 4.1 + 4.2 (el cambio mínimo). El refactor del Paso 4.3 es opcional y puede romper sutilezas — dejarlo para Sprint 3.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero `${pageContext.request.contextPath}/products/${publication.id}` en JS
grep -n "history.replaceState.*pageContext.request.contextPath" webapp/src/main/webapp/WEB-INF/views/products/detail.jsp
# Esperado: 0 matches

# B. Existe productCanonicalUrl
grep -n "productCanonicalUrl" webapp/src/main/webapp/WEB-INF/views/products/detail.jsp
# Esperado: 4 matches (1 declaración + 3 usos)

# C. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | `GET /products/{id}` (caso normal) | URL en address bar es `/products/{id}` | igual |
| 2 | Submit del rent con error de validación → re-render con `?error=...` | URL se normaliza a `/products/{id}` (history.replaceState) | igual |
| 3 | Self-provider intenta reservar su propio producto | modal de "self-provider" + URL normalizada | igual |
| 4 | Después de `rentSent=true` → modal "enviado" + URL limpia | igual | igual |
| 5 | View source HTML | `'${pageContext.request.contextPath}/products/123'` interpolado | `'${productCanonicalUrl}'` (mismo resultado a runtime) |

### 5.3 Tests a agregar

No aplica.

## 6. RIESGOS Y EDGE CASES

- **`<c:url>` y `${productCanonicalUrl}` in JS string**. JSTL emite el path con context path aplicado (e.g., `/paw/products/42` si la app está deployada bajo `/paw`). Sin context path, emite `/products/42`. En ambos casos es valid JS string literal.
- **Caracteres especiales**. `publication.id` es `Long` — no produce caracteres ofensivos. Si en el futuro se interpola algo string, `<c:url>` aplica URL encoding.
- **Modal opening logic**. El refactor del Paso 4.3 cambia un detalle: hoy si `selfProviderError=true` y `hasBindErrors=true`, se ejecutan AMBOS scripts (los dos `<c:choose>` se renderean). Después del refactor con `<c:if test="${not (selfProviderError eq true)}">` envolviendo el segundo, sólo se ejecuta uno. Si el caso "self-provider AND validation error" no es realista en práctica, el cambio es seguro.
- **TODO referencia archivo equivocado**. El TODO menciona `rent/manage.jsp:232,241,252`. Verificación: `grep -n "history.replaceState" webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp` retorna 0 matches. Las llamadas reales están en `products/detail.jsp`. Este plan trata el archivo correcto.
- **Coordinación con plan_25_M-PCARD y plan_9_A3.** Mismo patrón. Aplicar todos en el mismo PR.

## 7. DEFINICIÓN DE HECHO

- [ ] `products/detail.jsp` declara `<c:url var="productCanonicalUrl" value="/products/${publication.id}" />`.
- [ ] Las 3 invocaciones a `history.replaceState` usan `${productCanonicalUrl}`.
- [ ] No hay más `${pageContext.request.contextPath}/products/${publication.id}` interpolado en JS.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: la URL en el address bar se normaliza correctamente después de errores y rentSent.
