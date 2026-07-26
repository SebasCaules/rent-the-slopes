# Plan: Actualizar los mensajes descriptivos de etapa en la vista de gestión de un rent

## Objetivo

En `/rents/{id}` (vista "Gestionar solicitud"), el texto que describe la etapa actual quedó
**desactualizado** en varios lugares: el encabezado no cambia por etapa, y algunos mensajes predan el flujo
de pago (cash/transferencia) y el de pickup spots. Este plan los audita y los actualiza, en **es/en/fr**.

Es un cambio **display-only** (i18n + un poco de lógica de selección en el JSP). No toca estados, BD ni
transiciones.

---

## Hallazgo: sí, hay mensajes desactualizados

### 1. (PRINCIPAL) Título + subtítulo NO son por-etapa

`manage.jsp` (líneas ~264-274) elige título/subtítulo **solo por rol** (provider/renter) o `historical`,
**no por estado**:

```jsp
<c:set var="manageSubtitleKey"
       value="${view.viewerProvider ? 'manage.subtitle.provider' : 'manage.subtitle.renter'}"/>
```

- `manage.subtitle.provider` = *"Revisá los datos del/de la interesado/a y decidí si **aceptás o rechazás** la reserva."*

Ese texto **solo aplica a PENDING**. Pero se muestra igual cuando el rent está **APPROVED**,
**PAYMENT_PENDING**, **PAYMENT_ACCEPTED** o **RETURN_PENDING** → el encabezado dice "decidí si aceptás o
rechazás" cuando esa decisión ya pasó hace rato. **Desactualizado / engañoso.**

> El título `manage.title` = "Gestionar solicitud" también queda raro en etapas avanzadas (ya no es una
> "solicitud", es un alquiler en curso). Decisión abajo.

### 2. Mensajes que predan el flujo de pago y de pickup spots

| Clave | Texto actual | Problema |
|---|---|---|
| `manage.action.info` (PENDING provider) | "Si aceptás, **coordina la entrega** con el arrendatario por email. Si rechazás, se le avisará automáticamente." | Después de aceptar el **siguiente paso es el PAGO**, no la entrega. Además "coordinar la entrega por email" ignora que el inquilino ya **eligió un punto de retiro**. |
| `manage.confirm.accept.message` | "...Luego deberás **contactarlo para coordinar la entrega**." | Mismo: tras aceptar viene el pago, no la entrega. |
| `manage.result.accepted.contact` | "El arrendatario fue notificado. **Contactate para coordinar la entrega**:" | Igual: implica que la entrega es lo siguiente, salteando el pago. |

