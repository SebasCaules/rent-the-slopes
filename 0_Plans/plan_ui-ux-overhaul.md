# Plan: UI/UX Overhaul — Sprint 2
> Consultor: Senior UX/UI Designer & Frontend Architect  
> Fecha: 2026-04-23

---

## Alcance

5 áreas de mejora, 7 fases de implementación:

1. **Mis Publicaciones** — dropdown 3 puntos + confirmación de pausa
2. **Mis Reservas / Reservas Recibidas** — jerarquía tipográfica + status chips de alquiler
3. **Gestionar Solicitud** — barra de progreso horizontal con nodos
4. **Mailing** — reescribir los 6 templates transaccionales
5. **Cross-cutting** — CSS, i18n, reutilización de tags

---

## Decisiones de diseño

| Ítem | Decisión | Razonamiento |
|---|---|---|
| Dropdown 3 puntos | Solo restyling (mismos items: Ver + Eliminar) | Confirmado por usuario. Se aplican clases del design system. |
| Confirmación pausa | Modal (`confirm-modal.tag`) — solo al pausar | Consistencia con el patrón delete existente. Activar no requiere confirmación. |
| Progress bar branching | Happy path siempre (4 nodos fijos), terminales como nodo roto | El usuario siempre ve los 4 pasos; los estados muertos se marcan con error en su posición. |
| Rent status badges | Forma rectangular (6px) + icono BI de prefijo | Diferencia forma Y contenido vs product badges (pills sin icono). |
| Tipografía secciones | `paw:h2` → `paw:h3` solo en `rents-list.jsp` | Scoped, no afecta otras páginas. h3=1.5rem vs h1=2.5rem establece jerarquía clara. |
| Emails | Reescribir los 6 templates existentes (sin agregar triggers nuevos) | Confirmado por usuario. |

---

## Fase 1 — CSS: nuevas clases de componentes

**Archivo:** `webapp/src/main/webapp/css/components.css`

### 1.1 Dropdown de product-card

Nueva clase `.pc-dropdown-menu` (independiente del contexto `.navbar`):

```css
.pc-dropdown-menu {
  border-radius: 0.75rem;
  border: 1px solid var(--color-border);
  box-shadow: var(--shadow-card);
  background: var(--color-surface);
  padding: 0.4rem;
  min-width: 160px;
}
.pc-dropdown-menu .dropdown-item {
  color: var(--color-text);
  border-radius: 0.5rem;
  font-size: 0.875rem;
  font-weight: 500;
  padding: 0.45rem 0.75rem;
}
.pc-dropdown-menu .dropdown-item:hover,
.pc-dropdown-menu .dropdown-item:focus {
  background: var(--color-surface-muted);
  color: var(--color-text);
}
.pc-dropdown-menu .dropdown-item--danger {
  color: var(--color-danger-text);
}
.pc-dropdown-menu .dropdown-item--danger:hover {
  background: var(--color-danger-soft);
}
```

El botón trigger cambia de `btn btn-sm btn-outline-secondary` a usar clases del design system con variante ghost/secondary.

### 1.2 Rent status badges (9 estados)

Forma rectangular (border-radius: 6px), siempre con icono BI inline. Clases:

| Estado | Modificador CSS | Color | Icono BI |
|---|---|---|---|
| PENDING | `rent-badge--pending` | Amber | `bi-hourglass-split` |
| APPROVED | `rent-badge--approved` | Cyan/blue | `bi-check-circle` |
| PAYMENT_PENDING | `rent-badge--payment-pending` | Orange | `bi-credit-card` |
| PAYMENT_ACCEPTED | `rent-badge--payment-accepted` | Green | `bi-check-circle-fill` |
| PAYMENT_CANCELLED | `rent-badge--payment-cancelled` | Rose | `bi-x-circle` |
| PAYMENT_EXPIRED | `rent-badge--payment-expired` | Orange-red | `bi-clock-history` |
| REJECTED | `rent-badge--rejected` | Crimson | `bi-x-circle-fill` |
| CANCELLED | `rent-badge--cancelled` | Slate | `bi-slash-circle` |
| EXPIRED | `rent-badge--expired` | Purple-slate | `bi-archive` |

Base:
```css
.badge.rent-badge {
  display: inline-flex;
  align-items: center;
  gap: 0.3rem;
  padding: 0.25rem 0.55rem;
  border-radius: 6px;           /* rectangular — distinto de product-badge (999px) */
  font-size: 0.63rem;
  font-weight: 600;
  letter-spacing: 0.05em;
  text-transform: uppercase;
  line-height: 1;
  border: 1px solid transparent;
}
```

Dark mode: todas las variantes tienen overrides en `:root[data-theme="dark"]`.

### 1.3 Progress bar

```css
.rent-progress { ... }               /* flex row, full-width */
.rent-progress__step { ... }         /* nodo circular */
.rent-progress__step--done { ... }   /* verde, checkmark */
.rent-progress__step--active { ... } /* accent color, pulsing dot */
.rent-progress__step--error { ... }  /* rojo, X */
.rent-progress__step--future { ... } /* slate, desaturado */
.rent-progress__connector { ... }    /* línea horizontal */
.rent-progress__connector--done { ... } /* línea en color accent */
.rent-progress__label { ... }        /* texto debajo del nodo */
```

