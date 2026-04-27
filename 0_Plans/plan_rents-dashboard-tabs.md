# Plan: Rents Dashboard Tabs

Reemplazar la lista plana de `/dashboard/my-rents` y `/dashboard/my-products-rents` (ambas usan `dashboard/rents-list.jsp`) por una vista con **tabs accionables** que reflejen el flujo de reserva, con **sub-tabs en "Rechazadas"** y un **tag genérico reusable** para tabs.

---

## Decisiones tomadas (round 1–5 con el usuario)

| Tema | Decisión |
|---|---|
| Enum APPROVED vs PAYMENT_PENDING | Mantener **ambos**. APPROVED = renter no subió comprobante. PAYMENT_PENDING = subió, provider revisa. |
| Nuevo estado | Agregar `PAYMENT_ACCEPTANCE_EXPIRED` (provider no aceptó/rechazó comprobante antes del inicio de la renta). **Sin auto-expiración** por ahora — sólo se define el estado y el lugar en la UI. |
| PAYMENT_CANCELLED | Mantener; cubre "pago rechazado". Renombrar `displayName` a "Pago rechazado". |
| Tabs vacías | Siempre visibles + empty state contextual por tab. |
| Badges | Conteo numérico en **todas** las tabs. |
| Default tab | Primera del flujo (PENDING) siempre, aunque vacía. |
| URL | `?tab=<slug>`; sub-tabs como `?tab=rejected.<sub>`. |
| Sub-tabs estilo | Pills más pequeñas, mismo esquema. |
| Estilo top tabs | Pills horizontales con badge. |
| Filtrado | En el service. Conteos en una query (`GROUP BY status`), contenido en otra. |
| Tag | `tabs.tag` genérico (header reusable) + `rent-tabs.tag` wrapper específico. |
| i18n | 3 idiomas: es (default), en, fr. |
| `rent-card` | No se modifica. |

---

## Tabs por rol

### Renter (`/dashboard/my-rents`)

| Slug | Statuses incluidos | Label (es) |
|---|---|---|
| `pending` | PENDING | Esperando aprobación |
| `upload-payment` | APPROVED | Subir comprobante |
| `awaiting-review` | PAYMENT_PENDING | Comprobante en revisión |
| `completed` | PAYMENT_ACCEPTED | Finalizadas |
| `expired` | EXPIRED, PAYMENT_EXPIRED, PAYMENT_ACCEPTANCE_EXPIRED | Caducadas |
| `rejected` | (con sub-tabs) | Rechazadas |

Sub-tabs de `rejected`:
- `rejected.by-provider` → REJECTED — "Rechazada por dueño"
- `rejected.cancelled` → CANCELLED — "Cancelada"
- `rejected.payment-rejected` → PAYMENT_CANCELLED — "Pago rechazado"

### Provider (`/dashboard/my-products-rents`)

| Slug | Statuses | Label (es) |
|---|---|---|
| `pending` | PENDING | Por aceptar |
| `awaiting-payment` | APPROVED | Esperando comprobante |
| `review-payment` | PAYMENT_PENDING | Revisar comprobante |
| `completed` | PAYMENT_ACCEPTED | Finalizadas |
| `expired` | EXPIRED, PAYMENT_EXPIRED, PAYMENT_ACCEPTANCE_EXPIRED | Caducadas |
| `rejected` | (sub-tabs igual que renter) | Rechazadas |

> Nota: `EXPIRED` y `PAYMENT_EXPIRED` existían pero estaban subutilizados; los meto en "Caducadas" junto al nuevo `PAYMENT_ACCEPTANCE_EXPIRED`. Si en revisión se decide consolidar a un único estado de "expirado", se hace en una iteración posterior.

---

## Fases

### Fase 1 — Models / Enum
**Archivo:** `models/.../enums/RentStatus.java`

