# fix-b-h3-01-htmlutils-spring-web

**Fuente:** audit `H3-SERVICES.md` finding B-H3-01  
**Severidad:** Baja

## Problema

`services/pom.xml` declara `spring-web` como dependencia, usado únicamente porque
`EmailServiceImpl` importa `org.springframework.web.util.HtmlUtils` para escapar HTML en
templates de email. `docs/guidelines.md` prohíbe a `services` depender de `spring-web`.
La función es trivialmente reemplazable con 5 reemplazos de caracteres.

## Cambios

| Archivo | Qué cambia |
|---|---|
| `EmailServiceImpl.java:22` | Quitar `import org.springframework.web.util.HtmlUtils;` |
| `EmailServiceImpl.java:1873-1875` | Reemplazar cuerpo de `escapeHtml` con implementación local |
| `services/pom.xml:96-98` | Eliminar `<dependency>` de `spring-web` |

### Implementación de `escapeHtml` sin HtmlUtils

```java
private static String escapeHtml(final String input) {
    if (input == null) {
        return "";
    }
    return input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#x27;");
}
```

El orden importa: `&` primero para no doble-escapar.

## Notas

- `escapeHtml` es `private static` en `EmailServiceImpl` — solo un sitio en todo el módulo.
- Verificar con `grep -n "HtmlUtils\|spring.web" services/src/main/java` que no quede ninguna
  otra referencia a `spring-web` después del cambio.
- Si otra clase del módulo `services` dependiera de `spring-web`, habrá error de compilación
  que indicará qué agregar. El audit reportó solo una referencia (improbable que haya más).

## Verificación

```bash
mvn test -pl services
```
