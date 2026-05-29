# Feature A — Catalogue (Sprint 5)

> Plan de implementación (overseer). Solo planifica — no toca código. Las dos
> stories de esta feature son puramente de **capa de vista** (JSP tags + JS de
> presentación + i18n). No requieren cambios de modelo, schema, DAO, service ni
> migración Flyway (verificado contra el repo).

## Tabla resumen

| Story ID | Título | Puntos | Capas tocadas |
|---|---|---|---|
| PAW20-244 | Size & gender tags con iconos para escanear visualmente | 2 | Vista: `product-badge.tag`, `product-attribute(s)`, `product-card.tag`, `detail.jsp`; CSS `badges.css`; i18n (aria-labels) |
| PAW20-243 | Compartir link del producto con un solo click | 2 | Vista: `detail.jsp` (+ opcional `product-card.tag`); JS de presentación; CSS `buttons.css`/`cards.css`; i18n (label + toast) |

Esfuerzo total estimado: **S–M** (ambas son UI sobre infra ya existente: Bootstrap Icons 1.11.3 ya cargado globalmente, `window.showFlashToast` ya disponible, patrón clipboard ya implementado en `rent-action-panel.tag`).

---

## PAW20-244 — As a user, I want size and gender tags to include icons so that product information is easier to scan visually.

### Análisis

Hoy los "tags" de size y gender se renderizan en **dos lugares**, ambos sin icono:

1. **Tarjeta de catálogo** — `webapp/src/main/webapp/WEB-INF/tags/product-card.tag` (líneas 151-156):
   ```jsp
   <div class="product-card__badges">
       <c:if test="${not empty resolvedSize}">
           <paw:product-badge text="${resolvedSize}" />
       </c:if>
       <paw:product-badge text="${resolvedGender}" />
   </div>
   ```
   El tag `product-badge.tag` (`WEB-INF/tags/product-badge.tag`) hoy solo imprime un `<span class="badge product-badge"><c:out value="${text}"/></span>` — no acepta icono.

2. **Detalle de producto** — `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp` (líneas 303-308) usa `paw:product-attributes-grid`, que delega en `product-attribute.tag`. **Ese grid YA tiene iconos** (`product-attributes-grid.tag` líneas 24-39): `bi-rulers` para size, `bi-people` para gender, `bi-tag` brand, `bi-box-seam` category. Es decir, en el detalle el patrón ya está resuelto; el faltante real es la **card del catálogo**.

Datos relevantes verificados:
- Iconos: el proyecto usa **Bootstrap Icons 1.11.3**, cargado globalmente en `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp` (línea 39). NO hay que agregar dependencias. Convención del proyecto: `<i class="bi bi-xxx" aria-hidden="true"></i>`.
- `product-attribute(s)-grid.tag` ya estableció el mapeo semántico: **size → `bi-rulers`**, **gender → `bi-people`**. Reusar esos mismos iconos en la card mantiene consistencia visual entre catálogo y detalle.
- CSS del badge: `webapp/src/main/webapp/css/badges.css` (`.badge.product-badge`, líneas 195-216) ya define `display:inline-flex; align-items:center; gap:0.35rem`. El `gap` ya está preparado para acomodar un icono al lado del texto sin tocar CSS estructural.
- `Size.getDisplayName()` devuelve "XXS"/"36"/etc. (`models/.../enums/Size.java`). `Gender` se muestra i18n vía `enum.gender.<slug>` (resuelto en `product-card.tag` línea 40 a `resolvedGender`). El icono es **decorativo** (`aria-hidden="true"`), el texto ya transmite la info.

### Alternativas de implementación

