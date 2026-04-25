# [A3] XSS en interpolación EL dentro de JavaScript — ALTA

> Auditor: Claudio. Severidad: **ALTA** (CRÍTICO real en `image-carousel.tag`). Tiempo estimado: 1-2 h.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

Tres sitios interpolan **EL crudo dentro de contextos JavaScript** (atributos `on*` o bloques `<script>`). Los tres son XSS por construcción, aunque hoy "no exploten" porque las fuentes son seguras. La regla es de defensa en profundidad — la cátedra descontó por menos en TP1.

### 1.1 `image-carousel.tag:32` — el crítico real

```jsp
<img id="carousel-main-img"
     src="${ctx}/images/${images[0].id}"
     alt="${carouselMainAlt}"
     class="image-carousel__main-img--clickable"
     onclick="window.location.href='${href}'" />
```

`href` es un atributo del tag (línea 5: `<%@ attribute name="href" required="false" type="java.lang.String" %>`). Si en algún caller `href` proviene de input de usuario o de un campo string-derivado, una comilla simple en `href` rompe el atributo y permite inyección JS:

```
href = "x';alert(document.cookie);//"
→ render: onclick="window.location.href='x';alert(document.cookie);//'"
→ ejecuta: alert(document.cookie)
```

Hoy los callers (`product-card.tag`, etc.) construyen `href` con `<c:url>` que produce paths controlados — pero el patrón en sí está roto. El día que alguien meta un `href` derivado de un user input (búsqueda, slug, etc.), hay XSS. El fix correcto: NO interpolar EL en JS — usar `data-*` y leer en JS.

### 1.2 `publishProduct.jsp:74,78` y `editProduct.jsp:82,85`

```jsp
window.__publishFormConfig = {
    categoryGroupMap: {
        <c:forEach items="${categoryGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
    },
    sizeGroupMap: {
        <c:forEach items="${sizeGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
    }
};
```

Hoy `categoryGroupMap` y `sizeGroupMap` vienen de enums (`Category.name()`, `CategoryGroup.name()`) — strings controlados sin caracteres especiales. Pero el patrón de "construir JSON a mano interpolando EL en `<script>`" es exactamente lo que pide la cátedra que NO se haga. El día que alguien sume un `Map<String, String>` con valores de usuario, tenés XSS.

PAW Wiki (`concepts/JSP Security.md`):
> *Nunca interpolar EL crudo (`${...}`) dentro de bloques `<script>` ni de atributos `on*`. Usar `data-*` con escape correcto del atributo, leer en JS con `el.dataset.x` y `JSON.parse(...)`.*

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag` (líneas 26-41)
```jsp
<c:choose>
    <c:when test="${noLightbox}">
        <img id="carousel-main-img"
             src="${ctx}/images/${images[0].id}"
             alt="${carouselMainAlt}"
             class="image-carousel__main-img--clickable"
             onclick="window.location.href='${href}'" />
    </c:when>
    <c:otherwise>
        <img id="carousel-main-img"
             src="${ctx}/images/${images[0].id}"
             alt="${carouselMainAlt}"
             class="image-carousel__main-img--clickable"
             onclick="openLightbox(this.src)" />
    </c:otherwise>
</c:choose>
```

Archivo: `webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp` (líneas 66-91)
```jsp
<script>
    window.__publishFormConfig = {
        maxMb: 10,
        maxFiles: 7,
        showCoverBadge: true,
        categoryGroupMap: {
            <c:forEach items="${categoryGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
        },
        sizeGroupMap: {
            <c:forEach items="${sizeGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
        }
    };

    function goBackOrHome() {
        var ref = document.referrer;
        if (ref && ref.indexOf(window.location.host) !== -1) {
            history.back();
        } else {
            window.location.href = '${pageContext.request.contextPath}/';   // ← también ofensivo (M-HISTORY-style)
        }
    }
