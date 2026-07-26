# Hallazgos sobre la app surgidos del design-sync — backlog para atacar

> **Origen:** sesión de sync del design system a claude.ai/design (2026-07-24). Portar los 54
> custom tags a React y renderizar cada componente aislado expuso bugs y deuda que en la app JSP
> pasan desapercibidos (nunca se ve un componente solo, sin el resto de la página alrededor).
>
> **Estado (actualizado 2026-07-25, pipeline REST/SPA F0-F3):** este doc pasó a ser el **plan dedicado
> de fixes sugeridos** de todo el pipeline. La tabla de abajo refleja el estado real de A-01..A-10
> (varios se aplicaron en el branch `rest-migration` vía el paquete CSS `S-B.4b`, commit `70029e40` —
> ⚠ pendiente cherry-pick a `main`, decisión N0-8, hoy inaplicable — ver `../rest-migration/PLAN_MAESTRO.md` §15), y la
> sección final acumula los fixes sugeridos NUEVOS que van surgiendo de los verificadores del pipeline.
> **Alcance:** todo esto es sobre `webapp/` (la app real). El port React vive en `.design-sync/` y
> ya tiene los fixes donde correspondía — se indica cuál sirve de referencia.
>
> Ver también: [`HANDOFF_2026-07-24_revision-fable5.md`](HANDOFF_2026-07-24_revision-fable5.md)
> (auditoría del sync) y la fix-list previa del front en
> [`../rest-migration/final/03-frontend-design-system.md`](../rest-migration/final/03-frontend-design-system.md) §8
> (28 ítems, **no aplicada** — varios de acá la complementan o la confirman con evidencia nueva).

---

## Resumen

| # | Hallazgo | Severidad | Superficie | Estado (2026-07-25) |
|---|---|---|---|---|
| A-01 | `RETURNED` / `RETURN_LATE` muestran "Reserva cancelada" | **Alta** (funcional) | `rent-action-panel.tag` | **JSP: task chip spawneado** (fix en `main`, sesión aparte). Lado SPA: resuelto (RentActionPanel con ramas propias, verificado en F4) |
| A-02 | Copyright del footer por debajo de contraste AA | **Media** (a11y) | `footer.css` | ✅ Aplicado en `rest-migration` (S-B.4b, `70029e40`) — pendiente cherry-pick a `main` |
| A-03 | `filter-checkbox.tag` emite un comentario HTML en cada página | Media (higiene) | `filter-checkbox.tag` | Muere con la SPA (triage G-08 §5.a) — sin acción en JSP |
| A-04 | `char-counter.js` declarado y cargado dos veces | Baja | `head.jsp` | Muere con la SPA — sin acción |
| A-05 | Colisión de flag global `__pcNavInit` entre dos tags | Baja (latente) | `product-card.tag`, `rent-card.tag` | SPA: estado por instancia verificado (D-h). JSP: latente, sin acción |
| A-06 | Manrope declarada pero nunca cargada | Media (visual) | `typography.css` / `head.jsp` | SPA: resuelta (D-26, Google Fonts en `index.html`). JSP: se asume el fallback como look actual |
| A-07 | `.text-h1--hero` es CSS muerto y además invisible fuera de una banda de acento | Baja | `typography.css` | ✅ Borrada en `rest-migration` (S-B.4b) — pendiente cherry-pick |
| A-08 | `.btn-cyan-soft-custom` es una variante muerta | Baja | `buttons.css` | ✅ Borrada en `rest-migration` (S-B.4b) — pendiente cherry-pick |
| A-09 | `buttons.css` redeclara 9 tokens `--btn-*` que ya viven en `colors.css` | Baja | `buttons.css` | ✅ Bloque duplicado borrado en `rest-migration` (S-B.4b) — pendiente cherry-pick |
| A-10 | `image-carousel.tag` usa ids fijos: no soporta 2 carruseles por página | Baja (latente) | `image-carousel.tag` | SPA: resuelto (ImageCarousel con `useId`, test anti-colisión). JSP: latente, sin acción |

> El detalle FX-01..FX-28 (fix-list de `03 §8`) quedó triageado en
> [`../rest-migration/final/_ANEXO-reconciliacion-port.md` §5](../rest-migration/final/_ANEXO-reconciliacion-port.md):
> los de CSS compartido se aplicaron en `S-B.4b`; el resto muere con la SPA o ya estaba resuelto en el port.

