# [M-TITLE] `error/{400,404,500}.jsp:16` `<title>${pageTitle}</title>` sin `<c:out>` — BAJA

> Auditor: Claudio. Severidad: **BAJA** (defensa en profundidad). Tiempo estimado: 10 min.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

Las páginas de error (400, 404, 500) declaran `${pageTitle}` directamente en `<title>` sin envolver en `<c:out>`:

```jsp
<spring:message code="error.404.pageTitle" var="pageTitle" />
...
<head>
    <title>${pageTitle}</title>     <!-- ← sin <c:out> -->
    ...
</head>
```

**Hoy es seguro**: la fuente (`<spring:message code="error.404.pageTitle">`) viene de `messages.properties`, controlada por el equipo. No hay user input.

**Por qué arreglarlo igual**: defensa en profundidad. La regla del proyecto (PAW_Directives §6) es: *"todo `${...}` en contexto HTML va envuelto en `<c:out value="${...}"/>`. Sin excepciones, incluyendo fuentes seguras."* La razón: si mañana alguien refactoriza para que `pageTitle` venga del modelo dinámicamente (e.g., el handler global del `GlobalExceptionHandler` lo agrega con info del usuario), una `<` en el title rompe el HTML y permite XSS instantáneo.

El corrector PAW señala "EL crudo en HTML" como observación menor pero recurrente. Aplicar el fix toma 30 segundos por archivo y elimina el flag.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/webapp/WEB-INF/views/error/404.jsp` (líneas 14-18)
```jsp
<!DOCTYPE html>
<html>
<head>
    <title>${pageTitle}</title>                     <!-- línea 16 -->
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>
```

Archivo: `webapp/src/main/webapp/WEB-INF/views/error/500.jsp` — patrón idéntico:
```jsp
<head>
    <title>${pageTitle}</title>
    ...
</head>
```

(Verificar también `error/400.jsp`, `error/403.jsp`, `error/413.jsp` por consistencia.)

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/webapp/WEB-INF/views/error/400.jsp` — envolver `<title>` con `<c:out>`.
- `webapp/src/main/webapp/WEB-INF/views/error/404.jsp` — idem.
- `webapp/src/main/webapp/WEB-INF/views/error/500.jsp` — idem.
- `webapp/src/main/webapp/WEB-INF/views/error/403.jsp`, `413.jsp` — verificar y aplicar mismo patrón si corresponde.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — `error/404.jsp`

Archivo: `webapp/src/main/webapp/WEB-INF/views/error/404.jsp`

ANTES (línea 16):
```jsp
<title>${pageTitle}</title>
```

DESPUÉS:
```jsp
<title><c:out value="${pageTitle}"/></title>
```

### Paso 4.2 — `error/500.jsp`

Archivo: `webapp/src/main/webapp/WEB-INF/views/error/500.jsp`

ANTES (línea 16):
```jsp
<title>${pageTitle}</title>
```

DESPUÉS:
```jsp
<title><c:out value="${pageTitle}"/></title>
```

### Paso 4.3 — `error/400.jsp`

ANTES (línea similar a 16):
```jsp
<title>${pageTitle}</title>
```

DESPUÉS:
```jsp
<title><c:out value="${pageTitle}"/></title>
```

### Paso 4.4 — `error/403.jsp` y `error/413.jsp`

Verificar:
```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10
grep -n "<title>\${" webapp/src/main/webapp/WEB-INF/views/error/
```

Para cualquier `<title>${...}</title>` sin `<c:out>`, aplicar el mismo wrapping.

### Paso 4.5 (opcional, defensa amplia) — Auditar otros JSPs

```bash
grep -rn "<title>\${" webapp/src/main/webapp/WEB-INF/views/
```

Para cada hit, verificar:
- Si `${...}` viene de `<spring:message ... var="..."/>` (texto controlado), envolver en `<c:out>` por consistencia.
- Si viene de un campo de modelo que puede ser user-derived (e.g., `${publication.title}`), envolver en `<c:out>` es **obligatorio** y crítico.

Sitios típicos:
- `catalog/catalog.jsp:17` — `<title><c:out value="${catalogHeading}"/> — Rent The Slopes</title>` ya está bien (usa `<c:out>`).
- `products/detail.jsp:29` — `<title><c:out value="${publication.title}" /> — Rent The Slopes</title>` ya está bien.
- `auth/login.jsp`, `auth/register.jsp`, `publish/publishProduct.jsp` — verificar por consistencia.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero <title>${...}</title> sin <c:out> en error/
grep -n "<title>\${" webapp/src/main/webapp/WEB-INF/views/error/
# Esperado: 0 matches

# B. Confirmar que todos los error JSPs usan <c:out>
grep -rn "<title>" webapp/src/main/webapp/WEB-INF/views/error/
# Esperado: cada match incluye <c:out value=

# C. (Opcional) Auditoría amplia
grep -rn "<title>\${" webapp/src/main/webapp/WEB-INF/views/
# Esperado: 0 matches (o solo ya cubiertos por <c:out>)

# D. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | `GET /products/9999999` → 404 | título tab muestra "Página no encontrada — ..." | igual |
| 2 | Forzar 500 (e.g., DB caída) → 500 | título tab muestra "Error interno — ..." | igual |
| 3 | View source de la página de error | `<title>Página no encontrada</title>` | `<title>Página no encontrada</title>` (mismo render) |

### 5.3 Tests a agregar

No aplica — cambio cosmético.

## 6. RIESGOS Y EDGE CASES

- **`<c:out>` espaciado**. Si la propiedad `pageTitle` tiene leading/trailing whitespace por mistake, `<c:out>` lo respeta. Mismo comportamiento que `${...}` directo.
- **Performance**. `<c:out>` invoca un wrapper trivial — overhead despreciable.
- **`<c:out>` con `escapeXml=false`**. NO usar — el default `escapeXml=true` es lo que da la protección. Si en algún sitio el equipo puso `escapeXml="false"` para pasar HTML, marcar como riesgo XSS para auditoría.
- **Coordinación**: ningún plan depende de éste; es atómico y trivial.

## 7. DEFINICIÓN DE HECHO

- [ ] `error/400.jsp`, `error/404.jsp`, `error/500.jsp` envuelven `${pageTitle}` con `<c:out>`.
- [ ] `error/403.jsp`, `error/413.jsp` revisados y arreglados si aplica.
- [ ] (Opcional) Auditoría amplia confirma que ningún `<title>${...}</title>` queda sin `<c:out>` en `views/`.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: las páginas de error siguen mostrando el title correcto en el browser tab.