</script>
```

Archivo: `webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp` (líneas 75-88) — patrón idéntico.

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag` — reemplazar `onclick="window.location.href='${href}'"` por `data-href` + handler JS.
- `webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp` — emitir `categoryGroupMap` y `sizeGroupMap` como JSON serializado en un `data-*` del root, leerlo con `JSON.parse(el.dataset.config)`.
- `webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp` — idem.
- (Recomendado, paralelo) `PublishProductController` y `EditProductController` — exponer un solo `publishFormConfigJson` ya serializado por Jackson en lugar de los dos mapas sueltos.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — `image-carousel.tag`: data-href + handler

ANTES (líneas 26-41):
```jsp
<c:choose>
    <c:when test="${noLightbox}">
        <img id="carousel-main-img"
             src="${ctx}/images/${images[0].id}"
             alt="${carouselMainAlt}"
             class="image-carousel__main-img--clickable"
             onclick="window.location.href='${href}'" />
    </c:when>
    <c:otherwise>
        <img id="carousel-main-img"
             src="${ctx}/images/${images[0].id}"
             alt="${carouselMainAlt}"
             class="image-carousel__main-img--clickable"
             onclick="openLightbox(this.src)" />
    </c:otherwise>
</c:choose>
```

DESPUÉS:
```jsp
<c:choose>
    <c:when test="${noLightbox}">
        <img id="carousel-main-img"
             src="${ctx}/images/${images[0].id}"
             alt="${carouselMainAlt}"
             class="image-carousel__main-img--clickable"
             data-href="<c:out value='${href}'/>"
             onclick="carouselNavigate(this)" />
    </c:when>
    <c:otherwise>
        <img id="carousel-main-img"
             src="${ctx}/images/${images[0].id}"
             alt="${carouselMainAlt}"
             class="image-carousel__main-img--clickable"
             onclick="openLightbox(this.src)" />
    </c:otherwise>
</c:choose>
```

Y agregar al bloque `<script>` del tag (después de `closeLightbox`):
```javascript
function carouselNavigate(el) {
    var href = el.getAttribute('data-href');
    if (href) {
        window.location.href = href;
    }
}
```

(El `<c:out value='${href}'/>` aplica HTML escape correcto al atributo. Como no estamos interpolando dentro de JS sino dentro de un atributo HTML, el escape es estándar y no requiere reglas especiales.)

### Paso 4.2 — `publishProduct.jsp`: JSON via data-attribute

#### Opción recomendada — el controller serializa el mapa con Jackson y la JSP lo emite como string JSON

En `PublishProductController` (y `EditProductController`):
```java
@ModelAttribute("publishFormConfigJson")
public String publishFormConfigJson() throws JsonProcessingException {
    final Map<String, Object> config = new LinkedHashMap<>();
    config.put("maxMb", 10);
    config.put("maxFiles", 7);
    config.put("showCoverBadge", true);
    config.put("requirePhotos", true);
    config.put("categoryGroupMap", buildCategoryGroupMap());
    config.put("sizeGroupMap", buildSizeGroupMap());
    return new ObjectMapper().writeValueAsString(config);
}
```

(Cachear el `ObjectMapper` como campo, no instanciarlo por request.)

ANTES (`publishProduct.jsp` líneas 66-91):
```jsp
<script>
    window.__publishFormConfig = {
        maxMb: 10,
        maxFiles: 7,
        showCoverBadge: true,
        categoryGroupMap: {
            <c:forEach items="${categoryGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
        },
        sizeGroupMap: {
            <c:forEach items="${sizeGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
        }
    };
    ...
</script>
```

DESPUÉS:
```jsp
<div id="publish-form-config" data-config="<c:out value='${publishFormConfigJson}'/>" hidden></div>

<script>
    (function() {
        var el = document.getElementById('publish-form-config');
        window.__publishFormConfig = JSON.parse(el.dataset.config);
    })();

    function goBackOrHome() {
        var ref = document.referrer;
        if (ref && ref.indexOf(window.location.host) !== -1) {
            history.back();
        } else {
            window.location.href = document.getElementById('publish-form-config').dataset.home;
        }
    }
</script>
```