**Alternativa 1 — Agregar parámetro `iconClass` opcional a `product-badge.tag` (RECOMENDADA).**
Extender el tag existente con un atributo opcional `iconClass`; si está presente, renderiza `<i class="bi ${iconClass}" aria-hidden="true"></i>` antes del texto. Luego, en `product-card.tag`, pasar `iconClass="bi-rulers"` al badge de size y `iconClass="bi-people"` al de gender.
- ✅ Cambio mínimo y localizado; reusa el componente existente.
- ✅ Backwards-compatible: las otras llamadas a `product-badge` (condition en `detail.jsp` línea 104, status en `badges.css`) no pasan `iconClass` y siguen igual.
- ✅ Consistente con el patrón ya existente en `product-attribute.tag` (que ya tiene `iconClass`).
- ✅ El `gap` del CSS ya soporta icono+texto sin tocar layout.
- ⚠️ Tradeoff menor: hay que decidir aria. Como el texto del badge ya es legible, el icono va `aria-hidden="true"` (decorativo). No requiere i18n de aria-label.

**Alternativa 2 — Mapear el icono dentro del propio `product-badge.tag` según el texto/tipo.**
Pasar un atributo semántico `type="size"|"gender"` y que el tag elija el `bi-*`.
- ✅ El call-site queda más limpio (no hardcodea el icono).
- ❌ Mete una mini "tabla de decisión" (qué icono para qué tipo) dentro de la vista → roza "lógica en JSP". Para size/gender es trivial, pero abre la puerta a que crezca.
- ❌ Menos flexible que pasar el `iconClass` directo; el resto del proyecto ya pasa `iconClass` explícito (ver `product-attributes-grid.tag`).

**Alternativa 3 — Inyectar el `<i>` directamente en `product-card.tag` sin tocar `product-badge.tag`.**
Poner el icono fuera/dentro del badge desde la card, sin cambiar el tag.
- ✅ No toca el componente compartido.
- ❌ Rompe la encapsulación del badge: el icono quedaría suelto al lado del span, con riesgo de desalinearse del estilo `inline-flex` del badge. Inconsistente con cómo `product-attribute.tag` lo resuelve internamente.

→ **Recomendada: Alternativa 1.** Es la más conservadora, reusa el componente, queda consistente con `product-attribute.tag`, y los iconos coinciden con los del detalle.

### Archivos a tocar

- `webapp/src/main/webapp/WEB-INF/tags/product-badge.tag` — agregar atributo opcional `iconClass`; renderizar `<i class="bi ${iconClass}" aria-hidden="true"></i>` antes del `<c:out>` cuando esté presente (envuelto en `<c:if test="${not empty iconClass}">`).
- `webapp/src/main/webapp/WEB-INF/tags/product-card.tag` (líneas 151-156) — pasar `iconClass="bi-rulers"` al badge de size y `iconClass="bi-people"` al de gender.
- `webapp/src/main/webapp/css/badges.css` — **probablemente sin cambios** (el `gap:0.35rem` ya existe). Si el icono se ve desalineado o muy grande, agregar una regla menor `.badge.product-badge .bi { font-size: 0.9em; line-height: 1; }` en `badges.css` (NO inline, NO `!important`). Validar visualmente antes de añadirla.
- `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp` — **sin cambios** (el grid ya tiene iconos). Confirmar en verificación manual que size/gender ya muestran `bi-rulers`/`bi-people`.

### Cambios de modelo/schema/migración

Ninguno. (Verificado: los iconos son CSS/HTML; size y gender ya existen en `Product`/enums.)

### i18n

Ninguna clave nueva **obligatoria**: el icono es decorativo (`aria-hidden="true"`) y el texto del badge ya transmite la información, por lo que no necesita aria-label.

- ❓ Si en revisión de diseño se decide que el badge sea **icon-only** (sin texto) en algún breakpoint, ahí sí haría falta un `aria-label` i18n por badge. En ese caso agregar en las 4 bundles:
  - `messages.properties` (default, ES): `productCard.badge.size=Talle` · `productCard.badge.gender=Género`
  - `messages_en.properties`: `productCard.badge.size=Size` · `productCard.badge.gender=Gender`
  - `messages_fr.properties`: `productCard.badge.size=Taille` · `productCard.badge.gender=Genre`
  - `messages_es.properties`: dejar vacío (hereda del default — convención del equipo). Reusan los textos ya existentes `product.attr.size` / `product.attr.gender` si se prefiere no duplicar.

### Tests

