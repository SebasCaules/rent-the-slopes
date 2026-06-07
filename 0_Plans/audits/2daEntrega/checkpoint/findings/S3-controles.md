ESTADO: COMPLETA — 2026-06-07

# S3 — Controles focalizados (XSS / ownership / i18n)

> **Sección:** S3 del `PLAN_CHEQUEO_PRE-ENTREGA.md`. Agentes `overseer` C1–C3 corridos en paralelo, MODO READ-ONLY + CIEGO (sin leer LEDGER ni otros findings).
> **Escritor único de este archivo:** orquestador de S3. NO se tocó `LEDGER.md` ni otros `findings/*`.
> **Formato de fila:** `Sev | archivo:línea | hallazgo | fuente (doc/wiki §) | fix concreto | confianza`.
> **Sev:** `conceptual-grave` · `grave` · `medio` · `bajo` · `falso-positivo`. Reincidencia TP1→TP2 sube un nivel.

---

## Resumen de la sección

| Agente | Scope | conceptual-grave | grave | medio | bajo | falso-pos | Re-confirma ESTADO |
|--------|-------|:---:|:---:|:---:|:---:|:---:|:---:|
| C1 | XSS en todos los JSP/tags (42 views + 53 tags) | 0 | 0 | 0 | 0 | 1 (defense-in-depth) | — |
| C2 | ownership por endpoint (24 controllers) | 0 | 0 | 1 | 0 | 3 | — |
| C3 | i18n (es/en/fr) + uso en JSP | 0 | 0 | 6 | 1 | 2 | B-I-STATS-01 |

**Hallazgos NUEVOS (no en ESTADO.md):** 0 conceptual-grave · 0 grave · **7 medios** (1 ownership-in-service + 6 i18n incompleto) · 1 bajo · 6 falsos-positivos.
**Veredicto general:** **XSS limpio** (los 95 JSP/tags escapan consistentemente; cero `${userData}` crudo). **Ownership casi impecable** (patrón declarativo `@PreAuthorize`+access-handler en los 24 controllers; un solo service todavía tira `ForbiddenException` como gate). El cluster real es **i18n incompleto**: EN sin la página 409 ni 2 keys de footer, FR sin esas + un `aria-label` — choca con la directiva del equipo de traducir siempre al francés.

---

## C1 — XSS (todos los JSP/tags)

**SIN HALLAZGOS XSS.** Barrió 42 JSPs en `views/` + 53 tag files en `tags/`. Verificó físicamente cada candidato de riesgo: (a) `${object.field}` crudo en cuerpo HTML, (b) `<spring:message arguments=...>` con args de usuario vertidos a atributos, (c) cadenas guardadas en `var` tras `<spring:message>` sin `htmlEscape`. En todos los casos el sink final usa `<c:out>` (texto), `<c:url>` (URLs), `fn:escapeXml(...)` (atributos con contenido libre) o pasa por tags cuyos sinks internos escapan (`paw:h1/p/product-attribute/page-header/modal/expandable-text/feedback-modal/confirm-modal/back-link/empty-state/location-card`). `<form:*>` autoescapea atributos (aprovechado en `text-input.tag`).

| Sev | archivo:línea | hallazgo | fuente | fix concreto | conf |
|-----|---------------|----------|--------|--------------|------|
| falso-positivo | `webapp/.../views/admin/users.jsp:263-264,308,316-317` | `<spring:message arguments="${u.email}" var=...>` vertido crudo a `alt`/`title`/`aria-label` (MessageFormat no escapa HTML). **NO es XSS**: el `@Email` de `RegisterForm` rechaza `<`/`>`/`"` upstream. Defense-in-depth recomendable | docs/views-and-jsp.md §XSS (aplica a `alt`/`title`) | Envolver en `fn:escapeXml(${userAvatarAlt})` por consistencia con `tags/review-card.tag:58,62`. **Prioridad baja** | alta |

> **Nota de cruce:** S1-V4 había marcado este mismo punto (`admin/users.jsp`) como **medio**. El especialista XSS (C1) lo **baja a defense-in-depth/falso-positivo** porque el `@Email` upstream lo neutraliza. Resolución sugerida para S-FINAL: tratarlo como **bajo** (mejora de consistencia), no medio.

---

## C2 — Ownership (24 controllers)