Y agregar al `<div>` el atributo `data-home`:
```jsp
<c:url var="homeUrl" value="/" />
<div id="publish-form-config"
     data-config="<c:out value='${publishFormConfigJson}'/>"
     data-home="<c:out value='${homeUrl}'/>"
     hidden></div>
```

### Paso 4.3 — `editProduct.jsp`: idem

Aplicar el mismo patrón al edit. La única diferencia con publish: `showCoverBadge: false`, `requirePhotos: false`. Agregar otro `@ModelAttribute("publishFormConfigJson")` en `EditProductController` (o pasar un `Map<String, Boolean>` y reusar el método).

### Paso 4.4 — Verificar `publish-form.js`

El script `publish-form.js` lee `window.__publishFormConfig.categoryGroupMap` etc. Debería seguir funcionando idéntico — el JSON parsed produce un objeto con las mismas keys.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero EL crudo dentro de atributos on* en image-carousel.tag
grep -n "onclick=\".*\\\${" webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag
# Esperado: 0 matches

# B. Cero <c:forEach interpolando EL dentro de <script> en publishProduct/editProduct
grep -A1 "<script" webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp | grep -c "<c:forEach"
grep -A1 "<script" webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp | grep -c "<c:forEach"
# Esperado: 0 en ambos (todo el config viene como JSON via data-attribute)

# C. Existe data-config con publishFormConfigJson
grep -n "data-config" webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp
grep -n "data-config" webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp
# Esperado: matches en ambos

# D. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Abrir `/publish` y subir un producto, click en publicar | OK | OK |
| 2 | View source HTML, ver el `data-config` con JSON escapado HTML | (no existe) | aparece |
| 3 | DevTools console: `window.__publishFormConfig.categoryGroupMap` | objeto con 4-N entries | objeto con 4-N entries |
| 4 | Abrir `/products/{id}/edit` y guardar | OK | OK |
| 5 | En `image-carousel` con `noLightbox=true`, click en imagen | navega al href | navega al href |
| 6 | (Test de inyección) llamar al carousel con `href="x';alert(1);//"` | ejecuta alert | navega a la URL literal `x';alert(1);//` (segura) |

### 5.3 Tests a agregar

No aplica directamente — son cambios de view. Si se quiere garantizar la regla "no EL en JS" como invariante, agregar un test maven que falle si `grep -rn "onclick=\".*\\\${" webapp/src/main/webapp/` retorna match (script en `pom.xml` con plugin `exec`).

## 6. RIESGOS Y EDGE CASES

- **`<c:out value='...'/>` dentro de un atributo HTML.** El escape default de JSTL transforma `'` en `&#039;`, `"` en `&#034;`, `<` en `&lt;`, `&` en `&amp;`. Eso es correcto para atributos. Cuando JS hace `JSON.parse(el.dataset.config)`, el browser ya hizo el unescape HTML antes de exponerlo al DOM, así que el JSON queda intacto.
- **`href` vacío.** El nuevo `carouselNavigate` valida `if (href)` — si está vacío no hace nada, en lugar de redirigir a `/` (comportamiento actual con `''`).
- **`PublishFormOptionsHelper`.** El proyecto ya tiene un `PublicationFormOptionsHelper` (mencionado en el TODO línea 177) que arma los maps. Reusarlo en el `@ModelAttribute("publishFormConfigJson")`.
- **Coordinación**: ningún plan depende de éste; es atómico. Sí coordina con M-PCARD (otro patrón "EL en atributo on*") y M-MODAL (idem en `<script>`).

## 7. DEFINICIÓN DE HECHO

- [ ] `image-carousel.tag` no tiene `onclick="...'${...}'..."` — usa `data-href` + handler `carouselNavigate`.
- [ ] `publishProduct.jsp` no tiene `<c:forEach>` dentro de `<script>` interpolando `${entry.key/value}`.
- [ ] `editProduct.jsp` ídem.
- [ ] `PublishProductController` y `EditProductController` exponen `publishFormConfigJson` como string JSON (o equivalente).
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: subir/editar producto sigue funcionando, talles aparecen/se ocultan según categoría.
- [ ] Manual: image-carousel con `href` con apóstrofe NO ejecuta JS arbitrario.
