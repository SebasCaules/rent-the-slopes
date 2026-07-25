# Hallazgos sobre la app surgidos del design-sync — backlog para atacar

> **Origen:** sesión de sync del design system a claude.ai/design (2026-07-24). Portar los 54
> custom tags a React y renderizar cada componente aislado expuso bugs y deuda que en la app JSP
> pasan desapercibidos (nunca se ve un componente solo, sin el resto de la página alrededor).
>
> **Estado:** ninguno aplicado. Este doc es el backlog; cada ítem es independiente.
> **Alcance:** todo esto es sobre `webapp/` (la app real). El port React vive en `.design-sync/` y
> ya tiene los fixes donde correspondía — se indica cuál sirve de referencia.
>
> Ver también: [`HANDOFF_2026-07-24_revision-fable5.md`](HANDOFF_2026-07-24_revision-fable5.md)
> (auditoría del sync) y la fix-list previa del front en
> [`../rest-migration/final/03-frontend-design-system.md`](../rest-migration/final/03-frontend-design-system.md) §8
> (28 ítems, **no aplicada** — varios de acá la complementan o la confirman con evidencia nueva).

---

## Resumen

| # | Hallazgo | Severidad | Superficie | Nuevo? |
|---|---|---|---|---|
| A-01 | `RETURNED` / `RETURN_LATE` muestran "Reserva cancelada" | **Alta** (funcional) | `rent-action-panel.tag` | Nuevo |
| A-02 | Copyright del footer por debajo de contraste AA | **Media** (a11y) | `footer.css` | Nuevo |
| A-03 | `filter-checkbox.tag` emite un comentario HTML en cada página | Media (higiene) | `filter-checkbox.tag` | Confirma FX-02 |
| A-04 | `char-counter.js` declarado y cargado dos veces | Baja | `head.jsp` | Nuevo |
| A-05 | Colisión de flag global `__pcNavInit` entre dos tags | Baja (latente) | `product-card.tag`, `rent-card.tag` | Confirma §4.3 |
| A-06 | Manrope declarada pero nunca cargada | Media (visual) | `typography.css` / `head.jsp` | Confirma FX-01 |
| A-07 | `.text-h1--hero` es CSS muerto y además invisible fuera de una banda de acento | Baja | `typography.css` | Amplía §2.2 |
| A-08 | `.btn-cyan-soft-custom` es una variante muerta | Baja | `buttons.css` | Confirma §1.7 |
| A-09 | `buttons.css` redeclara 9 tokens `--btn-*` que ya viven en `colors.css` | Baja | `buttons.css` | Confirma §1.6 |
| A-10 | `image-carousel.tag` usa ids fijos: no soporta 2 carruseles por página | Baja (latente) | `image-carousel.tag` | Confirma §4.5 |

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
