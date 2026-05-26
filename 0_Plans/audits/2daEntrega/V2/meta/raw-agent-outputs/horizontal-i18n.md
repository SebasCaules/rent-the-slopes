# Auditoría horizontal — Capa i18n (2daEntrega/V2)

Branch: `main` · Commit: `38f6d5f` · Fecha: 2026-05-24

Scope: bundles en `webapp/src/main/resources/i18n/`, todos los JSPs y custom tags bajo `webapp/src/main/webapp/WEB-INF/`, validators en `webapp/src/main/java/.../validation/`, mails en `services/src/main/java/.../EmailServiceImpl.java`.

---

## Estadísticas globales

| Bundle | Líneas | Keys únicas |
|---|---|---|
| `messages.properties` (default, es) | 1645 | 1300 |
| `messages_en.properties` | 1621 | 1272 |
| `messages_es.properties` | 1 (solo `confirm.close`) | 1 |
| `messages_fr.properties` | 1648 | 1278 |
| Keys distintas usadas en JSP/tags (static) | — | 852 |

`messages_es.properties` existe (convención del equipo — OK), hereda del default.

---

## HALLAZGO H-I18N-01 [GRAVE]  Keys de feature "Locations" faltantes en EN y FR
**Severidad:** S (graves del corrector — i18n incompleta documentada en `docs/anti-patterns.md`).
**Justificación:** la feature `admin/locations` (creación + aprobación/rechazo de ubicaciones) tiene 10 keys usadas en JSPs que existen solo en español. Un usuario con locale EN/FR navegando a `/admin/locations` ve `??admin.locations.title_en_AR??` en la UI.

**Archivos involucrados:**
- `webapp/src/main/webapp/WEB-INF/views/admin/locations.jsp`
- `webapp/src/main/webapp/WEB-INF/tags/admin-tabs.tag` (tab "Ubicaciones")
- `webapp/src/main/resources/i18n/messages.properties` líneas 1258-1306

**Keys faltantes en EN y FR (10):**
```
admin.locations.create.name
admin.locations.create.region
admin.locations.create.submit
admin.locations.flash.approved
admin.locations.flash.created
admin.locations.flash.rejected
admin.locations.pending.empty
admin.locations.subtitle
admin.locations.title
admin.tab.locations
```

**Fix:** agregar las 10 keys traducidas en `messages_en.properties` y `messages_fr.properties`.

---

