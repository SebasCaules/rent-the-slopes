# Fix — Cache busting de assets estáticos + bugs de la auditoría CSS

> **Tipo:** Bug Fix / Refactor de infraestructura
> **Fecha:** 2026-06-02
> **Origen:** [`design_css-end-to-end-audit_20260602.md`](../../design_css-end-to-end-audit_20260602.md) (auditoría CSS end-to-end)
> **Módulos tocados:** `webapp` (config Spring, `web.xml`, JSP global, CSS)

---

## 1. Contexto

El usuario reportó tres síntomas en producción/dev:

1. *"el CSS no se carga bien en la caché"*
2. *"los modales se ven raros"*
3. *"a veces no se renderiza el diseño que debería"*

La auditoría CSS end-to-end (ver reporte enlazado arriba) identificó las causas raíz. Este documento explica los **fixes aplicados**, el **porqué técnico** de cada uno, y la **justificación contra las reglas de la cátedra** (`docs/*.md` + devoluciones consolidadas en `docs/correcciones-cohorte.md` / `docs/anti-patterns.md`).

---

## 2. Resumen de cambios

| # | Cambio | Archivo(s) | Síntoma que resuelve |
|---|---|---|---|
| 1 | Cache busting por content-hash con `VersionResourceResolver` + `Cache-Control` largo | `WebConfig.java`, `web.xml`, `layout/head.jsp` | #1 "no se carga bien en cache" |
| 2 | Cerrar correctamente un `<p>` mal cerrado con `</div>` | `tags/modal.tag` | #2 "modales se ven raros" |
| 3 | Borrar `styles.css` (archivo muerto) + sus 5 imports | `css/styles.css` + 5 JSPs | Higiene de repo / requests inútiles |

---

## 3. Cambio 1 — Cache busting de assets estáticos

### 3.1 Qué se hizo

**`WebConfig.java`** — los resource handlers de `/css/**` y `/assets/**` ahora versionan por hash de contenido y declaran cache de larga duración:

```java
@Override
public void addResourceHandlers(ResourceHandlerRegistry registry) {
    final CacheControl longLivedCache = CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic();
    final VersionResourceResolver versionResolver =
            new VersionResourceResolver().addContentVersionStrategy("/**");
    registry.addResourceHandler("/css/**")
            .addResourceLocations("/css/")
            .setCacheControl(longLivedCache)
            .resourceChain(true)
            .addResolver(versionResolver);
    registry.addResourceHandler("/assets/**")
            .addResourceLocations("/assets/")
            .setCacheControl(longLivedCache)
            .resourceChain(true)
            .addResolver(versionResolver);
}
```

**`web.xml`** — se registra el `ResourceUrlEncodingFilter`, que reescribe las URLs que pasan por `response.encodeURL()` a su forma hasheada:

```xml
<filter>
    <filter-name>resourceUrlEncodingFilter</filter-name>
    <filter-class>org.springframework.web.servlet.resource.ResourceUrlEncodingFilter</filter-class>
</filter>
<filter-mapping>
    <filter-name>resourceUrlEncodingFilter</filter-name>
    <url-pattern>/*</url-pattern>
</filter-mapping>
```

**`layout/head.jsp`** — no cambió: sigue usando `<c:url>` como siempre. No hay ningún `?v=` manual ni lógica de versionado en la vista.

### 3.2 Cómo funciona

1. `<c:url value="/css/colors.css"/>` (en `head.jsp`) llama internamente a `response.encodeURL()`.
2. El `ResourceUrlEncodingFilter` intercepta esa llamada y, vía el `VersionResourceResolver`, reescribe la URL a **`/css/colors-<md5-del-contenido>.css`**.
3. El browser pide esa URL hasheada; el resolver le quita el hash, valida contra el contenido del archivo y lo sirve con `Cache-Control: max-age=31536000, public`.
4. Cuando se edita un `.css`, su MD5 cambia → cambia la URL → el browser baja la versión nueva **sin hard-reload**. Los archivos no modificados conservan su hash y siguen cacheados.

### 3.3 El problema original

`WebConfig` servía `/css/**` sin `Cache-Control` y sin estrategia de versionado, y los `<link>` apuntaban a URLs estables (`/css/colors.css`). Resultado: cuando cambiaba un archivo, la URL era bit-idéntica a la anterior → el browser (y cualquier cache intermedio) seguía sirviendo la versión vieja hasta que el usuario hacía hard-reload. De ahí el síntoma "no se carga bien en cache".

### 3.4 Justificación contra la cátedra

Este cambio **no corrige un finding nominal de la cátedra** (no hay una devolución que castigue "falta de cache busting"). Pero se apoya directamente en reglas que la cátedra **sí** exige, y de hecho **solo es posible porque el proyecto ya las cumple**:

