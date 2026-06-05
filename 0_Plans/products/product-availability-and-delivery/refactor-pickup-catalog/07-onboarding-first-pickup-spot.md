# Etapa 07 — Onboarding: completar el primer pickup spot (muro duro)

> **Etapa 7 de 7.** Resuelve el estado "a medias" que dejó la incorporación tardía de `address` /
> `availability_from` / `availability_to` a `users`: algunos usuarios tienen 1 o 2 de esos 3 campos cargados
> (y por ende **no** recibieron spot seed en la migración). A esos —y solo a esos— se los **obliga a crear su
> primer pickup spot al loguearse** (muro duro) antes de poder navegar a cualquier otra cosa.
> **Pre-requisito:** Etapas 01–06 completas.
> **Output:** `mvn clean test` verde; el muro funciona end-to-end en `mvn jetty:run`.

---

## Estados de usuario tras la migración (V48)

| Estado | `address` / `from` / `to` | ¿Spot seed? (V48) | Comportamiento |
|---|---|---|---|
| **Completo** | los 3 cargados | **Sí** (1 spot) | Normal. Ya tiene catálogo. |
| **A medias** | 1 o 2 cargados | No | **Muro duro al loguear** → crear primer spot (esta etapa). |
| **Vacío** | los 3 en NULL (incl. usuarios nuevos) | No | Sin muro. Navegan/alquilan libre; solo chocan con el **gate de publicar** (Etapa 04/06) si intentan vender. |

> El muro distingue "a medias" de "vacío" para no molestar a quien nunca empezó a cargar nada (un renter
> puro). El "a medias" es un estado inconsistente que conviene cerrar.

Predicado del muro (sin query nueva sobre las columnas — ya están en el `User` en memoria):

```
requiresOnboarding(user) =
    user.hasPartialProfile()                    // 1 o 2 de los 3 campos no-null (ni 0 ni 3)
    AND NOT pickupSpotService.userHasAnySpot(user.id)   // todavía no tiene spot activo
```

`userHasAnySpot` ya existe (Etapa 04). `hasPartialProfile()` se agrega al modelo (abajo).

---

## 1. Modelo (`models`) — campos faltantes derivados

`User` mantiene sus 3 columnas (no se borran). Se agregan **métodos de dominio derivados** (puros, sin deps):

```java
// Cuáles de los 3 campos del perfil faltan (para la alerta).
public List<ProfileField> missingProfileFields() {
    final List<ProfileField> missing = new ArrayList<>();
    if (address == null || address.isBlank()) missing.add(ProfileField.ADDRESS);
    if (availabilityFrom == null)             missing.add(ProfileField.AVAILABILITY_FROM);
    if (availabilityTo == null)               missing.add(ProfileField.AVAILABILITY_TO);
    return missing;
}

// "A medias" = falta 1 o 2 (no los 3, no ninguno).
public boolean hasPartialProfile() {
    final int missing = missingProfileFields().size();
    return missing == 1 || missing == 2;
}
```

Nuevo enum `models/enums/ProfileField` siguiendo la convención del proyecto (implementa `HasMessageCode`,
expone `getMessageCode()` con `@Override`):

```java
public enum ProfileField implements HasMessageCode {
    ADDRESS("profile.field.address"),
    AVAILABILITY_FROM("profile.field.availabilityFrom"),
    AVAILABILITY_TO("profile.field.availabilityTo");
    // ctor + getMessageCode()
}
```

> Es lógica derivada de los propios campos del `User`, así que vive bien como método de dominio (no en el
> JSP ni en el controller). La vista solo itera `missingProfileFields()` y resuelve `<spring:message>`.

---

## 2. Interceptor (muro) — `webapp/interceptor`

`PickupSpotOnboardingInterceptor implements HandlerInterceptor` en
`ar.edu.itba.paw.webapp.interceptor` (mismo paquete que `PersistingLocaleChangeInterceptor`). `@Component`.

`preHandle`:
1. Resolver el usuario autenticado vía **`AuthenticationFacade`** (no `SecurityContextHolder` directo). Si es
   anónimo → `return true` (sin muro).