- Agregar `PAYMENT_ACCEPTANCE_EXPIRED("payment-acceptance-expired", "Aceptación de pago caducada")`.
- Renombrar `displayName` de `PAYMENT_CANCELLED` a `"Pago rechazado"` (slug `"payment-cancelled"` se mantiene para no romper URLs/datos).
- Limpiar comentarios ambiguos `//Tuvo la culpa el renter/provider`.
- Agregar helpers semánticos para que la lógica de mapeo a tab no viva en la JSP:
  - `boolean isFinal()` — terminal: COMPLETED, todos los rejected y expired.
  - `boolean isRejected()` — REJECTED, CANCELLED, PAYMENT_CANCELLED.
  - `boolean isExpired()` — EXPIRED, PAYMENT_EXPIRED, PAYMENT_ACCEPTANCE_EXPIRED.
  - `boolean isCompleted()` — PAYMENT_ACCEPTED.

### Fase 2 — Base de datos
**Crear:** `persistence/src/main/resources/db/migration/V9__add_payment_acceptance_expired_status.sql`

```sql
ALTER TABLE rents DROP CONSTRAINT IF EXISTS chk_rent_status;
ALTER TABLE rents ADD CONSTRAINT chk_rent_status CHECK (status IN (
    'PENDING','APPROVED','REJECTED','CANCELLED',
    'PAYMENT_PENDING','PAYMENT_ACCEPTED','PAYMENT_CANCELLED',
    'PAYMENT_EXPIRED','EXPIRED','PAYMENT_ACCEPTANCE_EXPIRED'
));
```

**Modificar:** `persistence/src/test/resources/schema.sql` — agregar el nuevo valor al CHECK del rents.status (mismo conjunto).

### Fase 3 — Persistence
**Modificar:** `persistence-contracts/.../RentDao.java` — agregar:

```java
Map<RentStatus, Long> countByStatusForRenter(Long renterId);
Map<RentStatus, Long> countByStatusForProvider(Long providerId);
List<RentData> findByStatusesForRenterWithCounterparty(Long renterId, Collection<RentStatus> statuses);
List<RentData> findByStatusesForProviderWithCounterparty(Long providerId, Collection<RentStatus> statuses);
```

**Modificar:** `persistence/.../RentJdbcDao.java`:
- Conteos: `SELECT status, COUNT(*) FROM rents WHERE renter_id = ? GROUP BY status` (idem provider con join a products). Mapear a `Map<RentStatus, Long>` (con default 0 para los ausentes).
- Listados: filtro `WHERE status IN (?,?,...)` — generar placeholders dinámicamente. Reusar el query existente que resuelve el counterparty para evitar N+1.

### Fase 4 — Service
**Crear:** paquete `service-contracts/.../dashboard/`:
- `RenterTab` — enum con: `slug`, `Set<RentStatus>`, `defaultEmptyMessageCode`.
- `ProviderTab` — análogo.
- `RejectedSubTab` — enum: `BY_PROVIDER (REJECTED)`, `CANCELLED`, `PAYMENT_REJECTED (PAYMENT_CANCELLED)`. Cada uno con slug y status asociado.
- Helpers `fromSlug(String)` que retornan `Optional` para validación en controller.

**Modificar:** `service-contracts/.../RentService.java` — agregar:

```java
Map<RentStatus, Long> getStatusCountsAsRenter(Long renterId);
Map<RentStatus, Long> getStatusCountsAsProvider(Long providerId);
List<RentData> getRenterRentsByTab(Long renterId, RenterTab tab, RejectedSubTab subTab);
List<RentData> getProviderRentsByTab(Long providerId, ProviderTab tab, RejectedSubTab subTab);
```

`subTab` se ignora si la tab no es `REJECTED`. Si `tab == REJECTED && subTab == null`, default a la primera sub-tab (`BY_PROVIDER`).

**Modificar:** `services/.../RentServiceImpl.java` — implementar delegando al DAO. Sin lógica adicional (los enums encapsulan el mapeo tab→statuses).

### Fase 5 — Controller
**Modificar:** `webapp/.../DashboardController.java`