| Sev | archivo:línea | hallazgo | fuente | fix concreto | conf |
|-----|---------------|----------|--------|--------------|------|
| medio | `services/.../PickupSpotServiceImpl.java:80-88` | `requireOwnedBy` tira `ForbiddenException` como gate primaria desde el service en `updateSpot`/`removeSpot`; el `@PreAuthorize` del controller (`ProfileController:183,203`) ya decide → el service debe quedar libre de la *decisión* de ownership (solo *query* booleana permitida). Patrón reincidente B11 TP2 | docs/security.md §Ownership ("the service never throws ForbiddenException for it"); correcciones-cohorte.md §3.1 #2, §4.2 (B11) | Reemplazar `requireOwnedBy` por path-integrity sin Forbidden: cargar el spot por id y si pertenece a otro usuario tirar `ResourceNotFoundException` (como `BlockServiceImpl.deleteManualBlock:88-91`), o eliminar el chequeo y confiar en `@PreAuthorize` | alta |
| falso-positivo | `webapp/.../FavoritesController.java:57-66` | `removeFavorite` sin `@PreAuthorize` (a diferencia de `addFavorite`) — refutado: borra solo la fila `(loggedUser.id, productId)` propia; no hay IDOR (un attacker solo no-op-borra su propia favorita) | docs/security.md §Ownership (self-action) | Sin acción | alta |
| falso-positivo | `services/.../UserServiceImpl.java:405,410,457` | `ForbiddenException` en `demoteFromAdmin`/`deactivateUser` (self-demote / last-admin / self-deactivate) — refutado: son **políticas de auto-acción**, no ownership cross-user; no expresables como SpEL ergonómica | docs/security.md §Ownership (policy ≠ ownership) | Sin acción (pero ver nota de cruce con S1-V4 abajo) | alta |
| falso-positivo | `services/.../ImageServiceImpl.java:121` | `ForbiddenException` en `findViewableById` — refutado: es el ACL per-row de imágenes (`protected` + `image_access`) explícitamente endorsado por `WebAuthConfig.java:75-79` (no expresable en matcher) | WebAuthConfig.java:75-79; docs/security.md §Ownership (per-row ACL exception) | Sin acción | alta |

**C2 verificó OK (24 controllers):** declarativo con `@PreAuthorize`+access-handler en EditProduct/ProductStatistics/Pauses/ProductAvailability/MyListingsProductReports/MyListingsReports/ReplicateProduct/ProductController.rentProduct/RentRequest(×10)/FavoritesController.addFavorite/ReportController.submit/ProfileController(pickup edit/delete); coarse por `WebAuthConfig` en `/admin/**` (AdminController/AdminLocationController); self-action por `SecurityContext` (Dashboard/History/MyListings/Profile/Publish/PickupSpotSetup/RequestLocation); público/ACL-especial (ProductController.detail/quote, ImageController); token-based (Reactivate/VerifyEmail/PasswordReset). **Cero `if (owner != logged)` manual, cero `@PreAuthorize` en service, cero doble-gating, disclosure 403 consistente.**

> **Nota de cruce con S1-V4:** V4 marcó `UserServiceImpl.demoteFromAdmin:405,410` como **medio** por semántica HTTP (debería ser `ConflictException`→409, no `ForbiddenException`→403). C2 lo refuta **desde el ángulo de ownership** (no es decisión de ownership). Ambos son compatibles: NO es violación de ownership (C2 OK), pero el **tipo de excepción** sí puede ser semánticamente incorrecto (V4). S-FINAL: mantener el punto de V4 como **bajo/medio de semántica de excepción**, separado de ownership.

---

## C3 — i18n (es/en/fr + uso en JSP)

