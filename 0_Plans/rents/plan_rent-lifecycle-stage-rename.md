# Plan: Renombrar etapas del ciclo de vida del rent + agregar etapa "Finalizada"

## Objetivo

Sacar la ambigüedad **"Aprobada" / "Confirmada"** en la barra de progreso de `/rents/{id}` y agregar una
etapa de cierre explícita. El ciclo pasa de 5 a **6 etapas**:

```
Solicitud → Aceptada → Pago → En alquiler → Devolución → Finalizada
```

- **"Aprobada" → "Aceptada"** (nodo 2): evita confundirse con "Confirmada".
- **"Confirmada" → "En alquiler"** (nodo 4): describe el período activo del alquiler mucho mejor.
- **"Finalizada" (nodo 6, NUEVO)**: etapa de cierre. En su panel, mensaje de que **opcionalmente** se
  puede dejar una reseña.

Es un cambio **display-only**: NO se tocan los valores del enum `RentStatus`, ni la BD, ni los slugs.

---

## Estado actual

`computeProgressBar(RentStatus)` (en `RentServiceImpl`) produce **5 nodos (n1–n5) + 4 conectores (c1–c4)**.
Mapeo actual de los nodos a estados:

| Nodo | Label (`manage.progress.stepN`) | Estado que lo activa |
|---|---|---|
| n1 | `Solicitud` | PENDING |
| n2 | `Aprobada` | APPROVED |
| n3 | `Pago` | PAYMENT_PENDING |
| n4 | `Confirmada` | PAYMENT_ACCEPTED (alquiler en curso) |
| n5 | `Devolución` | RETURN_PENDING (ACTIVE) → RETURNED (DONE) |

**Problema 1 — ambigüedad:** "Aprobada" (n2) y "Confirmada" (n4) suenan a lo mismo.
**Problema 2 — sin cierre:** `RETURNED` solo marca n5 (Devolución) como DONE; no hay una etapa
"Finalizada" propia. El happy path "termina" en Devolución.

La barra se renderiza **hardcodeada para 5 nodos** en `webapp/WEB-INF/views/rent/manage.jsp`:
- `nodeState0..4` (de `view.progressNodes[0..4]`), `pConn1..4` (de `view.progressConnectors[0..3]`).
- 5 bloques `<!-- Step N -->` (botón/estático) + 4 conectores.
- `progressStep1..5` (labels), `tip1..5` (tooltips), paneles `step1..step5`, `activeStepIndex` 1–5.

---

## Estado deseado

`computeProgressBar` produce **6 nodos (n1–n6) + 5 conectores (c1–c5)**. Nuevo mapeo:

| Nodo | Label nuevo | Estado que lo activa |
|---|---|---|
| n1 | `Solicitud` | PENDING |
| n2 | **`Aceptada`** | APPROVED |
| n3 | `Pago` | PAYMENT_PENDING |
| n4 | **`En alquiler`** | PAYMENT_ACCEPTED |
| n5 | `Devolución` | RETURN_PENDING (ACTIVE) |
| n6 | **`Finalizada`** | RETURNED (ACTIVE/DONE) |

Re-mapeo de estados terminales/error sobre 6 nodos:

| Estado | n1 | n2 | n3 | n4 | n5 | n6 | nodo ERROR |
|---|---|---|---|---|---|---|---|
| PENDING | ACTIVE | – | – | – | – | – | — |
| APPROVED | DONE | ACTIVE | – | – | – | – | — |
| PAYMENT_PENDING | DONE | DONE | ACTIVE | – | – | – | — |
| PAYMENT_ACCEPTED | DONE | DONE | DONE | ACTIVE | – | – | — |
| RETURN_PENDING | DONE | DONE | DONE | DONE | ACTIVE | – | — |
| **RETURNED** | DONE | DONE | DONE | DONE | DONE | **DONE** | — |
| REJECTED | DONE | **ERROR** | – | – | – | – | n2 |
| CANCELLED | DONE | DONE | **ERROR** | – | – | – | n3 |
| PAYMENT_CANCELLED / PAYMENT_EXPIRED / PAYMENT_ACCEPTANCE_EXPIRED / EXPIRED | DONE | DONE | DONE | **ERROR** | – | – | n4 |
| RETURN_LATE | DONE | DONE | DONE | DONE | **ERROR** | – | n5 |

