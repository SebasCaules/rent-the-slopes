# Design Audit — "Volver a..." back-link consistency
**Source:** code-level audit across `webapp/WEB-INF/views/` + `webapp/css/`
**Analyzed:** 2026-05-31
**Analyst:** Lyra Vasquez
**Scope:** todos los links de "Volver a X" / "Back to X" / "Volver al inicio" en JSPs

---

## 0. Executive summary

> Hay **cuatro patrones visuales distintos** para decir "volver a…" en la app, cuando debería haber **uno**. El proyecto ya tiene la infraestructura canónica resuelta (`<paw:back-link>` + `<paw:page-header>` con `.back-link` en `buttons.css:823`), pero el rollout quedó a medio camino: 7 JSPs lo adoptaron, 8 JSPs siguen con variantes ad-hoc.

**Diagnóstico en una frase:** el componente existe, está bien diseñado, está bien documentado en `page-header.tag` — pero cinco años de iteración dejaron en producción tres patrones legacy que nadie migró cuando se introdujo el tag canónico.

**Decisión clave que está ausente:** el design system no documenta qué pattern usar para "back" en pantallas que **no** son listings con header — es decir, **error pages, modales de auth con icono, formularios "secundarios" dentro de un card**, y **submit rows con cancel + submit**. Sin esa guía, cada autor inventó su propia variante.

**Hallazgo más serio (no obvio):** el caso de `rent/review.jsp:145-148` no solo es estéticamente distinto — es una `<a>` desnuda con clase `.review-card-form__back` cuyo color (`#475569`), border-radius (`999px`) y peso tipográfico (600) **no aparecen en ningún otro lado del proyecto**. Es un componente huérfano que pasó los reviews porque está físicamente dentro de un `__actions` row donde se "lee" como botón secundario — pero rompe el sistema.

---

## 1. El canónico — qué deberían ser todos

### Tag (`webapp/WEB-INF/tags/back-link.tag`)
```html
<a href="${href}"
   class="btn btn-custom btn-outline-custom btn-sm-custom back-link">
    <i class="bi bi-arrow-left" aria-hidden="true"></i>
    <c:out value="${text}"/>
</a>
```

### Wrapper (`webapp/WEB-INF/tags/page-header.tag:41-43`)
```html
<c:if test="${not empty backHref}">
    <paw:back-link href="${backHref}" text="${backText}" cssClass="mb-3"/>
</c:if>
```

### CSS hook (`webapp/css/buttons.css:823-829`)
```css
.back-link {
  /* intentionally empty — styling comes from
     .btn-custom + .btn-outline-custom + .btn-sm-custom */
}
```

### Resultado visual
- **Forma:** pill outline (small) con `bi-arrow-left` a la izquierda del texto.
- **Color:** outline neutral (tokens `--btn-outline-*`).
- **Posición:** arriba del `<h1>` del page-header, con `mb-3` que lo separa del título.
- **Comportamiento:** hover/focus heredados del sistema unificado de `.btn-custom`.

### Quién lo está usando bien (7 pantallas)

| JSP | Patrón |
|---|---|
| `statistics/product.jsp:44` | `<paw:page-header backHref backText>` |
| `products/availability.jsp:34` | `<paw:page-header backHref backText>` |
| `admin/report-detail.jsp:88` | `<paw:page-header backHref backText>` |
| `admin/reports-by-product.jsp:55` | `<paw:page-header backHref backText>` |
| `pauses/manage.jsp:42` | `<paw:page-header backHref backText>` |
| `my-listings/product-reports.jsp:42` | `<paw:page-header backHref backText>` |
| `my-listings/report-respond.jsp:33` | `<paw:page-header backHref backText>` |

★ Hallazgo importante: **ningún JSP** instancia `<paw:back-link>` directamente. Todos van por el wrapper `<paw:page-header>`. Eso es correcto y deseable — significa que **el patrón "back" siempre vive dentro de un page-header**. La excepción son las pantallas sin page-header (errores, auth-card, sub-forms).

---

## 2. Las cuatro variantes divergentes — inventario completo

### Variante A — `<paw:button>` primary tamaño lg
Pantallas de **error** (403, 404, 400, 413, 500) y **auth inválido** (reset-password-invalid, verify-email-invalid).

```html
<!-- error/404.jsp:42 -->
<paw:button text="${goHome}" variant="primary" size="lg" href="${homeUrl}" />
```

**Look:** botón sólido azul grande, sin ícono de flecha, full-width centrado bajo descripción.

**Archivos** (7):
- `webapp/WEB-INF/views/error/400.jsp:30`
- `webapp/WEB-INF/views/error/403.jsp:30`
- `webapp/WEB-INF/views/error/404.jsp:30`
- `webapp/WEB-INF/views/error/413.jsp:30`
- `webapp/WEB-INF/views/error/500.jsp:30`
- `webapp/WEB-INF/views/auth/reset-password-invalid.jsp:38`
- `webapp/WEB-INF/views/auth/verify-email-invalid.jsp:38`

