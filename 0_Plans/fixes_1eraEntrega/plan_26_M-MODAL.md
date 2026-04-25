# [M-MODAL] `modal.tag:95` escape de `currencySymbol` en JS frágil — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 30 min.
> Dependencias: ninguna. Coordina con plan_9_A3 (mismo patrón "EL en JS context").

---

## 1. ANÁLISIS DE FALLA

`modal.tag:95` interpola EL crudo dentro de un `<script>` para inicializar `modalCurrencySymbol`:

```jsp
var modalCurrencySymbol = '<c:out value="${not empty currencySymbol ? currencySymbol : &apos;&apos;}" />';
```

El autor escribió `&apos;&apos;` (HTML entity para `''`) como default cuando `currencySymbol` está vacío, intentando que el `<c:out>` no rompa la sintaxis JS. La técnica funciona **por casualidad**:

1. **`&apos;` no siempre se decodifica**. La spec HTML5 sí incluye `&apos;`, pero algunos parsers JSP lo dejan literal. Resultado impredecible: a veces emite `''` (correcto), a veces emite `&apos;&apos;` literal (rompe el JS).
2. **`<c:out>` aplica HTML escape, no JS escape**. Si `currencySymbol` contuviera `'` (improbable hoy — `Currency.symbol` viene del enum), se emitiría `&#039;` que en contexto JS dentro de `'...'` rompe la cadena.
3. **El default vacío es weird**: si la moneda no está, `parseFloat('') = NaN` y los cálculos rompen. Mejor: si no hay symbol, no usar la lógica.

PAW Wiki (`concepts/JSP Security.md`):
> *Para inicializar variables JS desde server-side, emitir el valor como JSON serializado (`JSON.parse(el.dataset.x)`). Nunca interpolar EL crudo dentro de `<script>` salvo `<c:set>` que produce un literal numérico.*

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/webapp/WEB-INF/tags/modal.tag` (líneas 93-96)
```jsp
<script>
    var modalPricePerDay    = parseFloat('${not empty priceAmount ? priceAmount : "0"}') || 0;
    var modalCurrencySymbol = '<c:out value="${not empty currencySymbol ? currencySymbol : &apos;&apos;}" />';
    ...
```

(`priceAmount` viene como BigDecimal serializable a número — el `parseFloat('${...}')` funciona; `currencySymbol` es un string corto del enum como `"$"`, `"€"`, `"USD"` — no contiene comillas hoy.)

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/webapp/WEB-INF/tags/modal.tag` — emitir `priceAmount` y `currencySymbol` como `data-*` attributes en un wrapper element, leerlos en JS con `el.dataset.xxx` y `JSON.parse`.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Agregar el wrapper con `data-*`

Archivo: `webapp/src/main/webapp/WEB-INF/tags/modal.tag`

Justo antes del `<div class="modal-overlay" id="reservationModal">` (línea 23), agregar un wrapper de config (o usar el mismo div existente):

ANTES (línea 23):
```jsp
<div class="modal-overlay" id="reservationModal">
```

DESPUÉS — agregar config en el atributo del overlay:
```jsp
<c:set var="resolvedPriceAmount" value="${not empty priceAmount ? priceAmount : '0'}" />
<c:set var="resolvedCurrencySymbol" value="${not empty currencySymbol ? currencySymbol : ''}" />

<div class="modal-overlay" id="reservationModal"
     data-price-per-day="<c:out value='${resolvedPriceAmount}'/>"
     data-currency-symbol="<c:out value='${resolvedCurrencySymbol}'/>">
```

### Paso 4.2 — Cambiar el `<script>` para leer los data-attributes

ANTES (líneas 93-96):
```jsp
<script>
    var modalPricePerDay    = parseFloat('${not empty priceAmount ? priceAmount : "0"}') || 0;
    var modalCurrencySymbol = '<c:out value="${not empty currencySymbol ? currencySymbol : &apos;&apos;}" />';
```

DESPUÉS:
```jsp
<script>
    (function () {
        var modalEl = document.getElementById('reservationModal');
        window.__modalPricePerDay    = parseFloat(modalEl.dataset.pricePerDay) || 0;
        window.__modalCurrencySymbol = modalEl.dataset.currencySymbol || '';
    })();

    function updateModalPriceSummary(startDate, endDate) {
        var summaryEl = document.getElementById('modal-price-summary');
        if (!summaryEl) return;
        if (!startDate || !endDate) {
            summaryEl.classList.add('d-none');
            return;
        }
        var msPerDay  = 1000 * 60 * 60 * 24;
        var totalDays = Math.max(1, Math.round((endDate.getTime() - startDate.getTime()) / msPerDay));
        var total     = (window.__modalPricePerDay * totalDays).toFixed(2);
        document.getElementById('modal-summary-per-day').textContent = window.__modalCurrencySymbol + ' ' + window.__modalPricePerDay.toFixed(2);
        document.getElementById('modal-summary-days').textContent    = '× ' + totalDays;
        document.getElementById('modal-summary-total').textContent   = window.__modalCurrencySymbol + ' ' + total;
        summaryEl.classList.remove('d-none');
    }
```