- **`<c:url>` obligatorio para recursos estáticos** — `docs/views-and-jsp.md`: *"NUNCA hardcodear paths de recursos estáticos ni URLs internas — siempre `<c:url>`."* Y en `docs/correcciones-cohorte.md` la falta de `<c:url>` figura como finding de **nuestro propio Grupo 10** (TP1). El `ResourceUrlEncodingFilter` funciona **precisamente porque `<c:url>` invoca `response.encodeURL()`**. Es decir: cumplir la regla de cátedra es la precondición que habilita el versionado automático. Si hubiéramos hardcodeado los paths (lo que la cátedra castiga), este fix no funcionaría y habría que ensuciar cada vista a mano.

- **Infraestructura declarada en `@Configuration`, no en la vista** — `docs/architecture.md`: *"Infrastructure is declared as `@Bean` methods inside `@Configuration` classes"* y el `ViewResolver`/`ResourceHandler` viven en `WebConfig`. El versionado queda **en la capa de config** (`WebConfig`), no esparcido en JSPs. Coherente con la arquitectura del proyecto.

- **Sin lógica en la vista / Single Source of Truth** — `docs/domain-and-layering.md`: las vistas *"no deben inferir decisiones"* y toda regla debe tener *"una sola implementación autoritativa"*. La estrategia de cache vive en un único lugar (`WebConfig`), y la vista no sabe nada de versiones.

- **Filtros en `web.xml`, sin duplicar** — el proyecto declara todos sus servlet filters en `web.xml` (`characterEncodingFilter`, `multipartFilter`, `springSecurityFilterChain`). El `ResourceUrlEncodingFilter` se suma ahí, en un solo lugar. La cátedra castigó (`docs/anti-patterns.md`) *"`CharacterEncodingFilter` configurado por bean Y en `web.xml`"* — duplicar config. Acá se evita esa duplicación: el filter va solo en `web.xml`, que es la convención del proyecto.

- **Usar el framework como corresponde, no reinventar** — `VersionResourceResolver` + `ResourceUrlEncodingFilter` es el mecanismo **canónico de Spring MVC** para esto. No se introduce código ad-hoc ni dependencias nuevas (todo es `spring-webmvc`, ya en el classpath). La cátedra valora el uso idiomático del framework por sobre soluciones caseras.

### 3.5 Por qué se descartó el approach `?v=${appVersion}`

Una primera iteración resolvía el cache busting con un `@ControllerAdvice` (`AppVersionAdvice`) que exponía `${appVersion}` (un `System.currentTimeMillis()` fijado al arranque), concatenado como `?v=${appVersion}` a cada `<link>`. Se descartó a favor del `VersionResourceResolver` porque:

| Criterio | `?v=${appVersion}` (descartado) | `VersionResourceResolver` (elegido) |
|---|---|---|
| Granularidad | Un único timestamp global: **invalida TODOS los assets** en cada redeploy/restart, aunque no hayan cambiado | Hash por archivo: invalida **solo el archivo que cambió** |
| Restart de Jetty en dev | Cambia el timestamp → invalida cache de gusto | El hash no cambia si el contenido no cambió |
| Código extra | Un `@ControllerAdvice` nuevo + `?v=` manual en 15 `<link>` de la vista | Cero código en la vista; todo en `WebConfig` |
| Lógica en la vista | Mete un parámetro de versionado en el JSP | La vista no sabe nada (cumple "sin lógica en vista") |
| Cobertura | Solo vistas servidas por un `@Controller` (el advice no aplica fuera de eso) | Cualquier `<c:url>`, transparente |

El approach elegido es más limpio, más correcto y elimina código en vez de agregarlo — `AppVersionAdvice.java` se borró.

### 3.6 Degradación graciosa

Si un request no pasa por el `DispatcherServlet` y el filter no encuentra el `ResourceUrlProvider`, `<c:url>` devuelve la URL **sin** hash, y el resolver igual sirve `/css/colors.css` directo. En el peor caso se pierde el busting, **no se rompe el CSS**.

---

## 4. Cambio 2 — Bug de markup en `modal.tag`

### 4.1 Qué se hizo

`webapp/src/main/webapp/WEB-INF/tags/modal.tag` — se cambió el cierre erróneo `</div>` por `</p>` (línea ~51).

### 4.2 El problema original

```jsp
<p class="modal-box__subtitle">          <%-- abre <p> --%>
    <c:out value="${modalSubtitle}"/>
    <a href="${productUrl}" ...>...</a>
</div>                                     <%-- ❌ cerraba con </div> --%>

<form:form modelAttribute="rentForm" ...>  <%-- el form quedaba afuera --%>
```