**Sin tests automatizados.** Es una feature 100% de vista (tags JSP + CSS). No hay lógica de negocio ni de servicio/persistencia testeable. Por convención de cátedra (`docs/testing.md`: "Si el service solo llama al DAO… NO se testea"; los flujos testeables son los que tocan BD/lógica), una feature de presentación pura no agrega tests. Verificación = manual (abajo).

### Riesgos y dependencias

- Riesgo bajo: agregar `iconClass` a `product-badge.tag` es backwards-compatible siempre que se envuelva en `<c:if test="${not empty iconClass}">` (las llamadas existentes de condition/status no lo pasan).
- Dependencia con PAW20-243: ninguna funcional, pero ambas tocan `product-card.tag` y `detail.jsp`. Coordinar para evitar conflictos de merge (implementar una, rebasar, implementar la otra).
- Dark mode: verificar que el `bi-*` herede `color: var(--color-text)` del badge (badges.css línea 203). No introducir colores HEX hardcodeados (regla `docs/anti-patterns.md` + memoria "hex hardcodeados que rompen dark mode").

### Pasos de verificación manual

1. `cd webapp && mvn jetty:run`, abrir `/catalog`.
2. Cada product-card debe mostrar el badge de **size** con icono `bi-rulers` y el de **gender** con icono `bi-people`, alineados con el texto (sin saltos de línea ni desalineación vertical).
3. Productos `ACCESSORIES`/`EQUIPMENT` (size = null): el badge de size **no** debe aparecer; el de gender sí, con su icono. (La card ya tiene `<c:if test="${not empty resolvedSize}">`.)
4. Abrir un detalle de producto (`/products/{id}`): confirmar que el grid de atributos ya muestra los iconos (size `bi-rulers`, gender `bi-people`).
5. Toggle dark mode (navbar): los iconos deben verse con el mismo color que el texto del badge, legibles.
6. Cambiar idioma (ES/EN/FR): el texto del badge cambia (gender) y el icono se mantiene.

### Estimación de esfuerzo

**S** (2 archivos de tag, CSS opcional, sin backend).

### ❓ Preguntas para el equipo

- ❓ ¿Los badges deben llevar icono **solo en la card del catálogo**, o también querés revisar el detalle? (El detalle ya tiene iconos vía el grid; la story habla genéricamente de "tags".)
- ❓ ¿Confirman `bi-rulers` (size) y `bi-people` (gender) como iconos, para mantener consistencia con `product-attributes-grid.tag`? ¿O prefieren otro set (p. ej. `bi-person`/`bi-gender-ambiguous` para gender)?
- ❓ ¿El badge mantiene texto + icono, o en algún caso debe ser icon-only? (Define si hace falta `aria-label` i18n — ver sección i18n.)

---

## PAW20-243 — As a renter, I want to share a product link with a single click so that I can easily send it to friends.

### Análisis

El detalle del producto (`webapp/src/main/webapp/WEB-INF/views/products/detail.jsp`) es la página cuya URL **es** el link a compartir. Ya existe infraestructura que hace este story casi trivial:

- **URL canónica ya renderizada y escapada**: `detail.jsp` líneas 413-416 ya generan la URL canónica con `<c:url>` y la exponen en un `data-*` escapado:
  ```jsp
  <c:url var="productCanonicalUrl" value="/products/${publication.id}" />
  <div id="product-navigation-data"
       data-canonical-url="${fn:escapeXml(productCanonicalUrl)}"
       hidden></div>
  ```
  Esto viene del plan previo `0_Plans/products/plan_fix-wf3-product-detail-script-data.md` (mover datos JS a `data-*` escapados). Es exactamente el patrón a reusar: **nada de URLs en strings JS, nada de base-url hardcodeada**.
  - Nota: `<c:url>` produce una ruta **absoluta-al-host pero relativa al esquema/dominio** (ej. `/products/5`, incluyendo el context path). Para un link compartible completo (`https://host/products/5`) lo correcto y portable es construirlo client-side con `window.location.origin + dataCanonicalUrl`, o directamente `window.location.href` (la página actual ya ES la URL canónica del producto). Ambos son JS de presentación pura → permitido. **No** hace falta `@Value("${app.base-url}")` server-side para esto (esa property existe y la usa `EmailServiceImpl`, pero meterla en la vista solo para esto sería innecesario; reservarla por si se quiere forzar el dominio público).