> Estos mensajes son de la época anterior al flujo de pago (Issue #10 CBU/comprobante) y al de pickup spots.

### 3. (Menor / enhancement) El pickup spot no se menciona en ninguna descripción de etapa

Ninguno de los textos de etapa referencia el **punto de retiro elegido**, aunque ya se muestra como tarjeta
aparte (fix reciente). Opcional: alinear el wording de "coordinar entrega" para que mencione el punto de
retiro.

### Lo que SÍ está OK (no tocar)

- Las **status cards** por estado en `rent-action-panel.tag` (APPROVED → "Esperando que el arrendatario
  confirme el pago", PAYMENT_ACCEPTED → "El pago fue confirmado…", etc.) describen bien cada etapa.
- Las variantes `.cash` / `.noCbu` del flujo de pago (renter y provider) ya contemplan cash vs transferencia.
- Los tooltips `manage.progress.tip.*` son en general correctos.

---

## Decisiones (confirmadas)

1. **Subtítulo: GENÉRICO**, válido en todas las etapas (opción B). Reescribir `manage.subtitle.provider` a
   algo neutro (`manage.subtitle.renter` ya es neutro ✓). Sin lógica por estado en el JSP.
2. **Título: "Gestionar reserva"** (reemplaza "Gestionar solicitud"; aplica bien a todas las etapas).
3. **Mencionar el punto de retiro: SÍ**, en los textos de "coordinar entrega" — pero **condicional**: solo
   cuando el rent tiene un spot elegido (`not empty view.selectedPickupSpot`). Los rents viejos
   (`selectedPickupSpot == null`) mantienen el wording genérico, para no referenciar un punto de retiro que
   no existe. Requiere un pequeño `<c:choose>` en el JSP (ver F2).

---

## Cambios por capa

### F1 — i18n (`messages.properties`, `messages_en.properties`, `messages_fr.properties`)

**Reescrituras** (3 idiomas):

| Clave | Propuesto (es) |
|---|---|
| `manage.title` | `Gestionar reserva` *(decisión §2)* |
| `manage.subtitle.provider` | `Gestioná esta reserva y completá los pasos cuando corresponda.` *(opción B)* |
| `manage.action.info` | `Si aceptás, el arrendatario deberá completar el pago para confirmar la reserva. Si rechazás, se le avisará automáticamente.` |
| `manage.confirm.accept.message` | `¿Confirmás que querés aceptar la reserva? El arrendatario recibirá un email y deberá completar el pago para confirmar la reserva.` |
| `manage.result.accepted.contact` | `El arrendatario fue notificado. Cuando complete el pago vas a poder coordinar la entrega:` |

EN (propuesto):

| Clave | en |
|---|---|
| `manage.title` | `Manage booking` |
| `manage.subtitle.provider` | `Manage this booking and complete each step when it applies.` |
| `manage.action.info` | `If you accept, the renter will need to complete payment to confirm the booking. If you reject, they'll be notified automatically.` |
| `manage.confirm.accept.message` | `Accept this booking? The renter will get an email and must complete payment to confirm it.` |
| `manage.result.accepted.contact` | `The renter was notified. Once they complete payment you'll be able to coordinate the handoff:` |

FR (propuesto):

| Clave | fr |
|---|---|
| `manage.title` | `Gérer la réservation` |
| `manage.subtitle.provider` | `Gérez cette réservation et complétez chaque étape le moment venu.` |
| `manage.action.info` | `Si vous acceptez, le locataire devra effectuer le paiement pour confirmer la réservation. Si vous refusez, il sera notifié automatiquement.` |
| `manage.confirm.accept.message` | `Accepter cette réservation ? Le locataire recevra un e-mail et devra payer pour la confirmer.` |
| `manage.result.accepted.contact` | `Le locataire a été notifié. Une fois le paiement effectué, vous pourrez organiser la remise :` |

**Mención condicional del punto de retiro (decisión §3).** En los textos de "coordinar entrega", agregar una
variante `.withSpot` que se usa **solo cuando `not empty view.selectedPickupSpot`**; si no, se usa la clave
genérica (rents viejos sin spot). Claves afectadas: `manage.result.accepted.contact` (post-aceptación) y
`manage.provider.status.payment_accepted.body` (PAYMENT_ACCEPTED, donde realmente se coordina la entrega).

| Clave (nueva, `.withSpot`) | es | en | fr |
|---|---|---|---|
| `manage.result.accepted.contact.withSpot` | `El arrendatario fue notificado. Cuando complete el pago vas a coordinar la entrega en el punto de retiro que eligió:` | `The renter was notified. Once they complete payment you'll coordinate the handoff at the pickup spot they chose:` | `Le locataire a été notifié. Une fois le paiement effectué, vous organiserez la remise au point de retrait qu'il a choisi :` |
| `manage.provider.status.payment_accepted.body.withSpot` | `El pago fue confirmado. Coordiná la entrega con el arrendatario en el punto de retiro elegido.` | `Payment confirmed. Coordinate the handoff with the renter at the chosen pickup spot.` | `Paiement confirmé. Organisez la remise avec le locataire au point de retrait choisi.` |

> Las claves genéricas correspondientes (`manage.result.accepted.contact`,
> `manage.provider.status.payment_accepted.body`) se conservan para los rents sin spot.

### F2 — `webapp/WEB-INF/views/rent/manage.jsp` + `rent-action-panel.tag`

- **Subtítulo (opción B):** **no requiere lógica nueva** — solo cambian los valores i18n de
  `manage.subtitle.provider` (y `manage.title`). El `<c:set var="manageSubtitleKey" ...>` existente se deja
  como está.
- **Mención del pickup spot (condicional):** en los dos puntos donde se renderiza un texto de "coordinar
  entrega", envolver con un `<c:choose>`:
  ```jsp
  <c:choose>
    <c:when test="${not empty view.selectedPickupSpot}">
      <spring:message code="manage.provider.status.payment_accepted.body.withSpot"/>
    </c:when>
    <c:otherwise>
      <spring:message code="manage.provider.status.payment_accepted.body"/>
    </c:otherwise>
  </c:choose>
  ```
  - `manage.result.accepted.contact` se renderiza en `manage.jsp` (panel de resultado de aceptación).
  - `manage.provider.status.payment_accepted.body` se renderiza en `rent-action-panel.tag` (bloque
    PAYMENT_ACCEPTED del provider). El tag ya recibe `selectedPickupSpot` como atributo → usar
    `${not empty selectedPickupSpot}` ahí.

### F3 — Revisión final (sin tests automáticos)

Esto es i18n/JSP — no hay tests unitarios. Verificación manual:
- Abrir un rent en cada estado (PENDING, APPROVED, PAYMENT_PENDING, PAYMENT_ACCEPTED, RETURN_PENDING,
  terminal) como provider y como renter, y confirmar que título/subtítulo y mensajes describen la etapa real.

---

## Archivos tocados

| Módulo | Archivo | Cambio |
|---|---|---|
| `webapp/i18n` | `messages.properties`, `messages_en.properties`, `messages_fr.properties` | reescritura de `manage.title`, `manage.subtitle.provider`, `manage.action.info`, `manage.confirm.accept.message`, `manage.result.accepted.contact` + 2 claves nuevas `.withSpot` (`manage.result.accepted.contact.withSpot`, `manage.provider.status.payment_accepted.body.withSpot`) |
| `webapp/views` | `rent/manage.jsp` | `<c:choose>` por `not empty view.selectedPickupSpot` en el texto de resultado de aceptación (subtítulo no cambia: opción B es solo i18n) |
| `webapp/tags` | `rent-action-panel.tag` | `<c:choose>` por `not empty selectedPickupSpot` en el body del bloque PAYMENT_ACCEPTED del provider |

---

## Relación con otros planes

- **`plan_rent-lifecycle-stage-rename.md`** (Aprobada→Aceptada, Confirmada→En alquiler, + nodo "Finalizada"):
  toca las **mismas** keys del área `manage.*`. **Coordinar:** conviene implementar ambos en la misma pasada
  para no editar `messages*.properties` dos veces y mantener consistencia de wording (ej. "En alquiler"
  debería aparigual en la barra y en cualquier descripción de esa etapa).

---

## No se hace en este plan

- No se tocan estados, transiciones, enum `RentStatus`, BD ni migraciones.
- No se reescriben las status cards por estado (ya están correctas), **salvo** el body de PAYMENT_ACCEPTED
  del provider, que recibe la variante condicional `.withSpot` (decisión §3).
- No se agrega obligatoriedad de nada; solo se corrige el texto descriptivo.