- Agregar `@RequestParam(value="tab", required=false) String tabParam` a ambos métodos.
- Helper `parseTab(String tabParam, Class<E> tabEnum)` que devuelve `(MainTab, RejectedSubTab)`. Si el slug es inválido, fallback a default sin error (no redirect — muestra default tab).
- Llamar `getStatusCountsAsXxx` (badges) y `getXxxRentsByTab(...)` (contenido) en paralelo conceptual (dos queries).
- Convertir `Map<RentStatus, Long>` a `Map<String slugTab, Long>` agregando los conteos por tab según el mapeo del enum (e.g. `expired` = sum de EXPIRED+PAYMENT_EXPIRED+PAYMENT_ACCEPTANCE_EXPIRED). Esto se puede mover a un método del enum `RenterTab.computeCount(Map<RentStatus,Long>)`.
- Atributos al modelo:
  - `role` (renter | provider)
  - `activeTab` (slug)
  - `activeSubTab` (slug o null)
  - `tabCounts` (Map<slug,Long> para top-level)
  - `subTabCounts` (Map<slug,Long> para sub-tabs de rejected)
  - `rents` (List<RentData>)
  - `pageTitleCode`, `emptyMessageCode` (este último contextual al tab activo).

### Fase 6 — Tags
**Crear:** `webapp/src/main/webapp/WEB-INF/tags/tabs.tag`

- Atributos:
  - `items` (List<TabItem> — clase ligera con slug, labelCode, count, href, active, baseLabelArg opcional)
  - `size` ("md" default | "sm" para sub-tabs)
  - `ariaLabel`
- Renderiza `<nav class="paw-tabs paw-tabs--{size}">` con un `<a>` por tab. Cada link incluye label (i18n) + badge.
- 100% reusable: no sabe nada de rents.

**Crear:** `webapp/src/main/webapp/WEB-INF/tags/rent-tabs.tag`

- Atributos: `role`, `activeTab`, `activeSubTab`, `tabCounts`, `subTabCounts`, `baseHref`.
- Arma la lista de TabItems en JSTL según el rol y delega el render a `<paw:tabs>`.
- Si `activeTab == "rejected"`, renderiza un segundo `<paw:tabs size="sm">` debajo con las 3 sub-tabs.

### Fase 7 — JSP
**Modificar:** `webapp/src/main/webapp/WEB-INF/views/dashboard/rents-list.jsp`

- Mantener navbar, footer, h1 actuales.
- Reemplazar los tres bloques `<c:if>` (`pendingRents`/`activeRents`/`closedRents`) por:
  1. `<paw:rent-tabs ...>` con todos los counts.
  2. `<c:choose>`: si `${empty rents}` → empty state contextual (icono + título + mensaje + CTA según rol). Si no → grid de cards `<paw:rent-card>` (mismo markup actual).
- Sin scriptlets, todo `<c:out>` / `<spring:message>` / `<c:url>`.

### Fase 8 — i18n
**Modificar:** `messages.properties`, `messages_en.properties`, `messages_fr.properties`

Agregar para cada idioma:
- `dashboard.rents.tab.pending`, `.upload-payment`, `.awaiting-review`, `.completed`, `.expired`, `.rejected`
- `dashboard.received.tab.pending`, `.awaiting-payment`, `.review-payment`, `.completed`, `.expired`, `.rejected`
- `dashboard.rents.tab.rejected.by-provider`, `.cancelled`, `.payment-rejected` (compartidas o duplicadas para provider según cómo queramos diferenciar copy)
- `dashboard.rents.empty.<tab>` y `dashboard.received.empty.<tab>` — un empty state distinto por cada tab.

### Fase 9 — Estilos (Claude design, alineado con la paleta actual)
**Crear:** `webapp/src/main/webapp/css/tabs.css` (incluir desde `head.jsp` o desde la propia JSP).

- Pills horizontales scrollable en mobile (`overflow-x: auto; scroll-snap-type`).
- Estados:
  - Inactive: `bg` neutro suave (var existente del proyecto), texto muted, badge plano.
  - Hover: `bg` un punto más oscuro, transición 150ms.
  - Active: `bg` primary suave + texto primary + ring sutil.
  - Badge: chip circular. Cuando `count > 0` y la tab requiere acción del usuario (ej. provider/pending, renter/upload-payment), color de acento (sin saturar) para señalizar urgencia. Cuando `count = 0`, gris muy claro.