**Diagnóstico:** semánticamente esto **no es un back-link**, es una "call to action" — la pantalla es un dead-end y el botón es la salida principal. Lyra dice: **aceptable mantener este patrón**, pero hay que documentarlo y nombrarlo explícitamente. Falta el ícono de flecha (`bi-arrow-left` o `bi-house`).

---

### Variante B — `<paw:button variant="outline" size="lg">` + `onclick="history.back()"`
Pantalla de **request location**.

```html
<!-- location/requestLocation.jsp:91-93 -->
<paw:button text="${btnCancel}" variant="outline" size="lg"
            cssClass="publish-actions__button publish-actions__button--secondary"
            onclick="history.back(); return false;"/>
```

**Look:** botón outline grande dentro de `.publish-actions` (flex row), al lado del submit primario. Sin ícono.

**Diagnóstico:** es un **cancel** dentro de un form de doble acción, no un back-link de página. Está OK semánticamente, pero el i18n dice "Volver" sin destino — y `history.back()` es frágil (si entrás vía URL directa o reload, puede ir a página externa o nada). Considerar reemplazar por href explícito.

---

### Variante C — `<a>` desnuda con clase propia (huérfano)
Pantalla de **review submission**.

```html
<!-- rent/review.jsp:144-148 -->
<c:url var="backUrl" value="/rents/${rentId}"/>
<a class="review-card-form__back" href="${backUrl}">
    <i class="bi bi-arrow-left" aria-hidden="true"></i>
    <spring:message code="reviews.form.back"/>
</a>
```

**Look:** pill con `border-radius: 999px`, `padding: 0.55rem 1.05rem`, `color: #475569`, hover gris claro. Ícono `bi-arrow-left`.

**CSS** (`webapp/css/reviews.css:608-626`, también `:826-830` para dark mode):
```css
.review-card-form__back {
    padding: 0.55rem 1.05rem;
    border-radius: 999px;          /* no aparece en .btn-custom */
    color: var(--color-text-muted, #475569);  /* hardcoded fallback */
    font-weight: 600;
    font-size: 0.88rem;            /* magic number */
    border: 1px solid transparent;
}
```

**Diagnóstico:** **el peor caso del audit**. Es un componente one-off con tokens hardcodeados, fallbacks HEX (`#475569` viola "no HEX literal" de design-system.md §241), y una geometría (`999px` pill, no aparece en `btn-sm-custom`) que no existe en ningún otro lado. Está dentro de un `__actions` row al lado de un submit grande, así que visualmente "funciona" como secondary action. **Pero no escala** — si mañana otro form quiere lo mismo, va a copiar y pegar y multiplicar el problema.

---

### Variante D — empty-state CTA dentro de admin panel
Pantalla de **admin users** (cuando el search query no devuelve nada).

```html
<!-- admin/users.jsp:213-222 -->
<spring:message code="admin.users.empty.cta" var="emptyCtaLabel"/>
<paw:button text="${emptyCtaLabel}" variant="primary" size="md" href="${searchUrl}"/>
```

i18n: `admin.users.empty.cta=Volver al listado completo`

**Diagnóstico:** este es un caso especial — es un **back/reset action dentro de un empty state**, no un back-link de navegación. El copy dice "Volver al listado completo" porque la semántica es "limpiar mi filtro y volver al estado base". Es ambiguo: ¿es CTA de empty-state (correcto como `paw:button primary`) o es back-link (debería ser `<paw:back-link>`)? Lyra dice: **es CTA de empty-state**, no back-link. Está bien como está, pero el copy "Volver" confunde. Mejor copy: "Limpiar filtros" o "Ver todos los usuarios". Excluir de este audit.

---

## 3. Mapa de las decisiones que faltan

Cuando hay un `<h1>` con page-header → **usar `<paw:page-header backHref>`**. Eso está claro. Las otras cuatro situaciones no tienen guía:

| Situación | Hoy | Recomendación Lyra |
|---|---|---|
| Page-header con título + back | `<paw:page-header backHref>` ✓ | Mantener |
| Error page (dead-end, una sola acción) | `paw:button primary lg` | Mantener pero **agregar ícono** (`bi-arrow-left` o `bi-house` según destino) + documentar como variante `error-cta` |
| Auth card (modal-like centrado con icono) | `paw:button primary w-100` | Mantener pero documentar como variante `auth-cta` |
| Cancel/back en form de doble acción (`.publish-actions`) | `paw:button outline lg` + `history.back()` | Reemplazar `history.back()` por href explícito; agregar ícono `bi-arrow-left` |
| Back link dentro de un card secundario (review form) | `<a>` ad-hoc con CSS propio | **Migrar a `<paw:back-link>`** y borrar `.review-card-form__back` |
| Empty-state CTA con copy "Volver al..." | `paw:button primary md` | Mantener; renombrar copy a algo no-back (ej. "Limpiar filtros") |

---

## 4. Plan de unificación (priorizado)

### Prioridad 1 — kill the orphan (1 archivo, 30 min)

`rent/review.jsp:144-148` → reemplazar el `<a class="review-card-form__back">` por `<paw:back-link>`.