## HALLAZGO H-I18N-02 [GRAVE]  Emails de "Location approved/rejected" rompen para usuarios EN/FR
**Severidad:** S — feature funcional **rota** para usuarios no-ES. Es un error grave porque el código intenta resolver una key inexistente y `MessageSource` levanta `NoSuchMessageException`, fallando el envío. Como está dentro de `@Async`, la excepción se loguea pero el usuario nunca recibe el mail.

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java`
- Líneas 860-880 (`sendLocationApproved`) y 886-907 (`sendLocationRejected`) resuelven `email.location-approved.*` y `email.location-rejected.*` con el locale del **destinatario** (`recipientLocale`).

**Keys definidas solo en `messages.properties` (es) — líneas 1332-1346 — y ausentes en EN y FR:**
```
email.location-approved.body
email.location-approved.cta
email.location-approved.greeting
email.location-approved.subject
email.location-approved.title
email.location-rejected.body
email.location-rejected.cta
email.location-rejected.greeting
email.location-rejected.next-steps
email.location-rejected.subject
email.location-rejected.title
```

**Fix:** agregar las 11 keys en `messages_en.properties` y `messages_fr.properties`.

---

## HALLAZGO H-I18N-03 [GRAVE]  Keys de "myHistory" + "navbar.notification" faltantes en FR
**Severidad:** S — feature usable solo en ES/EN; en FR la UI muestra `??myHistory.title_fr_FR??`.

**Keys usadas en JSPs/tags y faltantes en `messages_fr.properties`:**
```
admin.tabs.notification.locations
admin.tabs.notification.reports
myHistory.empty.cta
myHistory.empty.desc
myHistory.empty.title
myHistory.lastViewed
myHistory.title
navbar.myHistory
navbar.notification.admin
navbar.notification.dot
navbar.notification.myRentals
navbar.notification.profile
navbar.notification.requests
```

**Fix:** traducir al francés (la nota global de memoria del usuario advierte explícitamente: "SIEMPRE traducir al francés también").

---

## HALLAZGO H-I18N-04 [MEDIO]  Validation key `NotNull.publishForm.locationId` faltante en EN/FR
**Severidad:** M — si la validación dispara contra `locationId` con un user no-ES, se muestra `??NotNull.publishForm.locationId_en_AR??`.

**Archivos:** `messages_en.properties` y `messages_fr.properties`.
**Fix:** agregar la key en ambos bundles. También falta `validation.publishProductForm.location.required`.

---

## HALLAZGO H-I18N-05 [MEDIO]  19 keys huérfanas en `messages_fr.properties` (definidas, no usadas en ningún lado)
**Severidad:** M — ruido, suelen ser leftovers de features removidas. El corrector no descuenta directamente pero ensucia el bundle.

**Lista:**
```
email.admin-invite.preheader
footer.howToPublish.step1..3 + title
footer.howToRent.step1..4 + title
form.label.price
manage.price.total.breakdown
manage.renter.coordinate.hint
manage.status.approved.contact
manage.status.approved.title
manage.status.payment_cancelled.body
manage.status.payment_cancelled.title
manage.status.payment_expired.body
manage.status.payment_expired.title
```

Ninguna de esas keys aparece en JSPs, tags ni en código Java. Fueron removidas del default pero quedaron en FR.

**Fix:** borrar del `messages_fr.properties`. Confirmar antes que tampoco se construyen dinámicamente con `<spring:message code="footer.${...}"/>` (un `grep` reciente confirma que no).

---

## HALLAZGO H-I18N-06 [BAJO]  3 `aria-label` hardcodeados en inglés (sin `<spring:message>`)
**Severidad:** B — accesibilidad mínimamente impactada, especialmente para screen-readers en `es`/`fr`.

**Ocurrencias:**
- `webapp/src/main/webapp/WEB-INF/tags/admin-tabs.tag:31` → `aria-label="Admin sections"`
- `webapp/src/main/webapp/WEB-INF/views/admin/reports.jsp:63` → `aria-label="Reports sub-sections"`
- `webapp/src/main/webapp/WEB-INF/views/admin/reports-repeated.jsp:49` → `aria-label="Reports sub-sections"`

**Regla incumplida:** `docs/views-and-jsp.md` → "atributos `alt`, `title`, `aria-label` también requieren clave de mensaje."

**Fix:** reemplazar por:
```jsp
<spring:message code="admin.tabs.ariaLabel" var="adminTabsAriaLabel"/>
<nav class="admin-tabs" aria-label="${adminTabsAriaLabel}">
```

---

## HALLAZGO H-I18N-07 [BAJO]  Anti-pattern: pluralización manual con dos claves en lugar de ICU plural format
**Severidad:** B — `docs/views-and-jsp.md` recomienda explícitamente el formato ICU para no tener dos keys separadas.

**Archivo:** `messages.properties` líneas 1155-1156:
```
reviews.count.single=1 reseña
reviews.count.many={0} reseñas
```

**Fix (ICU):**
```
reviews.count={0, plural, one{# reseña} other{# reseñas}}
```

Replicar en EN y FR.

(Nota: el `MessageSource` del proyecto es `ReloadableResourceBundleMessageSource`. Confirmar que se le configuró `setAlwaysUseMessageFormat(true)` para soportar ICU; si no, el cambio requiere también modificar `WebConfig.messageSource()`.)

---

## HALLAZGO H-I18N-08 [VARIANTE / OBSERVACIÓN]  Many "keys huérfanas en default" son falsos positivos
491 keys aparecen como "definidas en default y no usadas en JSPs" según el diff inicial, pero la mayoría se construyen dinámicamente:

- `dashboard.${i18nPrefix}.tab.${tabSlug}` → resuelve `dashboard.rents.tab.activas`, `dashboard.received.row.completed`, etc.
- `admin.action.type.${a.actionType}` → resuelve `admin.action.type.USER_DEACTIVATED`, etc.
- `enum.category.${publication.category.slug}` → resuelve `enum.category.snowboard`, etc.
- `report.reason.${r.reason}`, `report.status.${r.status}`, `report.resolution.${opt}` → idem.

Esos casos NO son huérfanos. La auditoría no marca esto como hallazgo pero deja constancia para futuras pasadas.

Sí queda como recomendación menor: documentar las "familias dinámicas" en un comentario al inicio de cada bloque del `.properties` para que la limpieza futura no las borre por error.

---

## RESUMEN — Lista de hallazgos

| ID | Severidad | Descripción |
|---|---|---|
| **H-I18N-01** | S (grave) | 10 keys de feature `admin/locations` ausentes en EN y FR (UI rota para no-ES) |
| **H-I18N-02** | S (grave) | 11 keys `email.location-approved/rejected.*` ausentes en EN y FR (mails se rompen `@Async` y se logean ERROR silenciosamente) |
| **H-I18N-03** | S (grave) | 13 keys (myHistory + navbar.notification + admin.tabs.notification) ausentes en FR |
| **H-I18N-04** | M | `NotNull.publishForm.locationId` y `validation.publishProductForm.location.required` ausentes en EN y FR |
| **H-I18N-05** | M | 19 keys huérfanas en `messages_fr.properties` (limpiar) |
| **H-I18N-06** | B | 3 `aria-label` hardcodeados en inglés (admin-tabs.tag, reports.jsp, reports-repeated.jsp) |
| **H-I18N-07** | B | Anti-pattern `reviews.count.single` + `.many` en lugar de ICU plural |
| **H-I18N-08** | I (info) | Falsos positivos del diff "huérfanas en default" — son keys construidas dinámicamente |

**Total:** 3 graves (S) · 2 medios (M) · 2 bajos (B) · 1 informativo (I)
