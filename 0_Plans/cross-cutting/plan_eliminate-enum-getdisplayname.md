# Plan — Eliminar `getDisplayName()` de los enums (M-12, audit H1-MODELS)

> **Tipo:** Refactor · **Tópico:** `cross-cutting/`
> **Origen:** `0_Plans/audits/2daEntrega/V5/meta/raw-agent-outputs/horizontal-H1-MODELS.md` — **M-12** + **P-M2**.
> **Decisión de Azu:** `getDisplayName()` fue un error. La convención del proyecto es `HasMessageCode` + `getMessageCode()` resuelto vía `<spring:message>` (i18n verdadero). Hay que eliminar `getDisplayName()` de todo el código y dejar el doc consistente.

---

## 1. Diagnóstico (estado actual verificado por grep)

`getDisplayName()` aparece en **exactamente dos** clases de `models/`:

| Clase | ¿Es enum? | Qué devuelve | ¿Quién la consume? |
|---|---|---|---|
| `enums/AdminActionTargetType` | ✅ enum | `displayName` hardcodeado en **inglés** (`"User"`, `"Product"`, `"Report"`) | **Nadie.** Ni JSP ni Java la llaman. |
| `Location` | ❌ entidad JPA | el campo `name` de la BD (alias redundante de `getName()`) | 4 JSP vía `${...location.displayName}` |

Hallazgos puntuales:

- **`AdminActionTargetType`** ya implementa `HasMessageCode` y expone `getMessageCode()` (`"admin.action.target-type." + name()`). O sea: el reemplazo correcto ya existe, `getDisplayName()` es código muerto + texto inglés hardcodeado (finding "i18n incompleta" §3.1 #13).
  - ⚠️ Sutileza: hoy `getMessageCode()` apunta a claves `admin.action.target-type.USER/PRODUCT/REPORT` que **no existen** en ningún bundle, y la vista `admin/actions.jsp` **no usa** `getMessageCode()` — arma sus propias claves (`admin.actions.target.user/product/report`, con `targetId` como argumento → "Producto #5"). Son dos propósitos distintos (label suelto vs. label con id), así que la JSP se deja como está; solo se sanea el contrato del enum.
- **`Location.getDisplayName()`** NO es un enum y devuelve un **dato de la BD** (nombre propio: "Bariloche", "San Martín de los Andes"). **Internacionalizarlo sería incorrecto** — no hay traducción de un nombre propio cargado por un usuario. El fix correcto es eliminar el alias confuso y usar `getName()` directo en las vistas (la convención del proyecto ya prohíbe imprimir texto de BD sin `<c:out>`, que ya está aplicado en los 4 call sites).

**Falsos positivos a NO tocar** (verificados): `WebConfig.java:98` `StandardCharsets.UTF_8.displayName()` (API del JDK `Charset`), `EmailServiceImpl.normalizeDisplayName(...)` (helper privado de nombres de personas), `rent/review.jsp` `providerDisplayName` (var local de JSP de nombre de usuario). Ninguno tiene que ver con la convención de enums.

No hay interface `HasDisplayName` (verificado: `find -name HasDisplayName.java` → vacío). El header del audit la menciona como hipótesis; no existe.

---

## 2. Cambios

### 2.1 `models/` — `AdminActionTargetType` (enum)

`models/src/main/java/ar/edu/itba/paw/models/enums/AdminActionTargetType.java`

- Borrar el campo `displayName`, el constructor `AdminActionTargetType(String)` y el método `getDisplayName()`.
- Dejar el enum sin constructor (constantes desnudas, como `AdminActionType`).
- Agregar `@Override` a `getMessageCode()` (hoy falta — lo exige el patrón P-M2).

Resultado esperado:
```java
public enum AdminActionTargetType implements HasMessageCode {
    USER,
    PRODUCT,
    REPORT;

    @Override
    public String getMessageCode() {
        return "admin.action.target-type." + name();
    }
}
```

### 2.2 `models/` — `Location` (entidad, NO enum)

`models/src/main/java/ar/edu/itba/paw/models/Location.java:69`

- Borrar `public String getDisplayName() { return name; }` (alias redundante de `getName()`).

### 2.3 `webapp/` — actualizar las 4 vistas que usaban `location.displayName`

Reemplazar `.displayName` → `.name` (mantener el `<c:out>` ya presente):

| Archivo | Línea | Cambio |
|---|---|---|
| `WEB-INF/tags/product-card.tag` | 36 | `${publication.location.displayName}` → `${publication.location.name}` |
| `WEB-INF/tags/rent-card.tag` | 155 | `${rentData.location.displayName}` → `${rentData.location.name}` |
| `WEB-INF/views/admin/products.jsp` | 133 | `${p.location.displayName}` → `${p.location.name}` |
| `WEB-INF/views/products/detail.jsp` | 257 | `${publication.location.displayName}` → `${publication.location.name}` |

### 2.4 `webapp/` — i18n (saneo del contrato `getMessageCode` del enum)

Agregar las claves que hoy faltan, para que `AdminActionTargetType.getMessageCode()` resuelva a algo real y la convención `HasMessageCode` quede sin cabos sueltos. En los 3 bundles:

`messages.properties` (default, español):
```properties
admin.action.target-type.USER=Usuario
admin.action.target-type.PRODUCT=Producto
admin.action.target-type.REPORT=Reporte
```
`messages_en.properties`:
```properties
admin.action.target-type.USER=User
admin.action.target-type.PRODUCT=Product
admin.action.target-type.REPORT=Report
```
`messages_fr.properties`:
```properties
admin.action.target-type.USER=Utilisateur
admin.action.target-type.PRODUCT=Produit
admin.action.target-type.REPORT=Signalement
```
(`messages_es.properties` hereda del default — no se duplica.)

> Alternativa minimalista: si se prefiere no agregar claves no consumidas, dejar `getMessageCode()` tal cual (sin claves) — el contrato sigue siendo válido. Recomendado **agregarlas** porque (a) son baratas, (b) dejan el método 100% usable, (c) evitan un futuro "i18n incompleta" si alguien empieza a renderizar el target type.

### 2.5 `docs/` — consistencia doc↔código (parte explícita del pedido)

`docs/architecture.md:28` — reescribir la convención de enums. De:
> "**Enum conventions:** Every enum exposes a `getDisplayName()` method — use it whenever the value is shown in the UI. For persistence, use `.name()` directly..."

a algo como:
> "**Enum conventions:** Los enums que se muestran en la UI implementan `HasMessageCode` y exponen `getMessageCode()` (con `@Override`), que se resuelve vía `<spring:message code="${enum.messageCode}"/>` para i18n real. Los que aparecen en URLs/forms implementan además `HasSlug`. **No** usar `getDisplayName()` (texto hardcodeado sin traducir — prohibido). Para persistencia y parámetros HTTP, usar `.name()` directamente: matchea el texto guardado en la BD."

`docs/guidelines.md:149` — cambiar:
> `- enum.getDisplayName()` for UI.

a:
> `- enum.getMessageCode()` + `<spring:message>` for UI (never `getDisplayName()`).

### 2.6 Tracking del audit

- `0_Plans/audits/2daEntrega/V5/meta/raw-agent-outputs/horizontal-H1-MODELS.md` — marcar **M-12** como `- Listo` (consistente con el formato de los otros hallazgos).
- Si `ESTADO.md` o `V5/TODO_2daEntrega.md` listan M-12 como pendiente, moverlo a cerrado.

---

## 3. Tests

- **No hay tests que referencien `getDisplayName`** (verificado por grep). `AdminActionJpaDaoTest` compara con `.name()` y constantes del enum — sigue compilando sin cambios.
- No se agregan tests: el cambio es eliminación de código muerto + renombre de getter en vistas + claves i18n. Nada de lógica nueva que testear (regla `docs/testing.md`: no se testean passthrough ni vistas).

---

## 4. Verificación

```bash
# 0 ocurrencias de getDisplayName ligadas a la convención de enums/Location
grep -rn "getDisplayName\|\.displayName" \
  --include=*.java --include=*.jsp --include=*.tag \
  models services persistence webapp \
  | grep -v "UTF_8.displayName" | grep -v "normalizeDisplayName" | grep -v "providerDisplayName"
# (esperado: vacío)

# compila todo
mvn clean compile

# build completo + tests de los módulos con tests
mvn clean package
```

Smoke manual opcional: abrir catálogo (`product-card`), detalle de producto, dashboard de rents (`rent-card`) y admin/products → el nombre de la location se sigue mostrando.

---

## 5. Checklist de cierre

- [ ] `AdminActionTargetType` sin `displayName`/ctor/`getDisplayName()`; `getMessageCode()` con `@Override`.
- [ ] `Location.getDisplayName()` eliminado.
- [ ] 4 vistas migradas a `.name`.
- [ ] 3 claves `admin.action.target-type.*` en `messages`, `messages_en`, `messages_fr`.
- [ ] `docs/architecture.md:28` y `docs/guidelines.md:149` actualizados.
- [ ] M-12 marcado Listo en el raw del audit.
- [ ] `grep` de verificación vacío + `mvn clean package` verde.
