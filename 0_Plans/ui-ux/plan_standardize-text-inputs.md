# Plan — Estandarización de text inputs (y selects) a los componentes canónicos

> Tipo: **Refactor (UI/UX)** · Branch: `product-views-locations` · Fecha: 2026-06-06
>
> Pedido del usuario: *"estandarizar todos los text input que encuentres; deben ser todos como el del modal de report product, con máximo de chars y un placeholder bien posicionado. Crear componentes `.tag` nuevas si hace falta. Que no quede nada sin estandarizar, y un paso más: buscar otros componentes que no estén estandarizados. Revisar TODOS los JSP. Lanzar agentes paralelizados."*

## 1. Referencia / "gold standard"

El input del **modal de report product** (`views/products/detail.jsp`, `reportProductForm`):
- Textarea con `maxlength="1000"`, `placeholder` (vía `<spring:message>`), label, `.publish-field` wrapper.
- El select de "razón" usa `.publish-field__control form-select` (raw).

El estándar destilado = **`.publish-field`** + **maxlength alineado al `@Size(max)` del form** + **placeholder bien posicionado (i18n)** + (textareas) **contador de caracteres**.

## 2. Componentes canónicos (YA EXISTEN — el trabajo es adopción, no inventar)

- **`<paw:text-input>`** (`tags/text-input.tag`): renderiza `.publish-field` (label + control + `<form:errors>`); soporta `textarea`, `password`, `type`, `maxlength`, `placeholder`, `readonly`, `disabled`, `step`, `min`, `cssClass`, `inputCssClass`, `modelAttribute`/`path`. Con `textarea=true` + `maxlength` agrega el **contador** (`char-counter.js` + `.publish-field__char-*` en `publish.css`, dark-mode incluido).
- **`<paw:dropdown>`** (`tags/dropdown.tag`): select canónico `.publish-field` + `.publish-select` + chevron. Modos: `modelAttribute`/`path` con `options`+`msgKeyPrefix` o `<form:options>`; modo HTML plano con `optionsMap`/`name`/`selected`; `placeholder`.

**Conclusión:** no se crea un tag nuevo (los dos cubren todos los casos). "Crear si hace falta" se resuelve confirmando que NO hace falta + extendiendo `text-input.tag` solo si aparece un gap real durante la migración.

## 3. Mapa de constraints (maxlength = `@Size(max)` exacto del form)

| Form | field | maxlength |
|---|---|---|
| RegisterForm | name/surname | 80 · email 255 · password 100 |
| ReportProductForm | comments | 1000 |
| ReviewForm | comment | 500 · ReviewReplyForm.reply 500 |
| PublishProductForm | title 120 · description 1000 · brand 80 |
| PickupSpotForm / NewPickupSpotFormEntry | description | 200 |
| CreateLocationForm / RequestLocationForm | cityName 100 · countryRegion 100 · slug 50 |
| InviteAdminForm | email | 255 |
| UpdateNameForm/UpdateSurnameForm | 80 · UpdateCbuForm.cbu 22 |
| AskProviderForm | question | 2000 (min 10) |
| ResolveReportForm / BulkResolveReportsForm / DeactivateUserForm | reason | 500 |
| ProviderResponseForm | response | 2000 (min 10) |

(Las constantes `DESCRIPTION_MAX_LENGTH=1000/200`, `COMMENT/REPLY_MAX_LENGTH=500` ya están en los forms. Los textareas normalizan CRLF→LF en el setter, alineados al maxlength del browser.)

## 4. Trabajo por archivo (partición para agentes paralelos — sin solapamiento)

**A migrar a `<paw:text-input>` / `<paw:dropdown>` (consolidación pura, mismo visual `.publish-field`):**