- **Copia a portapapeles ya implementada en el repo** (patrón de oro a reusar): `webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag` líneas 994-1018 y `webapp/src/main/webapp/assets/js/rent-manage.js` (~línea 187). Usa `navigator.clipboard.writeText(...)` con `window.isSecureContext` y **fallback a `document.execCommand('copy')`** vía `<textarea>` temporal para navegadores/contextos no seguros. Copiar ese patrón evita reinventar.

- **Feedback de "link copiado" ya tiene canal global**: `window.showFlashToast(msg, type)` definido en `head.jsp` líneas 84-112 (toast con icono, auto-dismiss). Es ideal para confirmar la copia ("Link copiado al portapapeles"). Alternativa más sutil: swap del icono del botón a `bi-check2` por 1.5s (como hace `rent-action-panel.tag` línea 996). Se puede combinar (icon swap + toast).

- Iconos disponibles para el botón "compartir": `bi-share` / `bi-share-fill`, `bi-link-45deg` (ya usado en `admin/locations.jsp`), `bi-clipboard`. Bootstrap Icons ya cargado.

- Precedente i18n de copia: `manage.copy.email` / `manage.copy.cbu` (messages_en línea 72/501).

Dónde colocar el botón: en la zona de acciones del detalle, junto al título o al botón de favorito (detail.jsp líneas 171-201 tienen el bloque `d-flex` de título + favorito). El botón de compartir debería estar visible **para todos** (incluido owner, anónimo y renter) — compartir no requiere ownership ni login.

### Alternativas de implementación

**Alternativa 1 — Botón "Copiar link" en el detalle, usando `navigator.clipboard` + fallback + toast (RECOMENDADA).**
Botón con icono `bi-share`/`bi-link-45deg` en la barra de acciones del detalle. Al click: copia `window.location.href` (o `origin + dataCanonicalUrl`) al portapapeles reusando el patrón de `rent-action-panel.tag`, y muestra `showFlashToast` + icon-swap a `bi-check2`.
- ✅ Reusa 3 piezas ya existentes (data-* canónico, patrón clipboard con fallback, toast global).
- ✅ "Single click" literal: copiar al portapapeles es el caso de uso más universal para "mandárselo a un amigo".
- ✅ Sin dependencias nuevas, sin backend, sin hardcodear base-url.
- ✅ Degradación elegante: si no hay `navigator.clipboard` ni secure context, cae al `execCommand` legacy.
- ⚠️ Tradeoff: el toast/icon-swap es feedback necesario (si no, el usuario no sabe que se copió). Ya resuelto con `showFlashToast`.

**Alternativa 2 — Web Share API (`navigator.share`) con fallback a copy.**
Usar `navigator.share({url, title})` cuando exista (sheet nativo de compartir en mobile), y caer al copy de la Alt.1 en desktop.
- ✅ UX premium en mobile (comparte directo a WhatsApp/Mail/etc.).
- ✅ Sigue siendo JS de presentación puro, sin backend.
- ❌ `navigator.share` requiere secure context (HTTPS) y gesto de usuario; en el server de la cátedra (`http://pawserver…`) **no** estará disponible → siempre caería al fallback. Sumar complejidad por una ruta que en prod casi no se ejercita.
- ❌ Más superficie de testing manual (dos caminos).
- → Viable como mejora futura, pero para el sprint el copy-link es suficiente y predecible.

**Alternativa 3 — Botón de compartir también en cada product-card del catálogo.**
Añadir el botón a `product-card.tag` además del detalle.
- ✅ Permite compartir sin entrar al detalle.
- ❌ La card ya está cargada de controles (favorito, flechas de carrusel, dropdown de owner). Sumar otro control aumenta ruido visual y riesgo de clicks accidentales (la card entera es un `<a>`; un botón dentro necesita `event.stopPropagation()`, ya hay precedente con el form de favorito línea 110).
- ❌ La story dice "share a product link" — el lugar natural es el detalle del producto. Catálogo es alcance extra.
- → Dejar fuera del MVP; ofrecer como ❓ al equipo.

