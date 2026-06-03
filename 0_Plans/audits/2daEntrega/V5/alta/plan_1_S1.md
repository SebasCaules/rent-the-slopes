# [S1] `@PreAuthorize(...#id)` sin `@P("id")` en 9 controllers — ALTA

> **⚠️ Recalibrado en la pasada V5 (que pisa esta) → hallazgo `C1`, severidad MEDIA.** El fix sigue siendo válido y recomendado, pero NO es un bug activo: `maven-compiler` compila con `-g` (LocalVariableTable) por default, así que `DefaultParameterNameDiscoverer` resuelve `#id` hoy. `@P` es hardening (`docs/security.md`). Ver `../TODO_2daEntrega.md` §Apéndice A.

> Auditor: General Audit V5. Severidad: **ALTA**. Tiempo estimado: 1–1.5 h.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

Las reglas de ownership del proyecto son declarativas en el web layer vía `@PreAuthorize` + access handlers (`@productAccessHandler.isOwner(...)`, `@rentAccessHandler.canAccessAsProvider(...)`, etc.). La SpEL de esas anotaciones referencia el path variable por nombre: `#id`, `#productId`, `#rentId`.

Para que `#rentId` resuelva al argumento `rentId` del método, Spring Security necesita el **nombre del parámetro** en tiempo de evaluación. Hay dos formas de proveerlo: (a) compilar el bytecode con `-parameters`, o (b) anotar el path variable con `@P("rentId")` (Spring Security 5.8+). Verificado:

- `grep "@P(" webapp/src/main/java/.../controller/` → **0 ocurrencias**.
- `grep "parameters" pom.xml webapp/pom.xml` → el flag `-parameters` **no está declarado**.

Hoy la app funciona porque Spring usa la metadata de debug por defecto del compilador, pero es una dependencia frágil: si el build se reconfigura (optimización, otro compilador, `-g:none`), la resolución de `#rentId` cae y la SpEL falla en evaluación → la autorización se rompe (típicamente 403 espurio; según el orden de argumentos podría degradar a binding posicional). `docs/security.md` documenta `@P` como **obligatorio** y muestra el patrón canónico literal. Es además exactamente el tipo de robustez de autorización que el corrector revisa.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

26 anotaciones en 9 controllers. Todas tienen el `@PathVariable("...")` con nombre correcto; **sólo falta `@P("...")`**.

`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:53-55` (uno de 10):
```java
@PreAuthorize("@rentAccessHandler.canAccessAsParticipant(authentication, #rentId)")
@RequestMapping(value = "/rents/{rentId}", method = RequestMethod.GET)
public ModelAndView manage(@PathVariable("rentId") final Long rentId, ...)
```

`WebAuthConfig.java:35` ya tiene `@EnableMethodSecurity(prePostEnabled = true)` — la infraestructura está, sólo falta blindar el binding.

## 3. OBJETIVOS DE INTERVENCIÓN

Agregar `@P("<nombre>")` a cada `@PathVariable` referenciado por una SpEL de `@PreAuthorize`, en:

| Archivo | Path var | Anotaciones |
|---|---|---|
| `RentRequestController.java` | `rentId` | 10 (`:55,79,93,109,126,153,160,168,175,182`) |
| `EditProductController.java` | `id` | 3 |
| `PausesController.java` | `productId` | 3 |
| `ReplicateProductController.java` | `id` | 2 |
| `MyListingsReportsController.java` | `productId`/`reportId` | 2 |
| `MyListingsProductReportsController.java` | `id` | 1 |
| `ProductAvailabilityController.java` | `productId` | 1 |
| `ProductStatisticsController.java` | `id` | 1 |
| `ProductController.java` | `id` | 1 (`:86` rentProduct) |

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Import en cada controller afectado
```java
import org.springframework.security.access.method.P;
```

### Paso 4.2 — Anotar cada path variable
`RentRequestController.java` (ejemplo, replicar en los 10 métodos):

ANTES:
```java
public ModelAndView manage(@PathVariable("rentId") final Long rentId, ...)
```
DESPUÉS:
```java
public ModelAndView manage(@P("rentId") @PathVariable("rentId") final Long rentId, ...)
```

Repetir el patrón `@P("<nombre>") @PathVariable("<nombre>")` en cada handler de los 9 controllers, usando exactamente el nombre que aparece en la SpEL (`#rentId` → `@P("rentId")`, `#id` → `@P("id")`, `#productId` → `@P("productId")`).

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos
```bash
# Debe haber 26 @P( (igualando el número de @PreAuthorize con path var)
grep -rc "@P(" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ | grep -v ":0"
# Cada @PreAuthorize con #xxx debe tener su @P correspondiente en el mismo método
mvn -pl webapp -am compile
```

### 5.2 Pruebas manuales
| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Provider A abre `/rents/{rentId}` de B | 403 (si binding resuelve) | 403 estable |
| 2 | Provider dueño abre su `/products/{id}/edit` | 200 | 200 estable |
| 3 | Compilar con `-g:none` (sin debug info) y repetir #1 | autorización rota | 403 correcto (gracias a `@P`) |

### 5.3 Tests a agregar
No requiere tests nuevos (es robustez de binding); los tests de integración de ownership ya existen vía los access handlers. Opcional: un test de `WebAuthConfig` que verifique 403 cross-user para un endpoint representativo.

## 6. RIESGOS Y EDGE CASES

- Riesgo nulo de regresión funcional: `@P` sólo agrega metadata de nombre; no cambia comportamiento cuando el binding ya funciona.
- Asegurar que el nombre en `@P("x")` coincide **exactamente** con el `#x` de la SpEL (no con el nombre Java del parámetro si difirieran).
- No tocar `GlobalExceptionHandler` (su `@PreAuthorize` —si existe— no usa path vars).

## 7. DEFINICIÓN DE HECHO

- [ ] 26 `@P("...")` agregados (uno por cada `@PreAuthorize` con path var).
- [ ] `import org.springframework.security.access.method.P;` en los 9 controllers.
- [ ] `mvn -pl webapp -am compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Verificación manual #1 y #2 dan el mismo resultado que antes (403 / 200).