---

## A-01 — Una reserva devuelta le dice al usuario que fue cancelada · **Alta**

`webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag` no tiene rama para `RETURNED` ni
`RETURN_LATE` en **ninguna** de las dos vistas. Ambos estados caen en el `<c:otherwise>` terminal
(renter: líneas 657-665; provider: bloque equivalente ~295-303), que renderiza:

```
manage.status.cancelled.title = "Reserva cancelada"
manage.status.cancelled.body  = "Esta reserva fue cancelada."
```

O sea: una reserva **completada, con la devolución confirmada**, muestra en `rents/manage.jsp` una
status-card roja diciendo que fue cancelada — a las dos partes.

Evidencia de que es un hueco y no una decisión:

- `rent-card.tag` (dashboard) sí distingue esos estados y muestra el banner correcto en tono
  success. Las dos superficies del mismo dominio se contradicen.
- `rent-status-badge.tag` mapea los 12 estados, incluidos `rent.status.badge.returned` ("Devuelto")
  y `rent.status.badge.return-late` ("Devolución tardía").
- **No existe ninguna clave `manage.status.returned.*`** en `messages.properties` — la card nunca
  se escribió.

**Fix:** agregar ramas explícitas para los 2 estados en las 2 vistas, con status-card de tono
aprobado, y las claves i18n nuevas en **los cuatro** bundles (`paw_checks.py i18n` antes de cerrar).
Copy de referencia ya escrito en el port:
`.design-sync/rts-react/src/components/RentActionPanel.tsx` (`returnedTitle`, `returnLateTitle` y
sus cuerpos por rol). Verificar en localhost con una reserva en cada estado.

## A-02 — Copyright del footer casi ilegible · **Media (a11y)**

`webapp/src/main/webapp/css/footer.css:70-73`:

```css
.footer-copy { font-size: 0.8rem; color: var(--color-text-subtle); }
```

`--color-text-subtle` es `#64748b` (pensado para superficies claras) y el footer tiene fondo
`--color-footer-bg` = `#0f172a`. Contraste ≈ **3.5:1** con texto de 0.8rem — por debajo del 4.5:1
de WCAG AA que `docs/design-system.md` §10 declara como piso del proyecto.