- Sub-tabs `--sm`: padding/font ~80%, mismo esquema, sin sombra.
- Respeta dark-mode si está implementado (el plan `plan_dark-mode.md` existe — chequear variables CSS reusables).
- Nada de animaciones agresivas; transiciones sutiles solamente.

### Fase 10 — Tests
- `RentJdbcDaoTest` (HSQLDB): tests de `countByStatusForRenter/Provider` (insertar fixtures con varios statuses, asertar Map) y `findByStatusesFor...` (asertar filtrado correcto).
- `RentServiceImplTest` (Mockito): tests de los nuevos métodos que delegan al DAO. AAA, sin `Mockito.verify`, con `Mockito.when(...).thenReturn(...)` y `Assertions.*`. JUnit 5.
- No tocar tests de `rent-card`.

### Fase 11 — Validación final
- `mvn clean compile` desde la raíz.
- `mvn test`.
- Probar manualmente como renter y como provider, recorrer las 6 tabs + 3 sub-tabs en cada rol, verificar:
  - Default arranca en `pending`.
  - Refrescar mantiene la tab.
  - Cambiar de idioma actualiza labels.
  - Tabs vacías muestran empty state contextual.
  - Badge `0` en gris vs `n` en color.
  - Slug inválido en URL → fallback a default sin error.
- Confirmar que `rent-card` sigue mostrando los botones correctos para cada combinación rol/status.

---

## Archivos modificados / creados

| Tipo | Path |
|---|---|
| M | `models/.../enums/RentStatus.java` |
| A | `persistence/src/main/resources/db/migration/V9__add_payment_acceptance_expired_status.sql` |
| M | `persistence/src/test/resources/schema.sql` |
| M | `persistence-contracts/.../RentDao.java` |
| M | `persistence/.../RentJdbcDao.java` |
| M | `persistence/.../RentJdbcDaoTest.java` |
| A | `service-contracts/.../dashboard/RenterTab.java` |
| A | `service-contracts/.../dashboard/ProviderTab.java` |
| A | `service-contracts/.../dashboard/RejectedSubTab.java` |
| M | `service-contracts/.../RentService.java` |
| M | `services/.../RentServiceImpl.java` |
| M | `services/.../RentServiceImplTest.java` |
| M | `webapp/.../controller/DashboardController.java` |
| A | `webapp/src/main/webapp/WEB-INF/tags/tabs.tag` |
| A | `webapp/src/main/webapp/WEB-INF/tags/rent-tabs.tag` |
| M | `webapp/src/main/webapp/WEB-INF/views/dashboard/rents-list.jsp` |
| A | `webapp/src/main/webapp/css/tabs.css` (+ include en `head.jsp` o JSP) |
| M | `webapp/src/main/resources/i18n/messages.properties` |
| M | `webapp/src/main/resources/i18n/messages_en.properties` |
| M | `webapp/src/main/resources/i18n/messages_fr.properties` |

---

## Notas sobre el enum (revisión solicitada)

El enum actual está **funcionalmente correcto** pero tiene espacio para mejoras:

1. **Nombres ambiguos:** `PAYMENT_CANCELLED` no comunica que es "rechazado por el provider" vs "cancelado por el renter". Solución elegida: dejar el `name()` (data en BD) y solo cambiar `displayName`.
2. **Comentarios débiles:** `//Tuvo la culpa el renter/provider` no es semántico. Reemplazar por helpers (`isRejected()`, `isExpired()`, `isFinal()`).
3. **Tres estados de "expirado":** `EXPIRED`, `PAYMENT_EXPIRED`, `PAYMENT_ACCEPTANCE_EXPIRED`. Los tres caben en la misma tab visualmente, pero conceptualmente cubren tres timeouts distintos. Es defendible mantenerlos separados para auditoría/email diferenciado, aunque para la UI se agrupan.
4. **Falta autoexpiración:** la pieza que dispara la transición a `PAYMENT_ACCEPTANCE_EXPIRED` queda fuera de scope (TODO posterior, p. ej. cron o lazy on-page-load).

Si en el futuro se quiere simplificar, los candidatos a fusión serían `EXPIRED + PAYMENT_EXPIRED` (ambos significan "se venció el plazo"), pero requiere análisis de qué tan diferenciados están los flujos que los disparan.