| Sev | archivo:línea | hallazgo | fuente | fix concreto | conf |
|-----|---------------|----------|--------|--------------|------|
| medio | `messages_en.properties` (falta) vs `views/error/409.jsp:8-11` | 4 keys `error.409.{pageTitle,heading,description,goHome}` ausentes en EN → usuario EN que dispara `ConflictException`/`AlreadyReviewed`/`ReviewAlreadyReplied` ve la 409 en español | docs/views-and-jsp.md §i18n; anti-patterns.md (i18n a medias) | Agregar las 4 keys a `messages_en.properties` (existen en default + FR) | alta |
| medio | `messages_en.properties` (falta) vs `tags/footer.tag:7,45` | `footer.destinations.title` ausente en EN → footer (en TODAS las páginas) muestra "Destinos" para usuarios EN | docs/views-and-jsp.md §i18n; correcciones-cohorte.md §3.1 #4 | `footer.destinations.title=Destinations` en EN | alta |
| medio | `messages_fr.properties` (falta) vs `tags/footer.tag:7,45` | `footer.destinations.title` ausente en FR → footer "Destinos" para usuarios FR | docs/views-and-jsp.md §i18n; memoria `feedback_i18n_french.md` | `footer.destinations.title=Destinations` en FR | alta |
| medio | `messages_en.properties` (falta) vs `tags/footer.tag:8,54` | `footer.links.title` ausente en EN → "Accesos rápidos" para usuarios EN | docs/views-and-jsp.md §i18n | `footer.links.title=Quick links` en EN | alta |
| medio | `messages_fr.properties` (falta) vs `tags/footer.tag:8,54` | `footer.links.title` ausente en FR → "Accesos rápidos" para usuarios FR | docs/views-and-jsp.md §i18n; memoria `feedback_i18n_french.md` | `footer.links.title=Liens rapides` en FR | alta |
| medio | `messages_fr.properties` (falta) vs `views/admin/users.jsp:409-410` | `admin.users.action.resetPassword.self.aria` ausente en FR → admin FR ve el tooltip en español al hover su propio botón deshabilitado | docs/views-and-jsp.md §i18n; memoria `feedback_i18n_french.md` | `admin.users.action.resetPassword.self.aria=Vous ne pouvez pas réinitialiser votre propre mot de passe` en FR | alta |
| bajo | `messages.properties:31` (`validation.reviewForm.reviewImages`) | Key parent del validator es path muerto: `ReviewImagesValidator` siempre llama `disableDefaultConstraintViolation()` y usa subkeys `.max/.type/.size`; el parent `default ""` no se usa, y falta en EN/FR | docs/forms-and-validation.md §"Validation message resolution" | Eliminar la key del default (o copiar a EN/FR por simetría) | alta |
| bajo (re-conf) | `views/statistics/product.jsp:239,253,288,304,325` | `fn:substring(mv.month.month,0,3)` rinde `JAN/FEB/...` hardcoded EN = **B-I-STATS-01** ya ABIERTO | docs/views-and-jsp.md §i18n; **ESTADO.md §3** | 12 keys `month.abbrev.{1..12}` + `mv.month.monthValue` | alta |
| falso-positivo | `tags/product-attribute-total.tag:22` | Fallback `'$'` cuando no se pasa `currencySymbol` — refutado: los call-sites reales (detail/manage) pasan el símbolo correcto; en el modal es placeholder inicial sobreescrito por JS | docs/views-and-jsp.md §i18n | Cosmético: pasar `currencySymbol` también en `modal.tag` | media |
| falso-positivo | `tags/modal.tag:83` | `iconClass="bi-currency-dollar"` hardcoded en el modal de reserva — refutado: cosmético, placeholder inicial, no es texto user-facing ni accesibilidad | docs/views-and-jsp.md §i18n | Resolver dinámico como detail/manage | media |

**C3 diff (resumen):** 1672 keys default ES · 1665 EN · 1668 FR · 0 efectivas en `messages_es.properties` (vacío intencional, hereda — correcto). 97 JSP/tags escaneados, 1081 keys usadas. **0 keys usadas en JSP que falten en el default ES.** 6 faltantes en EN, 3 en FR (de las usadas en JSP). Checks limpios: **0 aria-label hardcodeado, 0 `alt`/`title`/`placeholder` con texto plano, 0 ICU `plural`/`select`, 0 `<html lang="es">` hardcodeado, `messages_es.properties` existe, `GlobalExceptionHandler` sin texto user-facing hardcodeado.**

---

## Cruces entre ángulos (señales para S-FINAL)

1. **COINCIDE pero severidad divergente — `admin/users.jsp` `spring:message arguments` email.** S1-V4 (medio) vs C1/XSS (defense-in-depth, mitigado por `@Email`). **Resolución:** bajo (consistencia), no medio. El `@Email` upstream lo hace no explotable.

2. **MATIZ — `UserServiceImpl.demoteFromAdmin` ForbiddenException.** S1-V4 lo ve como semántica HTTP (403 vs 409); C2 confirma que **NO** es violación de ownership. Los dos puntos conviven: ownership OK, tipo de excepción discutible. S-FINAL: clasificar como **bajo de semántica**, no como ownership.

3. **TENSIÓN DOCUMENTAL — `PickupSpotServiceImpl.requireOwnedBy` (C2).** docs/security.md dice "el service nunca tira ForbiddenException para ownership"; pero correcciones-cohorte.md §2.1 admite "defensa en profundidad en el service" como fallback aceptable. **S-FINAL debe resolver la tensión:** el fix de C2 (cambiar a `ResourceNotFoundException` por path-integrity, como `BlockServiceImpl`) satisface AMBOS docs → es el camino recomendado.

4. **CLUSTER i18n (C3) — 7 keys faltantes** repartidas en `messages_en.properties` (5) y `messages_fr.properties` (3, con overlap). Todas en archivos `.properties` → un solo agente de fix, sin colisión con código.

---

## Re-confirmaciones de ítems ya en ESTADO.md (no son nuevos)

| ID ESTADO | Re-confirmado por | archivo:línea | Estado |
|-----------|-------------------|---------------|--------|
| B-I-STATS-01 (month abbrev EN) | C3 | `statistics/product.jsp:239,253,288,304,325` | sigue ABIERTO |
| A-PMG-01 (IDOR replicate imageIds) | C2 (buscó análogos) | — | sin IDOR análogo nuevo; A-PMG-01 sigue siendo el único |

---

ESTADO: COMPLETA — 2026-06-07