(El resto del script — `openModal`, `closeModal`, `validateModalForm`, etc. — sigue igual. Las referencias internas a `modalPricePerDay`/`modalCurrencySymbol` cambian a `window.__modalPricePerDay`/`window.__modalCurrencySymbol`.)

### Paso 4.3 — Verificar que el wrapper está disponible al cargar

El IIFE en Paso 4.2 se ejecuta cuando el `<script>` se evalúa. Si el `<script>` está al final del body (como suele estar), el wrapper `<div id="reservationModal">` ya está en el DOM.

Verificar el flujo:
1. JSP renderiza `<div id="reservationModal" data-price-per-day="10.50" data-currency-symbol="$">`.
2. JSP renderiza `<script>...IIFE lee modalEl.dataset...</script>` después.
3. Browser parsea ambos en orden — el IIFE encuentra el div.

Si por alguna razón el script se carga antes (e.g., `<script src="..." async>`), envolver en `DOMContentLoaded`:
```javascript
document.addEventListener('DOMContentLoaded', function () {
    var modalEl = document.getElementById('reservationModal');
    window.__modalPricePerDay    = parseFloat(modalEl.dataset.pricePerDay) || 0;
    window.__modalCurrencySymbol = modalEl.dataset.currencySymbol || '';
});
```

(Más defensivo. Recomendado.)

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero `&apos;&apos;` en modal.tag
grep -n "&apos;&apos;" webapp/src/main/webapp/WEB-INF/tags/modal.tag
# Esperado: 0 matches

# B. Cero `<c:out` dentro de `<script>` con valor de string
grep -A2 "^<script" webapp/src/main/webapp/WEB-INF/tags/modal.tag | grep -c "<c:out"
# Esperado: 0

# C. data-currency-symbol existe
grep -n "data-currency-symbol" webapp/src/main/webapp/WEB-INF/tags/modal.tag
# Esperado: 1 match

# D. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Abrir `/products/{id}` con currency=USD, click "Reservar" → ver modal | modal abre, summary muestra "$ 100.00" | igual |
| 2 | Seleccionar fechas en el calendar del modal | summary actualiza | igual |
| 3 | View source HTML del modal | `var modalCurrencySymbol = '$';` interpolado | `data-currency-symbol="$"` en el div + IIFE lee desde dataset |
| 4 | Producto con `currentPrice = null` (raro) | `parseFloat('') || 0` → 0 | `parseFloat(undefined) || 0` → 0 (mismo) |

### 5.3 Tests a agregar

No aplica — cambio de view. Si se quiere garantizar el patrón, agregar regla `grep` en CI.

## 6. RIESGOS Y EDGE CASES

- **`reservationModal` ID único**. El tag asume que solo hay un modal por página. Si en el futuro se renderizan múltiples (e.g., uno por producto en `/my-listings`), agregar instance ID al wrapper y al script.
- **`currencySymbol` con caracteres especiales**. `<c:out>` escapa `<>&"'` correctamente para HTML attribute. El JS lee `dataset.currencySymbol` que ya viene unescaped por el browser. Seguro contra XSS.
- **`priceAmount` numérico**. `parseFloat(modalEl.dataset.pricePerDay)` espera string parseable. Si llega `"abc"` o `null`, retorna `NaN` → `|| 0` salva. Pero si el server pasa `"100,50"` (coma decimal de algunos locales), `parseFloat` retorna `100`. Verificar que el `BigDecimal.toPlainString()` use `.` (lo hace por default).
- **`window.__modalPricePerDay` namespace pollution**. Aceptable. Si molesta, encapsular en `window.PAW.modal = { pricePerDay, currencySymbol }`.
- **Coordinación con plan_9_A3.** Mismo patrón. Aplicar ambos planes para consistencia.

## 7. DEFINICIÓN DE HECHO

- [ ] `modal.tag` no tiene `&apos;` ni `&apos;&apos;` en `<script>`.
- [ ] `modal.tag` no interpola EL crudo dentro de `<script>` para strings.
- [ ] El wrapper `#reservationModal` tiene `data-price-per-day` y `data-currency-symbol`.
- [ ] El IIFE lee desde `el.dataset.xxx`.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: modal sigue funcionando — selección de fechas actualiza el summary.
