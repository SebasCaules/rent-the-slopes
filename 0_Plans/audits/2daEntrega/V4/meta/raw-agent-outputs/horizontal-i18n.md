# Horizontal Layer Audit — I18N

Commit: `0eb88155` · Branch: `main`
(Raw output persisted by orchestrator from agent's final message.)

**Estado MUY BUENO.** 3 bundles poblados (default/en/fr) perfectamente sincronizados (1524 claves c/u, CERO desync), traducciones fr genuinas, validators/excepciones con {key}, cuerpo de texto JSP internacionalizado.

## Tabla resumen
| ID | Sev | Hallazgo | Ubicación |
|---|---|---|---|
| I1 | ALTO | <html> sin lang dinámico en 38/40 vistas (reincidencia TP2) | 38 JSPs |
| I2 | MEDIO | Pluralización manual singular/plural (anti-patrón cátedra) — count + días | messages.properties:144-145, 4 JSPs + 2 tags |
| I3 | MEDIO | Chip filtro admin renderiza report.status/reason.${filterX} con param sin validar → ???key??? | AdminController.java:245-246 + reports.jsp:167,172 |
| I4 | MEDIO | alt/aria-label hardcodeados (reincidencia TP1 aria-label) | product-card.tag:77, admin-tabs.tag:31, reports.jsp:63, reports-repeated.jsp:49, products.jsp:97 |
| I5 | BAJO | Clave duplicada en _fr: enum.currency.{ars,eur,usd} y manage.confirm.reset | messages_fr.properties:982-984/1049-1051, 394/1017 |
| O1 | OBS | navbar.logoAlt/footer.faviconAlt en _fr en español (válido por coincidencia) | messages_fr.properties |
| O2 | OBS | confirm.close redundante en messages_es.properties (default ya lo tiene) | messages_es.properties:1 |

## DETALLE
### I1 — <html> sin lang dinámico 38/40 (ALTO, reincidente TP2)
Solo rent/manage.jsp:8 y rent/review.jsp:10 con lang="${pageContext.response.locale}". 38 con <html> pelado. = correcciones-cohorte §4.1 #13 (G7 corrector B). Peor que hardcodear: falta por completo. Fix: replicar en 38 (extraer apertura a tag compartido). Refs: anti-patterns.md. [SOLAPADO con H5 V1]

### I2 — Pluralización manual (MEDIO)
A) catalog.count.single/many (messages.properties:144-145) + c:choose en catalog.jsp:196-200, favorites.jsp:32-33, history/list.jsp:27-28, products.jsp:37-38. B) catalog.day.singular/plural + ternario en product-card.tag:171, catalog.jsp:216. MessageSource es ReloadableResourceBundleMessageSource (WebConfig.java:91) soporta ICU. = correcciones-cohorte §3.2 (G12 TP1). catalog.count.single hardcodea "1". Fix: clave ICU única {0, plural, one{} other{}}. Refs: views-and-jsp.md Pluralización ICU.

### I3 — Chip filtro admin con param crudo → ???key??? (MEDIO)
AdminController.java:233-234 valida a enum (parseEnumOrNull) para query, pero :245-246 pasa strings crudos a vista (filterStatus, filterReason). reports.jsp:166-174 arma spring:message code="report.status.${filterStatus}". Con ?status=garbage → ???report.status.garbage???. Admin-only + param manipulado. pagination-and-search.md: filtro inválido → ignorar. Fix: pasar enums normalizados o text= fallback. Refs: pagination-and-search.md.

### I4 — alt/aria-label hardcodeados (MEDIO, reincidente TP1) [SOLAPADO con H5 V2/V4]
product-card.tag:77 alt español (inconsistente con :70 que usa spring:message); admin-tabs.tag:31 "Admin sections"; reports.jsp:63 + reports-repeated.jsp:49 "Reports sub-sections"; products.jsp:97 "thumb". = correcciones-cohorte §2.1 finding nominal G10 + §5. Fix: claves en 3 bundles. Refs: views-and-jsp.md.

### I5 — Claves duplicadas en _fr (BAJO)
enum.currency.usd :982 (muerta) / :1051 (efectiva); ars :983/:1049; eur :984/:1050; manage.confirm.reset :394/:1017 idénticas. Valor efectivo correcto. Default y _en una sola def. Fix: eliminar duplicados.

## OBSERVACIONES
- O1 navbar.logoAlt/footer.faviconAlt en _fr en español (coincidentalmente válido en fr).
- O2 messages_es.properties solo confirm.close redundante (inofensivo, archivo necesita existir).
- Claves dinámicas robustas: verificado enum.category/condition/currency/gender/size/status.${slug}, report.*, admin.action.type.* (12/12), rent.status.badge.* (13/13), rentCard.outcome.${slug}.${role} (guardado por showBanner), dashboard.* completos. admin.action.reason.auto con text="" fallback.
- Validators/excepciones: cero message="literal", todos {key}. ProductSizeForCategoryValidator propaga {validation.publishProductForm.size.*} (claves presentes 3 bundles). GlobalExceptionHandler solo views estáticas.
- Orphans: ~475 "no usadas" dominado por falsos positivos (Bean Validation jerárquicas + dinámicas mid-string). No accionable.

## RESUMEN conteos
- default: 1524 claves; _en: 1524; _fr: 1524 (+4 duplicadas físicas); _es: 1 (confirm.close redundante, hereda).
- Desync entre bundles: 0.
- Claves usadas en JSP sin definir (literales): 0 (las 49 del scan son dinámicas y resuelven).
- Duplicadas dentro de bundle: 4 (todas _fr).
- <html> sin lang: 38/40.
- Pluralizaciones manuales: 2 familias.
- alt/aria-label hardcodeados: 5.
- Validators mensaje hardcodeado: 0. Excepciones a UI sin i18n: 0.

Veredicto: i18n sólido y sincronizado. Prioridad I1 → I4 → I2 → I3 → I5.
