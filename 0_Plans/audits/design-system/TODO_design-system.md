# DICTAMEN FORENSE — AUDITORÍA DE DESIGN SYSTEM, SPA REACT (DS)

> **Auditor:** revisión adversarial multi-agente (6 ejes: tipografía · page-header/empty-state · modales · botones e inputs · estados y feedback · consistencia entre verticales)
> **Ejecución:** COMPLETA (2026-07-26) — los 20 hallazgos ejecutados en 5 olas verificadas + auditoría final adversarial. Bitácora, decisiones y gates: [`EXEC_STATE.md`](EXEC_STATE.md).
> **Caso:** `paw-2026a-10` · branch `main` · commit `d6738b13`
> **Fecha:** 2026-07-26
> **Veredicto:** La SPA es un port razonablemente fiel de los 54 custom tags JSP: la mayoría del markup crudo es paridad deliberada y no es defecto. Pero quedan tres focos reales de deriva del design system — (a) las 6 pantallas de error, que degradaron los 4 tags canónicos a markup pelado y hoy son la única superficie de la app sin estilos; (b) los 16 modales, que copiaron 14 veces el mismo shell Bootstrap y perdieron Escape, click-en-backdrop, focus-trap y scroll-lock que el legacy sí tenía; (c) los estados asincrónicos (error de carga, éxito, carga en curso), que no existían en el MVC y por eso nacieron sin convención única. **20 hallazgos confirmados: 0 CRÍTICOS, 6 ALTOS, 11 MEDIOS, 3 BAJOS.** (2 candidatos más fueron refutados por fidelidad de port — ver [Apéndice C](#apéndice-c--hallazgos-refutados-por-la-verificación-adversarial).)

---

## CONTEXTO

Auditoría independiente, acotada al módulo `frontend/` (39 vistas en `src/routes/`, 92 componentes en `src/components/`). No cubre backend, persistencia ni el módulo `webapp` salvo como referencia de paridad.

Metodología:

1. Lectura de los SSOT del port: [`03-frontend-design-system.md`](../../rest-migration/final/03-frontend-design-system.md) (§2.2 escala tipográfica, §2.4 `.page-header`, §4 catálogo de componentes, §4.8 modales), [`04-frontend-transfer-spec.md`](../../rest-migration/final/04-frontend-transfer-spec.md) (12 estándares React duros, decisiones D-01..D-27) y [`_ANEXO-reconciliacion-port.md`](../../rest-migration/final/_ANEXO-reconciliacion-port.md) (deltas del port, D-b y D-h).
2. Inyección de [`ADJUDICACIONES.md`](../ADJUDICACIONES.md) en cada sub-agente para no re-litigar lo cerrado.
3. **Regla de encuadre dominante:** la SPA es un port 1:1 de JSP. Markup crudo NO es defecto por sí mismo. Para cada candidato se abrió el `.tag`/`.jsp` original y solo entró al dictamen si (i) el JSP usaba el tag canónico y React lo degradó, (ii) la SPA se contradice a sí misma entre pantallas equivalentes, o (iii) es superficie nueva de React sin convención única.
4. Verificación adversarial: 32 hallazgos candidatos pasaron por una segunda pasada de refutación con instrucción explícita de **refutar, no confirmar**. 5 fueron corregidos en conteo o encuadre y **2 fueron refutados y retirados** por ser fidelidad de port demostrable ([Apéndice C](#apéndice-c--hallazgos-refutados-por-la-verificación-adversarial), agregados también a `ADJUDICACIONES.md`). Ninguno sobrevivió sin evidencia `archivo:línea`. Este documento consolida y deduplica los 30 restantes en 20 IDs estables.
5. Todos los conteos citados fueron re-verificados con `grep` contra el código en el commit `d6738b13`; ninguno es estimado.

**Qué NO se verificó** (declarado en [Apéndice A](#apéndice-a--alcance-no-cubierto-y-deuda-aceptada)): render visual en navegador, comportamiento en tema oscuro, y la totalidad de los 86 `.btn` crudos (solo se adjudicaron los que tienen `<paw:button>` demostrable en el JSP origen).

---

## TABLA DE HALLAZGOS

| ID | Sev. | Área | Qué | Dónde | Esfuerzo |
|---|---|---|---|---|---|
| [DS-01](#ds-01--errorpage-ignora-el-catálogo-completo-h1h2pbutton-37-puntos-de-render-sin-estilo) | ALTA | Tipografía / botones | Las 6 pantallas de error no usan H1/H2/P/Button ni el ícono Bootstrap; el JSP sí | `components/ErrorPage.tsx:61-69` | S |
| [DS-02](#ds-02--un-fallo-de-query-se-muestra-como-empty-state-en-11-listados) | ALTA | Estados | `isError` descartado: un 500 se renderiza como "todavía no hay nada" | 11 listados + `ProductDetailPage.tsx:116` | M |
| [DS-03](#ds-03--14-copias-del-mismo-shell-bootstrap-de-modal) | ALTA | Modales | 136 líneas de shell duplicadas en 14 archivos; el SSOT pedía un `<Modal>` único | `components/*Modal.tsx` (14) | M-L |
| [DS-04](#ds-04--ningún-modal-cierra-con-escape-ni-con-click-en-el-backdrop) | ALTA | Modales / a11y | Regresión vs. Bootstrap del legacy; contradice a los 8 overlays de la propia SPA | los 14 shells | S |
| [DS-05](#ds-05--cero-manejo-de-foco-y-de-scroll-lock-en-los-16-modales) | ALTA | Modales / a11y | Foco queda detrás del backdrop; fondo tabulable y scrolleable | los 14 shells | M |
| [DS-06](#ds-06--20-de-los-48-toasts-del-jsp-se-perdieron) | ALTA | Feedback | ProfilePage, AdminUsersPage y AdminReportDetailPage mutan sin confirmar nada | 3 vistas + 9 bundles i18n | M |
| [DS-07](#ds-07--rentmanagepage-escribe-a-mano-la-escala-tipográfica) | MEDIA | Tipografía | Único archivo de las 39 vistas con `className="text text-h4"`; degrada `<paw:h4>` | `RentManagePage.tsx:231,236,246,399` | S |
| [DS-08](#ds-08--rentmanagepage-emite-dos-h1-y-deja-3-bloques-css-huérfanos) | MEDIA | Tipografía / layout | Banner promovido a `<h1>`; `rent-finalized`, `rent-review`, `rent-manage__title` sin consumidor | `RentManagePage.tsx:191-208,395-399` | M |
| [DS-09](#ds-09--confirmmodal-no-expone-el-color-del-cta-y-eso-forzó-2-forks-del-shell) | MEDIA | Modales | 252 líneas duplicadas por una prop faltante; el JSP lo resolvía con 2 líneas de JS | `ConfirmModal.tsx:103` + 2 forks | S |
| [DS-10](#ds-10--el-error-de-submit-de-auth-tiene-tres-presentaciones-distintas) | MEDIA | Feedback | `<AuthAlert>` · el mismo markup copiado a mano · un `<p>` rojo | `RegisterPage.tsx:243`, `ReactivateAccountPage.tsx:81` | S |
| [DS-11](#ds-11--el-estado-cargando-tiene-tres-tratamientos-según-la-vertical) | MEDIA | Estados | Bloque copiado 12 veces · ausente en 9 de 10 listados · presente en 1 | 22 vistas | M |
| [DS-12](#ds-12--tres-pantallas-degradan-el-fallo-de-carga-a-un-p-pelado-sin-pasar-por-errorpage) | MEDIA | Estados | `/profile`, `/publish` y `/onboarding` omiten el tier `<ErrorPage>` | 3 vistas | S |
| [DS-13](#ds-13--dos-ctas-degradan-pawbutton-a-link--clases-escritas-a-mano) | MEDIA | Botones | Misma acción con `<Button>` en una pantalla y markup crudo en la hermana | `AdminReportsPage.tsx:459`, `MyProductReportsPage.tsx:194` | S |
| [DS-14](#ds-14--3-links-internos-del-formulario-de-publicación-usan-a-href-y-tiran-el-form-a-medio-llenar) | MEDIA | Navegación | Viola D-b; recarga completa del SPA y pérdida de estado del form | 3 componentes + 9 call-sites | M |
| [DS-15](#ds-15--dos-pantallas-inventan-un-éxito-inline-donde-el-jsp-usaba-toast) | MEDIA | Feedback | `<p role="status">` sin clase, y un bloque centrado ad-hoc | `InviteAdminForm.tsx:96`, `VerifyEmailSentPage.tsx:47` | S |
| [DS-16](#ds-16--admintabs-clona-notificationdot-con-un-helper-local-marcado-como-provisorio) | MEDIA | Componentes | El componente real existe; la variante `tab` quedó sin call-sites de producción | `AdminTabs.tsx:64-71` | S |
| [DS-17](#ds-17--dos-modales-perdieron-el-aria-labelledby-que-el-jsp-sí-tenía) | MEDIA | Modales / a11y | Regresión: el diálogo se anuncia sin nombre accesible | `ProfilePhotoModal.tsx:104`, `ProfilePasswordModal.tsx:86` | S |
| [DS-18](#ds-18--reservationmodal-es-el-único-con-id-de-dom-fijo-en-vez-de-useid) | BAJA | Modales | Reintroduce el patrón que A-10 / D-h prohíben explícitamente | `ReservationModal.tsx:136,141` | S |
| [DS-19](#ds-19--el-error-de-guardado-de-editproductpage-es-el-único-publish-feedback-sin-rolealert) | BAJA | Feedback / a11y | 4 de 5 formularios largos lo anuncian; uno no | `EditProductPage.tsx:353` | S |
| [DS-20](#ds-20--reportrespondpage-hereda-admin-header-sin-ser-una-pantalla-de-admin) | BAJA | Page-header | Único de 19 pares JSP↔React donde React agrega una prop que el original no tenía | `ReportRespondPage.tsx:179` | S |

---

## DS-01 — ErrorPage ignora el catálogo completo (H1/H2/P/Button); 37 puntos de render sin estilo

**Severidad:** ALTA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`frontend/src/components/ErrorPage.tsx:61-69`](../../../frontend/src/components/ErrorPage.tsx)

**Problema.** Es el único componente compartido de la SPA que no consume ni un solo elemento del catálogo §4.1. `grep` sobre el archivo devuelve 0 ocurrencias de `H1|H2|<P |Button` y 0 de `bi-`: los íconos son emojis literales ([`ErrorPage.tsx:44-51`](../../../frontend/src/components/ErrorPage.tsx)). Consecuencias verificables: sin `.text` se pierde `font-family` y `overflow-wrap: anywhere`; sin `.text-h1`/`.text-h2`/`.text-body` se pierde la escala completa y se heredan los defaults del navegador; sin `.error-page-shell` no hay centrado ni alto de página; el CTA es un `<a>` pelado en vez de `.btn.btn-custom.btn-primary-custom.btn-lg-custom`. Además se perdió el código numérico grande ("404") que el original mostraba como H1.

No es paridad: **el JSP sí usaba los tags.** [`webapp/.../views/error/404.jsp:23-30`](../../../webapp/src/main/webapp/WEB-INF/views/error/404.jsp) usa `<paw:h1 text="404" .../>`, `<paw:h2 text="${heading}" .../>`, `<paw:p text="${description}" .../>` y `<paw:button text="${goHome}" variant="primary" size="lg" href="${homeUrl}"/>`, dentro de `div.error-page-shell` con `<i class="bi bi-compass">`. Mismo patrón en `400/403/409/413/500.jsp` (`grep -c` de los 5 tags → 5 en cada uno).

Prueba de que el CSS quedó huérfano: `.error-page-shell` / `.error-page-icon` / `.error-page-icon--danger` están definidos en [`frontend/src/styles/rts/inline-replacements.css:184-195`](../../../frontend/src/styles/rts/inline-replacements.css) y tienen **cero** referencias en `.tsx`.

Superficie medida: `grep -rn "<ErrorPage" frontend/src --include="*.tsx" | grep -v test` → **37 call-sites en 16 archivos**. Es la pantalla que el usuario ve cuando algo falla, en las 6 verticales.

Inconsistencia interna: [`TokenInvalidState.tsx:26-33`](../../../frontend/src/components/TokenInvalidState.tsx) arma el mismo bloque conceptual (ícono + heading + descripción + CTA) de forma canónica, con `<H2>`, `<P>` y `<Button>`.

**Código actual (líneas 62-66):**
```tsx
<div data-testid="error-page" data-code={code} data-variant={variant}>
  <span aria-hidden="true">{resolvedIcon}</span>
  <h1>{t(resolvedHeadingKey)}</h1>
  <p>{t(resolvedDescKey)}</p>
  <Link to="/">{t(resolvedCtaKey)}</Link>
</div>
```

**Fix propuesto** — replicar `error/404.jsp`:
```tsx
<div data-testid="error-page" data-code={code} data-variant={variant}
     className="container d-flex flex-column align-items-center justify-content-center error-page-shell">
  <div className={cx('error-page-icon', tone === 'danger' && 'error-page-icon--danger')}>
    <i className={cx('bi', resolvedIcon)} aria-hidden="true" />
  </div>
  <H1 text={String(code)} className="mb-2 text-primary display-1 fw-bold" />
  <H2 text={t(resolvedHeadingKey)} className="mb-3 fw-bold" />
  <P  text={t(resolvedDescKey)}    className="mb-4 text-muted fs-5" />
  <Button text={t(resolvedCtaKey)} variant="primary" size="lg" to="/" />
</div>
```
Reemplazar el mapa `DEFAULT_ICONS` de emojis por las clases `bi-*` reales de cada JSP (`404 → bi-compass`; leer las de `400/403/409/413/500.jsp`), y usar `error-page-icon--danger` donde el JSP lo aplique. Preservar `data-testid`/`data-code`/`data-variant` para no romper los tests existentes.

**Archivos a modificar:** [`components/ErrorPage.tsx`](../../../frontend/src/components/ErrorPage.tsx) (~15 líneas) · [`components/ErrorPage.test.tsx`](../../../frontend/src/components/ErrorPage.test.tsx) — hoy solo hace `querySelector('h1')`/`('p')`, por eso no detectó la degradación.

**Justificación:**
- **`04-frontend-transfer-spec.md:471`** — literal: *"**Componentes:** `H1` (código numérico grande), `H2` (heading), `P` (descripción), `Button` (CTA "volver al inicio") … las 6 variantes son estructuralmente idénticas (icono + h1 + h2 + p + botón), solo cambian el **ícono Bootstrap** y las 4 claves i18n"*. No es criterio del auditor: es incumplimiento nominal de SSOT.
- **`04-frontend-transfer-spec.md:63`** (estándar duro #8) — *"los componentes reusan las clases documentadas en `03`"*.
- **`03-frontend-design-system.md` §4.1** — mapeo `h1..h4/p → H1..H4/P`.

---

## DS-02 — Un fallo de query se muestra como empty-state en 11 listados

**Severidad:** ALTA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`FavoritesPage.tsx:89,106,131`](../../../frontend/src/routes/favorites/FavoritesPage.tsx) y 10 vistas más (ver lista abajo)

**Problema.** Las queries de lista se destructuran sin `isError`, se calcula `isEmpty` solo con `!isLoading`, y el fallo cae en el `EmptyState`. Verificado con grep: `isError` aparece **0 veces** en `FavoritesPage`, `HistoryPage`, `MyListingsPage`, `MyReportsPage`, `AdminUsersPage`, `AdminProductsPage`, `AdminReportsPage`, `AdminActionsPage`, `AdminLocationsPage`, `RentsDashboardPage` y `ReceivedDashboardPage` — y `<ErrorPage` tampoco aparece en ninguna de las 11. Caso embebido adicional: [`ProductDetailPage.tsx:116`](../../../frontend/src/routes/products/ProductDetailPage.tsx) (`useProductReviews` sin `isError`) → `EmptyState` en la línea 681.

Un 500 o un timeout se le presenta al usuario como *"no tenés favoritos"* o *"todavía no hay usuarios registrados"*, con CTA incluido. No es un estado degradado: es información falsa. En `AdminUsersPage` / `AdminProductsPage` un admin puede tomar decisiones de moderación sobre una lista fantasma.

**La SPA ya decidió lo contrario y no lo propagó.** [`AdminReportsRepeatedPage.tsx:92-101`](../../../frontend/src/routes/admin/AdminReportsRepeatedPage.tsx) documenta literalmente: *"A failed leaderboard request must not be indistinguishable from 'no repeated reports' — an error renders `ErrorPage`, never the empty state (review finding, S-F3.3)"* y hace `if (isError) return <ErrorPage .../>`. [`CatalogPage.tsx:194-198`](../../../frontend/src/routes/catalog/CatalogPage.tsx) hace lo mismo. Son 2 de 13.

No hay red de contención: [`api/queryClient.ts:5`](../../../frontend/src/api/queryClient.ts) es `new QueryClient()` pelado (sin `throwOnError`) y `grep -rn "ErrorBoundary" frontend/src` → 0 resultados.

**Fix propuesto** — anteponer el guard ya validado, en cada una de las 11:
```tsx
const { data, isLoading, isError, error } = useXxxPage(...);
if (isError) return <ErrorPage {...(errorPageProps(error) ?? { code: 500 })} />;
const isEmpty = !isLoading && content.length === 0;
```
En las vistas con más de una query (dashboards: contenido + `tabCounts`; History/Favorites/MyReports: lista + resoluciones por fila) usar el `isError` agregado, igual que `AdminReportsRepeatedPage.tsx:94`. Complemento recomendado pero no sustituto: `throwOnError` en `queryClient.ts` + un `ErrorBoundary` de ruta.

**Archivos a modificar:** las 11 vistas listadas + [`ProductDetailPage.tsx`](../../../frontend/src/routes/products/ProductDetailPage.tsx).

**Justificación:**
- **Decisión de review S-F3.3**, escrita en el propio código (`AdminReportsRepeatedPage.tsx:92-93`) y aplicada en 2 pantallas: la SPA es internamente inconsistente contra su propio criterio.
- **`docs/architecture.md` §`@ControllerAdvice` pair** — en el MVC un fallo de datos era una excepción mapeada a `error/500`; el `<paw:empty-state>` se emitía **solo** con colección vacía y nunca podía representar un fallo. La ambigüedad la introdujo la SPA al mover el fetch al cliente sin portar el camino de error.

---

## DS-03 — 14 copias del mismo shell Bootstrap de modal

**Severidad:** ALTA · **Estado:** ejecutado (2026-07-26)

**Localización:** los 14 archivos `components/*Modal.tsx` listados abajo

**Problema.** De los 16 `*Modal.tsx`, **14 repiten el mismo shell** y solo 2 componen correctamente. `grep -c` devuelve 14/14 para cada uno de los 6 marcadores: `"modal fade"`, `tabIndex={-1}`, `role="dialog"`, `aria-modal="true"`, `"modal-dialog modal-dialog-centered"`, `"modal-content"`, `"modal-backdrop fade show"`. Líneas de shell por archivo: ReportProductModal 12, ShareLinkModal 12, ConfirmModal 11, FeedbackModal 11, PriceConflictModal 11, AdminReportsListModal 11, ForgotPasswordModal 10, IdentityConflictModal 10, ReservationModal 10, DeactivateUserModal 8, ManageRoleModal 8, ProfilePasswordModal 8, ProfilePhotoModal 8, PickupSpotEditModal 6 = **136 líneas**. Los 2 que sí delegan: [`ReactivateUserModal.tsx`](../../../frontend/src/components/ReactivateUserModal.tsx) y [`ResetPasswordModal.tsx`](../../../frontend/src/components/ResetPasswordModal.tsx), 47 líneas cada uno, componiendo `<ConfirmModal>` — prueba de que el patrón compartido funciona.

El shell no lo aporta la librería: [`frontend/package.json:19`](../../../frontend/package.json) trae `bootstrap ^5.3.8` pero [`src/styles/index.css:8`](../../../frontend/src/styles/index.css) importa solo el CSS, y `grep -rn "bootstrap/dist/js|from 'bootstrap'" frontend/src` → 0 hits. El markup es 100 % manual.

Esta es la deuda que habilita a DS-04, DS-05, DS-09, DS-17 y DS-18: cada corrección de comportamiento o de a11y hay que aplicarla 14 veces, y ya se nota que no se aplicó pareja (0/14 con Escape, 12/16 con `aria-labelledby`, 15/16 con `useId`). También pega en tests: solo 6 de 16 modales tienen `.test.tsx`; con un shell único, un test cubre el contrato de los 16.

**Fix propuesto.** Extraer `frontend/src/components/Modal.tsx` con slots, cubriendo las **dos** variantes que el JSP legítimamente tenía (no unificarlas a la fuerza):

```tsx
type ModalProps = {
  open: boolean; onClose: () => void;
  dismissible?: boolean;            // default true — ver DS-04
  variant: 'feedback' | 'header';
  size?: 'md' | 'lg'; scrollable?: boolean;
  labelledById?: string;            // default useId() — ver DS-17/DS-18
  icon?: { className: string; tone?: 'success' | 'danger' };
  title?: ReactNode; showCloseButton?: boolean; closeLabel: string;
  children: ReactNode; footer?: ReactNode; className?: string;
};
```
`variant="feedback"` renderiza X absoluta + `px-4 pt-4 pb-0 text-center` con `.feedback-modal__icon`/`__title` y footer `d-flex justify-content-center gap-2 px-4 pb-4 pt-2`. `variant="header"` renderiza `.modal-header` + `.modal-title` + X interna y `.modal-footer`. Encima, `ConfirmModal` y `FeedbackModal` quedan como presets de footer (2 botones / 1 botón).

Reparto de la migración: `ConfirmModal`, `FeedbackModal`, `PriceConflictModal`, `ShareLinkModal`, `ForgotPasswordModal`, `ReportProductModal`, `IdentityConflictModal` → `feedback`; `ReservationModal`, `AdminReportsListModal`, `PickupSpotEditModal`, `ProfilePasswordModal`, `ProfilePhotoModal` → `header`; `DeactivateUserModal` / `ManageRoleModal` → `ConfirmModal` con las props de DS-09.

**Justificación:**
- **`03-frontend-design-system.md` §4.8** — literal: *"`confirm-modal`, `feedback-modal` y el 'result modal' inline dentro de `rent-action-panel.tag` … son la **misma familia visual** con 3 variantes de footer … Candidato fuerte a un único componente `Modal` con slots de icon/title/body/footer"*. La consolidación se especificó y no se ejecutó; tampoco figura en la tabla `S-nn` de [`plan_hallazgos-app-desde-design-sync.md`](../../design-sync/plan_hallazgos-app-desde-design-sync.md).
- **`docs/domain-and-layering.md` §Single Source of Truth** — *"Every business rule must have a single authoritative implementation"*; la cátedra castiga la misma regla implementada en varios lugares.

---

## DS-04 — Ningún modal cierra con Escape ni con click en el backdrop

**Severidad:** ALTA · **Estado:** ejecutado (2026-07-26)

**Localización:** los 14 shells; backdrop sin handler en `ConfirmModal.tsx:112`, `FeedbackModal.tsx:102`, `DeactivateUserModal.tsx:135`, `ManageRoleModal.tsx:111`, `ForgotPasswordModal.tsx:176`, `PriceConflictModal.tsx:166`, `ShareLinkModal.tsx:188`, `ReportProductModal.tsx:187`, `ReservationModal.tsx:260`, `IdentityConflictModal.tsx:126`, `AdminReportsListModal.tsx:131`, `PickupSpotEditModal.tsx:137`, `ProfilePasswordModal.tsx:159`, `ProfilePhotoModal.tsx:172`

**Problema.** Los 14 emiten el backdrop como `<div className="modal-backdrop fade show" />` — **sin `onClick`**. Y `grep -l "Escape" frontend/src/components/*Modal.tsx` devuelve **un solo archivo**, `IdentityConflictModal.tsx`, donde el match es un comentario (línea 5), no código.

En la misma SPA, los overlays no-diálogo **sí** cierran con Escape: `Lightbox.tsx:62`, `LangToggle.tsx:70`, `DateRangePicker.tsx:572`, `Navbar.tsx:199`, `ProductCard.tsx:236`, `RentCard.tsx:197`, `AdminProductActionsMenu.tsx:78`, `AdminProductStatusMenu.tsx:94`. Un kebab de card se cierra con Escape; un diálogo a pantalla completa no.

Es regresión frente al legacy: los originales eran modales Bootstrap reales (`grep -c data-bs-dismiss` sobre `WEB-INF/` → 26 ocurrencias; `new bootstrap.Modal(...)` en `my-listings/products.jsp:172,204,243` y `products/detail.jsp:734,755`), y Bootstrap 5 cierra con Escape y con backdrop por defecto. La prueba de que era intencional: los **únicos 4 sitios** del legacy que lo desactivan lo hacen explícitamente — [`tags/feedback-modal.tag:31`](../../../webapp/src/main/webapp/WEB-INF/tags/feedback-modal.tag) (condicional a `staticBackdrop`), [`tags/rent-action-panel.tag:727`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag), [`views/auth/register.jsp:113`](../../../webapp/src/main/webapp/WEB-INF/views/auth/register.jsp) y [`views/publish/publishProduct.jsp:91-92`](../../../webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp). El port colapsó esa distinción: ahora **todos** son static, y `FeedbackModal.staticBackdrop` ([`FeedbackModal.tsx:35,66`](../../../frontend/src/components/FeedbackModal.tsx)) quedó semánticamente vacío — solo oculta la X.

Impacto concreto: `ShareLinkModal` y `AdminReportsListModal` no tienen botón de cancelar; el único escape es acertarle al `btn-close` de 1rem.

**Fix propuesto.** En el `Modal` compartido de DS-03, montar una sola vez el efecto que ya existe y está probado en [`Lightbox.tsx:56-79`](../../../frontend/src/components/Lightbox.tsx): `keydown` → `Escape` llama `onClose`, y `onClick` en `.modal-backdrop` → `onClose`. Exponer `dismissible?: boolean` (default `true`) y pasar `dismissible={false}` exactamente en los 4 que el legacy marcaba: `IdentityConflictModal` (register.jsp:113), `PriceConflictModal` (publishProduct.jsp:91-92), `FeedbackModal` con `staticBackdrop` (feedback-modal.tag:31) y el result-modal de `RentActionPanel` (rent-action-panel.tag:727). Eso devuelve a `staticBackdrop` la semántica que hoy no tiene.

**Justificación:**
- **`03-frontend-design-system.md:945-948`** — literal: *"un componente `<Modal>` … que replique: focus-trap, `Escape` cierra, scroll-lock del body, y el patrón 'reparent a `<body>`'"*. Requisito documentado, incumplido en 14/14.
- **Paridad con el legacy** — comportamiento por defecto de Bootstrap 5, con 4 excepciones explícitas que el port no distinguió.

---

## DS-05 — Cero manejo de foco y de scroll-lock en los 16 modales

**Severidad:** ALTA · **Estado:** ejecutado (2026-07-26)

**Localización:** los 14 shells + los 2 wrappers que los componen

**Problema.** `grep -rn "\.focus()|autoFocus|focusTrap|inert" frontend/src/components/*Modal.tsx` → **ningún resultado**. Ningún modal usa portal: `grep -rn createPortal frontend/src/components/` solo devuelve `DateRangePicker.tsx:3,913`. Los modales se montan inline como hermanos del contenido — p. ej. [`ProfilePage.tsx:713`](../../../frontend/src/routes/profile/ProfilePage.tsx) cierra `</main>` y las líneas 717/726/734 montan `ProfilePhotoModal`/`ProfilePasswordModal`/`PickupSpotEditModal` a continuación, sin `aria-hidden` ni `inert` sobre el `<main>`. Ninguno bloquea el scroll: `grep -rn "document.body" frontend/src/components/` → solo `Lightbox.tsx:60` y `:76`.

Con teclado, al abrir cualquier modal el foco sigue en el botón que quedó **detrás** del backdrop: Tab recorre navbar, footer y todos los inputs de la página de fondo antes de llegar (o sin llegar) al modal. En los modales con formulario esto es funcionalmente roto: `ProfilePasswordModal.tsx:99-137` (3 `TextInput` de contraseña), `ForgotPasswordModal.tsx:137`, `ReportProductModal.tsx:141-163`, `DeactivateUserModal.tsx:102`. Sin scroll-lock, la página de fondo scrollea con la rueda sobre el backdrop.

Nótese la ironía del `tabIndex={-1}` que los 14 copian: existe precisamente para que Bootstrap pueda enfocar el contenedor — y acá nadie lo enfoca nunca. La pérdida está documentada en [`AdminReportsListModal.tsx:16-18`](../../../frontend/src/components/AdminReportsListModal.tsx) (*"Sin portal ni foco atrapado … monta el markup de Bootstrap modal 'a mano'"*), pero documentar la pérdida no la compensa.

**Fix propuesto** — todo en el `Modal` compartido:
1. `document.body.style.overflow = 'hidden'` mientras `open`, con cleanup (copia de `Lightbox.tsx:56-79`).
2. Al abrir, enfocar el primer focuseable del `.modal-content` (fallback: el contenedor `tabIndex={-1}`) vía `ref`.
3. Guardar `document.activeElement` al abrir y devolverle el foco en el cleanup — como ya hace [`LangToggle.tsx:72`](../../../frontend/src/components/LangToggle.tsx).
4. Focus-trap mínimo: `onKeyDown` en `.modal-content` que en `Tab`/`Shift+Tab` cicle entre el primer y el último focuseable.

Alternativa más barata y más estándar: renderizar el shell con `<dialog>` nativo + `showModal()`, que da focus-trap, backdrop inerte y Escape gratis — pero cambia el CSS del backdrop, así que solo si se quiere ir a fondo.

**Justificación:**
- **`03-frontend-design-system.md:945-948`** — el focus-trap y el scroll-lock están enumerados nominalmente en la traducción React del modal.
- **Regresión vs. legacy** — el JS de Bootstrap 5 hacía focus-trap, movía el foco al abrir, lo devolvía al trigger al cerrar y fijaba `overflow:hidden` en el body.

---

## DS-06 — 20 de los 48 toasts del JSP se perdieron

**Severidad:** ALTA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`ProfilePage.tsx`](../../../frontend/src/routes/profile/ProfilePage.tsx) · [`AdminUsersPage.tsx`](../../../frontend/src/routes/admin/AdminUsersPage.tsx) · [`AdminReportDetailPage.tsx`](../../../frontend/src/routes/admin/AdminReportDetailPage.tsx)

**Problema.** El JSP emite 48 `rts-flash` (verificado con `grep -rc rts-flash` sobre las 15 vistas). La SPA porta 23 (`grep -c "showToast("` sobre `routes/` + `components/` → 23, en 12 pantallas). Los 20 faltantes se concentran en las tres pantallas de acción más pesadas:

| Pantalla | Flashes del JSP | Estado en React |
|---|---|---|
| [`profile/index.jsp:54-81`](../../../webapp/src/main/webapp/WEB-INF/views/profile/index.jsp) | 10 (`photoUpdated`, `passwordUpdated`, `nameUpdated`, `surnameUpdated`, `pickupSpotAdded/Updated/Removed`, `pickupSpots.inUse`, `pickupSpotEditError`, `cbuUpdated`) | `ProfilePage.tsx` **no importa `useToast`**; sus 10 mutaciones (`:99, :120, :151, :166-167, :186, :225, :246, :263, :280`) solo cierran el modal. `i18n/locales/es/profile.json` no tiene ni una clave `flash`/`success`. |
| [`admin/users.jsp:52-77`](../../../webapp/src/main/webapp/WEB-INF/views/admin/users.jsp) | 6 (`passwordResetSent`, `invite.promoted/invited/already`, `deactivate.success`, `reactivate.success`) | `AdminUsersPage.tsx` no importa `useToast`, tiene **0** `onSuccess`; los 4 handlers (`:99, :109, :124, :132`) hacen `await mutateAsync(...)` + `closeModal()`. `adminUsers.json` solo conserva `invite.flashPromoted`/`flashInvited`. |
| [`admin/report-detail.jsp:65-80`](../../../webapp/src/main/webapp/WEB-INF/views/admin/report-detail.jsp) | 4 (`resolved`, `rejected`, `reviewStarted`, `questionSent`) | `AdminReportDetailPage.tsx` no importa `useToast`; `:185` resolve, `:198-203` askQuestion y `:286` startReview no notifican nada. |

Impacto: un admin desactiva una cuenta, el modal se cierra y no hay señal de que la operación se aplicó. "Resetear contraseña" manda un mail al usuario y no confirma nada — el admin no sabe si repetir la acción. En `ProfilePage`, el usuario cambia su CBU o su contraseña sin ninguna confirmación, cuando el JSP le mostraba un toast por cada una de las 10 operaciones.

Contraste: 12 pantallas sí lo hacen bien (p. ej. `ReportRespondPage.tsx:145`, `FavoritesPage.tsx:123`).

**Fix propuesto.** Portar los 20 flashes al canónico `useToast().show(msg, type)`, respetando el `data-type` original (`success`/`info`):
- **ProfilePage** — `showToast(t('flash.<accion>'), 'success')` en el `try` de cada `mutateAsync`; agregar el bloque `flash` a `profile.json` en los 3 locales.
- **AdminUsersPage** — `showToast` en los 4 handlers, con claves nuevas `passwordResetSent` / `deactivate.flashSuccess` / `reactivate.flashSuccess`.
- **AdminReportDetailPage** — `showToast` en el `onSuccess` de resolve / ask / startReview, con claves `flash.resolved|rejected|reviewStarted|questionSent`.

Son ~20 claves nuevas × 3 locales. Correr `python3 .claude/scripts/paw_checks.py i18n` antes de cerrar.

**Justificación:**
- **`03-frontend-design-system.md` §5.2.9** — documenta la traducción del dispatcher `rts-flash` a *"un `ToastProvider` + `useToast().show(msg, type)` con exactamente los mismos 4 tipos"*. Contrato de paridad, no opción.
- **`CLAUDE.md` §Reglas operativas** — toda key i18n nueva va en los cuatro bundles en el mismo edit, con `paw_checks.py i18n` antes de cerrar.

---

## DS-07 — RentManagePage escribe a mano la escala tipográfica

**Severidad:** MEDIA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`RentManagePage.tsx:231,236,246,399`](../../../frontend/src/routes/rents/RentManagePage.tsx)

**Problema.** `grep -rnE '<h[1-6][^>]*"text text-h' frontend/src/routes frontend/src/components` devuelve **5** hits: los 4 de este archivo más `FormSection.tsx:25`. `FormSection` **no es finding** (port 1:1 de [`tags/form-section.tag:22`](../../../webapp/src/main/webapp/WEB-INF/tags/form-section.tag), que efectivamente tiene `<h2 class="text text-h3 publish-section__title">` crudo). O sea: `RentManagePage` es el único desvío real de las 39 vistas.

Las 3 secciones (`:231` renter, `:236` provider, `:246` booking) emiten `<h2 className="text text-h4 mb-2">`, que es byte por byte lo que produce `<H4 text={...} className="mb-2"/>` ([`H4.tsx:16,20`](../../../frontend/src/components/H4.tsx)) salvo por el nombre del tag. **El original usaba el componente**: [`rent/manage.jsp:922,951,990`](../../../webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp) invocan `<paw:h4 text="${personSection}" cssClass="mb-2"/>`, y `h4.tag:12` emite `<h4 class="text text-h4 ...">`. Es degradación tag→markup crudo, no paridad. Además `grep -c '<h2' rent/manage.jsp` → **0**: el JSP no tiene ni un h2 crudo.

Dos consecuencias: (a) si cambia la escala en `H4.tsx`, estas 3 secciones no la reciben; (b) el nivel semántico baja de h4 a h2, dejando tres `<h2>` hermanos al mismo peso jerárquico que el H1 de la página.

El caso `:399` es distinto y se reclasifica: el original [`rent/manage.jsp:1064`](../../../webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp) es `<h3 id="rentReviewTitle" class="rent-review__title">` — un h3 crudo con clase BEM propia, sin tag canónico. La SPA agregó `text text-h3`, perdió `rent-review__title` y demotó h3→h2. Y el estilo **no es el mismo**: `.text-h3` es `1.5rem/700` ([`typography.css:64-69`](../../../frontend/src/styles/rts/typography.css)) contra `.rent-review__title` que es `clamp(1.1rem, 1.55vw, 1.3rem)/800; margin:0` ([`reviews.css:973-980`](../../../frontend/src/styles/rts/reviews.css)) — el título renderiza visiblemente más grande y con otro peso que en el legacy.

Contraejemplos de la propia SPA: [`ProductDetailPage.tsx:557`](../../../frontend/src/routes/products/ProductDetailPage.tsx) y [`ProductAvailabilityPage.tsx:190`](../../../frontend/src/routes/products/ProductAvailabilityPage.tsx) usan `<H4 text={...} className="mb-2"/>` para el mismo tipo de sub-encabezado.

**Fix propuesto.** Líneas 231/236/246 → `<H4 text={t('renter.section')} className="mb-2" />` (y análogas), importando `H4` desde `../../components/H4`. Línea 399 → restituir el markup del JSP: `<h3 id="rentReviewTitle" className="rent-review__title">` (**no** `<H3>`: el JSP nunca usó `paw:h3` y el estilo difiere). No debe quedar ninguna clase `text text-hN` escrita a mano en el archivo.

**Justificación:**
- **`03-frontend-design-system.md` §4.1** — mapeo `h4 → H4`; el call-site no debe duplicar el contrato de clases del componente.
- **`04-frontend-transfer-spec.md:63`** (estándar duro #8) — los componentes reusan las clases documentadas; los call-sites no las reescriben.

---

## DS-08 — RentManagePage emite dos `<h1>` y deja 3 bloques CSS huérfanos

**Severidad:** MEDIA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`RentManagePage.tsx:191-208`](../../../frontend/src/routes/rents/RentManagePage.tsx) (hero + banner) y `:395-399` (bloque de reseña)

**Problema.** Tres desvíos concentrados en la misma pantalla, la única de las 9 hero-pages que no es 1:1 con su JSP.

1. **Dos `<h1>`.** `:196` renderiza `<H1 text={t('finalized.title', ...)} className="mb-2"/>` dentro del banner `finalizedBanner` (condicional `:173`, sin rama `else`), y `:206` renderiza `<H1 text={t('title')}/>` a continuación. Cuando el banner está activo, la página emite dos títulos de nivel 1. El JSP tiene **exactamente uno** (`grep -c 'paw:h1|<h1' rent/manage.jsp` → 1, en la línea 294) y el banner era un **párrafo**: [`rent/manage.jsp:272-273`](../../../webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp) → `<p class="rent-finalized__title">` + `<p class="rent-finalized__body">`.
2. **El hero pierde sus 4 clases.** `:205-207` emite `<section className="section-secondary rent-manage">` + `<H1 className="mb-2">` + `<P className="mb-4">`, contra `rent/manage.jsp:282-296`: `<div class="rent-manage__hero mb-4">` + `<paw:h1 cssClass="rent-manage__title mb-2"/>` + `<paw:p color="slate-600" cssClass="rent-manage__subtitle"/>`. `.rent-manage__title` no es cosmético: define `font-size: clamp(1.85rem, 3.6vw, 2.6rem); font-weight: 800; letter-spacing: -0.025em; text-wrap: balance` ([`dashboard.css:1036-1044`](../../../frontend/src/styles/rts/dashboard.css)). Sin ella el título usa la escala base de `.text-h1`, más chico y sin balanceo. Las otras 8 hero-pages sí son 1:1 (Landing, RequestLocation, EditProduct, Publish, Replicate, Profile, RentReview, ProductDetail).
3. **Tres familias de CSS bundleadas sin consumidor.** `grep` sobre `frontend/src/**/*.tsx` da **cero** usos de `.rent-finalized*` ([`dashboard.css:725,749,768`](../../../frontend/src/styles/rts/dashboard.css)), `.rent-review*` ([`reviews.css:920,943,973`](../../../frontend/src/styles/rts/reviews.css), más overrides dark en `:1155,:1161` y responsive en `:1200,:1215`) y `rent-manage__title`/`__subtitle`. El banner se re-hizo con `reserve-card rounded-3 shadow-sm p-4 text-center` — una superficie que en el legacy pertenece **exclusivamente** a la ficha de producto ([`products/detail.jsp:279`](../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp)) — y el bloque de reseña con un `<div className="d-flex …">` genérico. También se perdieron el `role="region"` + `aria-label` del banner y el `id="rentReviewTitle"` destino del `aria-labelledby`.

**Fix propuesto.**
- **Hero:** envolver en `<div className="rent-manage__hero mb-4">` y usar `<H1 className="rent-manage__title mb-2"/>` + `<P color="slate-600" className="rent-manage__subtitle"/>`.
- **Banner:** reproducir `rent/manage.jsp:263-278` — `<section className="rent-finalized" role="region" aria-label={t('finalized.eyebrow')}>` con `rent-finalized__seal` (`bi-patch-check-fill`), `rent-finalized__eyebrow` + `__dot`, el título como `<p className="rent-finalized__title">` (**no** `<H1>`), `<p className="rent-finalized__body">` y `<Link className="rent-finalized__cta">` con `bi-arrow-right`.
- **Reseña:** restaurar `<section className={cx('rent-review','surface-card', review ? 'rent-review--filled' : 'rent-review--empty')} aria-labelledby="rentReviewTitle">` + `<span className="rent-review__eyebrow"><span className="rent-review__dot" aria-hidden="true"/></span>` + el `<h3 id="rentReviewTitle" className="rent-review__title">` de DS-07.
- **Gate de no-regresión:** agregar al smoke un chequeo de que `rent-finalized` / `rent-review` tengan al menos un consumidor `.tsx`.

**Justificación:**
- **`04-frontend-transfer-spec.md`** — paridad pantalla-por-pantalla; esta es la única de las 9 hero-pages que se aparta.
- **`03-frontend-design-system.md` §2.2 / §2.4** — la escala y el `.page-header` son tokens del sistema; reemplazarlos por utilidades Bootstrap ad-hoc rompe el sistema y deja el CSS muerto en el bundle.

---

## DS-09 — `ConfirmModal` no expone el color del CTA, y eso forzó 2 forks del shell

**Severidad:** MEDIA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`ConfirmModal.tsx:103`](../../../frontend/src/components/ConfirmModal.tsx) · [`ManageRoleModal.tsx`](../../../frontend/src/components/ManageRoleModal.tsx) (114 líneas) · [`DeactivateUserModal.tsx`](../../../frontend/src/components/DeactivateUserModal.tsx) (138 líneas)

**Problema.** `ConfirmModal.tsx:103` hardcodea `className="btn btn-custom btn-primary-custom btn-md-custom"` — no hay prop de variante, ni siquiera cuando `iconTone="danger"` (`:39`, `:71-74`). El propio `ManageRoleModal` lo admite en su header (`:1-5`): *"no una instancia literal de ConfirmModal: necesita el botón de confirmar con color condicional grant=cyan/revoke=danger, algo que ConfirmModal no expone"*. Resultado: 252 líneas de shell duplicado (que arrastran también las ausencias de DS-04 y DS-05) por una prop faltante. Que la delegación es viable lo prueban `ReactivateUserModal` y `ResetPasswordModal`, de 47 líneas.

Efecto visible: hoy conviven dos tratamientos para "confirmar acción destructiva" — [`ReportProductModal.tsx:100-110`](../../../frontend/src/components/ReportProductModal.tsx) monta `ConfirmModal` con `iconTone="danger"` y sale con CTA **cyan**, mientras `DeactivateUserModal` sale **rojo**. Hay 14 sitios con `iconTone="danger"`, todos condenados al cyan: el ícono promete peligro y el footer lo contradice.

El cyan de `ConfirmModal` **es fiel** ([`tags/confirm-modal.tag:58`](../../../webapp/src/main/webapp/WEB-INF/tags/confirm-modal.tag) también hardcodea `btn-primary-custom`), así que el hallazgo no es el color por defecto: es cómo el JSP conseguía la variante **sin duplicar el shell**. [`views/admin/users.jsp:673-674`](../../../webapp/src/main/webapp/WEB-INF/views/admin/users.jsp) hace `confirmBtn.classList.toggle('btn-danger-custom', isAdmin); confirmBtn.classList.toggle('btn-primary-custom', !isAdmin);` sobre el mismo modal. El JSP era más DRY que el port.

**Fix propuesto.** Agregar a `ConfirmModal` dos props: `confirmVariant?: 'primary' | 'danger'` (default `'primary'`, no mueve los 29 usos actuales) y `submitting?: boolean`. Reescribir `:103` como `cx('btn btn-custom btn-md-custom', confirmVariant === 'danger' ? 'btn-danger-custom' : 'btn-primary-custom')`. Después: `DeactivateUserModal` pasa a ser `ConfirmModal` con `confirmVariant="danger"` + el textarea inyectado como `body` (mismo patrón de `ReactivateUserModal.tsx:38-44`), y `ManageRoleModal` a `ConfirmModal` con `confirmVariant={isAdmin ? 'danger' : 'primary'}`. Se borran ~200 líneas. Por separado, documentar la regla *"acción destructiva ⇒ `confirmVariant='danger'`"* y aplicarla a los 14 sitios con `iconTone="danger"`.

**Justificación:**
- **`docs/domain-and-layering.md` §Single Source of Truth** — la misma familia visual con tres implementaciones.
- **`03-frontend-design-system.md` §4.8** — `confirm-modal` es un componente del catálogo cerrado con variantes de footer; el color del CTA es una variante, no un motivo para forkear.

---

## DS-10 — El error de submit de auth tiene tres presentaciones distintas

**Severidad:** MEDIA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`RegisterPage.tsx:243-249`](../../../frontend/src/routes/auth/RegisterPage.tsx) · [`ReactivateAccountPage.tsx:81-84`](../../../frontend/src/routes/auth/ReactivateAccountPage.tsx) · [`AuthAlert.tsx:19-38`](../../../frontend/src/components/AuthAlert.tsx)

**Problema.** Mismo estado ("el submit del formulario de auth falló"), tres superficies dentro de una vertical de 6 pantallas:

| Pantalla | Cómo se pinta |
|---|---|
| `LoginPage.tsx:221` y `:232` | `<AuthAlert variant=… iconClass=… title=… message=… />` — canónico |
| `RegisterPage.tsx:243-249` | El shell `.auth-alert` reimplementado a mano |
| `ReactivateAccountPage.tsx:81-84` | `<p role="alert" className="text-color-deep-crimson mb-3">` — sin caja, sin ícono, sin título |

`AuthAlert` tiene **solo 2 call-sites**, ambos en `LoginPage`. Verificado: `grep -rn "auth-alert" frontend/src/routes` devuelve exactamente las 4 líneas de `RegisterPage`.

La copia de `RegisterPage` **ya nació desincronizada**: reimplementa `AuthAlert.tsx:30-38` **omitiendo** el `<span className="auth-alert__title">` que el componente siempre emite (`:32`, con `title` como prop **requerida** en la interfaz, `:20`). Es decir, la causa raíz es la API: `RegisterPage` solo tiene un mensaje y esquivó el componente en lugar de flexibilizarlo.

Ninguno de los dos es paridad: `grep 'auth-alert|deep-crimson|role="alert"'` sobre `views/auth/register.jsp` y `views/auth/reactivate-account.jsp` devuelve **0 hits** — el legacy re-renderizaba el form con `<form:errors>` por campo. Son superficies nuevas de React, escritas **después** de que `AuthAlert` ya existía (su header, `:1-6`, dice que fue creado para reemplazar los 4 bloques inline de `login.jsp:68,80,95,106`).

**Fix propuesto.** Hacer `title` opcional en `AuthAlertProps` (`:19`) y renderizar el `<span className="auth-alert__title">` condicionalmente (`:33`). Después:
- `RegisterPage.tsx:242-250` → `{submitError && <AuthAlert variant="danger" iconClass="bi-exclamation-triangle-fill" message={submitError} className="mb-3" />}`
- `ReactivateAccountPage.tsx:81-84` → `<AuthAlert variant="danger" iconClass="bi-exclamation-triangle-fill" message={t('error')} className="mb-3" />`

Verificación: `grep -rn 'auth-alert' frontend/src/routes` debe quedar en **0**, y `AuthAlert` pasa a 4 call-sites.

**Justificación:**
- **`03-frontend-design-system.md` §4** — catálogo **cerrado**: si existe el componente, la vista no reimplementa su markup.
- **`docs/domain-and-layering.md` §Single Source of Truth** — dos copias del mismo shell derivan en silencio.

---

## DS-11 — El estado "cargando" tiene tres tratamientos según la vertical

**Severidad:** MEDIA · **Estado:** ejecutado (2026-07-26)

**Localización:** 15 bloques de carga en vistas de detalle · 10 listados paginados

**Problema.** Tres respuestas para el mismo estado:

1. **Detalle (15 vistas):** el bloque `<section className="section-secondary"><div className="container"><p>{t('loading')}</p></div></section>` repetido casi verbatim — `ProductDetailPage.tsx:295`, `ProductAvailabilityPage.tsx:111` (esta usa `section-secondary--compact`, las otras 11 no), `ProductStatisticsPage.tsx:71`, `EditProductPage.tsx:116`, `ProductPausesPage.tsx:93`, `ReplicateProductPage.tsx:151`, `AdminReportsByProductPage.tsx:108`, `AdminReportDetailPage.tsx:162`, `RentReviewPage.tsx:217`, `RentManagePage.tsx:149`, `PublishPage.tsx:452`, `ProfilePage.tsx:310`, `ReportRespondPage.tsx:125`, `PickupSpotOnboardingPage.tsx:150`, `MyProductReportsPage.tsx:273`. `grep -c "t('loading')"` sobre `routes/` → **15**.
2. **Listados (9 de 10):** nada. `CatalogPage.tsx:545`, `FavoritesPage.tsx:130`, `HistoryPage.tsx:153`, `MyListingsPage.tsx:152`, `MyReportsPage.tsx:98`, `AdminUsersPage.tsx:216`, `AdminProductsPage.tsx:305`, `AdminActionsPage.tsx:368`, `AdminReportsPage.tsx:386` van directo a `{isEmpty ? <EmptyState/> : <tabla|grid>}`. Mientras carga, `isEmpty` es `false` y se pinta la `<table>` con `<thead>` y cero filas.
3. **El décimo listado sí lo hace:** `MyProductReportsPage.tsx:273-274` — y su hermano de la **misma vertical**, `MyReportsPage.tsx:98`, no.

Confirmado por i18n: `grep -c loading` sobre los 10 namespaces de listado (`adminUsers`, `adminProducts`, `adminReports`, `adminActions`, `adminLocations`, `favorites`, `history`, `myListings`, `myReports`, `catalog`) → **0 en los 10**, contra `myProductReports.json:6` que sí la tiene.

Verificado que **no hay flash de EmptyState**: los 10 listados computan `isEmpty` con la guarda `!isLoading`. El impacto es de percepción y a11y, no un bug funcional. `aria-busy` aparece en **2 de los 15** bloques (`ReplicateProductPage.tsx:151`, `PickupSpotOnboardingPage.tsx:150`), así que para lector de pantalla no hay señal.

No hay precedente JSP (el legacy renderizaba server-side; no existe tag `loading` en los 54 `.tag`). Es superficie 100 % nueva de la SPA, sin componente compartido, portada pantalla por pantalla.

**Fix propuesto.** Extraer `components/PageLoading.tsx` con el bloque de (1), agregando `role="status"` + `aria-busy="true"`, y usarlo en las 15. Para los listados, adoptar la rama que ya existe en `MyProductReportsPage.tsx:273`: `{isLoading ? <PageLoading/> : isEmpty ? <EmptyState/> : …}` + la clave `loading` en los 10 namespaces × 3 locales. Alternativa mínima si no se quiere tocar 22 archivos: unificar solo (1) + `aria-busy`, y documentar explícitamente que los listados no muestran placeholder por decisión.

**Justificación:**
- **`04-frontend-transfer-spec.md`** §12 estándares React — un estado transversal se resuelve con un componente compartido, no copiado por pantalla.
- **Consistencia interna** — dos pantallas contiguas de la misma vertical (`my-listings`) resuelven el mismo estado de formas distintas.

---

## DS-12 — Tres pantallas degradan el fallo de carga a un `<p>` pelado sin pasar por `ErrorPage`

**Severidad:** MEDIA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`ProfilePage.tsx:316-324`](../../../frontend/src/routes/profile/ProfilePage.tsx) · [`PublishPage.tsx:458-466`](../../../frontend/src/routes/publish/PublishPage.tsx) · [`PickupSpotOnboardingPage.tsx:158-166`](../../../frontend/src/routes/onboarding/PickupSpotOnboardingPage.tsx)

**Problema.** Cinco pantallas contienen el bloque `<p role="alert">{t('loadError')}</p>`. En dos de ellas es un fallback documentado **en cascada**, después de intentar `errorPageProps(error)` → `<ErrorPage/>`: `ProductAvailabilityPage.tsx:117-128` y `EditProductPage.tsx:123-135`. El defecto está en las otras tres, que **omiten el tier de `ErrorPage`** y degradan directo: ninguna de las tres referencia `ErrorPage` ni `errorPageProps` (`grep` sobre los 3 archivos → 0 hits).

Resultado: un 403/404/500 en `GET /users/self` deja al usuario de `/profile` o `/publish` con una oración sin estilo, sin código de error, sin CTA de vuelta y sin la página de error diseñada — mientras las otras 15 vistas que renderizan `<ErrorPage>` (`grep -rl '<ErrorPage ' routes/` → 15 archivos) muestran la superficie correcta. `/profile` y `/publish` están entre las pantallas autenticadas más visitadas.

No hay precedente legacy para el `<p>` pelado: `GlobalExceptionHandler` enrutaba **todo** fallo a `error/404.jsp` / `403.jsp` / `500.jsp` (`docs/architecture.md`, tabla de mapeos), o sea el equivalente legacy de `<ErrorPage>` era universal.

**Fix propuesto.** Adoptar la cascada de `EditProductPage`, **no** reemplazar la rama entera:
```tsx
const props = errorPageProps(error);
if (props) return <ErrorPage {...props} />;
// … y recién después el <p role="alert">{t('loadError')}</p> como último recurso
```
Así la clave `loadError` de `profile.json` / `publish.json` / `onboarding.json` sigue siendo legítima y no hay que borrarla de los 3 locales.

**Justificación:**
- **Consistencia con las 15 vistas** que ya establecieron el patrón (`ProductDetailPage.tsx:301-303`, `RentManagePage.tsx:155-157`).
- **`docs/architecture.md` §`@ControllerAdvice` pair** — el mapeo excepción → pantalla de error era universal en el legacy; la SPA debe reproducirlo, no fragmentarlo.

---

## DS-13 — Dos CTAs degradan `<paw:button>` a `<Link>` + clases escritas a mano

**Severidad:** MEDIA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`AdminReportsPage.tsx:459-462`](../../../frontend/src/routes/admin/AdminReportsPage.tsx) · [`MyProductReportsPage.tsx:194-199`](../../../frontend/src/routes/my-listings/MyProductReportsPage.tsx)

**Problema.** Dos degradaciones netas verificadas contra el JSP:

1. **`AdminReportsPage.tsx:459`** — `<Link className="btn btn-custom btn-outline-custom btn-sm-custom"><i className="bi bi-eye-fill btn-custom__icon" …/>{t('action.view')}</Link>`. Reimplementa a mano el mapa `VARIANT_CLASS`/`SIZE_CLASS` (`Button.tsx:20-34`) y la composición del ícono (`Button.tsx:82-84`). En el **mismo archivo**, `:249-250` sí usa `<Button … variant="primary" size="sm" iconClass="bi-funnel-fill"/>`. El JSP usaba el tag con `iconClass` incluido: [`admin/reports.jsp:403`](../../../webapp/src/main/webapp/WEB-INF/views/admin/reports.jsp) → `<paw:button text="${actionView}" variant="outline" size="sm" href="${detailUrl}" iconClass="bi-eye-fill"/>`; `grep -c 'btn btn-custom' admin/reports.jsp` → **0** (el original no tenía ni un botón crudo).
2. **`MyProductReportsPage.tsx:194`** — `<Link className="btn btn-custom btn-primary-custom btn-sm-custom">`. Es el único botón del archivo y no hay ningún `<Button>` importado. Su pantalla hermana hace lo correcto: [`MyReportsPage.tsx:124-129`](../../../frontend/src/routes/my-listings/MyReportsPage.tsx) → `<Button text={…} variant="primary" size="sm" to={\`/my-listings/reports/${report.id}\`} />`. Misma acción, mismo destino, misma variante, dos implementaciones. Ambos JSPs origen usaban el tag ([`product-reports.jsp:200`](../../../webapp/src/main/webapp/WEB-INF/views/my-listings/product-reports.jsp) y [`reports.jsp:72`](../../../webapp/src/main/webapp/WEB-INF/views/my-listings/reports.jsp)); solo uno de los dos ports lo respetó.

**Fix propuesto.** DOM byte-idéntico en ambos casos:
- `AdminReportsPage.tsx:459-462` → `<Button to={\`/admin/reports/${report.id}\`} text={t('action.view')} variant="outline" size="sm" iconClass="bi-eye-fill" />`
- `MyProductReportsPage.tsx:194-199` → copia literal de `MyReportsPage.tsx:124-129` cambiando la clave i18n

**Justificación:**
- **`03-frontend-design-system.md` §4.2** — mapeo `button/text-input/dropdown → Button/TextInput/Select`; catálogo cerrado.
- **`_ANEXO-reconciliacion-port.md` D-b** — `Button` recibe `to` y renderiza `<Link>` precisamente para este caso; la prop existe y no se usa.

---

## DS-14 — 3 links internos del formulario de publicación usan `<a href>` y tiran el form a medio llenar

**Severidad:** MEDIA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`ProductBasicFields.tsx:142`](../../../frontend/src/components/ProductBasicFields.tsx) · [`PickupSpotsFields.tsx:120`](../../../frontend/src/components/PickupSpotsFields.tsx) · [`PaymentMethodsFields.tsx:111`](../../../frontend/src/components/PaymentMethodsFields.tsx)

**Problema.** Los tres renderizan `<a href={... ?? '#'}>` y los callers les pasan rutas **internas** del SPA, no URLs externas: `PublishPage.tsx:534` (`locationRequestHref="/locations/request"`), `:584`, `:612` (`profileHref="/profile"`), e idénticamente `EditProductPage.tsx:412,436,450` y `ReplicateProductPage.tsx:468,524,547` — 9 call-sites.

Un `<a href="/profile">` dentro del SPA dispara recarga completa del navegador: se pierde todo el estado de React, incluido el formulario de publicar/editar producto a medio llenar (título, descripción, imágenes ya seleccionadas, precios especiales cargados). Es la pérdida de trabajo del usuario más concreta de este dictamen. Además, el fallback `?? '#'` convierte un caller olvidadizo en un link a la misma página en lugar de un error visible.

En el JSP eran anchors server-side legítimos, pero **eso no se traslada**: el delta D-b es una decisión explícita del port, y los componentes que sí la aplicaron la documentan en su header — `BackLink.tsx:1-5,33-39` (`to` interno / `href` externo), `Button.tsx:1-3,86-93`, `Navbar.tsx:5`, `Footer.tsx:5`, `AdminTabs.tsx:3`. En las mismas tres pantallas conviven `Button`/`BackLink` que navegan con `<Link to>` y estos tres anchors que no.

**Fix propuesto.** Cambiar las props a `locationRequestTo?: string` / `profileTo?: string` y renderizar `<Link to={…}>` (import de `react-router-dom`, mismo patrón que `BackLink.tsx:33-39`), manteniendo `className` intacto para no tocar el CSS. Actualizar los 9 call-sites. Para migración incremental, aceptar ambas props (`to` gana sobre `href`) como ya hacen `Button` y `BackLink`. Ajustar `PaymentMethodsFields.test.tsx` / `PickupSpotsFields.test.tsx` si asertan sobre el anchor.

**Justificación:**
- **`_ANEXO-reconciliacion-port.md:23` (D-b)** — literal: *"Props `href`/URL … pasan a `<Link to>` de React Router para navegación interna (o el componente recibe `to` y renderiza `<Link>`). URLs de assets/imágenes siguen siendo strings"*.
- **`04-frontend-transfer-spec.md`** — estándares React duros: la navegación interna del SPA no recarga el documento.

---

## DS-15 — Dos pantallas inventan un "éxito inline" donde el JSP usaba toast

**Severidad:** MEDIA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`InviteAdminForm.tsx:96-100`](../../../frontend/src/components/InviteAdminForm.tsx) · [`VerifyEmailSentPage.tsx:47-51`](../../../frontend/src/routes/auth/VerifyEmailSentPage.tsx)

**Problema.** Dos desviaciones de la convención canónica del toast (23 llamadas a `showToast(` en 12 pantallas):

1. `InviteAdminForm.tsx:96-100` → `<p role="status">{outcome.mode === 'promoted' ? t('invite.flashPromoted', …) : t('invite.flashInvited', …)}</p>`. Sin ninguna clase del design system: texto plano, sin color ni ícono de éxito. La clave se llama literalmente `flashPromoted` — el port sabía que era un flash y lo bajó a `<p>`.
2. `VerifyEmailSentPage.tsx:47-51` → `<div role="status" className="text-center mb-3">` + `<P>`.

Ambos orígenes eran toast: [`admin/users.jsp:57-72`](../../../webapp/src/main/webapp/WEB-INF/views/admin/users.jsp) emite tres `rts-flash` (`promoted` success, `invited` success, `already` info) y [`auth/verify-email-sent.jsp:39-41`](../../../webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp) emite `<span class="d-none rts-flash" data-type="success">`. Ninguno renderizaba texto inline: el formato lo inventó el port.

El usuario termina aprendiendo un lenguaje visual por pantalla: en catálogo/favoritos/rents el éxito es un toast flotante; en "invitar admin" un párrafo sin estilo bajo el form; en "reenviar verificación" un texto centrado. (Nota: el `FeedbackModal` de `RequestLocationPage.tsx:15` **no** cuenta como variante en disputa — está documentado en el header del archivo como decisión deliberada.)

Severidad MEDIA y no ALTA: acá el usuario **sí** recibe feedback, solo que en otro formato — a diferencia de DS-06, donde no recibe ninguno.

**Fix propuesto.**
- `InviteAdminForm.tsx` — consumir `useToast()` (ya está bajo el provider) y disparar `showToast(t('invite.flashPromoted'|'flashInvited', { email }), 'success')` en el `onSuccess`, borrando el `<p role="status">` (`:95-101`). Agregar además la variante `already` con tipo `'info'`, que hoy no existe (paridad con `users.jsp:67`).
- `VerifyEmailSentPage.tsx:47-51` — reemplazar el bloque `isSuccess &&` por `showToast(t('sent.resendSent'), 'success')` en el `onSuccess`.

Si se decide conservar feedback inline en alguna, documentarlo en el header del archivo como hace `RequestLocationPage.tsx:15`, y usar **una** sola forma.

**Justificación:**
- **`03-frontend-design-system.md` §5.2.9** — los toasts son contrato de paridad con los 4 tipos del dispatcher `rts-flash`, no una de varias opciones.

---

## DS-16 — `AdminTabs` clona `NotificationDot` con un helper local marcado como provisorio

**Severidad:** MEDIA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`AdminTabs.tsx:64-71`](../../../frontend/src/components/AdminTabs.tsx) (usado en `:91` y `:99`) · [`NotificationDot.tsx:21-30`](../../../frontend/src/components/NotificationDot.tsx)

**Problema.** `AdminTabs` define `function TabNotificationDot(...)` que emite `<span className="notification-dot notification-dot--tab" role="status" aria-label={ariaLabel} />`. Su propio header (`:14-19`) dice textualmente: *"`NotificationDot` … todavía no existe en `frontend/src/components/` — … Cuando `NotificationDot.tsx` exista, se puede reemplazar este helper local por el import sin cambiar el DOM resultante"*. **Pero `NotificationDot.tsx` existe** y su rama `variant === 'tab'` (`:21-30`) produce exactamente ese DOM. Es un TODO auto-documentado cuya precondición ya se cumplió.

Consecuencia medida: `grep -rn 'variant="tab"' frontend/src --include=*.tsx` → **3 hits**: `AdminTabs.tsx:18` y `:64` (ambos comentarios) y `NotificationDot.test.tsx:39` (test que sí ejercita la rama). O sea, la variante `tab` tiene cobertura de test pero **cero call-sites de producción**, porque su único consumidor legítimo la reimplementó inline.

Dos fuentes de verdad para el mismo punto rojo: `Navbar` lo consume vía `<NotificationDot>` en 6 sitios (`:280, :305, :314, :323, :332, :358`) y `AdminTabs` por el clon. Drift garantizado en cuanto alguien toque el markup, el `role` o el aria.

El JSP **sí** usaba el canónico: [`tags/admin-tabs.tag:47,62`](../../../webapp/src/main/webapp/WEB-INF/tags/admin-tabs.tag) → `<t:notification-dot show="${navbarCounters.adminReportsPending}" ariaLabel="…" variant="tab" />`, el mismo tag que consume `navbar.tag`.

**Fix propuesto.** Borrar `TabNotificationDot` (`:64-71`), agregar `import { NotificationDot } from './NotificationDot';` y en `:91`/`:99` usar `<NotificationDot show={pendingReports} ariaLabel={reportsDotAriaLabel} variant="tab" />`. DOM idéntico (mismas clases, mismo `role="status"`), así que los tests de `AdminTabs` no cambian. Borrar también el párrafo `:14-19`, ya obsoleto.

**Justificación:**
- **`03-frontend-design-system.md` §4** — catálogo cerrado: si el componente existe, se compone, no se clona.
- **`docs/domain-and-layering.md` §Single Source of Truth**.

---

## DS-17 — Dos modales perdieron el `aria-labelledby` que el JSP sí tenía

**Severidad:** MEDIA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`ProfilePhotoModal.tsx:104,108`](../../../frontend/src/components/ProfilePhotoModal.tsx) · [`ProfilePasswordModal.tsx:86,90`](../../../frontend/src/components/ProfilePasswordModal.tsx)

**Problema.** Ambos declaran `role="dialog" aria-modal="true"` **sin** `aria-labelledby`, y su `<h5 className="modal-title">` no lleva `id`. Conteo verificado sobre los 16: presente en 12 (11 vía `useId()` + 1 literal), ausente en `PickupSpotEditModal`, `ProfilePasswordModal` y `ProfilePhotoModal`; los 2 restantes (`ReactivateUserModal`, `ResetPasswordModal`) lo heredan de `ConfirmModal`.

De los 3 sin atributo, **2 son regresión y 1 es paridad**:
- [`profile/index.jsp:532,537`](../../../webapp/src/main/webapp/WEB-INF/views/profile/index.jsp) → `aria-labelledby="profilePhotoModalLabel"` + `<h5 id="profilePhotoModalLabel">`. **Lo tenía.**
- `profile/index.jsp:585,590` → `aria-labelledby="profilePasswordModalLabel"` + su `<h5 id=…>`. **Lo tenía.**
- `profile/index.jsp:392` (`pickupSpotEditModal`) → **no** lo declara. `PickupSpotEditModal` es port fiel y **no es finding**.

Sin nombre accesible, el lector de pantalla anuncia "diálogo" sin decir cuál: el usuario no sabe si está en el de foto de perfil o en el de cambio de contraseña.

**Fix propuesto.** En ambos: `const labelId = useId();`, agregar `aria-labelledby={labelId}` al div raíz e `id={labelId}` al `<h5 className="modal-title">` — mismo patrón que los otros 11. Con el `Modal` compartido de DS-03 sale gratis: el shell genera el `useId()` y lo cablea al slot `title`, y ningún modal futuro puede olvidarlo.

**Justificación:**
- **Regresión de paridad** — el atributo estaba en la entrega anterior y se perdió al portar.
- **`docs/correcciones-cohorte.md` §2.1** — la cátedra ya nos marcó el tratamiento de atributos de accesibilidad (*"los `aria-label` están hardcodeados en inglés"*); reincidencia = penalización doble.

---

## DS-18 — `ReservationModal` es el único con `id` de DOM fijo en vez de `useId()`

**Severidad:** BAJA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`ReservationModal.tsx:136,141`](../../../frontend/src/components/ReservationModal.tsx)

**Problema.** `aria-labelledby="reservationModalLabel"` y `<h5 className="modal-title" id="reservationModalLabel">` son literales. Es el único: los otros 11 modales con nombre accesible lo derivan de `useId()` (`ConfirmModal.tsx:41`, `FeedbackModal.tsx:37`, `DeactivateUserModal.tsx:50`, `ManageRoleModal.tsx:41`, `ForgotPasswordModal.tsx:72`, `PriceConflictModal.tsx:74`, `ShareLinkModal.tsx:62`, `ReportProductModal.tsx:67`, `IdentityConflictModal.tsx:48`, `AdminReportsListModal.tsx:74`).

El repo tiene la regla escrita a raíz de este mismo bug: [`Lightbox.tsx:8-11`](../../../frontend/src/components/Lightbox.tsx) — *"State lives per mounted instance (`useId` for the root id) — no globals, no `document.getElementById`: the JSP's fixed `carousel-lightbox`/`carousel-lightbox-img` ids broke as soon as more than one carousel/lightbox existed on the same page (D-h, A-10 — **do not regress to fixed ids**)"*.

Es fiel al original ([`tags/modal.tag:41`](../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag) usa el id fijo porque el tag se montaba una vez por página) y hoy también se monta una sola vez (`ProductDetailPage.tsx:727` es el único render). Por eso es **BAJA**: no hay colisión hoy, es deuda latente — el mismo perfil de riesgo con que A-10 quedó clasificado.

**Fix propuesto.** `import { useId } from 'react'` (hoy solo importa `useState`, `:12`), `const labelId = useId();`, y reemplazar el literal en `:136` y `:141`. Con el `Modal` compartido desaparece solo. Red de seguridad: agregar a `ReservationModal.test.tsx` el chequeo anti-colisión que `ImageCarousel` ya tiene (montar dos instancias y verificar que los ids difieren).

**Justificación:**
- **`_ANEXO-reconciliacion-port.md:29` (D-h)** y **[`plan_hallazgos-app-desde-design-sync.md:35`](../../design-sync/plan_hallazgos-app-desde-design-sync.md) (A-10)** — el equipo adjudicó este patrón y se comprometió a no reintroducirlo.

---

## DS-19 — El error de guardado de `EditProductPage` es el único `.publish-feedback` sin `role="alert"`

**Severidad:** BAJA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`EditProductPage.tsx:353`](../../../frontend/src/routes/products/EditProductPage.tsx)

**Problema.** Los 5 formularios largos muestran el error de submit con el mismo bloque `.publish-feedback` ([`publish.css:592`](../../../frontend/src/styles/rts/publish.css)); 4 lo marcan como alert y 1 no:

| Archivo:línea | `role="alert"` |
|---|---|
| `PublishPage.tsx:500` | sí |
| `ReplicateProductPage.tsx:407` | sí |
| `RequestLocationPage.tsx:113` | sí |
| `RentReviewPage.tsx:266` | sí |
| **`EditProductPage.tsx:353`** | **no** |

El formulario de editar producto es largo y el error aparece arriba de todo: sin `role="alert"` no hay región viva, así que quien envía desde el botón del final no recibe ningún anuncio de que el guardado falló — solo percibe que la página no navegó.

En el MVC el atributo no era relevante (el POST fallido recargaba la página entera). En la SPA el error aparece sin recarga, y la propia SPA ya estableció la convención en los otros 4.

**Fix propuesto.** Agregar `role="alert"` en `EditProductPage.tsx:353`. Verificable: `grep -rn 'publish-feedback' frontend/src/routes` → los 5 resultados deben incluir `role="alert"`.

**Justificación:**
- **Consistencia interna** — 4 de 5 call-sites equivalentes ya lo tienen; es un olvido puntual, no un criterio distinto.

---

## DS-20 — `ReportRespondPage` hereda `admin-header` sin ser una pantalla de admin

**Severidad:** BAJA · **Estado:** ejecutado (2026-07-26)

**Localización:** [`ReportRespondPage.tsx:179`](../../../frontend/src/routes/my-listings/ReportRespondPage.tsx)

**Problema.** `<PageHeader … className="admin-header" />` en una pantalla del vertical `my-listings`. Su hermana `MyProductReportsPage.tsx:262` no lo pasa, ni `MyListingsPage.tsx:115` ni `MyReportsPage.tsx:96`. CSS: `.page-header { margin-bottom: 2rem }` ([`typography.css:154`](../../../frontend/src/styles/rts/typography.css)) vs `.admin-header { margin-bottom: 1.5rem }` ([`admin.css:8`](../../../frontend/src/styles/rts/admin.css)) — 8 px de desalineamiento visible entre pantallas contiguas del mismo flujo, e induce a error a quien lee el código.

Verificadas las 19 invocaciones JSP contra las 19 React: `admin-header` aparece solo en los 8 JSP de `views/admin/*` (`actions:56`, `locations:65`, `products:81`, `report-detail:94`, `reports-by-product:55`, `reports-repeated:42`, `reports:65`, `users:88`), y esos 8 lo replican correctamente. [`my-listings/report-respond.jsp:37-40`](../../../webapp/src/main/webapp/WEB-INF/views/my-listings/report-respond.jsp) invoca `<paw:page-header title="${mlrTitle}" backHref="${backUrl}" backText="${mlrBack}"/>` **sin `cssClass`**. Es el único de los 19 pares donde React agrega una prop que el original no tenía.

**Fix propuesto.** Quitar `className="admin-header"` de `ReportRespondPage.tsx:179`.

**Justificación:**
- **`03-frontend-design-system.md` §4.7** — `.page-header` y su modificador `admin-header` pertenecen a verticales distintos; el modificador no se hereda por conveniencia.

---

# PLAN DE ATAQUE

Ordenado para maximizar estandarización con el mínimo riesgo de regresión visual. Los tramos son secuenciales; dentro de cada tramo los ítems son independientes entre sí.

### Tramo 0 — Ganancias inmediatas, riesgo visual nulo (~1 sesión corta)

Cambios de 1 a 3 líneas que producen DOM idéntico o estrictamente mejor, sin tocar layout. Conviene hacerlos primero porque bajan el ruido y no requieren verificación visual.

| Orden | ID | Por qué acá |
|---|---|---|
| 1 | **DS-13** | `<Button>` produce el mismo DOM byte a byte; cero riesgo |
| 2 | **DS-16** | DOM idéntico; los tests de `AdminTabs` no cambian |
| 3 | **DS-17** | 3 líneas × 2 archivos; solo agrega atributos ARIA |
| 4 | **DS-18** | 3 líneas; `useId` no cambia render |
| 5 | **DS-19** | 1 atributo |
| 6 | **DS-20** | 1 prop de menos; único cambio con delta visual (8 px), trivial de verificar |

### Tramo 1 — DS-01: la pantalla de error (~1 sesión)

Se hace sola y temprano porque es el hallazgo de mayor superficie (37 call-sites, 16 archivos), es un solo archivo de ~15 líneas y su verificación es trivial (abrir una ruta inexistente). Los tests existentes anclan por `data-testid`, así que no se rompen. Incluye reemplazar los emojis por los `bi-*` de los 5 JSP restantes y endurecer `ErrorPage.test.tsx` para que la degradación no pueda repetirse.

### Tramo 2 — El shell de modal (~1-2 sesiones)

Orden **obligatorio**, porque cada paso depende del anterior:

1. **DS-09** primero, y por separado: agregar `confirmVariant` + `submitting` a `ConfirmModal` y reescribir `DeactivateUserModal` / `ManageRoleModal` como wrappers. Borra ~200 líneas y **reduce de 14 a 12** los shells a migrar. Es independiente del `Modal` genérico, así que se puede empezar hoy.
2. **DS-03**: extraer `Modal.tsx` con las dos variantes (`feedback` / `header`) + 1 test del contrato, y migrar los 12 restantes. Cada migración borra 6-12 líneas de shell y deja el contenido intacto.
3. **DS-04** y **DS-05** encima del shell único: Escape + backdrop + `dismissible`, y luego scroll-lock + focus-in/out + trap. Escritos **una** vez, cubren 16 pantallas. Hacerlos hoy ×14 sería inviable — esa es la razón de que DS-03 vaya antes.

Riesgo de regresión: medio pero acotado, porque `ReactivateUserModal` / `ResetPasswordModal` ya demuestran que la composición funciona. Verificar visualmente los dos formatos de footer y los 4 modales `dismissible={false}`.

### Tramo 3 — Estados asincrónicos (~1-2 sesiones)

Es donde la SPA es más inconsistente consigo misma, y todo el trabajo es aditivo (agrega ramas, no reemplaza markup existente), así que el riesgo visual es bajo:

1. **DS-02** — el más importante del tramo: hoy la app miente. El patrón está verificado en `AdminReportsRepeatedPage` y es copy-paste × 11 + 1.
2. **DS-12** — 3 pantallas, adoptando la cascada de `EditProductPage`.
3. **DS-06** — 20 toasts + ~20 claves × 3 locales. **Correr `python3 .claude/scripts/paw_checks.py i18n` antes de cerrar** (una key faltante rompe la vista en runtime).
4. **DS-15** — 2 componentes, cierra el lenguaje de "éxito" en una sola forma.
5. **DS-11** — el más ancho (22 archivos) y el de menor impacto funcional; dejarlo último. Aceptable hacer solo la mitad (extraer `PageLoading` + `aria-busy` en las 15 de detalle) y documentar que los listados no muestran placeholder.

### Tramo 4 — RentManagePage y AuthAlert (~1 sesión, requiere ojo visual)

Se dejan para el final porque son los únicos que **cambian pixeles**:

1. **DS-10** — `title` opcional en `AuthAlert` + 2 reemplazos. Bajo riesgo, pero toca la vertical auth.
2. **DS-07** — 4 líneas, pero `:399` cambia tamaño y peso del título de reseña (`.text-h3` → `.rent-review__title`): verificar en ambos temas.
3. **DS-08** — reconstruir hero, banner y bloque de reseña. Es el único que reactiva CSS ya bundleado y el que más se ve. Verificar en light y dark (`reviews.css:1155-1161` ya tiene overrides dark) y agregar el gate de smoke contra CSS huérfano.

### Criterio de corte si hay que priorizar

Con presupuesto para **un solo tramo**: hacer el **Tramo 1 (DS-01)**. Es un archivo, arregla 37 puntos de render y es la única superficie de la SPA que hoy se ve completamente fuera del design system.
Con presupuesto para **dos**: sumar el **Tramo 0**, que cierra 6 hallazgos con riesgo cero.
El **Tramo 2** es el de mayor valor estructural pero el que más tiempo consume; conviene planificarlo como PR propio, no mezclado con los demás.

---

## Apéndice A — Alcance no cubierto y deuda aceptada

### No verificado en esta auditoría

| Qué | Por qué |
|---|---|
| **Render visual real** (localhost / navegador) | La auditoría es estática, sobre código. Todo hallazgo con delta visual (DS-01, DS-07, DS-08, DS-10, DS-20) está marcado como "requiere verificación visual" y **no debe cerrarse** sin abrir la página. Aplica la regla de `CLAUDE.md` §Verificación antes de declarar "Done". |
| **Tema oscuro** | Ninguna afirmación de este dictamen se apoya en el comportamiento dark. `reviews.css:1155-1161` y `dashboard.css:1359` tienen overrides dark que hay que revisar al ejecutar DS-08. |
| **Los 86 `.btn` crudos** | Solo se adjudicaron los 3 con `<paw:button>` demostrable en el JSP origen (DS-13). Los ~13 restantes (`ProductDetailPage` ×4, `ProfilePage` ×5, `AdminReportsRepeatedPage` ×3, `ProductAvailabilityPage` ×1) llevan clases BEM adicionales (`product-detail__action--share`, `admin-leaderboard__view-btn`, `profile-password-btn`) que `Button` no expone hoy: migrarlos exige primero decidir si `Button` acepta `className` compositivo. **Fuera de scope, no descartado.** |
| **Los 178 `<p>` crudos, 36 `<h2>`, 8 `<h3>`** | Revisados por muestreo contra su JSP origen: son paridad deliberada. No se auditó uno por uno. |
| **Cobertura de tests de los 16 modales** | Se constató que solo 6 tienen `.test.tsx`; no se evaluó la calidad de esos 6 ni se propuso plan de cobertura (queda implícito en DS-03: un shell único hace barato un test de contrato). |

### Deuda aceptable (identificada, no propuesta para fix)

- **`FormSection.tsx:25`, `ImageUpload.tsx:68`, `StatCard.tsx:40`** escriben `text text-hN` a mano — pero son **port fiel** de `form-section.tag:22`, `image-upload.tag:47,94` y `stat-card.tag`, que tienen esa clase cruda en el `.tag` original. No son findings.
- **`PickupSpotEditModal` sin `aria-labelledby`** — `profile/index.jsp:392` tampoco lo declara. Paridad correcta; se arregla gratis si se ejecuta DS-03, pero no lo justifica por sí solo.
- **El cyan del CTA de `ConfirmModal`** — `confirm-modal.tag:58` también lo hardcodea. Lo que se corrige en DS-09 es la falta de variante, no el default.
- **`FeedbackModal` de `RequestLocationPage`** — no usa toast, pero la decisión está documentada en el header del archivo. No es finding (y es el modelo a seguir si se decide conservar algún feedback inline en DS-15).

### Nada de este dictamen re-litiga adjudicaciones

Se verificó contra [`ADJUDICACIONES.md`](../ADJUDICACIONES.md): ningún hallazgo toca CSRF, locale default, `admin.bootstrap.email`, ni ninguno de los IDs descartados (A-SEC1, M-R1, M-04, los 13 de ESTADO.md). DS-18 **cita** A-10 / D-h como respaldo, no como re-apertura: A-10 se adjudicó para `image-carousel.tag`, y este es un caso nuevo en `ReservationModal`.

---

## Apéndice B — Verificación de conteos

Todos los números del dictamen fueron re-verificados con `grep` contra el commit `d6738b13`. Los que corrigen la afirmación original de algún auditor están marcados.

```text
<ErrorPage  (sin tests)                             → 37 call-sites en 16 archivos
components/*Modal.tsx                               → 16 archivos; 14 con shell duplicado
grep -l Escape components/*Modal.tsx                → 1 (IdentityConflictModal, y es un comentario)
<h[1-6] className="text text-…"  (routes+components)→ 5 hits  [corregido: no 6]
                                                      4 en RentManagePage + 1 en FormSection (fiel)
showToast(  (routes+components, sin tests)          → 23 llamadas
grep -rn auth-alert frontend/src/routes             → 4 líneas, todas en RegisterPage
isEmpty =   (routes)                                → 10 listados  [corregido: no 11]
t('loading')  (routes)                              → 15 bloques
aria-busy   (frontend/src, sin tests)               → 2
publish-feedback  (routes)                          → 5, uno sin role="alert"
variant="tab"                                       → 3 hits  [corregido: no 2]
                                                      2 comentarios + 1 test; 0 call-sites de producción
isError / <ErrorPage en los 11 listados de DS-02    → 0 y 0 en las 11
createPortal (components/)                          → solo DateRangePicker
document.body (components/)                         → solo Lightbox
ErrorBoundary (frontend/src)                        → 0
```

---

## Apéndice C — Hallazgos refutados por la verificación adversarial

Dos candidatos fueron **retirados** del dictamen. Ambos son el mismo tipo de falso positivo, el que esta
auditoría estaba más expuesta a cometer: confundir *markup crudo* con *defecto*, cuando el JSP original
hacía exactamente lo mismo. Se registran acá — y en [`ADJUDICACIONES.md`](../ADJUDICACIONES.md) — para que
una auditoría futura no vuelva a levantarlos.

| Candidato | Por qué se refutó | Evidencia de paridad |
|---|---|---|
| `admin-report-section__title` alterna `<h2>`/`<h3>` entre pantallas de reportes | La incoherencia **ya existe idéntica en el JSP**; ningún original usaba `<paw:hN>`, así que el markup crudo en React es paridad correcta. Lo heredado es el nivel de heading, no una degradación de tag | [`my-listings/product-reports.jsp:93,151`](../../../webapp/src/main/webapp/WEB-INF/views/my-listings/product-reports.jsp) usan `<h3>` y `:221` usa `<h2>`; `report-respond.jsp:47,78,135` y `admin/report-detail.jsp:239,281,349,403,461,501` usan `<h2>` |
| "Resetear contraseña" con `<Button>` en una rama del ternario y `<button>` crudo en la otra (`AdminUsersPage`) | Fidelidad de port: el `<c:choose>` del JSP tiene la misma asimetría | [`admin/users.jsp:418-441`](../../../webapp/src/main/webapp/WEB-INF/views/admin/users.jsp) |

**Matiz que sobrevive a la refutación** (registrado, no accionado acá): en ambos casos la *motivación*
original desaparece con la SPA. En `AdminUsersPage` la rama cruda del JSP existía para colgar
`data-bs-toggle`/`data-bs-target`; en React el modal se abre con `onClick`, así que la asimetría quedó sin
causa. Y los `<h3>` de `MyProductReportsPage:121,158` cuelgan de un `<PageHeader/>` sin `<h2>` intermedio,
o sea un salto de nivel h1→h3 que es deuda de accesibilidad con independencia de la paridad. Cuando FIN.1
borre los JSP, la justificación de paridad se evapora en los dos.

Por eso **no se descartan del todo**: van como ítems oportunistas a la tabla `S-nn` de
[`plan_hallazgos-app-desde-design-sync.md`](../../design-sync/plan_hallazgos-app-desde-design-sync.md),
que es el destino único de los fixes sugeridos según [`CATALOG.md`](../../CATALOG.md). No son hallazgos
de auditoría; son deuda registrada.

---

## Apéndice D — Glosario de referencias

**SSOT del port** (`0_Plans/rest-migration/final/`):
- [`03-frontend-design-system.md`](../../rest-migration/final/03-frontend-design-system.md) — §2.2 escala tipográfica · §2.4 `.page-header` · §4 catálogo cerrado (tag JSP → componente React) · §4.1 tipografía · §4.2 inputs · §4.7 page-header/empty-state · §4.8 modales (líneas 940-948: el `<Modal>` único con Escape, focus-trap y scroll-lock) · §5.2.9 toasts.
- [`04-frontend-transfer-spec.md`](../../rest-migration/final/04-frontend-transfer-spec.md) — 12 estándares React duros (`:63` = #8, reuso de clases documentadas) · decisiones D-01..D-27 · `:471` especificación nominal de la pantalla de error.
- [`_ANEXO-reconciliacion-port.md`](../../rest-migration/final/_ANEXO-reconciliacion-port.md) — `:23` delta D-b (`href` → `<Link to>`) · `:29` delta D-h (no regresar a ids fijos).

**Convenciones del proyecto** (`docs/`):
- [`domain-and-layering.md`](../../../docs/domain-and-layering.md) — §Single Source of Truth.
- [`architecture.md`](../../../docs/architecture.md) — §`@ControllerAdvice` pair (mapeo excepción → pantalla de error en el legacy).
- [`correcciones-cohorte.md`](../../../docs/correcciones-cohorte.md) — §2.1, atributos de accesibilidad e i18n; reincidencia = penalización doble.
- [`views-and-jsp.md`](../../../docs/views-and-jsp.md) — §Reglas de i18n.

**Registro de adjudicaciones y backlog:**
- [`audits/ADJUDICACIONES.md`](../ADJUDICACIONES.md) — falsos positivos cerrados; regla de completitud por grep.
- [`design-sync/plan_hallazgos-app-desde-design-sync.md`](../../design-sync/plan_hallazgos-app-desde-design-sync.md) — tabla `S-nn`, destino único de fixes sugeridos; `:35` = A-10.
- [`audits/AUDIT_GUIDE.md`](../AUDIT_GUIDE.md) — formato de este documento.

**Legacy de referencia** (`webapp/src/main/webapp/WEB-INF/`) — 54 `.tag` y 44 `.jsp`; citados en línea a lo largo del dictamen como fuente de paridad.

> **Ubicación de este documento:** `0_Plans/audits/design-system/TODO_design-system.md`. Todos los links relativos (`../../../` hacia la raíz del repo) están calculados desde ahí.