Responsive: en mobile los labels se achican, los nodos reducen tamaño.

---

## Fase 2 — rent-status-badge.tag

**Archivo:** `webapp/src/main/webapp/WEB-INF/tags/rent-status-badge.tag`

Reescribir completamente cubriendo los 9 estados de `RentStatus`. Cada rama de `c:choose` setea:
- `badgeModifier` → sufijo de clase CSS
- `badgeKey` → clave i18n para el label
- `badgeIcon` → clase Bootstrap Icons

HTML resultante:
```html
<span class="badge rent-badge rent-badge--${badgeModifier}">
  <i class="bi ${badgeIcon}" aria-hidden="true"></i>
  <c:out value="${badgeLabel}" />
</span>
```

El atributo `status` sigue siendo `type="ar.edu.itba.paw.models.enums.RentStatus"`.

---

## Fase 3 — Mis Publicaciones

### Archivos
- `webapp/src/main/webapp/WEB-INF/tags/product-card.tag`
- `webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp`

### 3.1 Dropdown restyling (product-card.tag)

Botón trigger:
```html
<!-- antes -->
<button class="btn btn-sm btn-outline-secondary" ...>

<!-- después -->
<button class="btn btn-custom btn-secondary-custom btn-sm-custom" ...>
```

Menú:
```html
<ul class="dropdown-menu dropdown-menu-end pc-dropdown-menu">
  <li>
    <a class="dropdown-item" href="${viewUrl}">
      <i class="bi bi-eye me-2"></i><c:out value="${pcViewText}"/>
    </a>
  </li>
  <c:if test="${publication.status.name() != 'DELETED'}">
    <li><hr class="dropdown-divider my-1"></li>
    <li>
      <button class="dropdown-item dropdown-item--danger" type="button"
              onclick="window.confirmDeleteProduct('${resolvedId}')">
        <i class="bi bi-trash me-2"></i><c:out value="${pcDeleteText}"/>
      </button>
    </li>
  </c:if>
</ul>
```

### 3.2 Pause confirmation (product-card.tag + products.jsp)

En `product-card.tag`: el toggle ACTIVE→PAUSED reemplaza su `onchange` inline por:
```js
onchange="window.confirmPauseProduct('${resolvedId}')"
```
El toggle PAUSED→ACTIVE conserva el submit inmediato (activar no requiere confirmación).

En `products.jsp` (fuera del loop, junto al delete-modal existente):
```jsp
<paw:confirm-modal modalId="pause-product-confirm-modal"
                   title="${mlPauseTitle}"
                   confirmText="${mlPauseConfirm}"
                   cancelText="${mlPauseCancel}" />
```

JS en `products.jsp`: igual patrón que el delete-modal. `confirmPauseProduct(id)` guarda el ID pendiente, el modal confirm-btn submitea `toggle-status-form-${id}`.

Antes de abrir el modal, se inyecta el cuerpo del mensaje y el icono de advertencia (igual que delete usa ícono trash + danger, pause usará ícono `bi-pause-circle` + warning amber).

---

## Fase 4 — rents-list.jsp: tipografía

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/dashboard/rents-list.jsp`

Las 3 apariciones de `<paw:h2>` para las secciones de estado:
```jsp
<!-- antes -->
<paw:h2 cssClass="mt-4 mb-3" text="${pendingTitle}"></paw:h2>
<paw:h2 cssClass="mt-4 mb-3" text="${activeTitle}"></paw:h2>
<paw:h2 cssClass="mt-4 mb-3" text="${closedTitle}"></paw:h2>

<!-- después -->
<paw:h3 cssClass="mt-4 mb-3" text="${pendingTitle}"></paw:h3>
<paw:h3 cssClass="mt-4 mb-3" text="${activeTitle}"></paw:h3>
<paw:h3 cssClass="mt-4 mb-3" text="${closedTitle}"></paw:h3>
```

Un solo cambio cubre ambas páginas (Mis Reservas + Reservas Recibidas comparten la misma vista).

---

## Fase 5 — manage.jsp: progress bar

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp`

### Mapeo estado → nodos

| RentStatus | Nodo 1 | Nodo 2 | Nodo 3 | Nodo 4 |
|---|---|---|---|---|
| PENDING | active | future | future | future |
| APPROVED | done | active | future | future |
| PAYMENT_PENDING | done | done | active | future |
| PAYMENT_ACCEPTED | done | done | done | done |
| EXPIRED | done | done | done | done |
| REJECTED | done | error | future | future |
| CANCELLED | done | done | error | future |
| PAYMENT_CANCELLED | done | done | done | error |
| PAYMENT_EXPIRED | done | done | done | error |

### Labels de los 4 pasos (i18n)

- Paso 1: `manage.progress.step1` = "Solicitud"
- Paso 2: `manage.progress.step2` = "Aprobada"
- Paso 3: `manage.progress.step3` = "Pago"
- Paso 4: `manage.progress.step4` = "Confirmada"

### Implementación JSP

