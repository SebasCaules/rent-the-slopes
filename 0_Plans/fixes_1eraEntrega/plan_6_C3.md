# [C3] Scriptlets `<%= %>` en `catalog.jsp` — CRÍTICA

> Auditor: Claudio. Severidad: **CRÍTICA**. Tiempo estimado: 30 min.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

PAW_Directives §6 es claro: **NUNCA usar scriptlets ni expresiones Java en JSPs. Solo JSTL + EL.** El motivo no es estilístico — es porque mezclar Java en la vista mata la separación de concerns, dificulta el testing, fuerza imports en archivos de presentación, y abre la puerta a que mañana alguien meta lógica de negocio en el JSP. La cátedra descontó por esto en TP1.

`catalog.jsp` tiene 4 `<%@ page import %>` y 4 `<c:set value="<%= ... %>">` para inyectar `Location.values()`, `Category.values()`, `Gender.values()`, `Condition.values()` al contexto del JSP. Es el caso de libro: lógica que pertenece al **controller** filtrada al view porque "es más rápido". El precio: un JSP que importa enums del modelo, ejecuta código Java en runtime y rompe el contrato del MVC.

La solución es trivial: el `CatalogController` ya tiene los enums disponibles vía `Category.values()` etc., y Spring tiene `@ModelAttribute` precisamente para inyectar valores comunes al modelo de cada request del controller. 4 métodos de 1 línea, los `<c:set>` y los imports desaparecen.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp` (líneas 1-30)
```jsp
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="ar.edu.itba.paw.models.enums.Location" %>           <!-- línea 2 -->
<%@ page import="ar.edu.itba.paw.models.enums.Category" %>           <!-- línea 3 -->
<%@ page import="ar.edu.itba.paw.models.enums.Gender" %>             <!-- línea 4 -->
<%@ page import="ar.edu.itba.paw.models.enums.Condition" %>          <!-- línea 5 -->

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
...
<section class="section-secondary">
    <div class="container">
    <c:set var="locations" value="<%= Location.values() %>" />       <!-- línea 27 -->
    <c:set var="categories" value="<%= Category.values() %>" />      <!-- línea 28 -->
    <c:set var="genders" value="<%= Gender.values() %>" />           <!-- línea 29 -->
    <c:set var="conditions" value="<%= Condition.values() %>" />     <!-- línea 30 -->
```

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java` (estado actual: NO tiene `@ModelAttribute` para los enums; el método `catalog` empieza en línea 47)

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java` — agregar 4 métodos `@ModelAttribute` que expongan los enums al modelo.
- `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp` — eliminar las 4 directivas `<%@ page import %>` (líneas 2-5) y los 4 `<c:set value="<%= ... %>">` (líneas 27-30).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Agregar `@ModelAttribute` al `CatalogController`

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java`

Insertar dentro de la clase `CatalogController`, después del constructor (línea 44) y antes del método `catalog`:

```java
@ModelAttribute("locations")
public Location[] locations() {
    return Location.values();
}

@ModelAttribute("categories")
public Category[] categories() {
    return Category.values();
}

@ModelAttribute("genders")
public Gender[] genders() {
    return Gender.values();
}

@ModelAttribute("conditions")
public Condition[] conditions() {
    return Condition.values();
}
```

Asegurar el import (verificar que esté presente):
```java
import org.springframework.web.bind.annotation.ModelAttribute;
```

`Location`, `Category`, `Gender`, `Condition` ya están importados (líneas 6-9 del archivo) — no hace falta agregar imports.

### Paso 4.2 — Limpiar `catalog.jsp`

Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp`

ANTES (líneas 1-10):
```jsp
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="ar.edu.itba.paw.models.enums.Location" %>
<%@ page import="ar.edu.itba.paw.models.enums.Category" %>
<%@ page import="ar.edu.itba.paw.models.enums.Gender" %>
<%@ page import="ar.edu.itba.paw.models.enums.Condition" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
```

DESPUÉS (eliminar las 4 líneas `<%@ page import %>`):
```jsp
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
```

ANTES (líneas 25-31):
```jsp
<section class="section-secondary">
    <div class="container">
    <c:set var="locations" value="<%= Location.values() %>" />
    <c:set var="categories" value="<%= Category.values() %>" />
    <c:set var="genders" value="<%= Gender.values() %>" />
    <c:set var="conditions" value="<%= Condition.values() %>" />
```

DESPUÉS (eliminar las 4 líneas `<c:set>`):
```jsp
<section class="section-secondary">
    <div class="container">
```

El resto del JSP no cambia: las referencias `${locations}`, `${categories}`, `${genders}`, `${conditions}` siguen funcionando porque ahora el modelo de la request las contiene gracias a `@ModelAttribute`.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero scriptlets en catalog.jsp
grep -n "<%[=@!]" webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp
# Esperado: solo `<%@ page contentType...%>` y `<%@ taglib ...%>`. Ningún `<%= %>` ni `<%@ page import %>`

# B. Cero scriptlets en TODA la app (defensa en profundidad)
grep -rn "<%=" webapp/src/main/webapp/WEB-INF/views/ webapp/src/main/webapp/WEB-INF/tags/
# Esperado: 0 matches

# C. CatalogController tiene los 4 @ModelAttribute
grep -n "@ModelAttribute" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java
# Esperado: 4 matches (locations, categories, genders, conditions)

# D. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | `GET /catalog` (sin filtros) | renderiza correcto | renderiza correcto, idéntico HTML |
| 2 | `GET /catalog?location=bariloche` | renderiza correcto | renderiza correcto |
| 3 | Click en checkbox de category | recarga con filtro | recarga con filtro |
| 4 | View source HTML del filter panel | aparecen Bariloche, Mendoza, etc. | aparecen Bariloche, Mendoza, etc. |

### 5.3 Tests a agregar

No aplica — cambio cosmético sin lógica nueva.

## 6. RIESGOS Y EDGE CASES

- **Otros JSPs que importen enums vía `<%@ page import %>`.** Buscar con `grep -rn "<%@ page import" webapp/src/main/webapp/`. Si hay otros, el patrón a aplicar es el mismo: mover al controller con `@ModelAttribute`. El TODO no flagea otros JSPs — confirmar antes de cerrar.
- **Performance.** `Location.values()` clona el array en cada llamada. Spring invoca el `@ModelAttribute` una vez por request. Aceptable. Si en el futuro hay enums muy grandes, cachear con `private static final Location[] VALUES = Location.values();` y retornar `VALUES`.
- **Otros controllers usan los mismos enums.** Si `PublishProductController` y `EditProductController` necesitan los mismos enums, considerar mover los 4 métodos a un `@ControllerAdvice` global. Hoy no es necesario: la cátedra evalúa por archivo.
- **Coordinación**: ningún plan depende de éste; es atómico.

## 7. DEFINICIÓN DE HECHO

- [ ] `catalog.jsp` no contiene `<%= %>` ni `<%@ page import %>` para los 4 enums.
- [ ] `CatalogController` tiene 4 métodos `@ModelAttribute` para `locations`, `categories`, `genders`, `conditions`.
- [ ] `grep -rn "<%=" webapp/src/main/webapp/WEB-INF/` retorna 0 matches.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] `GET /catalog` renderiza el filter panel completo con todas las opciones.
