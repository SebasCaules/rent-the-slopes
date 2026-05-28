# Horizontal Layer Audit — VIEW (JSP/Tags/CSS/JS)

Commit: `0eb88155` · Branch: `main`
(Raw output persisted by orchestrator from agent's final message.)
Scope: 40 JSP + 47 tags, 27 CSS, 6 JS.

**Capa notablemente limpia:** cero scriptlets, cero <style> inline, cero !important activos (solo en comentarios), XSS bien controlado (todo dato usuario/BD con c:out o fn:escapeXml), c:url consistente, sec:authorize para roles, 4 findings nominales TP1 G10 remediados.

## Tabla resumen
| ID | Sev | Hallazgo | Ubicación |
|---|---|---|---|
| V1 | MEDIA | <html> sin lang dinámico en 38/40 views (inconsistente con las 2 que sí lo tienen) | 38 views |
| V2 | MEDIA | aria-label hardcodeados en inglés (reincidencia TP1 nominal G10) | 4 instancias JSP/tag |
| V3 | MEDIA | Textos visibles + aria-label hardcodeados en español dentro de JS | 2 archivos JS |
| V4 | BAJA | alt placeholder hardcodeado español (rama otherwise no reusa key i18n) | product-card.tag:77 |
| V5 | BAJA | Color hex #ffffff hardcodeado en atributo tag → clase CSS muerta text-color-#ffffff | landing.jsp:32 |
| I1 | OBS | Mapeo slug→imagen hardcodeado en JSP (c:when por location) | landing.jsp:48-64 |
| I2 | OBS | Pagination/JSON construyen URLs/payload concatenando EL crudo (seguro pero frágil) | pagination.tag, detail.jsp:72, availability.jsp:50 |
| I3 | OBS | color="cyan-100" en paw:p genera clase text-color-cyan-100 sin regla CSS (dead class) | landing.jsp:33 |

## DETALLE
### V1 — <html> sin lang dinámico 38/40 (MEDIA)
Solo rent/manage.jsp:8 y rent/review.jsp:10 usan <html lang="${pageContext.response.locale}">. Otras 38 con <html> pelado (landing:13, catalog:9, detail:10, login:36, admin/*, error/*). App es/en/fr con lang-toggle → screen readers usan default. Fix: estandarizar 38 views. Refs: anti-patterns.md (lang hardcoded); correcciones-cohorte §4.1 #13.

### V2 — aria-label hardcodeados inglés (MEDIA, reincidencia TP1 nominal)
admin-tabs.tag:31 "Admin sections"; admin/reports.jsp:63 "Reports sub-sections"; admin/reports-repeated.jsp:49 "Reports sub-sections"; admin/products.jsp:97 "thumb". = finding nominal TP1 G10 (correcciones-cohorte §2.1). Reincidencia = doble penalización. Fix: spring:message var. Refs: views-and-jsp.md i18n; correcciones-cohorte §5.

### V3 — textos+aria-label hardcodeados español en JS (MEDIA)
publish-form.js:47,50,54-55,103,114,127 (textContent + setAttribute aria-label); edit-images.js:63,75. El archivo ya tiene mecanismo window.__publishFormConfig + data-attributes (publish-form.js:2,26). en/fr ven español. Fix: pasar spring:message resueltos por data-*. Refs: views-and-jsp.md i18n; anti-patterns.md.

### V4 — alt placeholder hardcodeado español (BAJA)
product-card.tag:77 alt="Imagen del producto: ${...}". La rama imagen real :70 usa spring:message code='productCard.imageAlt'. Rama otherwise no reusó la key. Fix: usar la key existente. Refs: views-and-jsp.md; correcciones-cohorte §5.

### V5 — color hex #ffffff en atributo tag → clase CSS muerta (BAJA)
landing.jsp:32 <paw:h1 color="#ffffff">. h1.tag:13 genera class text-color-#ffffff (no existe en CSS). Texto blanco por text-white del div padre. Código muerto + hex hardcodeado. Fix: quitar color o crear clase real. Refs: guidelines.md CSS.

## OBSERVACIONES
- I1 landing.jsp:48-64 c:choose slug→imagen hardcodeado. Presentación no dominio. Fix: image_url en view-model location.
- I2 pagination.tag:33,49,66,86,106,123 concatena baseUrl+page (baseUrl generado con c:url upstream, page entero → seguro); detail.jsp:72/availability.jsp:50 specialPricesJson concatena fechas ISO+montos numéricos (XSS-safe).
- I3 landing.jsp:33 color="cyan-100" → text-color-cyan-100 sin regla CSS (dead class).

## BIEN (verificado, NO marcar)
- Scriptlets: cero <% %>/<%= %> (solo <%@ y <%--).
- <style> inline / CSS en JSP: cero.
- !important: cero activos (solo en comentarios).
- XSS: todo dato usuario/BD escapado (reviews detail.jsp:353,364; report comments report-detail.jsp:189,220,242; nombres product-attribute.tag:35; emails manage.jsp:774,803). ${} crudos restantes son enums/slugs/números/IDs/spring:message var o fn:escapeXml.
- c:url para todos href/src/action.
- sec:authorize hasRole('ADMIN'); cero c:if magic string.
- Findings nominales TP1 G10 REMEDIADOS: buildFilterQueryString→c:url/c:param (catalog.jsp:255); WF3 productCanonicalUrl/quote/productId→data-attributes (detail.jsp:408-433); paginación preserva filtros+search+sort+fechas en URL.

## Conclusión: sin GRAVES. 5 hallazgos i18n/accesibilidad MEDIA-BAJA. V2/V4 reincidencia aria-label/alt TP1 → priorizar. V1 trivial (copiar patrón de manage.jsp). V3 traslada i18n a JS. V5/I3 código muerto.
