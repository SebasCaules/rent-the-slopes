# Prompt — Implementar Variante 1: ISO symbol fusion (AR$, US$, €)

> Pegale esto a Claude Code en una sesión limpia. Está pensado para que implemente la Variante 1 del mockup de currency display de punta a punta.

---

## Contexto que tenés que leer ANTES de tocar nada

Leé estos archivos en este orden, sin saltearte ninguno:

1. `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md` — reglas de la cátedra, Sprint actual, convenciones del equipo.
2. `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/index.md` — índice de la wiki.
3. `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/0_Plans/mockup_currency-display.html` — mockups de las 8 variantes. Abrí mentalmente la **Variante 1** ("ISO symbol fusion — AR$, US$, €") para entender el resultado visual esperado.
4. `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/models/src/main/java/ar/edu/itba/paw/models/enums/Currency.java` — el enum que vas a modificar.
5. `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/tags/price.tag` — la tag que renderiza el precio.

Si necesitás más detalle sobre patrones JSP / i18n / testing, buscá la página correspondiente en `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/concepts/`.

---

## Objetivo

Implementar la **Variante 1** del mockup: que la card de producto (y todos los lugares donde se muestra `Price`) use el símbolo ISO-localizado en vez de un `$` ambiguo:

| Currency | Antes | Después |
|---|---|---|
| ARS | `$3.000` | `AR$3.000` |
| USD | `$3.00`  | `US$3.00`  |
| EUR | `€3.00`  | `€3.00`    |

Cero cambios estructurales en CSS, ni en el layout del footer, ni en `price.tag`. **Toda la implementación vive en el enum `Currency`.** Esa es la elegancia de esta variante.

---

## Estado actual del código

### `Currency.java` (lo que hay hoy)

```java
public enum Currency implements HasDisplayName, HasSlug {
    USD("usd", "USD $"), ARS("ars", "ARS $"), EUR("eur", "EUR €");

    private final String slug;
    private final String displayName;

    Currency(final String slug, final String displayName) {
        this.slug = slug;
        this.displayName = displayName;
    }

    @Override
    public String getSlug() { return slug; }

    public static Currency fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "currency");
    }

    @Override
    public String getDisplayName() { return displayName; }

    public String getSymbol() {
        return displayName.substring(displayName.lastIndexOf(' ') + 1);
    }
}
```

### Llamadas a `currency.symbol` en el codebase

(las verificaste con grep — no hace falta tocar ninguna, pero las listo para que sepas qué se afecta indirectamente)

- `webapp/src/main/webapp/WEB-INF/tags/product-card.tag:125-126`
- `webapp/src/main/webapp/WEB-INF/tags/rent-card.tag:135`
- `webapp/src/main/webapp/WEB-INF/tags/modal.tag:28`
- `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:89, 129, 166, 285`
- `webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp:292`

### `displayName` (NO tocar la semántica)

`displayName` se usa en `PublicationFormOptionsHelper` para llenar dropdowns de moneda. Hoy muestra "USD $", "ARS $", "EUR €". **No es objetivo de este plan cambiar esos labels** — quedan como están salvo que el código de la implementación los rompa accidentalmente.

---

## Plan de implementación

### Paso 1 — Refactor `Currency.java`

Reemplazá el enum por esta versión (campo explícito `symbol`, eliminá la lógica de `substring`):

```java
package ar.edu.itba.paw.models.enums;

public enum Currency implements HasDisplayName, HasSlug {
    USD("usd", "USD $", "US$"),
    ARS("ars", "ARS $", "AR$"),
    EUR("eur", "EUR €", "€");

    private final String slug;
    private final String displayName;
    private final String symbol;

    Currency(final String slug, final String displayName, final String symbol) {
        this.slug = slug;
        this.displayName = displayName;
        this.symbol = symbol;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static Currency fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "currency");
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }

    public String getSymbol() {
        return symbol;
    }
}
```

**Razones de este diseño** (por si alguien pregunta en code review):
- `symbol` deja de ser una función derivada del `displayName` → ahora es un dato explícito.
- `displayName` queda intocado: los selects de formulario siguen mostrando "USD $", "ARS $", "EUR €".
- La API pública (`getSymbol()`, `getDisplayName()`, `getSlug()`, `fromSlug()`) NO cambia. Cero impacto en call-sites.

### Paso 2 — Verificar JSPs (no tocar)

Después del cambio, todas estas JSPs van a renderizar bien automáticamente:
- `product-card.tag` → `${price.currency.symbol}` ahora vale `"AR$"` / `"US$"` / `"€"`.
- `detail.jsp`, `manage.jsp`, `rent-card.tag`, `modal.tag` → idem.

**No edites ningún JSP.** Si te parece que necesitás tocar uno, parate y preguntá antes de seguir.

### Paso 3 — `resolvedPriceTitle` en product-card.tag

