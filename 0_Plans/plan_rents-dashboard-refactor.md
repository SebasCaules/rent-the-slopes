# Plan — Refactor de filtros y layout del dashboard de reservas

## Contexto

Vistas afectadas: `dashboard/my-rents` (renter) y `dashboard/my-products-rents` (provider). Ambas comparten:

- Controller: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java`
- Vista: `webapp/src/main/webapp/WEB-INF/views/dashboard/rents-list.jsp`
- Sidebar: `webapp/src/main/webapp/WEB-INF/tags/rent-tabs.tag`
- Card: `webapp/src/main/webapp/WEB-INF/tags/rent-card.tag`
- DTO sidebar: `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/SidebarNode.java`
- i18n: `webapp/src/main/resources/i18n/messages*.properties`

## Objetivo

1. Aplanar el sidebar: dejar **4 filtros leaf** (Activas, Finalizadas, Caducadas, Rechazadas) sin subitems ni subgroups.
2. Cuando el filtro activo es **Activas**, mostrar **una sola pantalla con 3 filas** segmentadas por sub-estado: Por aceptar / Esperando comprobante / Revisar comprobante.
3. Para los demás filtros, **grilla normal** + **banner informativo** en cada card que indique el sub-estado real (ej. "Pago expirado", "Rechazada por dueño") para distinguir dentro del filtro.

## Diseño

### Sidebar (rent-tabs.tag + DashboardController)

**Mapping nuevo (slug del filtro → set de RentStatus):**

| Slug filtro | RentStatus cubiertos |
|---|---|
| `activas` | PENDING, APPROVED, PAYMENT_PENDING |
| `finalizadas` | PAYMENT_ACCEPTED |
| `caducadas` | EXPIRED, PAYMENT_EXPIRED, PAYMENT_ACCEPTANCE_EXPIRED |
| `rechazadas` | REJECTED, CANCELLED, PAYMENT_CANCELLED |

**Comportamiento de selección: mutuamente excluyente** (radio-style). Razón: el filtro "Activas" cambia el layout de la pantalla (3 filas) vs. el resto (grilla). Multi-select volvía la UI ambigua.

- Default (sin filtro en URL) → **Activas** seleccionado implícitamente.
- Click en otra pestaña → reemplaza la selección.
- El sidebar pasa de checkboxes con jerarquía a un **stack de chips/pills** (estilo segmented control vertical).

### Controller

`DashboardController` se simplifica drásticamente:

- Borrar `ACTIVAS`, `CADUCADAS`, `RECHAZADAS` como `List<RentStatus>` privados → mover a un **enum nuevo `RentFilterTab`** (en `webapp/dto/`) con: slug, set de `RentStatus`, label code.
- Borrar `buildActivas`, `buildCerradas`, `aggregateNode`, `leaf`, `leaves`, `parseFilters`, `joinSlugs`, etc.
- `parseFilters(String)` → devuelve un `RentFilterTab` (default `ACTIVAS`).
- En vez de `List<SidebarNode>` con árboles, expone una `List<RentFilterTab>` con su contador agregado.
- Si el tab elegido es `ACTIVAS`, agrupa los rents por sub-estado en un `Map<RentStatus, List<RentData>>` y expone:
  - `activeGroups` con orden fijo: PENDING, APPROVED, PAYMENT_PENDING.
  - Atributo `selectedTab = "activas"` para que la JSP elija el layout.

### Vista (rents-list.jsp)

- `<paw:rent-tabs>` deja de recibir un árbol; recibe la `List<RentFilterTab>` ya armada y el slug seleccionado.
- En `dashboard-results`:
  - Si `selectedTab == 'activas'` → renderizar **3 filas** (cada una con título + grilla de cards). Si una fila no tiene rents, mostrar un placeholder vacío sutil ("No hay reservas por aceptar", etc.) o esconderla (a confirmar).
  - Si no → grilla actual.

### Card (rent-card.tag)

- Para estados terminales (Finalizadas/Caducadas/Rechazadas), pintar un **banner superior** dentro del card con:
  - Icono + texto del sub-estado (`rentCard.banner.${slug}.${role}`).
  - Color por categoría: verde (success) para Finalizada, ámbar (muted/warning) para Caducadas, rojo (danger) para Rechazadas.
- Quitar el `rent-card__info` actual al pie (que mostraba el outcome) para no duplicar — para terminales el banner reemplaza ese chip.
- Para Activas, el card sigue mostrando los CTAs (aceptar/rechazar, subir comprobante, revisar comprobante) o el chip "esperando" según rol/estado, igual que hoy.

### i18n

Agregar/renombrar:
- `dashboard.rents.tab.activas`, `.finalizadas`, `.caducadas`, `.rechazadas` (renter).
- `dashboard.received.tab.activas`, `.finalizadas`, `.caducadas`, `.rechazadas` (provider).
- `dashboard.rents.row.pending`, `.approved`, `.paymentPending` (títulos de las 3 filas en activas, renter).
- `dashboard.received.row.pending`, `.approved`, `.paymentPending` (provider).
- `rentCard.banner.{slug}.{role}` para los 7 estados terminales (3 caducadas + 3 rechazadas + 1 finalizada).
- En 3 idiomas: `messages.properties` (es), `messages_en.properties`, `messages_fr.properties`.

Las claves viejas que quedan huérfanas (`dashboard.rents.section.cerradas`, `dashboard.rents.subgroup.caducadas`, etc.) se eliminan.

## Pasos de ejecución

1. **Mensajes i18n** — agregar nuevas keys en es/en/fr; eliminar las huérfanas al final.
2. **Models DTO**: crear `RentFilterTab.java` (enum) en `webapp/dto/`.
3. **Controller**: reescribir `DashboardController` con la lógica nueva (parse single tab, agrupación por sub-estado para activas, contadores por tab).
4. **rent-tabs.tag**: simplificar a una lista de pills (un único form, radio o links). Borrar la lógica de select-all, indeterminate, expand/collapse.
5. **rents-list.jsp**: renderizar layout 3-filas si `selectedTab == 'activas'`; grilla en el resto.
6. **rent-card.tag**: introducir el banner superior para terminales; eliminar chip de outcome al pie.
7. **CSS**: agregar reglas para `.rent-card__banner--success/warning/danger` y `.dashboard-row` (título + grilla de la fila). Reusar tokens existentes.
8. **Smoke test manual** con `mvn jetty:run`: seed de reservas en cada estado y validar las 4 pestañas y ambos roles.
9. **i18n cleanup** + `mvn compile` + `mvn test`.

## Riesgos / cosas a mirar

- **Compatibilidad de URL**: usuarios con bookmarks tipo `?filter=pending` ya no resuelven a un filtro válido. El nuevo `parseFilters` cae a default (Activas) ante slug desconocido — sin error, pero pierden contexto. Aceptable porque la entrega 1 todavía no salió.
- **Banner en `Finalizadas`**: como cubre solo PAYMENT_ACCEPTED, técnicamente no necesita "distinguir subcategorías"; igual ponemos banner verde "Reserva concretada" para coherencia visual con las otras pestañas terminales.
- **Filas vacías en Activas**: si el provider no tiene ninguna `PENDING`, la fila "Por aceptar" queda vacía. Decisión: mostrarla siempre con un mensaje sutil de vacío para que el usuario entienda la estructura. Se puede esconder si queda visualmente cargado.
- **`rent-card__info` duplicado**: para activas (no terminales) el chip "esperando aprobación / esperando comprobante" sigue al pie del card como hoy; el banner solo aparece para terminales.