```html
<!-- antes -->
<a class="review-card-form__back" href="${backUrl}">
    <i class="bi bi-arrow-left" aria-hidden="true"></i>
    <spring:message code="reviews.form.back"/>
</a>

<!-- después -->
<spring:message code="reviews.form.back" var="reviewBackLabel"/>
<paw:back-link href="${backUrl}" text="${reviewBackLabel}"/>
```

Borrar también las reglas CSS `.review-card-form__back` (3 bloques en `reviews.css`: línea 608-626 normal, 826-830 dark mode, ~1166 responsive).

★ Por qué primero: es el **único caso que está mal estructuralmente** (CSS huérfano con HEX hardcoded violando design-system.md §241). Los demás son decisiones de estilo defendibles; este no.

---

### Prioridad 2 — error pages: agregar ícono al CTA (5 archivos, 15 min)

Las 5 error pages usan `<paw:button variant="primary" size="lg">` sin ícono. Lyra dice: **mantener el button** (es CTA de dead-end, no back-link), pero **agregar el ícono** para visual consistency con el resto del sistema "voy a otro lado".

Verificar si `<paw:button>` soporta `icon=` o `iconClass=`. Si no, agregar el atributo.

Pantallas: `error/{400,403,404,413,500}.jsp` + `auth/{reset-password-invalid,verify-email-invalid}.jsp`.

---

### Prioridad 3 — `location/requestLocation.jsp`: ditch `history.back()` (1 archivo, 10 min)

`onclick="history.back(); return false;"` es frágil. Pasar un href explícito al destino real (`/catalog` o de donde se viene). Si el flujo es genuinamente "depends-on-referrer", al menos agregar un fallback:

```html
onclick="if(document.referrer){history.back();return false;}"
href="<c:url value='/catalog'/>"
```

---

### Prioridad 4 — documentar las 3 variantes en `docs/design-system.md`

Agregar sección **"Back navigation"** con esta matriz:

| Variante | Cuándo usar | Tag |
|---|---|---|
| **`<paw:back-link>`** (vía `<paw:page-header backHref>`) | Página con título + back link contextual | siempre que haya page-header |
| **`<paw:button variant="primary" size="lg" icon="bi-arrow-left">`** | Error pages, dead-ends, auth invalid screens | una sola acción CTA |
| **`<paw:button variant="outline" size="lg">`** dentro de `.publish-actions` | Cancel en form doble-acción (submit + cancel) | siempre con href explícito, no `history.back()` |

Eso elimina la ambigüedad para el próximo autor.

---

## 5. Lyra's recommendations

**Lo que está funcionando:**
- El tag `<paw:back-link>` es elegante: 4 atributos, CSS scoping hook vacío, delega al sistema `btn-custom`. Eso es buen diseño de componente.
- El wrapper `<paw:page-header backHref>` hace que el back-link nazca con el espaciado correcto (`mb-3`) y nunca quede huérfano arriba del título.
- 7 de 8 pantallas con header ya migraron. El rollout no está roto, está **incompleto**.

**Lo que me preocuparía si fuera el reviewer del TP:**
- `rent/review.jsp` viola `docs/design-system.md` (HEX literal, magic numbers de spacing). Esto cae en `correcciones-cohorte.md §3.2` (tokens semánticos, no HEX). Es **finding directo** si el corrector mira ese archivo.
- La inconsistencia visual entre las 4 variantes es visible para el usuario que navega entre `/products/{id}/stats` (pill outline pequeña arriba) y `/rents/{id}/review` (pill gris grande abajo) — son la misma palabra ("Volver") con tres looks distintos en tres scrolls del producto.

**Lo que refinaría si me lo pidieran:**
- En el page-header, el back-link tiene `mb-3` hardcoded en el tag. Eso debería ser un token (`--space-back-to-header`) o vivir en `.back-link` directamente para que cualquier uso futuro herede el spacing correcto.
- El ícono `bi-arrow-left` se hardcodea en `back-link.tag:18`. Considerar exponerlo como atributo `icon` con default — algunas pantallas (error pages que van a `/`) tendrían más sentido con `bi-house`.

**Lo que NO tocaría:**
- Las 7 pantallas que ya usan `<paw:page-header backHref>` están perfectas. No las refactorices.
- El empty-state CTA de `admin/users.jsp` (Variante D) — es semánticamente diferente. Solo cambiar el copy si querés (recomiendo "Limpiar filtros").

---

## 6. Cierre

El proyecto **no necesita un componente nuevo**. Necesita:
1. Migrar 1 archivo huérfano (`rent/review.jsp`) — 30 min.
2. Agregar ícono al `<paw:button>` de 7 pantallas (errors + auth invalid) — 15 min.
3. Reemplazar `history.back()` por href en 1 pantalla — 10 min.
4. Documentar las 3 variantes en `docs/design-system.md` — 20 min.

**Total: ~75 min de trabajo, cero código nuevo, alta ganancia de consistencia.** Recomendación: hacerlo como un solo PR con título "ui: unify back-navigation patterns across views" para que quede limpio en `git log`.

Si querés, el próximo paso natural es un plan paso a paso en `0_Plans/ui-ux/plan_back-link-unification.md`.

— Lyra
