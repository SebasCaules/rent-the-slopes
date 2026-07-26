# 00 — Decisiones & Convenciones REST (SSOT de la entrega final)

> **Qué es esto.** El **contrato único** de la migración a REST + SPA. Los planes [`01-backend-rest-api.md`](01-backend-rest-api.md) y [`02-react-spa.md`](../../legacy-plans/rest-migration/final-superseded/02-react-spa.md) **no repiten** estas reglas: las **citan** (`ver 00 §X`). Si una decisión cambia, se cambia **acá** y los otros dos heredan.
>
> **Estado (2026-07-02):** diseño; **cero código** Jersey/JWT/SPA en `main` (confirmado en `analyses/estado-api-rest-repo.md`). Este set **supersede** a `0_Plans/rest-migration/plans/` (5 planes + `API_DOCUMENTATION.md`), que quedó desactualizado: se escribió con 14 preguntas abiertas que la **consulta con el profe** (2026-07-02) ya resolvió.

---

## 0. Orden de autoridad de las fuentes

Cuando dos fuentes chocan, gana la de más arriba. Está anotado en cada regla en conflicto.

1. **`sources/consulta-api-rest-entrega-final.md`** — nuestra consulta, el profe revisando **nuestro** diseño endpoint por endpoint. **Canónica.**
2. **`sources/correcciones-finales-defensa.md`** — 9 defensas ya corregidas. Define **qué penaliza** la defensa en general. Se usa como *nota de defensa* y para lo que la consulta no cubre.
3. **`concepts/rest-api-jersey.md` + `concepts/spa-frontend.md` + `sources/presentacion-*` + `sources/clases-*`** — teoría y setup técnico (Pet Store, live coding).

**Regla madre (las tres coinciden):** *Jersey reemplaza **solo** la capa de controllers.* `services`, `persistence` (100% JPA/Hibernate, patrón 1+1, clamp en el DAO), `models`, **Spring Security como motor de authz** (`@PreAuthorize` + los 5 access handlers), `MessageSource`, y las transacciones **no se tocan**. La migración es de **superficie** (controllers → recursos JAX-RS) + **de transporte de identidad** (sesión → token).

---

## 1. Recursos y URNs (modelado)

| # | Regla | Fuente | Anti-ejemplo penalizado |
|---|---|---|---|
| R1 | **La URL nombra un recurso (URN); el verbo va en el método HTTP.** Nada de acciones en el path. | consulta TL;DR#3 y §8, corr §1 | `/rents/{id}/review`, `/getUser`, `/users/create`, `/make-admin` |
| R2 | **Un atributo NO es un recurso.** `password`, `profilePicture`, `role`, `averageRating`, `status` son **campos** → se tocan con `PATCH /users/{id}` (o via representación), no con sub-recursos propios. | consulta §1,§12 | `PUT /users/{id}/password`, `POST /users/{id}/make-admin`, `/users/{id}/admin` |
| R3 | **Dos URLs al mismo recurso = error grave.** Si una colección "contiene" otra entidad fuerte, devolvé **links**, no la entidad duplicada. | consulta §3,§7, corr §1 | `/products` **y** `/users/{id}/favorites` devolviendo productos enteros; `/users/{id}` **y** `/users/email/{email}` |
| R4 | **Filtros / ordenamientos NO son recursos** — van en query params. *Litmus test del corrector:* si `POST /books/bestRated` no tiene sentido, no es un recurso. | corr §1 | `/books/bestRated`, `/api/users/top-rated`, `/locations/pending` |
| R5 | **Una URL cuyo contenido depende del usuario que llama no es URN.** | corr §1 | `/api/user` (el "yo"), `POST /shows/{id}/follows` dependiente del requester |
| R6 | **Entidad débil** (propia de un padre): se accede vía el padre, no hay colección global. | consulta §4 | `/pickup-spots` global (es `/users/{id}/pickup-spots`) |
| R7 | **Referenciás otros recursos por su id en el body** (o por URN), no por paths construidos a mano ni ids sueltos en el path de acción. | consulta §3,§7, corr §1 | `POST /products/{id}` para favoritear; `POST /users/{id}/favorites/{prodId}` |