- `views/products/detail.jsp` — report modal: `comments` textarea → text-input (maxlength 1000, +counter), `reason` select → dropdown. **Preservar ids `reportComments`/`reportReason` y el JS de confirm-flow.**
- `views/admin/report-detail.jsp` — `question` textarea (2000), `reason` textarea (500), `resolution` select. Preservar ids `askQuestion`/`adminReason`/`resolutionField` (referenciados por JS de confirm).
- `views/admin/reports-by-product.jsp` — `reason` textarea (500), `resolution` select (`bulkReasonField`/`bulkResolutionField`).
- `views/admin/users.jsp` — `email` invite input (255), `reason` deactivate textarea (500).
- `views/admin/locations.jsp` — `cityName`/`countryRegion`/`slug` inputs (create), `slug` (edit, raw `name=`).
- `views/location/requestLocation.jsp` — `cityName`/`countryRegion` (100).
- `views/my-listings/report-respond.jsp` — `response` textarea (2000).
- `views/profile/pickup-spot-setup.jsp` + add-spot en `views/profile/index.jsp` — `description` (200) → text-input. (Time inputs quedan con time-wheel.)

**Contrato sólo (mantener skin bespoke, agregar lo que falte):**
- `views/rent/review.jsp` — `comment`: ya tiene maxlength+placeholder+counter (`.review-card-form__*`). ✔ dejar.
- `views/rent/manage.jsp` — `reply`: tiene maxlength+counter, **falta placeholder** → agregar placeholder i18n.
- `tags/product-details-fields.tag` — `newSpots[].description` (templates JS con `__INDEX__`, `data-field`): no son form-path puros → mantener raw, asegurar `maxlength="200"` + placeholder consistente.

**Fuera de scope (patrones deliberados / no son "text input con max chars"):**
- `profile` inline-edit `name`/`surname`/`cbu` (componente inline-edit con `data-original-value`, readonly toggle; ya tienen maxlength; placeholder N/A porque muestran el valor actual).
- Inputs `type=time` (time-wheel), `type=file` (image-upload), `type=number` price (digit-cap JS propio).
- Search inputs: `search-bar.tag` ya es el componente; `adminUserQuery` / my-listings search → consistencia mínima, sin forzar.

## 5. Reglas duras para los agentes (no negociables)

1. **No tocar** controllers/services/validators ni bindings: `modelAttribute`, `path`, `action`, ids referenciados por JS, `name=` de inputs.
2. **No tocar JS** ni la lógica de confirm-flows. Preservar todos los `id=` existentes.
3. `maxlength` = exactamente el `@Size(max)` de la tabla §3.
4. Placeholder por `<spring:message>` (reusar key existente si el campo ya tenía placeholder; si no, crear key nueva con convención `<contexto>.<campo>.placeholder`). Label por `<spring:message>`.
5. `<c:out>` para texto de usuario, `<c:url>` para URLs, sin scriptlets, **sin CSS inline ni `<style>`**.
6. **No editar** `messages*.properties` ni archivos `.css` (son shared → conflicto entre agentes). En su lugar, **devolver** en el mensaje final: (a) lista de keys i18n nuevas con `es` / `en` / `fr`, (b) cualquier necesidad de CSS.
7. Compilar mentalmente: el wrapper del tag ya trae `<form:errors>`, así que al migrar se elimina el `<form:errors>` raw para no duplicar.

## 6. Post-merge (lo hace el orquestador, secuencial)

- Agregar todas las keys i18n nuevas a `messages.properties` (es default), `messages_en.properties`, `messages_fr.properties`.
- Aplicar cualquier CSS reportado (archivo correcto según `docs/design-system.md` §5).
- `mvn -q -pl webapp compile` + sweep grep: que no queden `<form:textarea>`/`<form:select>` raw fuera de los tags canónicos ni `<form:input>` de texto sin migrar (salvo excepciones §4).

## 7. Riesgos

- Report modal y admin report-detail tienen JS de confirmación que referencia ids → **preservar ids**.
- `text-input.tag` mete un `<div class="publish-field__char-wrap">` alrededor del textarea con maxlength → validar que ningún selector JS dependa del textarea siendo hijo directo del form (no es el caso en los flows revisados).