```jsp
<%-- Determinar estado de cada nodo con c:choose --%>
<c:set var="step1" value="future"/>
<c:set var="step2" value="future"/>
<c:set var="step3" value="future"/>
<c:set var="step4" value="future"/>
<c:choose>
  <c:when test="${rentStatus == 'PENDING'}">
    <c:set var="step1" value="active"/>
  </c:when>
  <c:when test="${rentStatus == 'APPROVED'}">
    <c:set var="step1" value="done"/>
    <c:set var="step2" value="active"/>
  </c:when>
  <%-- ... etc --%>
</c:choose>
```

El bar se coloca **dentro de `<section class="section-secondary">`, antes del `<div class="container">`**, para que sea full-width visual pero respete el container en mobile.

---

## Fase 6 — EmailServiceImpl.java: reescribir 6 templates

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java`

### Principios para todos los templates

1. Saludo con nombre del destinatario (siempre que el parámetro esté disponible).
2. Bloque visual "¿Qué hacés ahora?" con el siguiente paso concreto según rol.
3. Tono: directo, humano, sin "este mensaje fue generado automáticamente" en el body principal.
4. Pie de página mínimo y honesto.

### Por template

| Método | Destinatario | Siguiente paso comunicado |
|---|---|---|
| `sendRentRequest` | Provider | "Entrá a Gestionar solicitud → revisá los datos → aceptá o rechazá." |
| `sendRentDecisionToRenter` (accepted) | Renter | "Entrá a Gestionar solicitud → copiá el CBU → subí el comprobante de pago." |
| `sendRentDecisionToRenter` (rejected) | Renter | "Lamentablemente esta vez no pudo ser. Podés buscar otras opciones en el catálogo." |
| `sendPaymentInitiated` | Provider | "Revisá el comprobante adjunto → si el pago es correcto, confirmalo en Gestionar solicitud." |
| `sendPaymentAccepted` | Renter | "¡Todo listo! Coordiná con el proveedor la forma de retirar el equipo." |
| `sendRentCancelled` | Ambas partes (actor-aware) | Provider cancela → renter: buscá alternativas. Renter cancela → provider: el slot quedó libre. |
| `sendPaymentCancelled` | Provider | "No necesitás hacer nada: la reserva volvió a Aprobada, esperando un nuevo comprobante." |

---

## Fase 7 — i18n

**Archivos:**
- `webapp/src/main/resources/i18n/messages.properties`
- `webapp/src/main/resources/i18n/messages_en.properties`
- `webapp/src/main/resources/i18n/messages_fr.properties`

### Keys nuevas

```properties
# --- Pausa de publicación (Fase 3) ---
myListings.pause.title=¿Pausar publicación?
myListings.pause.body=Esta publicación dejará de ser visible en el catálogo. Podés reactivarla cuando quieras.
myListings.pause.confirm=Sí, pausar
myListings.pause.cancel=Cancelar

# --- Rent status badges — estados faltantes (Fase 2) ---
rent.status.badge.payment-pending=Pago pendiente
rent.status.badge.payment-accepted=Pago confirmado
rent.status.badge.payment-cancelled=Pago cancelado
rent.status.badge.payment-expired=Pago expirado
rent.status.badge.expired=Finalizada

# --- Progress bar (Fase 5) ---
manage.progress.step1=Solicitud
manage.progress.step2=Aprobada
manage.progress.step3=Pago
manage.progress.step4=Confirmada
```

---

## Orden de ejecución

```
Fase 7 (i18n)           ← primero: los demás dependen de las keys
  ↓
Fase 1 (CSS)            ← base visual, luego se usa en todos
  ↓
Fase 2 (rent-badge tag)
Fase 3 (product-card + products.jsp)
Fase 4 (rents-list tipografía)
Fase 5 (manage progress bar)
  ↓
Fase 6 (emails)         ← independiente, puede ir en cualquier momento
```

---

## Archivos modificados (resumen)

| Archivo | Fases |
|---|---|
| `css/components.css` | 1 |
| `WEB-INF/tags/rent-status-badge.tag` | 2 |
| `WEB-INF/tags/product-card.tag` | 3 |
| `WEB-INF/views/my-listings/products.jsp` | 3 |
| `WEB-INF/views/dashboard/rents-list.jsp` | 4 |
| `WEB-INF/views/rent/manage.jsp` | 5 |
| `services/.../EmailServiceImpl.java` | 6 |
| `i18n/messages.properties` | 7 |
| `i18n/messages_en.properties` | 7 |
| `i18n/messages_fr.properties` | 7 |

**Ningún archivo nuevo.** Todo se integra en la infraestructura existente.

---

## Checklist PAW antes de entregar

- [ ] Sin scriptlets en JSPs
- [ ] `<c:out>` para todo texto de usuario
- [ ] `<c:url>` para todos los recursos estáticos
- [ ] `<spring:message>` para todos los textos visibles
- [ ] Dark mode: todas las clases CSS nuevas tienen overrides en `[data-theme="dark"]`
- [ ] Ownership no afectado (cambios son 100% presentación)
- [ ] No se agrega lógica de negocio a controllers ni vistas