2. Si `requiresOnboarding(user)` es **false** → `return true`.
3. Si la request ya apunta a la pantalla de completar, a `/logout`, a assets estáticos o a `/error/**` →
   `return true` (no encerrar al usuario; debe poder completar y desloguearse).
4. Si no → `response.sendRedirect(<c:url>/profile/pickup-spots/setup)` y `return false`.

**Allowlist** (rutas permitidas aun estando "a medias"):
`/profile/pickup-spots/setup` (GET y POST), `/logout`, `/css/**`, `/js/**`, `/assets/**`, `/images/**`,
`/favicon.ico`, `/error/**`, `/.well-known/**`, y el endpoint de cambio de idioma (para que el locale switch
no quede bloqueado). Mantener la lista alineada con la de `permitAll()` de `WebAuthConfig`.

Registrar en `WebConfig.addInterceptors`:

```java
registry.addInterceptor(pickupSpotOnboardingInterceptor);   // inyectado por tipo, junto al de locale
```

> **Por qué interceptor y no filtro de Spring Security:** es una regla de **completar perfil**, no de
> autenticación/autorización. El ACL (`WebAuthConfig`) sigue intacto; el muro es una capa MVC por encima.
> Inyecta `PickupSpotService` (interface de `service-contracts`) — un interceptor es un cliente válido de un
> service, igual que un controller.

> **Costo:** para usuarios "a medias" hace 1 query (`userHasAnySpot`) por request hasta que completan. Es un
> conjunto chico y transitorio (en cuanto crean el spot, el predicado se vuelve false y el muro desaparece).
> No hace falta cachear.

---

## 3. Pantalla de completar — controller + vista

**Controller** (`PickupSpotSetupController` o método en `ProfileController`):
- `GET /profile/pickup-spots/setup`:
  - Si el usuario **no** requiere onboarding (ya tiene spot o perfil completo/vacío) → redirect a `/` (no
    mostrar la pantalla a quien no corresponde).
  - Arma un `PickupSpotForm` (Etapa 05) **pre-poblado** desde las columnas legacy que sí tenga
    (`description ← address`, `availabilityFrom`, `availabilityTo`); los faltantes quedan vacíos.
  - Pasa `missingFields = loggedUser.missingProfileFields()` para la alerta.
- `POST /profile/pickup-spots/setup`:
  - `@Valid PickupSpotForm` + `BindingResult` (mismas reglas que el alta normal: description no-blank ≤200,
    from/to obligatorios, from < to).
  - En éxito → `pickupSpotService.addSpot(...)` → el usuario deja de cumplir el predicado (ya tiene spot) →
    redirect a `/` (o a `?publishIntent` si venía a publicar). PRG.
  - En error → re-render de la pantalla con el form y la alerta.

**Vista** `WEB-INF/views/profile/pickup-spot-setup.jsp`:
- Layout simple y centrado (es un wall): **alerta** listando qué falta —
  `<c:forEach var="f" items="${missingFields}"><spring:message code="${f.messageCode}"/></c:forEach>` — y el
  form del pickup spot. `<c:out>` para cualquier valor pre-poblado. `<c:url>` en el action.
- Sin navbar completa o con navbar mínima (solo logout + idioma), para reforzar que no hay a dónde ir hasta
  completar. Reusar `<paw:time-wheel>` para los horarios como el resto de los forms de spot.

---

## 4. i18n (es / en / fr)

```
profile.field.address
profile.field.availabilityFrom
profile.field.availabilityTo
onboarding.pickupSpot.title           # "Completá tu punto de retiro para continuar"
onboarding.pickupSpot.intro           # explica por qué (perfil incompleto)
onboarding.pickupSpot.missing         # "Te falta completar: {campos}" (o lista)
onboarding.pickupSpot.submit
```

`messages_es.properties` existe (hereda del default).

---

## 5. Relación con el resto

- **No reemplaza** el gate de publicar (Etapa 04/06): el usuario "vacío" (3 NULL) nunca ve el muro, pero al
  intentar **publicar** sí se le exige tener ≥1 pickup spot (`PublishPrerequisite.PICKUP_SPOTS`) + CBU. El
  muro es solo para cerrar el estado "a medias".