→ **Recomendada: Alternativa 1.** Conservadora, reusa todo lo existente, "single click" real, sin riesgos en el server de cátedra. (Alt.2 como posible enhancement progresivo encima de la 1, ya que comparten el fallback.)

### Archivos a tocar

- `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp`:
  - Agregar un botón "Compartir / Copiar link" en la barra de acciones (cerca de líneas 171-215, junto a favorito/report). Usar `<button type="button" class="btn btn-custom btn-outline-custom btn-sm-custom" ...>` con `<i class="bi bi-share" aria-hidden="true"></i>` + `<spring:message>`; `title`/`aria-label` i18n vía `<spring:message ... var=...>`.
  - El botón ya puede leer la URL del `#product-navigation-data` existente (líneas 413-416). **No** crear un segundo `data-canonical-url`; reusar ese. Si por orden del DOM conviene, mover/duplicar el render del `<c:url>` arriba, pero preferible reusar el bloque existente.
  - Agregar un `<script>` (IIFE, estilo del resto del archivo) que: tome la URL (`window.location.href` o `window.location.origin + canonical`), copie con el patrón clipboard+fallback, y dispare `window.showFlashToast(<msg i18n>, 'success')` + icon-swap. El texto del toast debe inyectarse de forma segura (usar `<spring:message ... javaScriptEscape="true"/>` como ya hace head.jsp línea 104, o leerlo de un `data-*`/span oculto i18n, evitando interpolar EL crudo dentro de JS).
- `webapp/src/main/webapp/css/buttons.css` o `cards.css` — **probablemente sin CSS nuevo** (reusa `.btn-custom .btn-outline-custom .btn-sm-custom` ya existentes, usados por el botón de report línea 207). Solo agregar clase si se quiere un estado visual de "copiado"; preferible reusar el icon-swap por JS.
- ❓ Opcional (Alt.3): `webapp/src/main/webapp/WEB-INF/tags/product-card.tag` si el equipo quiere el botón también en la card.

### Cambios de modelo/schema/migración

Ninguno. (Verificado: no hay endpoint nuevo; se comparte la URL existente del detalle. La property `app.base-url` ya existe y no necesita tocarse para esta story.)

### i18n — claves nuevas en las 4 bundles

| Key | `messages.properties` (default/ES) | `messages_en.properties` | `messages_fr.properties` | `messages_es.properties` |
|---|---|---|---|---|
| `product.share.button` | Compartir | Share | Partager | (vacío, hereda) |
| `product.share.copyLink` | Copiar link | Copy link | Copier le lien | (vacío, hereda) |
| `product.share.copied` | Link copiado al portapapeles | Link copied to clipboard | Lien copié dans le presse-papiers | (vacío, hereda) |

- `product.share.button` → texto/label visible del botón (o tooltip si es icon-only).
- `product.share.copyLink` → `title`/`aria-label` del botón.
- `product.share.copied` → mensaje del toast de confirmación.
- Recordar acentos como escape unicode si el resto del archivo lo usa (ej. `é`); ver convención del repo (`messages.properties` mezcla literales y `\uXXXX`).
- `messages_es.properties` se deja **sin estas claves** (archivo intencionalmente vacío que hereda del default ES) — convención del equipo confirmada (`docs/views-and-jsp.md`).

### Tests

**Sin tests automatizados.** No hay lógica de negocio/servicio/persistencia: es un botón + JS de presentación (clipboard) + i18n. No hay nada testeable según las convenciones de `docs/testing.md` (no toca BD, no hay branching de dominio). Verificación = manual.

### Riesgos y dependencias

