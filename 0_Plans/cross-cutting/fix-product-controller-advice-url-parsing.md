# fix: ProductControllerAdvice — usar URI template variables en lugar de split manual

## Problema

`ProductControllerAdvice.extractProductId` parseaba la URL a mano:

```java
private static String extractProductId(final String uri) {
    final String[] parts = uri.split("/");
    for (int i = 0; i < parts.length - 1; i++) {
        if ("products".equals(parts[i])) {
            return parts[i + 1];
        }
    }
    return "";
}
```

Problemas:
- Frágil ante cambios de ruta (`/catalog/products/{id}`, context path, etc.)
- Duplica trabajo que Spring ya hizo al resolver el `@RequestMapping`
- Devuelve `""` silenciosamente si no encuentra el segmento → redirect a `/products/` sin error visible

## Fix aplicado

Reemplazado por `HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE`, el mapa que Spring
guarda en el request con las variables del path ya resueltas:

```java
@SuppressWarnings("unchecked")
private static String extractProductId(final HttpServletRequest request) {
    final Map<String, String> vars = (Map<String, String>)
            request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
    return (vars != null && vars.containsKey("id")) ? vars.get("id") : "";
}
```

## Archivo modificado

`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java`