- **CBU** sigue siendo prerequisito de publicar aparte (no entra en el muro — el muro es solo los 3 campos →
  primer spot).
- Una vez creado el primer spot, el usuario gestiona su catálogo normal desde el perfil (Etapa 06).

---

## 6. Tests

- `webapp` no se testea (convención del proyecto), así que el interceptor y el controller no llevan test.
- El predicado derivado **sí** se puede testear barato si se quiere, pero `models` no tiene tests en este
  proyecto (solo `persistence` y `services`). Si `userHasAnySpot` / la lógica del gate quedaran en un service
  con ramas, cubrirlas ahí (Etapa 04 ya cubre `userHasAnySpot`). `User.missingProfileFields()` /
  `hasPartialProfile()` son puros y triviales; sin test dedicado (no hay tests en `models`).

---

## Verificación / smoke

```bash
mvn clean test
cd webapp && mvn jetty:run
```

1. Usuario "a medias" (p.ej. solo `address`) loguea → es redirigido a `/profile/pickup-spots/setup` y no
   puede ir a ningún otro lado; la alerta dice "faltan: horario desde / horario hasta".
2. Completa el form (los 3 campos) → se crea el spot → el muro desaparece y queda en el home.
3. Usuario "vacío" (3 NULL) loguea → **no** ve muro; navega libre. Al intentar publicar → gate de pickup spot.
4. Usuario "completo" (con spot seed) → nunca ve el muro.
5. Desde el muro, el botón de logout funciona (no queda encerrado).

> **Fin del refactor + onboarding.** Cerrar actualizando `0_Plans/CATALOG.md` y el índice del feature.

---

## Desviaciones de implementación (lo que cambió respecto a este plan)

> **Estado: IMPLEMENTADA ✅** — `mvn clean test` verde. Diferencias reales vs. lo planeado:

1. **Allowlist del interceptor: NO se agregó el endpoint de cambio de idioma.** El plan lo incluía en la lista.
   En su lugar, el muro se registra en `WebConfig.addInterceptors` **después** de
   `PersistingLocaleChangeInterceptor`: el de locale corre primero y persiste el `?lang` aunque el muro redirija
   esa request. Resultado equivalente sin ensuciar la allowlist. La allowlist final es: `SETUP_PATH` (GET y POST),
   `/logout`, `/css/`, `/js/`, `/assets/`, `/images/`, `/error/`, `/.well-known/` y `/favicon.ico`.
2. **Controller dedicado `PickupSpotSetupController`** (la opción "controller nuevo" del §3), no un método en
   `ProfileController`.
3. **Éxito del POST redirige siempre a `/`.** El plan ofrecía "`/` o `?publishIntent` si venía a publicar"; no se
   implementó el carry de `publishIntent` (simplificación — el usuario llega al home liberado y, si quería
   publicar, el flujo de publicar lo vuelve a guiar).
4. **Navbar del muro: `<paw:auth-navbar/>` (idioma + theme) + un `<form>` de logout propio en la card.** El plan
   pedía "navbar mínima (solo logout + idioma)". `auth-navbar` ya da idioma (y theme) pero **no** trae logout, así
   que el logout se agregó como botón dentro de la pantalla para que el usuario nunca quede encerrado.
5. **No se reusó `<paw:time-wheel>`** en la pantalla del muro: `<input type="time">` nativos, consistente con la
   decisión de la Etapa 06 (ver desviación 5 de ese plan).
6. **Guard duplicado en el controller.** Tanto `GET` como `POST /profile/pickup-spots/setup` chequean
   `requiresOnboarding` y redirigen a `/` si no aplica (defensa: que nadie que no corresponda vea/postee la
   pantalla). El predicado autoritativo sigue en el interceptor.
7. **i18n:** las 7 claves del §4 (`profile.field.*` + `onboarding.pickupSpot.*`) se agregaron en los 3 bundles.
   `navbar.logout` se reusó (ya existía) para el botón de logout del muro.