**Fix:** usar `--color-footer-text` (#e2e8f0), que es lo que usan los demás textos del footer; si se
quiere jerarquía menor, agregar un token dedicado (`--color-footer-copy`) en `colors.css` en
**ambos** bloques de tema, con valor que supere 4.5:1 sobre `--color-footer-bg` en light y dark.

## A-03 — `filter-checkbox.tag` filtra documentación al HTML de producción · **Media**

El archivo abre con un comentario **HTML literal** (`<!-- ... -->`), no JSP (`<%-- --%>`), antes de
la directiva `<%@ tag %>`. Resultado: ese bloque de documentación en español se emite **en cada
página que use `<paw:filter-checkbox>`** (visible en "ver código fuente"). Hoy son 6 usos en el
catálogo.

**Fix:** cambiar `<!--` / `-->` por `<%--` / `--%>`. Un solo edit.

## A-04 — `char-counter.js` duplicado en `head.jsp` · **Baja**

`webapp/src/main/webapp/WEB-INF/views/layout/head.jsp` declara la misma URL dos veces
(líneas 24 y 26) y emite el mismo `<script>` dos veces (líneas 72 y 76). El script es idempotente,
así que no rompe nada — pero es una request extra en cada página y ruido en el `<head>`.

**Fix:** borrar la declaración y el `<script>` duplicados.

## A-05 — Dos tags comparten el mismo flag global `__pcNavInit` · **Baja (latente)**

`product-card.tag` y `rent-card.tag` guardan su IIFE con `if (window.__pcNavInit) return;` — el
**mismo** nombre de flag — pero cada uno define una función global distinta
(`window.pcNavFromButton` vs `window.pcNav`). Si ambos tags aparecieran en la misma página, el
segundo en cargar **no se inicializa** y sus flechas de carrusel quedan muertas.

Hoy no coexisten en ninguna vista (verificado), así que es latente. Cualquier pantalla futura que
mezcle publicaciones y reservas lo dispara.

**Fix:** un flag distinto por tag (`__pcNavInit` / `__rcNavInit`).

## A-06 — Manrope se declara pero nunca se carga · **Media (visual)**

`typography.css:49` declara `font-family: "Manrope", "Avenir Next", "Segoe UI", sans-serif` pero no
existe `@font-face`, ni `<link>` de Google Fonts, ni archivo local en todo el proyecto. La app
**nunca** renderiza con Manrope: cae al fallback del sistema. Es decir, la tipografía que
`docs/design-system.md` §3 describe como identidad de marca no se ve en ningún deploy.

**Fix (decisión de producto, no técnica):** cargarla de verdad — `<link>` de Google Fonts o woff2
self-hosted (`family=Manrope:wght@400..800`, la app usa pesos no estándar 450/650/750 que el
variable font cubre) — **o** aceptar el fallback como el look real y corregir la doc. El port React
ya la embarca self-hosted (`.design-sync/rts-react/src/styles/fonts/`), sirve como referencia de
los archivos exactos.

## A-07 — `.text-h1--hero`: muerta, con bug de cascada y además invisible · **Baja**

Ya documentado como CSS muerto (ningún JSP la usa) y con bug de cascada (`.text-h1` se declara
después y pisa `font-size`/`font-weight`). **Dato nuevo de esta sesión:** la variante además setea
`color: var(--color-text-on-accent)` (#ffffff), así que solo es legible sobre una banda de acento —
renderizada sobre superficie clara es literalmente invisible.

**Fix:** borrarla, o arreglar el orden de cascada **y** documentar que requiere fondo de acento.

## A-08 — `.btn-cyan-soft-custom` es variante muerta · **Baja**

Definida en `buttons.css` (~374-412), consume `--cyan-soft-*`, **no** está mapeada en el
`<c:choose>` de `button.tag` y no se usa con la clase cruda en ningún JSP. Además `colors.css` no
define el override dark de `--cyan-soft-*`, así que si se activara hoy quedaría rota en dark.

**Fix:** borrarla, o activarla (mapear el variant en `button.tag` + agregar los tokens dark).

## A-09 — `buttons.css` duplica tokens que ya viven en `colors.css` · **Baja**

`buttons.css:5-15` redeclara un segundo bloque `:root` con 9 tokens `--btn-*` idénticos a los de
`colors.css` (omite `--btn-cyan-400`). No rompe nada porque los valores coinciden, pero contradice
la regla dura de `docs/design-system.md` §2 ("todos los tokens viven en `colors.css`") y es un SSOT
duplicado esperando divergir.

**Fix:** borrar el bloque de `buttons.css`.

## A-10 — `image-carousel.tag` no soporta dos instancias por página · **Baja (latente)**

Todo el estado vive en variables JS globales (`carouselIndex`, `carouselImages`) y los ids son fijos
(`carousel-main-img`, `carousel-lightbox`). Dos carruseles en la misma página se pisan.

Hoy hay un solo uso (detalle de producto), así que es latente.

**Fix:** parametrizar ids por instancia y mover el estado a un objeto por carrusel (el port React ya
lo resuelve con estado por instancia).

---

## Orden sugerido

1. **A-01** — es el único que le muestra información incorrecta al usuario.
2. **A-02**, **A-03** — baratos, uno es a11y y el otro filtra texto a producción.
3. **A-06** — decisión de producto; conviene resolverla antes de la entrega final / la SPA.
4. **A-04, A-05, A-07, A-08, A-09, A-10** — higiene; agrupables en un solo PR de limpieza.

---

## Tasks sugeridas (chips de Claude Code spawneados)

> Registro de las tareas que Claude sugirió como chip clickeable en la app (un click las abre en
> sesión propia con worktree). Además de mostrarse en el chat, SIEMPRE quedan anotadas acá.

| Chip | Qué hace | Rama destino | Estado |
|---|---|---|---|
| "Fix rent-action-panel: ramas RETURNED/RETURN_LATE" | Fix del bug A-01 en el JSP vivo: agrega las ramas faltantes en `rent-action-panel.tag` (vistas renter y provider) + claves `manage.status.returned.*` en LOS CUATRO bundles + `paw_checks.py i18n` | `main` | Spawneado 2026-07-25; ya no figura pendiente (iniciado o descartado por el usuario) |
| "Cherry-pick fixes CSS S-B.4b a main" | Lleva a `main` el paquete CSS de `rest-migration` (`70029e40` + hunk de `6127a273`): contraste footer A-02, touch targets FX-04, tokens FX-08/25, focus-visible FX-17, limpieza FX-22/23/24/26/27/28 — beneficia al JSP vivo. Cierra la decisión N0-8 | `main` | Spawneado 2026-07-25 — pendiente |
| "Dedup 4th JWT role decoder in productDetail.ts" | 4º decoder duplicado en `productDetail.ts` | `rest-migration` | ✅ Resuelto por el orquestador al cierre de F6 (migrado a `auth/jwt.ts`); chip descartado |

---

## Fixes sugeridos del pipeline REST/SPA (acumulativo — F0-F3, 2026-07-25)

> Surgidos de los workers/verificadores adversariales del pipeline (doc `06`). Cada ítem es
> independiente y NO bloquea la ola que lo reportó (las 22 pantallas cerraron VERDES).
> Los que dicen "S-G.1"/"S-I" se resuelven naturalmente en esos pasos del runbook (F6).

| # | Fix sugerido | Superficie | Origen | Cuándo |
|---|---|---|---|---|
| S-01 | `TextInput` con `required` concatena "*(obligatorio)" DENTRO del `<label>`: rompe `getByLabelText` exacto en tests y es verboso para screen readers. Mover el marcador fuera del text node del label (span aparte + `aria-required`) | `frontend/src/components/TextInput.tsx` | nota del builder S-F0.1 | ✅ Hecho (F6·W3): marcador fuera del label + aria-required; `getByLabelText` exacto restaurado |
| S-02 | Handler default de MSW para `POST /users` token-request chequea el substring `user-token-request` (guion) pero el MIME del contrato es `application/vnd.paw.user.token-request.v1+json` (punto). Alinear el default (los tests actuales usan handlers propios, no los afecta) | `frontend/src/test/msw/handlers.ts` | nota del builder S-F0.1 | ✅ Hecho (F6·W4): MIME con punto, tolera ambas formas |
| S-03 | `RegisterPage` asume que tras `201` con `adminInviteToken` hay que loguear client-side con las credenciales; si el `201` devolviera tokens en headers, simplificar. **Confirmar contra backend real** | `frontend/src/routes/auth/RegisterPage.tsx` | finding baja S-F0.2 | CHECK-real Ola 0 |
| S-04 | Landing usa claves `landing.verifySuccess.*` donde `04 V1 §1` lista `auth.verifySuccess.home.*` — desviación de nomenclatura (funcionalmente verde y consistente ×3 locales). Alinear clave↔contrato al consolidar bundles | `frontend/src/i18n/locales/*/landing.json` + `04` | finding baja S-F1.1 | ✅ Cerrado por decisión (F6): la implementación es canónica (claves `landing.*` verdes ×3); nomenclatura del doc 04 queda como está |
| S-05 | `error.backHome` unificado al CTA mayoritario ("Volver al refugio", 4/6 códigos) pero los bundles JSP distinguen `error.<code>.goHome` ("Volver al inicio") para 400/409. Decidir si se preserva la distinción por código | `frontend/src/i18n/locales/*/errors.json` | nota del builder W0 (F2) | ✅ Cerrado por decisión (F6): se mantiene el CTA unificado (mayoritario 4/6); sin distinción por código |
| S-06 | `common.save`/`common.back`/`common.cancel` de la SPA toman valores de claves page-scoped del JSP (`profile.modal.save`, `reviews.form.back`, `confirm.*`) porque no existen claves genéricas. Al consolidar, decidir si se promueven claves genéricas también en los 4 bundles JSP | `frontend/src/i18n/locales/*/common.json` | nota del builder W0 (F2) | ✅ Cerrado por decisión (F6): la SPA mantiene sus claves genéricas; los 4 bundles JSP no se tocan (mueren con la SPA) |
| S-07 | `Navbar` duplica el decoder local de JWT de `ProtectedRoute` (que no lo exporta). Extraer a un único `src/auth/jwt.ts` (decode payload + rol + uid) y reusar en ProtectedRoute/Navbar/`getCurrentUserId` | `frontend/src/components/Navbar.tsx`, `src/auth/ProtectedRoute.tsx`, `src/api/queries/users.ts` | nota del builder V1 (F3) | ✅ Hecho (F6·W4 + orquestador): `src/auth/jwt.ts` único; los 4 decoders migrados (incl. `productDetail.ts` — chip descartado) |
| S-08 | Bundle único >500 kB (warning de Vite). Code-splitting por ruta (`React.lazy` en App.tsx) o `manualChunks` — natural en S-H (cache/file-revving) | `frontend/src/App.tsx` / `vite.config.ts` | build F3 | ✅ Hecho (F6·W6): React.lazy por vertical, 7 chunks hasheados, sin warning 500kB |
| S-09 | Comentario CSS con `*/` embebido (`--btn-cyan-*/--btn-blue-*`) rompía el parseo — **ya corregido** (`6127a273`); regla para el futuro: nunca patrones `-*/` dentro de comentarios CSS | `webapp/css/buttons.css` | build F2 | ✅ Hecho |

| S-10 | `RentsDashboardPage` y `ReceivedDashboardPage` son un fork de ~295 líneas c/u con la tabla `outcomeLabels` (9 entradas) duplicada palabra por palabra. Extraer `components/RentDashboardView.tsx` parametrizado por `role` (lo recomienda `05 §S-F2.2`; el bucketing ya está compartido en `lib/rentDashboard.ts`) | `frontend/src/routes/dashboard/*` | finding media S-F2.2 (2ª vuelta) | ✅ Hecho (F6·W5): `RentDashboardView` único por role; pages = wrappers finos |
| S-11 | Tooltips de los info-icon de `RentCard` caen al `title` nativo; el JSP inicializa tooltips Bootstrap estilizados (`rents-list.jsp:166`). Decidir: portar el bubble estilizado (CSS propio, sin JS de Bootstrap) o aceptar el nativo | `frontend/src/components/RentCard.tsx` | finding media S-F2.1 | Ver S-17: cerrado por decisión (title nativo) |
| S-12 | `OUTCOME_STATUSES` en `RentsDashboardPage` incluye `RETURN_PENDING` (categoría ACTIVE) contradiciendo su propio comentario — cómputo muerto que nunca se muestra. Limpiar al extraer S-10 | `frontend/src/routes/dashboard/RentsDashboardPage.tsx:58-69` | finding baja S-F2.1 | ✅ Hecho (F6·W5, con S-10) |
| S-13 | Deriva de copy: `empty.action` = "Explorá catálogo" (voseo) vs clave legacy `messages.properties:1258` "Explorar catálogo". Alinear al consolidar bundles | `frontend/src/i18n/locales/es/dashboardRents.json` | finding baja S-F2.1 | ✅ Hecho (F6·W1) |
| S-14 | Tabs del dashboard sin `tabHref` real (`href="#"`): click derecho→abrir en pestaña no funciona (afordancia menor; estado-en-URL OK). `RentTabs` ya soporta `tabHref` pero con un bug de `preventDefault` condicional que hay que arreglar antes de usarlo (ver notas del verify S-F2.1 1ª vuelta) | `frontend/src/components/RentTabs.tsx`, `routes/dashboard/*` | findings baja/alta S-F2.1 | ✅ Hecho (F6·W5): preventDefault incondicional en click sin modificadores + tabHref real |
| S-15 | Contrato `04:746` y Javadoc de `RentDashboardCategory.java:12` desactualizados: la tab Finalizadas incluye `RETURNED` además de `PAYMENT_ACCEPTED` (el enum real ya lo mapea). Actualizar los DOS docs | `04-frontend-transfer-spec.md:746`, `models/.../RentDashboardCategory.java` | finding baja S-F2.1 | ✅ Hecho (F6): 04:746 + los 3 Javadocs de `RentDashboardCategory` (ACTIVE/FINISHED/EXPIRED estaban desactualizados) |

| S-16 | `Select.tsx` tiene el MISMO patrón que S-01 arregló en TextInput (asterisco + span sr-only DENTRO del `<label>`): aplicarle el mismo fix (marcador hermano + aria-required) | `frontend/src/components/Select.tsx` | nota del builder W3 (F6) | Antes de F7 |
| S-17 | S-11 (tooltips estilizados de RentCard) cerrado por decisión N0: se acepta el `title` nativo — portar el bubble Bootstrap requeriría JS/CSS nuevo fuera de paridad | `frontend/src/components/RentCard.tsx` | decisión N0 (F6) | ✅ Cerrado por decisión |

| S-18 | `Pagination.withPage` reescribe a mano el param `page` de una URL conocida en vez de usar las URLs de las rels tal cual — mismo espíritu que PAG-01 (F7); unificar cuando se toque Pagination | `frontend/src/components/Pagination.tsx:37-48` | auditoría F7 (PAG-02, baja) | Oportunista |
| S-19 | `ProductPausesPage` no pasa `placeholder` al DateRangePicker (inconsistencia menor con otras pantallas) | `frontend/src/routes/products/ProductPausesPage.tsx:177` | auditoría F7 (I-06, baja) | Oportunista |
| S-20 | Drift informativo del `openapi.yaml` regenerado vs decisiones más nuevas que el código ya sigue — re-sincronizar la spec en la próxima pasada de contrato (pre-backend) | `0_Plans/rest-migration/swagger-ui/openapi.yaml` | auditoría F7 (API-05, informativo) | Antes de arrancar backend B0 |
| S-21 | Paths del spec que la SPA no llama (p.ej. `DELETE /auth` logout — deliberado: el logout es client-side hasta blacklist opcional). Documentado, sin acción | `openapi.yaml` | auditoría F7 (API-06, informativo) | Sin acción |
| S-22 | Tras redimir el temp-token, `ResetPasswordPage` mantiene los tokens de la redención en el storage (sesión iniciada de facto) — evaluar si post-cambio-de-password conviene forzar re-login o es UX deseada (el JSP actual no inicia sesión ahí) | `frontend/src/routes/auth/ResetPasswordPage.tsx` | auditoría F7 (SEC-03, baja) | Decidir con CHECK-real Ola 0 |
| S-23 | **Mismo gap que el fix del dropdown del navbar:** `ProductCard` y `RentCard` también usan `dropdown-menu-end` sin `data-bs-popper`, y su CSS (`pc-dropdown-menu`, `product-card__kebab-menu`) no fija `right` explícito. En Bootstrap 5 el `right: 0; left: auto` real vive en `.dropdown-menu-end[data-bs-popper]` y ese atributo lo escribe el JS de Bootstrap, que la SPA no carga (open state hand-rolled con `.show`) → la clase es un no-op y el menú queda anclado a la IZQUIERDA del trigger. No verificado en runtime (los kebabs no renderizan en modo mock). Revisar los dos y alinear con el patrón del navbar (offsets en CSS) o con el de `AdminProductStatusMenu` (`data-bs-popper` en el JSX) | `frontend/src/components/ProductCard.tsx:541`, `frontend/src/components/RentCard.tsx:460` | fix del dropdown de perfil (2026-07-26) | Oportunista |
| S-24 | Overflow horizontal preexistente en la landing a ≤390px: `documentElement.scrollWidth` 402 vs `clientWidth` 390 (la página scrollea de costado). Culpables medidos: `.navbar-container` y el grid `.row.g-5` / `.col-*`. Verificado que es INDEPENDIENTE del dropdown de perfil (idéntico con el menú cerrado, abierto, y con el fix neutralizado) | `frontend/src/styles/rts/navbar.css`, landing (`.row.g-5`) | medición headless durante el fix del dropdown (2026-07-26) | Oportunista |
| S-25 | Salto de nivel de heading h1→h3 en `MyProductReportsPage`: los `<h3 className="admin-report-section__title">` de `:121` y `:158` cuelgan de un `<PageHeader/>` (`:262`, el único `<h1>`) sin `<h2>` intermedio. Normalizar a `<h2>` (nivel mayoritario, 9 de 12 ocurrencias). **Verificar antes** que `.admin-report-section__title` fije su propio `font-size` y no dependa del default del navegador para h2 vs h3. Hoy es paridad fiel del JSP (por eso NO es hallazgo de auditoría — ver `ADJUDICACIONES.md`), pero FIN.1 borra los JSP y la justificación de paridad se evapora | `frontend/src/routes/my-listings/MyProductReportsPage.tsx:121,158` | auditoría DS (refutado por paridad, deuda a11y real) | Oportunista / post-FIN.1 |
| S-26 | Asimetría sin causa en `AdminUsersPage`: las dos ramas del mismo ternario de "Resetear contraseña" usan `<Button>` (`:314`) y `<button className="btn btn-custom…">` (`:317-324`). Es fiel a `admin/users.jsp:418-441`, pero la motivación original desapareció: en el JSP la rama cruda existía para colgar `data-bs-toggle`/`data-bs-target`, y en React el modal se abre con `onClick`. Unificar a `<Button variant="outline" size="sm" onClick={…}/>` | `frontend/src/routes/admin/AdminUsersPage.tsx:311-326` | auditoría DS (refutado por paridad) | Oportunista |
| S-27 | CSS muerto tras consolidar el shell de modal (DS-03): `.report-modal__body` (admin.css:2799), `.report-modal__icon` (:2803) y `.report-modal__footer` (:2830) quedaron sin consumidor — `ReportProductModal` ahora usa las clases genéricas `feedback-modal__*` del `Modal` compartido. Borrarlas | `frontend/src/styles/rts/admin.css:2799-2830` | ejecución DS (Ola 2b, 2026-07-26) | Oportunista |
| S-28 | Inconsistencia de tono preexistente: `MyListingsPage` trata "pausar publicación" como éxito (iconTone default success en su ConfirmModal) mientras `AdminProductActionsMenu`/`AdminProductStatusMenu` lo tratan como danger. Decidir un tono único para "pausar" y aplicar `confirmVariant`/`iconTone` parejos | `frontend/src/routes/my-listings/MyListingsPage.tsx` | ejecución DS (Ola 2a, DS-09, 2026-07-26) | Oportunista |
| S-29 | `MyProductReportsPage`: su rama loading adopta `PageLoading` anidado dentro de un `section-secondary` existente → `<section>` dentro de `<section>` (funciona, semántica mejorable). Evaluar una prop `bare` en `PageLoading` o desanidar | `frontend/src/routes/my-listings/MyProductReportsPage.tsx:273` | ejecución DS (Ola 3, DS-11, 2026-07-26) | Oportunista |
| S-30 | `ReplicateProductPage`: al adoptar `PageLoading` su loading perdió el `text-center` que tenía su bloque propio (uniformidad deliberada con las otras 14 vistas de detalle — ninguna centra). Si molesta visualmente, pasar `className` | `frontend/src/routes/products/ReplicateProductPage.tsx` | ejecución DS (Ola 3, DS-11, 2026-07-26) | Sin acción salvo reclamo visual |

### Auditoría final F7 (2026-07-25) — cerrada

> **Addendum post-F7 (demo visual con MSW en browser):** el smoke con datos cazó una desviación de
> contrato que los auditores no muestrearon — `RentManagePage`/`rentManage.ts` leían `dateFrom/dateTo`
> pero el `RentDto` del spec dice `from/to` (los tests pasaban porque definían sus propios fixtures).
> Corregido: página+tipo+tests alineados al contrato y `formatDisplayDate` null-safe (paridad con
> `pawfn:fmtDate`). Además quedó activable el **modo demo sin backend**: `localStorage['rts-mock']='1'`
> en dev levanta MSW en el browser con las fixtures de los tests (tokens JWT-shaped con rol por email,
> imágenes SVG determinísticas).

7 dimensiones horizontales sobre la SPA completa + verificación adversarial: 20 findings → 12
confirmados (6 altas + 6 medias) → **los 12 corregidos en la misma fase** (i18n del chrome
Footer/Navbar/AuthNavbar, MIME token-request unificado en `src/api/mime.ts`, POST /images a binario
crudo por contrato, refresh single-flight + limpieza de tokens en fallo, helpers de error sin axios
directo, paginación por rel next, resync de búsqueda en admin/users, input compacto en
admin/locations). Las 5 bajas quedaron arriba como S-18..S-22. Gates de cierre: 996/996 tests ·
tsc limpio · paridad i18n ×3 OK · build 7 chunks · WAR integrado.

> **Convención de acá en más:** todo fix sugerido nuevo que salga de F4-F7 se agrega a esta tabla
> (no queda solo en notas de EXEC_STATE ni en outputs de workflows).