El `<p>` nunca se cerraba explícitamente. El parser HTML5, al encontrar el `</div>` (elemento block) con un `<p>` abierto, **auto-cierra el `<p>`** y deja el `</div>` cerrando el `.modal-box__body` antes de tiempo. Resultado en el DOM real: el `<form>` y el `.modal-box__footer` **quedaban fuera** de `.modal-box__body`, rompiendo cualquier regla CSS que dependa de esa jerarquía (padding del body, layout del calendario, etc.). Ese es el origen del síntoma "modales se ven raros".

Tras el fix, el balance de tags del markup cierra perfecto (verificado: `div` 6/6, `p` 2/2).

### 4.3 Justificación contra la cátedra

- **Vistas correctas y demo funcional** — `docs/views-and-jsp.md` exige JSPs bien formados (solo JSTL + EL, estructura válida). La cátedra **evalúa la demo en vivo**: en TP1 de nuestro Grupo 10 hubo findings de demo justamente sobre modales (*"Acciones terminales sin modal de confirmación"*, en `docs/correcciones-cohorte.md §2.1`). Un modal que renderiza mal es exactamente el tipo de bug funcional que baja nota en la demo.
- No hay lógica de negocio involucrada: es estrictamente una corrección de markup. No viola ninguna capa.

---

## 5. Cambio 3 — Borrar `styles.css` (código muerto)

### 5.1 Qué se hizo

- Se eliminó `webapp/src/main/webapp/css/styles.css` (61 bytes: solo el comentario `/*DEPRECATED*/` y reglas comentadas).
- Se quitaron sus `<link>` + `<c:url>` muertos de 5 vistas: `publish/publishProduct.jsp`, `edit/editProduct.jsp`, `replicate/replicateProduct.jsp`, `profile/index.jsp`, `location/requestLocation.jsp`.

### 5.2 El problema original

5 vistas cargaban un archivo CSS deprecado y vacío → 5 requests HTTP inútiles por render de esas páginas, y ruido en el repo.

### 5.3 Justificación contra la cátedra

- **Higiene de repositorio** — `docs/guidelines.md` (Repository hygiene): *"Empty configuration files added by accident"* y *"Tests commented out (delete them or fix them)"* están listados como cosas que **nunca** deben commitearse. `styles.css` es exactamente eso: un archivo con solo código comentado/muerto. `docs/anti-patterns.md` lo refuerza: *"configuraciones vacías, tests comentados — limpiar antes de cada commit"*.
- **`schema.sql` vacío fue un finding real de cátedra** (`docs/anti-patterns.md`, grupo 14) — el mismo principio aplica a un `.css` vacío y deprecado: si la app no lo usa, no se commitea.

---

## 6. Verificación

```bash
# 1. Compila
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10
mvn -q -pl webapp -am compile        # ✅ sin errores

# 2. Levantar y comprobar headers + URL hasheada
cd webapp && mvn jetty:run
#  → DevTools > Network: los .css salen como  colors-<hash>.css
#    con  Cache-Control: max-age=31536000, public
#  → el modal de reserva ahora envuelve bien el <form>
```

Checks de higiene corridos (todos OK):
- `modal.tag`: balance de tags `div` 6/6, `p` 2/2.
- Cero referencias residuales a `styles.css` / `stylesCssUrl`.
- Cero referencias residuales a `appVersion` / `AppVersionAdvice`.
- Sin `${}` crudo nuevo, sin scriptlets, sin `System.out`.

> Antes de commitear: correr `/gp` (los cambios tocan `WebConfig`, `web.xml`, `head.jsp` y 6 JSPs).

---

## 7. Pendientes de la auditoría (NO incluidos en este fix)

El reporte completo lista refactors mayores que quedaron fuera de este cambio por riesgo/alcance (cada uno merece su propia pasada). Resumen:

- **C-03** — Migrar `modal.tag` (reserva) del sistema legacy `.modal-overlay` a Bootstrap `.modal` (resuelve conflicto de z-index 1050↔1055, scroll-lock, focus-trap, Escape).
- **A-01** — Reemplazar 100+ `rgba(...)`/HEX hardcoded por tokens de `colors.css` (`docs/design-system.md`: *"Nunca hardcodear valores HEX en otros archivos"*). **Este sí es deuda alineada con una regla del proyecto.**
- **A-02** — Definir escala de z-index en tokens; borrar `style.zIndex='9000'` de `calendar.tag`.
- **A-04** — Agregar SRI hash al `<link>` de Bootstrap CDN (no se hizo: un hash incorrecto rompería todo el CSS; requiere copiar el `integrity` exacto del release 5.3.8).
- **M-03** — Cobertura `prefers-reduced-motion` en `buttons.css`, `carousel.css`, `dashboard.css` (accesibilidad).

Detalle y prioridades en [`design_css-end-to-end-audit_20260602.md`](../../design_css-end-to-end-audit_20260602.md) §6.