> ⚠ **Conflicto de fuentes (R7/R8 — id-en-body vs URN-en-body vs `PUT` a URN conocida).** `corr §1` prefiere referenciar **por URN en el body** ("no por ids sueltos") y sugiere que `POST /users/{id}/favorites/{restaurantId}` "**debería ser `PUT`** (crea-o-reemplaza en una URN conocida)". La **consulta** (canónica, autoridad #1) pide lo contrario para *nuestros* endpoints: **id suelto en el body** ("no le pasás el link, le pasás el **id**" — §7 imágenes, dos veces; `POST /favorites` con `productId` en el body — §3). **Reconciliación:** seguimos la consulta, por autoridad y porque revisó *estos* endpoints puntualmente: se referencia por **id en el body**. Para favoritos en particular el diseño final es el **patrón conexión** (`POST /users/{id}/favorites {productId}` / `DELETE /users/{id}/favorites/{productId}` — ver §9): la relación N–N pura no tiene id propio, y el "agregar" sigue siendo un `POST` con el id en el body (no un `PUT`), porque lo que se crea es la conexión — mismo caso que producto–imagen, que corr no objetó. `corr` queda como principio general para casos que la consulta no cubrió.

**Namespace:** todos los recursos se sirven bajo **`/api`** (ver §8 routing). Conceptualmente `/users`, `/products`; desplegados como `/api/users`, `/api/products`. `UriInfo` lo resuelve solo en los `self` links.

---

## 2. Verbos y códigos de estado

| Verbo | Uso | Respuesta OK | Body de respuesta |
|---|---|---|---|
| `GET` | Leer (safe, idempotente, cacheable) | `200 OK` (+ `Link` si es lista) | el recurso / la lista |
| `POST` | **Crear** (no idempotente) | **`201 Created` + header `Location`** | **NINGUNO** (no devuelve el recurso) |
| `PATCH` | **Editar** (parcial; recibe el JSON con los campos a cambiar) | **`200 OK` + entidad modificada** | la entidad |
| `PUT` | Reemplazo **total** del recurso | `200 OK` / `204 No Content` | — |
| `DELETE` | Borrar | `204 No Content` | ninguno |

**Reglas duras:**

- **R8 — Nunca `PUT`, siempre `PATCH` para editar.** `PUT` solo con una razón puntual de reemplazo total. Con `PATCH` el front no tiene que averiguar qué campos cambiaron: manda solo esos. *(consulta §5)*
- **R9 — `POST`/creación → `201 Created` + `Location`, sin body.** Opcional: header custom con el id (`X-Rent-Slopes-Resource-Id`) para el front. *(consulta §5, teoría)*
- **R10 — `PATCH` → `200 OK` + la entidad** (elegido: el front la guarda directo en el estado y se ahorra el `GET` siguiente). La alternativa `204 No Content` (más "HATEOAS puro") es válida pero **no** la usamos por defecto. *(consulta §5)*
- **R11 — Códigos de error:** `400` validación · `401` sin/mal token · `403` autorizado-pero-prohibido · `404` no existe · `405` método no soportado (Jersey lo da gratis) · `409` conflicto de estado (transición inválida) · `410 Gone` token consumido/expirado · `413` upload muy grande.
- **R12 — El código HTTP alcanza para saber si salió bien.** Prohibido "siempre `200` con success/error en el body". *(convención propia del equipo — buena práctica REST estándar; no aparece literal en las fuentes. El caso más cercano en corr: "devolver `200 OK` vacío ante token inválido está mal")*
- **R12b — Un `PATCH`/`DELETE` apunta a UN URN, nunca a un set filtrado por query.** Un `PATCH /x?filtro=…` que muta muchos recursos a la vez = **"PATCH global"**, que la consulta rechaza explícitamente (*"¿Cambiarle el nombre a **todos** los users? Un `PATCH` global no vale"*). Bulk = **N operaciones individuales** desde el cliente (o un recurso batch dedicado, si se justifica). *(consulta)*

---

## 3. HATEOAS

- **R13 — Todo `GET` devuelve los links de la entidad que devolvés:** `self` + relaciones. El cliente **nunca** construye URLs. *(consulta §6, corr §1)*
- **R14 — Forma:** bloque **`_links`** por entidad (HAL-lite):
  ```json
  { "id": 17, "description": "Cerro Catedral - Base",
    "_links": { "self":  { "href": "/api/users/1/pickup-spots/17" },
                "owner": { "href": "/api/users/1" } } }
  ```
  El video usó un campo `self` plano en el DTO; adoptamos `_links` para que las relaciones tengan lugar. Los `href` los arma `UriInfo` (absolutos o relativos al context — consistentes).
- **R15 — Las relaciones fuertes van como link, NO embebidas.** Evita `LazyInitializationException`, filtrar PII, y duplicar recursos (R3). Ej.: un `Rent` linkea a `/api/products/{id}` y `/api/users/{renterId}`, no los inlinea.
- **R16 — HATEOAS "de nombre" = error grave.** Si ponés un campo link, **populalo de verdad**. Prohibido: DTOs con URIs que nunca se setean; `self` y otra rel idénticos; `POST` que devuelve `200` sin `Location`. *(corr §1)*

---

## 4. Paginación

- **R17 — Metadata de paginación en el header `Link` (RFC 8288), NUNCA en el body.** Rels `first`/`prev`/`next`/`last`. Además `X-Total-Count: <n>` con el total. El front itera siguiendo `rel="next"` hasta que no venga. *(corr §1, teoría — la consulta pide paginar pero no detalla el mecanismo de header)*
  ```
  Link: </api/products?page=1>; rel="first", </api/products?page=3>; rel="next",
        </api/products?page=1>; rel="prev", </api/products?page=9>; rel="last"
  X-Total-Count: 98
  ```
- **R18 — Paginá TODA lista**, aunque hoy sea chica (pickup spots, favoritos, reports, reviews, imágenes, conversation…). Alternativa aceptada solo para pickup spots: **límite duro (≤10)**. Si no, "se marca en la defensa". *(consulta TL;DR#7, §4)*
- **R19 — El conteo se hace con `COUNT`, no trayendo todo y contando en memoria.** Reusar el patrón **1+1** que ya está en los DAOs (native query de ids → JPQL `WHERE id IN (:ids)` + `JOIN FETCH`), con el **clamp en el DAO**. El recurso solo traduce `Page<T>` → `Link` header. *(corr §1,§4, `concepts/hibernate-jpa.md`)*
- **R20 — El body de una colección es un array limpio**, sin wrapper `{items, pagination}`.

---

## 5. Content negotiation, versionado y MIME types

- **R21 — Versionado por vendor media type:** `application/vnd.paw.<recurso>.v1+json` (ej. `application/vnd.paw.product.v1+json`). Documentar los content-types propios (modelo: API de GitHub). *(concepts §2, teoría)*
- **R22 — El MIME type define solo el FORMATO/representación; nunca la operación.** ⚠ **Conflicto de fuentes:** la **consulta** propone un MIME especial *"decorated"* sobre `GET /products/{id}` para agregar `averageRating` calculado (§9) — esto es **legítimo** porque es **content negotiation sobre un `GET`** (misma entidad, representación más rica), no un cambio de operación. La **corrección** penaliza que un `POST`/`PATCH` cambie de comportamiento según el MIME type. **Reconciliación (seguimos ambas):** MIME especial ✅ solo para **representación en `GET`**; ❌ nunca para elegir qué hace un `POST`/`PATCH`. *(ver también §7 reset — el único punto donde la consulta roza esta línea)*
- **R23 — Un vendor MIME usado para *todo* no es superior a `application/json`.** Usalo con intención (versionar, "decorated"), no como decorado universal. *(corr §1)*

---

## 6. Autenticación stateless (JWT)

La app pasa a **stateless**: sin `JSESSIONID`, sin `formLogin`, sin `rememberMe`. Se reusa **Spring Security como motor de authz** (`@PreAuthorize` + los 5 access handlers + `UserDetailsService`); solo cambia el **transporte de identidad**.

- **R24 — Sin `/login` como recurso.** El login es autenticarse con **Basic** contra cualquier endpoint de auth. `Authorization: Basic base64(email:password)` — **base64 obligatorio** (mandar `email:password` crudo = error grave). *(teoría, corr §1)*
- **R25 — Los tokens vuelven en headers de RESPONSE dedicados:** `X-Access-Token` y `X-Refresh-Token`. **No** devolver el token en `Authorization` (es un header de *request*; devolverlo ahí en el login está flaggeado en ~5 defensas). *(corr §1; ⚠ la teoría del Pet Store en `concepts/rest-api-jersey.md §4` mostraba el token en el **body** — seguimos la corrección: header dedicado)*
- **R26 — Las requests autenticadas llevan `Authorization: Bearer <accessToken>`.** *(teoría — estándar; no confundir con R25, que es sobre la RESPONSE del login)*
- **R27 — Refresh:** ante `401 {code: TOKEN_EXPIRED}` el cliente reintenta mandando el **refresh token**; el server **rota los DOS** (emite access+refresh nuevos → refresh **single-use** → sin replay). **`403` NO se refresca** (es autorización, no autenticación: refrescar no ayuda). *(teoría, corr §1)*
- **R28 — El refresh se resuelve **reintentando el request que falló** desde un interceptor central del front, no con un round-trip dedicado repetido en cada llamada.** Un refresh-token-por-request = riesgo de replay = error grave. *(corr §1)*
- **R29 — Delegar en `UserDetailsService`**; nada de validar credenciales a mano en el recurso ni lanzar `BadCredentialsException`/`403` manual. *(corr §1)*
- **R30 — CSRF disabled es correcto** en una API stateless (no es finding — coincide con `docs/security.md`).
- **R30b — CORS:** en producción el SPA se sirve del **mismo WAR** (mismo origen, §8) → no hace falta habilitar CORS; en dev el proxy de Vite (`/api` → `:8080`) también lo evita. Si igual se configurara: (a) **nunca** wildcard `*` ni whitelist de `localhost` en la config de producción (abre CSRF); (b) preferir `permitAll()` en el `SecurityFilterChain` sobre `WebSecurityCustomizer.ignoring()` — `ignoring()` saltea CORS **y** la renovación de token; (c) nunca marcar el mismo endpoint como `ignored` **y** protegido por un voter a la vez. *(corr §1 "Seguridad de la superficie API")*
- **JWT:** HS256, secret externalizado (`@Value`), `jjwt`. Access corto (~15 min), refresh largo (equivalente al viejo remember-me).

---

## 7. Reset de password y verificación (token = contraseña temporal)

Patrón unificado (consulta §2,§12). **No existe** endpoint `/reset-password` ni `/password-recovery-token`.

1. El backend genera un **token** (UUID random persistido en la tabla de tokens `userId ↔ token`; podría ser un JWT corto), **TTL corto** (5 min o lo elegido) + `@Scheduled` que limpia vencidos.
2. Ese token **funciona como una contraseña temporal**, equivalente a la password guardada.
3. El mail lleva **`?token=...&email=...`** (ambos: la redención necesita construir `Basic base64(email:token)` — hoy los builders de URL solo ponen `?token=`, hay que agregar `&email=`); viajan al **frontend** como **query params**, pero al **backend** el par viaja en `Authorization: **Basic** email:token`.
4. El backend reconoce la password temporal, la deja pasar, y devuelve **access + refresh** válidos.
5. El front redirige a "nueva contraseña" → **`PATCH /users/{id}`** con la password nueva (cambio de contraseña común).
6. **Verify de cuenta** = mismo mecanismo (el primer login se hace con el token temporal recibido por mail).
7. **Un solo MIME de "token-request"** para todos los disparos (reset / re-envío de verify / reactivación de cuenta self-deactivated): `POST /users` con ese MIME + `{email}`; el **backend decide qué mail manda** según el estado de la cuenta (no verificada → verify; activa → reset; self-deactivated → reactivación, y re-habilita al redimir el token). Una representación, cero endpoints extra, y el response es siempre el mismo (anti-enumeración).

**⚠ Conflicto de fuentes — cómo se DISPARA el "mandame el mail de reset":**
- **Consulta (canónica):** `POST /users` con un **MIME type especial** para "reset" y el `email` en el body. → **seguimos esto.** *(La consulta lo transcribe hablado como "`POST /user`" en singular; se normaliza al plural `users` — la URN del recurso en todo el contrato, R1. Una sola URL: la misma que el registro, distinguida por el MIME type de la representación.)*
- **Corrección (nota de defensa):** un alumno preguntó la forma correcta; el corrector avaló **`PATCH /users/{id}` pidiendo blanquear la password a `null`**, y marcó `POST /users/password-recovery-token` como error (no es entidad de dominio). También: "el MIME type nunca define la operación".
- **Decisión (default #4 — nuestra consulta manda):** implementamos el disparo como en la consulta, **pero** dejamos el `PATCH`-blanqueo documentado como alternativa por si en la defensa lo cuestionan. Nota de riesgo: el disparo-por-MIME-en-`POST` es el **único** punto donde nuestra consulta roza la línea de R22 — tenerlo listo para justificar (es "una representación/variante del recurso `user`", no una operación nueva).

---

## 8. Routing web (API + SPA en el mismo WAR)

⚠ **Corrección importante sobre los planes viejos.** El set `plans/` monta Jersey en `/*` con `forwardOn404=true`. Eso tiene **exactamente** el bug que la defensa castiga como reclamo #1: un `GET /products/999` genuino (producto inexistente) haría *forward* a `index.html` en vez de devolver `404 JSON`. *(que refrescar una ruta del SPA no pueda dar 404 es corr §3 / spa deck; que `forwardOn404` sobre `/*` colisione con los 404 de dominio de la API es inferencia de diseño nuestra — la solución `/api/*` la evita de raíz)*

**Diseño adoptado — namespace `/api` + precedencia de `servlet-mapping` (sin filtro custom, sin Java):**

```xml
<!-- 1. Jersey SOLO para la API → un 404 de API es 404 JSON, no forward -->
<filter-mapping> <filter-name>jersey</filter-name> <url-pattern>/api/*</url-pattern> </filter-mapping>
<!-- 2. assets estáticos del SPA → default servlet (con cache no condicional, §10) -->
<servlet-mapping> <servlet-name>default</servlet-name> <url-pattern>/assets/*</url-pattern> </servlet-mapping>
<!-- 3. catch-all → index.html del SPA (deep-links de rutas client-side) -->
<servlet> <servlet-name>spa</servlet-name> <jsp-file>/index.html</jsp-file> </servlet>
<servlet-mapping> <servlet-name>spa</servlet-name> <url-pattern>/*</url-pattern> </servlet-mapping>
```

- **R31 — La API vive bajo `/api/*`;** el SPA se sirve del resto. Los patterns más específicos ganan, así que solo las **rutas client-side reales** caen al catch-all `index.html`. *(spa deck — versión `web.xml` es la autoritativa; el rótulo "SpaFilter" del slide es engañoso)*
- **R32 — Jersey queda DETRÁS de `OpenEntityManagerInViewFilter` y `springSecurityFilterChain`** en el orden de filtros (esos aplican primero). *(concepts §5)*
- **R33 — Refrescar/compartir/bookmarkear cualquier ruta del SPA NO puede dar 404** ni la página de error de Tomcat. Prohibido el atajo "mapear todo 404 a index.html" (rompe los errores JSON de la API). *(corr §3)*
- **R34 — El base path del bundler DEBE coincidir con el context-path del WAR** (`vite.config.js → base`), o los assets dan 404. *(spa deck)*

---

## 9. Reglas por recurso (resumen — detalle de endpoints en `01 §Rollout`)

| Recurso | Reglas específicas (consulta) |
|---|---|
| **users** | password/foto/role/status = **atributos** → `PATCH /users/{id}` (R2). Foto en 2 pasos: `POST /images` (→`201`+`Location`+header id) → `PATCH /users/{id}` con el **image id**. Promover admin / desactivar = `PATCH` del campo, no sub-recurso de acción. `PATCH` global (a "todos los users") no vale. |
| **favorites** | `GET /users/{id}/favorites` = lista **paginada de links** a `/products/{id}` (R3), no productos enteros. Agregar = `POST /users/{id}/favorites` con `productId` en el body. Sacar = `DELETE /users/{id}/favorites/{productId}` = borra la **conexión**. Sin `PUT`. ⚠ **Ajuste al código real:** la consulta esbozó `POST /favorites` + `DELETE /favorites/{id}` asumiendo un id propio del favorito; nuestro modelo es N–N **puro** (`user_favorites` con PK compuesta, `@ManyToMany`, sin surrogate id). En vez de migrar el schema, se adopta el **patrón conexión que la misma consulta avaló para imágenes de producto (§7)**: la identidad de la relación es el par — `DELETE .../favorites/{productId}` borra la conexión, no el producto. Defensa: "favorito = relación sin atributos propios, mismo caso que producto–imagen". |
| **pickup-spots** | Entidad débil → `/users/{id}/pickup-spots`. `GET` **paginado** o límite ≤10 (R18). `self` + `owner` links. |
| **products/images** | N–N. `GET /products/{id}/images` = links a `/images/{id}`. Agregar = `POST /products/{id}/images` con **image id** (no el link). Borrar = `DELETE /products/{id}/images/{imgId}` = **borra la conexión, no la imagen**. Subir = 2 requests (`POST /images` binario → luego `POST /products/{id}/images`). |
| **images** | `/images/{id}` = el **binario** (identidad fuerte, existe una vez). `POST /images` para crearla (→`201`+`Location`+header id). **Setear el `Content-Type` correcto** o no anda. **Binario real con headers, NUNCA base64 en JSON** (~50% overhead, rompe cache). |
| **reviews** | `POST /rents/{id}/reviews` (plural; el verbo va en HTTP). La review es entidad fuerte, propia de **una** renta. La **respuesta** del provider es un **atributo** de la review (una sola, solo el dueño del producto). |
| **averageRating** | No como atributo crudo. `GET /products/{id}` con MIME **"decorated"** → números calculados en header custom `X-Rent-Slopes-*` (R22). El front arma el objeto con parte del body + parte de headers. |
| **rents** | Aceptar/transicionar = **`PATCH /rents/{id}`**. **Autorización primero** (`@PreAuthorize` → `403` si falla) → **después** validación; **los campos aceptados del `PATCH` dependen del rol** (provider/renter/admin). Estados: `409` si la transición es inválida. El "block" queda **encapsulado**: pausas vía `/products/{id}/pauses` (statu quo) y reservas vía `/rents/{id}`; se **descarta** el `/blocks/{id}` top-level con `type` que la consulta esbozó — crearía una segunda URL para la misma reserva (R3). Ver §12 P15. |
| **reports** | `GET /reports` **paginado**; `POST /reports` con `productId`; **`PATCH /reports/{id}`** (id en la URL — sin id no hay qué patchear) para resolver. **Bulk = N × `PATCH /reports/{id}`** desde el cliente; **nunca** `PATCH /reports?filtro=` (= "PATCH global", R12b). `GET /reports?product={id}` sirve a admin **y** provider con la **misma URN**: payload filtrado por rol server-side — el provider no ve la identidad del reportante (los campos sensibles se **omiten** del DTO según rol, igual que los links condicionales R14). |
| **reports/conversation** | Idas y vueltas admin↔reportado = sub-recurso **`/reports/{id}/conversation`** (plural), ordenado por timestamp. **`POST` + `GET`, sin `DELETE`** (no se borra). *(Si fuera una única pregunta/respuesta, iría dentro del report como atributo.)* |
| **locations** | El estado (`pending`, etc.) es un **estado**, no un recurso: `GET /locations?status=pending`; **un no-admin no puede filtrar por ese estado**. `PATCH /locations/{id}` para estado/nombre. El mismo patrón admin-only aplica a los filtros de moderación de productos: `GET /products?status=&titleQuery=&providerQuery=` (ver `01 §5 Ola 1`). |
| **admin invites** | No es recurso. Invitar = crear/parchear el user con `role=admin` y password `null` + mail con token temporal (§7). `PATCH /users/{id}` si existe (`404` si no), o `POST` para crearlo con el rol. |

---

## 10. Cache (pedido por enunciado — flaggeado en ~8/9 defensas)

- **R35 — Cache no condicional (inmutable) + cache busting / file-revving van SIEMPRE JUNTOS.** Uno sin el otro es inútil y se marca grave. *(corr §2)*
- **R36 — El hash de contenido es parte del nombre del archivo** estático (`main.abc123.js`). Assets con `Cache-Control: public, max-age=<mucho>, immutable`. *(spa deck)*
- **R37 — Imágenes de BD editables NO pueden usar cache inmutable plano** (no se actualizarían): URL que cambia con el contenido **o** cache condicional por **ETag**. *(corr §2)*
- **R38 — El cliente NO pisa el cache del servidor** con `Pragma`/`Cache-Control: no-cache` (`Pragma` es inválido; `Expires: 0` sobre assets revved anula el propósito). *(corr §2)*

---

## 11. Errores, capas y testing (lo que la defensa cruza con TP1/TP2)

- **R39 — `ExceptionMapper<E>` por status, registrado; NADA de try/catch por método** en el recurso (el `500` ante excepción no capturada ya es el default de Jersey → `catch(Exception)` genérico es inútil). Portar el `GlobalExceptionHandler` 1:1. *(corr §1, `concepts §8`)*
- **R40 — `jersey-bean-validation` en `webapp/pom.xml <dependencies>`** (no solo en el `<dependencyManagement>` del padre) o `@Valid` **pasa de largo** y un POST inválido da **500 en vez de 400**. Es *el* gotcha del video. *(concepts §8)*
- **R41 — `ConstraintViolationMapper`** extrae el **leaf** del property path (`password`, no `create.arg0.password`) y **localiza** con el `MessageSource` de Spring + `Accept-Language`. **No** usar `LocaleContextHolder.getLocale()` (NPE en el contexto Jersey — asegurar el locale en la cadena de filtros). *(concepts §8)*
- **R42 — DTOs en la frontera, nunca entidades JPA.** Sin tipos `java.sql`. Sin filtrar PII (los emails + el flag admin de *todos* los users = error grave). Sin datos agregados que no se pueden setear en create/update. Sub-objetos como objeto embebido, no props sueltas (`oneStar`, `twoStar`). *(corr §1)*
- **R43 — Lógica de negocio en services, no en el recurso.** El recurso no inicializa modelos ni re-busca data ya presente; sin magic strings/números; sin nombres de columnas/alias en el recurso. `@Transactional` **solo** en services (nunca en la capa web). `BadRequestException` no va en módulos no-web; los `ExceptionMapper` no van en el package de seguridad. *(corr §1,§4)*
- **R44 — La app nunca crea archivos en disco** (`File.deleteOnExit` leakea + llena disco = grave). **Fechas en ISO 8601**, no arrays de componentes. *(corr §4)*
- **R45 — Tests de frontend OBLIGATORIOS por enunciado** ("no hay un solo test de frontend" aparece en casi todas). Testear **lógica de negocio** (manejo/persistencia de estado) mockeando la API; **no** la parte estática. *(corr §3, spa §6)*
- **R46 — El SPA es un módulo Maven** y `webapp` declara dependencia sobre él para que `mvn clean package` genere el build completo. **Debe** buildear y deployar funcionando. *(corr §3)*
- **R47 — Tests de persistencia siguen las reglas de `docs/testing.md`** (unitarios de verdad, cubren writes, `JdbcTestUtils`, sin usar la CUT en el setup). El *pitfall de DI* que marca la defensa (un `*JdbcDaoTest` ejercitando la impl JPA) ya no aplica: no quedan `JdbcDao`. *(corr §4)*

---

## 12. Preguntas abiertas → estado tras la consulta

Las 14 preguntas de `plans/API_DOCUMENTATION.md §10`, actualizadas:

| # | Pregunta | Estado |
|---|---|---|
| P1 | Versionado por media type | **Resuelto:** vendor MIME `application/vnd.paw.<r>.v1+json` (R21) |
| P2 | Refresh token | **Resuelto:** sí, single-use, rota ambos (R27) |
| P3 | Revocación | **Resuelto (implícito):** refresh single-use + TTL; sin blacklist explícita salvo logout |
| P4 | Paginación `Link` vs `X-Total-Count` | **Resuelto:** ambos (R17) |
| P5 | Transiciones de Rent (modelo A/B/C) | **Resuelto:** **`PATCH` + authz-primero + campos-por-rol** (§9 rents; consulta §13). Se descarta el "híbrido con sub-recursos de acción" |
| P6 | Mutaciones admin sobre users | **Resuelto:** `PATCH` del campo (`role`/`status`), no sub-recurso (R2, §9) |
| P7 | HATEOAS | **Resuelto:** `_links` por entidad, links reales (R13–R16) |
| P8 | Replicar producto | **Abierto (menor):** modelar como `POST /products` con `source` en el body, no `/replicate` (acción). Confirmar en implementación |
| P9 | i18n en SPA | **Resuelto:** `react-i18next`, locale por `Accept-Language` al backend (R41) |
| P10 | Framework SPA | **Resuelto:** **React + Vite + TanStack Query** (consulta §14) |
| P11 | Multipart vs base64 imágenes | **Resuelto:** binario real + headers; nunca base64 JSON (§9 images, R37) |
| P12 | Namespace `/api` | **Resuelto:** sí, `/api/*` (R31, §8) |
| P13 | Coexistencia MVC+REST vs big-bang | **Decisión:** big-bang de la superficie web (JSP fuera al terminar el SPA); ver alcance |
| P14 | Alcance del final | **Decisión de trabajo:** olas 0–3 (auth + catálogo + reserva + moderación) = **mínimo demostrable**; olas 4+ completan paridad. Confirmar con el equipo (ver `01 §Rollout`) |
| P15 | Modelo de pausas: `/products/{id}/pauses` vs `/blocks/{id}` top-level | **Resuelto (decisión propia):** se mantiene `/products/{id}/pauses` (statu quo); se descarta `/blocks/{id}` top-level — un `Rent` ya vive en `/rents/{id}`, un block top-level duplicaría esa URN (R3). La consulta esbozó ambas sin cerrar ("en pausas no usamos `blocks` directamente") |

---

## 13. Checklist de defensa (pegar en el PR final)

- [ ] Cada recurso = **una** URN; sin acciones-verbo, sin filtros-como-recurso, sin dos-URLs-mismo-recurso.
- [ ] Atributos (`password`/`role`/`status`/foto) por `PATCH`, no sub-recursos; `averageRating` **solo lectura** vía MIME decorated sobre `GET` (R22) — nunca PATCHeable.
- [ ] `POST`→`201`+`Location` sin body; `PATCH`→`200`+entidad; `DELETE`→`204`.
- [ ] `_links` poblados de verdad en cada respuesta; el cliente no construye URLs.
- [ ] Paginación en `Link` header (+`X-Total-Count`), `COUNT` no select-all, TODA lista paginada.
- [ ] Stateless: sin `JSESSIONID`; access token en `X-Access-Token`, request con `Bearer`; refresh single-use rota ambos; refresh-by-retry.
- [ ] Basic en base64; authz delegada a Spring Security; sin chequeos manuales de credenciales.
- [ ] CORS: mismo origen (SPA dentro del WAR); sin wildcard ni localhost en prod; `permitAll()` sobre `ignoring()` (R30b).
- [ ] Favoritos: saber defender el **patrón conexión** (`POST /users/{id}/favorites {productId}` / `DELETE .../{productId}`): relación N–N pura sin id propio, mismo caso que producto–imagen (consulta §7); y por qué no `PUT` (corr §1): lo que se crea es la conexión, con el id en el body (⚠ §1, §9).
- [ ] `ExceptionMapper` por status; `jersey-bean-validation` presente; mensajes localizados por `Accept-Language`.
- [ ] DTOs sin PII, sin `java.sql`, sin agregados no-seteables; imágenes binario+headers, no base64.
- [ ] Cache no condicional **+** file-revving juntos; ETag para imágenes de BD editables; el cliente no pisa el cache.
- [ ] SPA: estado en la URL (bookmark/refresh/back-forward andan); deep-link no da 404; `<title>` por página; interceptor central de Axios/TanStack; tests de lógica.
- [ ] Módulo `frontend` Maven; `mvn clean package` produce el WAR completo y deploya.
- [ ] Jersey detrás de OEMIV + Spring Security; `@Transactional` solo en services.

---

## Ver también
- [`01-backend-rest-api.md`](01-backend-rest-api.md) — infra Jersey + JWT + DTOs/HATEOAS + ExceptionMappers + rollout de recursos (teoría + pasos).
- [`02-react-spa.md`](../../legacy-plans/rest-migration/final-superseded/02-react-spa.md) — SPA React+Vite+TanStack, hosting en el WAR, deep-linking, cache, tests (pasos auto-chequeantes).
- Fuentes: `sources/consulta-api-rest-entrega-final.md` · `sources/correcciones-finales-defensa.md` · `concepts/rest-api-jersey.md` · `concepts/spa-frontend.md` · `analyses/estado-api-rest-repo.md`.
- Superseded: `0_Plans/rest-migration/plans/` (histórico; NO seguir sus decisiones de `PUT`/`forwardOn404`/preguntas-abiertas).