- `navigator.clipboard` solo funciona en **secure context** (HTTPS o localhost). El fallback `execCommand('copy')` cubre el server de cátedra si corre por HTTP plano — **incluir el fallback es obligatorio** (igual que `rent-action-panel.tag`). Verificado: hay precedente exacto a copiar.
- XSS: el mensaje del toast no debe venir de input de usuario (es i18n estático) → seguro. La URL se toma de `window.location`/`<c:url>`+`fn:escapeXml` → seguro. No interpolar EL crudo dentro del `<script>` (usar `javaScriptEscape` o `data-*`).
- Reusar `#product-navigation-data` (líneas 413-416): si esta story y un futuro refactor del bloque WF3 se tocan juntos, coordinar. Ese bloque ya está blindado por el plan previo `plan_fix-wf3-product-detail-script-data.md`.
- Dependencia con PAW20-244: ambas tocan `detail.jsp` (244 no lo toca si el grid ya tiene iconos) y potencialmente `product-card.tag`. Coordinar merges.

### Pasos de verificación manual

1. `cd webapp && mvn jetty:run`, abrir un detalle `/products/{id}`.
2. El botón "Compartir/Copiar link" aparece en la barra de acciones (visible para anónimo, renter y owner).
3. Click en el botón → aparece toast "Link copiado al portapapeles" (y/o el icono cambia a `bi-check2` ~1.5s).
4. Pegar (Cmd/Ctrl+V) en una nota/navegador → debe pegar la URL del producto (ej. `http://localhost:8080/products/5`, o `http://localhost:8080/<context>/products/5` si hay context path). Abrir ese link en pestaña nueva → carga el mismo producto.
5. Probar en un navegador/contexto sin clipboard API (o forzar HTTP) → debe seguir copiando vía fallback `execCommand`.
6. Cambiar idioma ES/EN/FR → label del botón, tooltip y toast traducidos.
7. Dark mode → botón legible con estilos `btn-outline-custom` existentes.

### Estimación de esfuerzo

**S–M** (1 vista + ~30 líneas JS reusando patrón existente + 3 claves × 3 bundles).

### ❓ Preguntas para el equipo

- ❓ "Single click" = ¿**copiar al portapapeles** (recomendado, universal) o querés el sheet nativo de compartir (`navigator.share`) en mobile con fallback a copy (Alt.2)?
- ❓ ¿El botón de compartir va **solo en el detalle** del producto, o también en cada card del catálogo (Alt.3)?
- ❓ ¿Botón con **texto + icono** ("Compartir") o **icon-only** con tooltip? (Define si el label visible es necesario o solo aria-label.)
- ❓ ¿Querés que el link compartido sea siempre el dominio público (`app.base-url`) aunque lo abras desde localhost, o alcanza con `window.location` (lo que ve el usuario)? (Recomendado: `window.location` — simple y correcto; `app.base-url` solo si quieren forzar el dominio de prod en links salientes.)

---

## Notas transversales (ambas stories)

- **Reglas JSP respetadas en el plan**: `<c:out>` para datos de usuario/DB, `<c:url>` para URLs (ya en uso para la canónica), `<spring:message>` para todo texto visible incluido `title`/`aria-label`, iconos `bi-*` decorativos con `aria-hidden="true"`. Cero scriptlets. Cero lógica de negocio en la vista (los iconos son mapeo estático de presentación; copiar al portapapeles es presentación pura).
- **CSS**: nada de `<style>` en JSP ni `!important`; cualquier ajuste va a `badges.css`/`buttons.css`/`cards.css`. Reusar variables `var(--color-*)` para no romper dark mode (memoria: hex hardcodeados rompen dark mode).
- **Sin nuevas dependencias**: Bootstrap Icons 1.11.3 y `showFlashToast` ya están en el proyecto.
- **i18n**: las 3 traducciones (es default + en + fr) planificadas; `messages_es.properties` se deja vacío heredando del default (convención del equipo).
- **Sin cambios de capa de datos**: 0 migraciones Flyway, 0 cambios en `schema.sql`/`populator.sql`, 0 cambios en DAOs/services/controllers (verificado: `CatalogController`/`ProductController` no necesitan tocarse — ambas stories son render).
