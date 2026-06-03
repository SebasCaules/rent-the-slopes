# [L1] `spring-web` en `services/pom.xml` (layer leak, reincidente B6 TP2) — ALTA

> **⚠️ Recalibrado en la pasada V5 (que pisa esta) → hallazgo `L2`, severidad MEDIA.** Sigue vigente y el fix es válido, pero es un smell de frontera suave (un solo `HtmlUtils.htmlEscape`), no el reincidente exacto B6 (que era `spring-web` en *contracts/interfaces*; acá es el módulo `services` impl). Ver `../TODO_2daEntrega.md` §D / §Apéndice A.

> Auditor: General Audit V5. Severidad: **ALTA**. Tiempo estimado: 30–45 min.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

El módulo `services` declara `spring-web` en su POM. `docs/guidelines.md` (Layer Boundaries) lista explícitamente que `services` **debe NOT importar** la capa web — sólo `spring-context` + `spring-tx`. `spring-web` es la capa de la webapp.

La cátedra marcó este patrón como **reincidente TP1→TP2** (grupo B6 corrector B: *"`spring-web` en módulo de interfaces"*) — `docs/correcciones-cohorte.md §4.2`. Reincidencia = penalización doble.

Verificado: el **único** símbolo de `spring-web` usado en todo el módulo es `org.springframework.web.util.HtmlUtils` (`EmailServiceImpl.java:22`), consumido sólo por el helper `escapeHtml` (`EmailServiceImpl.java:1416-1417`):

```java
private static String escapeHtml(final String input) {
    return HtmlUtils.htmlEscape(input != null ? input : "");
}
```

Es decir: una dependencia de capa entera arrastrada al módulo de negocio por **un solo helper de escaping HTML**. El impacto funcional es nulo, pero la violación de frontera es real, documentada y reincidente.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`services/pom.xml:90-93`:
```xml
<dependency>
  <groupId>org.springframework</groupId>
  <artifactId>spring-web</artifactId>
</dependency>
```

`EmailServiceImpl.java:22`:
```java
import org.springframework.web.util.HtmlUtils;
```

`escapeHtml` se usa ~30 veces en `EmailServiceImpl` para escapar nombre/apellido/email/título de producto en los cuerpos de mail HTML. No hay `commons-text`/`commons-lang` en el classpath (verificado), así que el reemplazo es un escaper local mínimo.

## 3. OBJETIVOS DE INTERVENCIÓN

- `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java` — reimplementar `escapeHtml` sin `HtmlUtils`; quitar el import.
- `services/pom.xml` — eliminar la dependencia `spring-web`.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Reemplazar el helper `escapeHtml`
`EmailServiceImpl.java:1416-1418`

ANTES:
```java
private static String escapeHtml(final String input) {
    return HtmlUtils.htmlEscape(input != null ? input : "");
}
```
DESPUÉS:
```java
private static String escapeHtml(final String input) {
    if (input == null) {
        return "";
    }
    return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
}
```
> Nota: `&` se reemplaza primero para no doble-escapar las entidades recién insertadas. Cubre los 5 caracteres peligrosos en contexto HTML (mismo set que `HtmlUtils.htmlEscape` para los casos del proyecto: contenido de texto, no atributos con encoding numérico exótico).

### Paso 4.2 — Quitar el import
`EmailServiceImpl.java:22` — eliminar:
```java
import org.springframework.web.util.HtmlUtils;
```

### Paso 4.3 — Quitar la dependencia del POM
`services/pom.xml:90-93` — eliminar el bloque `<dependency>` de `spring-web`.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos
```bash
# Cero referencias a spring-web en el módulo services
grep -rn "org.springframework.web" services/src/main/java        # → vacío
grep -n "spring-web" services/pom.xml                            # → vacío
# Compila sin la dependencia
mvn -pl services -am clean compile
mvn -pl services test
```

### 5.2 Pruebas manuales
| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Enviar mail de reserva con nombre `<b>Ana</b>` | `&lt;b&gt;Ana&lt;/b&gt;` en el HTML | idéntico (`&lt;b&gt;Ana&lt;/b&gt;`) |
| 2 | Nombre con `&` (ej. `A&B`) | `A&amp;B` | `A&amp;B` |
| 3 | Nombre con comilla `O'Brien` | `O&#39;Brien` (o `&#39;`) | `O&#39;Brien` |

### 5.3 Tests a agregar
Opcional: un test unitario del escaper local (`escapeHtml("<b>&'\"")` → `&lt;b&gt;&amp;&#39;&quot;`). Como `escapeHtml` es `private static`, alternativamente verificar el cuerpo del mail vía el `@Async Boolean` ya testeable.

## 6. RIESGOS Y EDGE CASES

- `HtmlUtils.htmlEscape` por defecto también encoda caracteres no-ASCII a entidades numéricas (`&#225;` para `á`). El escaper local **no** lo hace — pero los mails se envían con `Content-Type: text/html; charset=UTF-8` (verificable en `helper.setText(body, true)`), así que los acentos se renderizan correctamente como UTF-8 sin necesidad de entidades numéricas. Esto es equivalente funcional.
- Verificar que ningún otro archivo de `services/` importe algo de `spring-web` (grep confirmó que sólo `EmailServiceImpl`).
- Si en el futuro se necesita escaping más robusto, agregar `commons-text:StringEscapeUtils` al BOM (dependencia neutra de capa), no `spring-web`.

## 7. DEFINICIÓN DE HECHO

- [ ] `escapeHtml` reimplementado sin `HtmlUtils`.
- [ ] Import de `HtmlUtils` eliminado.
- [ ] Dependencia `spring-web` eliminada de `services/pom.xml`.
- [ ] `grep "org.springframework.web" services/src/main/java` → vacío.
- [ ] `mvn -pl services -am clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Prueba manual #1–#3 (escaping equivalente al anterior).