> Nota: `RETURNED` ahora marca n5 (Devolución) DONE + c5 + n6 (Finalizada) DONE. El `activeStepIndex`
> para RETURNED pasa a ser **6** (hoy "otherwise" → 5).

---

## Decisiones a confirmar (no bloquean, pero revisá)

1. **Wording nodo 4: "En alquiler".** Lo pediste explícitamente ("describe el período activo muchísimo
   mejor"). Para el panel/tooltip se puede usar "Alquiler en curso" (más descriptivo). ✅ asumido.
2. **Badges de estado (`enum.rent-status.*`) quedan fuera de scope.** La ambigüedad está en la barra de
   progreso, no en los badges (`Aprobado` / `Pago aceptado` son precisos para lo que son). Si querés
   alinear los badges también (ej. `approved` → "Aceptada"), se agrega — avisá.
3. **Sin tocar enum / BD / slugs.** `RentStatus` y sus `slug` quedan igual; cambio puramente de
   presentación. ✅ asumido.
4. **Textos exactos del panel "Finalizada" y de la reseña opcional**: propuestos abajo (§ i18n). Ajustables.

---

## Cambios por capa (orden de implementación)

### F1 — Modelo de progreso + `computeProgressBar` (`services`)

**`RentServiceImpl.computeProgressBar`** — pasar de 5 nodos/4 conectores a **6 nodos/5 conectores**:
- Agregar `n6` y `c5` (inicializados en `FUTURE` / `false`).
- Agregar el `case RETURNED` el cierre del nodo 6 (n5 DONE, c5 true, n6 DONE/ACTIVE).
- Revisar cada `case` según la tabla de arriba.
- `return new ProgressBar(Arrays.asList(n1..n6), Arrays.asList(c1..c5));`

> `ProgressBar` (record/clase interna): si valida tamaños, ampliar. `RentManageView` expone
> `progressNodes`/`progressConnectors` como `List<...>` → **no cambia su firma**, solo llegan listas de 6/5.

### F2 — `RentManageView` (`service-contracts`)

Sin cambios de firma: ya recibe `List<ProgressNodeState> nodes` y `List<Boolean> connectors`. Verificar
que no haya asserts de tamaño fijo (5/4).

### F3 — Barra de progreso en `manage.jsp` (`webapp`)

- **Variables de estado de nodos/conectores:** agregar `nodeState5` (`${view.progressNodes[5]}`) y el
  derivado `pStep6`; agregar `pConn5` (`${view.progressConnectors[4]}`).
- **Markup:** agregar **un 5º conector** + un **6º bloque `<!-- Step 6: Finalizada -->`** clonando el patrón
  de los pasos existentes (botón selectable / div estático, ícono check/x/número `6`, label
  `${progressStep6}`, tooltip `tip6`, `data-panel-target="step6"`, `aria-selected` por
  `activeStepIndex == 6`).
- **Labels:** declarar `progressStep6` (`<spring:message code="manage.progress.step6" .../>`) y cambiar los
  valores i18n de step2/step4 (§ i18n). `progressStep1..5` ya existen.
- **`activeStepIndex`:** extender a 6:
  - `pStep5 == 'active' or error` → 5
  - `pStep6 == 'active' or done` → 6 (RETURNED)
  - revisar el `otherwise`.

### F4 — Paneles de paso (`manage.jsp`) — separar Devolución de Finalizada

Hoy el panel del paso final está sobrecargado (`step4.panel.title=Resultado final` cubre PAYMENT_ACCEPTED
activo **y** estados terminales; `step5.panel.returned` el retorno). Con 6 nodos hay que:

- **Panel n5 (Devolución):** estado RETURN_PENDING (acción de confirmar devolución, ya existe en
  `rent-action-panel.tag`).
- **Panel n6 (Finalizada):** estado RETURNED → **nuevo panel de cierre** con:
  - título "Alquiler finalizado",
  - el **CTA/recordatorio de reseña opcional** (reusar el `canReview` + `manage.step.*.review_cta` que ya
    existen para el renter; mostrar el texto "podés dejar una reseña" de forma opcional, no obligatoria).
- Mantener el ruteo de estados terminales (REJECTED/CANCELLED/PAYMENT_*) a su panel de error correspondiente
  (n2/n3/n4), sin romper los textos `manage.step*.panel.*` actuales.

> Esta es la fase con más detalle de UI; al implementar, revisar `step1Selectable..step5Selectable` y
> agregar `step6Selectable`, y el `<c:if test="${stepNSelectable}">` de cada panel.

### F5 — Tooltips (`manage.jsp`)

Agregar el bloque de `tip6` (RETURNED → `manage.progress.tip.step6.*`). Revisar que los `tipN` de los pasos
renombrados sigan coherentes (no hace falta tocar las keys de tooltip salvo agregar step6).

### F6 — i18n (3 idiomas) — ver § detalle abajo

### F7 — Tests (`services`)

`RentServiceImplTest` (o un test dedicado de `computeProgressBar` si se expone): cubrir el tamaño y el
contenido de `progressNodes`/`progressConnectors` para:
- RETURN_PENDING (n5 ACTIVE, n6 FUTURE, 6 nodos / 5 conectores),
- RETURNED (n5 DONE, c5 true, n6 DONE, activeStepIndex 6),
- un terminal de pago (n4 ERROR) y RETURN_LATE (n5 ERROR), confirmando 6 nodos.
Assertions sobre el valor de retorno (sin `verify`).

---

## i18n — claves y valores (es / en / fr)

### Renombres (claves existentes)

| Clave | es (actual → nuevo) | en (actual → nuevo) | fr (actual → nuevo) |
|---|---|---|---|
| `manage.progress.step2` | Aprobada → **Aceptada** | Approved → **Accepted** | Approuvé → **Acceptée** |
| `manage.progress.step4` | Confirmada → **En alquiler** | Confirmed → **Rented** | Confirmé → **En location** |

### Claves nuevas

| Clave | es | en | fr |
|---|---|---|---|
| `manage.progress.step6` | `Finalizada` | `Completed` | `Terminée` |
| `manage.progress.tip.step6.provider` | `El alquiler finalizó.` | `The rental is complete.` | `La location est terminée.` |
| `manage.progress.tip.step6.renter` | `¡Listo! Tu alquiler finalizó. Podés dejar una reseña si querés.` | `All done! Your rental is complete. You can leave a review if you'd like.` | `Terminé ! Votre location est finie. Vous pouvez laisser un avis si vous le souhaitez.` |
| `manage.step6.panel.title` | `Alquiler finalizado` | `Rental completed` | `Location terminée` |
| `manage.step6.panel.body` | `¡Listo! El alquiler se completó. Si querés, podés dejar una reseña sobre tu experiencia — es opcional.` | `All done! The rental is complete. If you'd like, you can leave a review of your experience — it's optional.` | `Terminé ! La location est complète. Si vous le souhaitez, vous pouvez laisser un avis sur votre expérience — c'est facultatif.` |

> `messages_es.properties` hereda del default `messages.properties` (ambos español) — agregar las claves en
> `messages.properties` (default) + `messages_en` + `messages_fr`. Mantener `messages_es.properties`
> presente aunque vacío (convención del equipo). El CTA de reseña ya existe
> (`manage.step4.panel.review_cta=Dejar review` / `Leave a review`); reusarlo en el panel Finalizada para el
> botón, y el `manage.step6.panel.body` para el texto "opcional".

---

## Archivos tocados

| Módulo | Archivo | Cambio |
|---|---|---|
| `services` | `RentServiceImpl.java` | `computeProgressBar`: 6 nodos / 5 conectores + re-mapeo |
| `services/test` | `RentServiceImplTest.java` | tests de `computeProgressBar` para los nuevos nodos |
| `webapp/views` | `rent/manage.jsp` | nodo 6 + conector 5 + `nodeState5`/`pStep6`/`pConn5`; `activeStepIndex` 1–6; panel Finalizada; tooltip step6; labels |
| `webapp/i18n` | `messages.properties`, `messages_en.properties`, `messages_fr.properties` | rename step2/step4 + claves nuevas step6/panel/tooltip |

> Sin cambios en `models` (enum `RentStatus`), persistence, migraciones ni `schema.sql`.

---

## No se hace en este plan

- No se renombran los valores del enum `RentStatus` ni sus `slug` (display-only).
- No se tocan los badges de estado (`enum.rent-status.*`) — salvo que se confirme la decisión §2.
- No se cambia la lógica de transición de estados ni el dashboard (`my-rents` / `my-products-rents`); solo
  la barra de progreso + paneles de la vista de gestión.
- No se agrega obligatoriedad de reseña: el cierre solo **ofrece** dejar una reseña (opcional).