En `product-card.tag:125`:
```jsp
<c:set var="resolvedPriceTitle" value="${price.currency.symbol}${price.amount}" />
```

Esto va a quedar `"AR$3.000"` en el `title=` (tooltip nativo del browser). Está bien — es coherente con lo visible. **No tocar.**

### Paso 4 — Default en `manage.jsp`

En `manage.jsp:292` hay un fallback:
```jsp
currencySymbol="${not empty view.currentPrice ? view.currentPrice.currency.symbol : '$'}"
```

El fallback `'$'` se usa si no hay `currentPrice`. Como es un caso defensivo (no debería pasar), podés dejarlo en `'$'` o cambiarlo a `''` (string vacío). **Recomendación:** dejalo en `'$'` para no introducir cambios fuera de scope. Si querés cambiarlo, marcá la decisión en el PR description.

### Paso 5 — Tests

Buscá tests existentes para `Currency`:

```bash
find /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10 -path "*/test/*" -name "Currency*Test.java"
grep -rn "Currency\.\(USD\|ARS\|EUR\)\|getSymbol()" \
  /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/*/src/test 2>/dev/null
```

- Si existen tests que asertean el valor de `getSymbol()`, **actualizalos** al nuevo valor (`"AR$"`, `"US$"`, `"€"`).
- Si NO existen, **agregá** un test simple en el módulo `models` (o donde estén otros tests del package `enums`):
  ```java
  @Test
  public void getSymbol_returnsIsoDisambiguatedSymbol() {
      assertEquals("AR$", Currency.ARS.getSymbol());
      assertEquals("US$", Currency.USD.getSymbol());
      assertEquals("€",   Currency.EUR.getSymbol());
  }

  @Test
  public void getDisplayName_remainsUnchanged() {
      assertEquals("USD $", Currency.USD.getDisplayName());
      assertEquals("ARS $", Currency.ARS.getDisplayName());
      assertEquals("EUR €", Currency.EUR.getDisplayName());
  }

  @Test
  public void fromSlug_roundTrips() {
      for (Currency c : Currency.values()) {
          assertEquals(c, Currency.fromSlug(c.getSlug()));
      }
  }
  ```
  Antes de agregarlos, fijate qué framework usan los tests existentes (JUnit 4 vs 5, AssertJ, etc.) y respetá la convención. Mirá `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/concepts/testing-practices.md` si no tenés certeza.

### Paso 6 — Build + smoke test

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10
mvn -q -pl models -am test                                    # corre tests del módulo models
mvn -q -DskipTests=true clean install                         # compila todo
```

Si el proyecto tiene un comando para levantar el server (Tomcat / Jetty), corré uno de los dos pero **no me pidas que vaya a verificar manualmente** — solo dejá indicado en tu reporte el comando que recomendás correr al humano.

---

## Checklist PAW (de `PAW_Directives.md`)

Antes de marcar como done, verificá:

- [ ] El `enum Currency` sigue implementando `HasDisplayName` y `HasSlug`.
- [ ] `getSlug()` y `fromSlug()` funcionan igual que antes.
- [ ] No hay cambios en JSPs ni en CSS.
- [ ] No hay scriptlets nuevos en JSPs (no debería haber porque no las tocaste).
- [ ] El test del enum cubre los 3 valores.
- [ ] El test de roundtrip de slug pasa.
- [ ] Build verde (`mvn clean install`).
- [ ] No se filtró el cambio de `displayName` por accidente.

---

## Reglas duras

- **NO toques `getDisplayName()`** ni los strings `"USD $"`, `"ARS $"`, `"EUR €"` del enum (eso afecta los selects de formulario; out of scope).
- **NO toques `price.tag`** — la tag está bien, solo cambia el dato que recibe.
- **NO toques CSS** — la variante 1 es invisible para el design system.
- **NO toques JSPs** — se actualizan solas vía el `getSymbol()` nuevo.
- **NO agregues lógica de formato de moneda** (separadores de miles, decimales por locale, etc.). Eso es otro ticket. El amount ya viene formateado upstream.
- **NO agregues lógica de currency conversion** (ARS↔USD↔EUR). Out of scope.
- Si encontrás un call-site que parece necesitar cambios, **parate y avisame antes de tocarlo**.

---

## Reporte final

Cuando termines, devolveme:

1. **Diff resumido** — qué archivos tocaste, cuántas líneas + / − cada uno.
2. **Resultado de `mvn test`** — pasos / falló / cuántos tests corrieron.
3. **3 screenshots imaginarios / cómo se vería**: card de ARS, USD, EUR (texto plano alcanza, no necesito que abras un browser).
4. **Posibles efectos colaterales** que detectaste pero NO arreglaste (con una línea cada uno: por qué los descartaste).
5. **Comando que recomendás al humano** para levantar el server y verificar visualmente.
