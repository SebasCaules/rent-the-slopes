# DICTAMEN FORENSE — AUDITORÍA GENERAL PAW Rent The Slopes (2daEntrega · V5)

> **Auditor:** General Audit (vertical + horizontal) — pasada que **pisa** la V5 previa
> **Caso:** `paw-2026a-10` · branch `main` · commit `d005ce61`
> **Fecha:** 2026-06-03
> **Metodología:** doble pasada paralela — **9 agentes verticales** (por feature, de raíz a punta) + **8 agentes horizontales** (por capa, cross-feature), deduplicación cruzada y **re-validación contra el código** de cada hallazgo (anti-alucinación). Inventario: **326 `.java`** · **42 JSP** + **50 `.tag`** · **25 CSS** + **10 JS** · **45 migraciones Flyway** · `schema.sql` + `populator.sql` (HSQLDB) · 15 tests de persistencia + 17 de servicios.
> **Veredicto:** sistema **funcional y maduro** — la mayoría de los 65 hallazgos consolidados de V1→V4 están **realmente cerrados** (verificado en código, no asumido). Esta pasada confirma esos cierres, **rechequea los pendientes** y descubre hallazgos que las pasadas anteriores no cachearon. **34 hallazgos vivos al momento del audit; 26 activos tras los fixes del H3-SERVICES + capa VIEWS (2026-06-05): 0 CRÍTICOS · 3 ALTOS · 12 MEDIOS · 11 BAJOS**. Cerrados post-audit: L2, L6, C2, B5 (commits `c053845a`, `203ab7a2`, `79156946`, `de1c182d`) + M-H3-01 (`e4517238`, hallazgo de H3 raw no reflejado en este TODO) + **V1, I1, V2, V3** (capa VIEWS; commits `f471e9c6`, `5b68993b`, `438cf1f3`, `9968e2ed`) + **I4** (capa VIEWS, obs. H8 I-6 `<title>` brand-only en landing; commit `f324e251`). Los ALTOS son **nuevos** (no estaban en V1→V4): un IDOR de copia de imágenes en `replicateProduct`, session fixation en el auto-login manual, y corrupción de `totalCount` en el catálogo con filtro de fechas. Ninguno bloquea el flujo principal hoy; los tres tienen fix acotado. **`mvn clean test` → BUILD SUCCESS.** (Nota de rechequeo: el cuarto "ALTO" de la pasada inicial —"migración Flyway editada post-apply", B1— se **reclasificó a observación cerrada**: `WebConfig.flyway()` ya llama `flyway.repair()` en cada arranque (`WebConfig.java:127`, commit `1480b0c3`), que neutraliza el checksum mismatch automáticamente; el `V41` actual ya contiene los `ALTER TABLE products`. Ver §B/B1.)

---

## CONTEXTO

Auditoría **completamente nueva** sobre el estado actual del código. Las pasadas V1–V4 (consolidadas en [`../ESTADO.md`](../ESTADO.md)) y la V5 previa (preservada en [`meta/_prev-v5/`](meta/_prev-v5/)) se usaron **solo como referencia de qué rechequear**, nunca como fuente de hallazgos: cada item se re-derivó leyendo el código a `d005ce61`.

Esta pasada sirve a los **cuatro ángulos** pedidos:
1. **§A — Errores ya corregidos** (verificados en código).
2. **§B — Hallazgos nuevos / no cacheados** (foco principal — tabla y secciones detalladas).
3. **§C — Fuera de lo corriente** (anomalías, dead code, configs raras, mismatches).
4. **§D — Hallazgos de auditorías anteriores aún SIN corregir** (rechequeo real, no copia de ESTADO.md).

Metodología por hallazgo: el agente lo propuso con `archivo:línea` → el orquestador **releyó el rango** y la **fuente canónica** (`docs/*.md`, `PAW_Directives.md`, wiki) antes de incluirlo. Lo que no se pudo confirmar quedó como observación (Apéndice A). **Reglas duras aplicadas:** CSRF disabled NO es hallazgo (decisión del equipo); `application.properties` fuera de scope.

Raw outputs de los 17 agentes: [`meta/raw-agent-outputs/`](meta/raw-agent-outputs/) (`vertical-*.md`, `horizontal-*.md`).

---

## TREE (condensado — solo módulos y archivos con hallazgo `❌` / observación `⚠️`)

> Los archivos no listados fueron revisados y están limpios (`✅`) o solo tienen cosméticos menores. El detalle por archivo está en cada `meta/raw-agent-outputs/*.md`.

<pre>
paw-2026a-10/
├── <a href="../../../../pom.xml">pom.xml</a>                                              ⚠️ plugins sin versión en pluginManagement (C2,B6)
├── <a href="../../../../services/pom.xml">services/pom.xml</a>                                     ✅ L2 CERRADO · ❌ C4 (url placeholder)
├── <a href="../../../../webapp/pom.xml">webapp/pom.xml</a>                                       ❌ B3 (jetty &lt;path&gt; + version hardcodeada)
├── models/src/main/java/.../models/
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Rent.java">Rent.java</a>                                        ❌ M4 (sin métodos de intención de estado)
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Product.java">Product.java</a>                                     ❌ M4 (setStatus/setStatusBeforeReview genéricos)
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/User.java">User.java</a>                                        ✅ M7 CERRADO
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Page.java">Page.java</a>                                        ⚠️ getTotalPages()=1 con totalCount=0
│   └── enums/<a href="../../../../models/src/main/java/ar/edu/itba/paw/models/enums/AdminActionTargetType.java">AdminActionTargetType.java</a>                ⚠️ M6 (getMessageCode sin keys, no usado)
├── persistence/src/main/
│   ├── java/.../persistence/
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java">BlockJpaDao.java</a>                             ❌ L1 (consulta tabla rents en 3 métodos)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java">ImageJpaDao.java</a>                             ❌ A3 (grantAccess loop INSERT)
│   │   └── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJpaDao.java">ProductImagesJpaDao.java</a>                     ❌ A3 (addImages/setOrder loop INSERT)
│   └── resources/db/migration/
│       ├── <a href="../../../../persistence/src/main/resources/db/migration/V41__product_availability_and_delivery_spots.sql">V41__...sql</a>                                  ✅ B1 CERRADO (ya contiene los ALTER TABLE products)
│       └── <a href="../../../../persistence/src/main/resources/db/migration/V45__add_review_images.sql">V45__add_review_images.sql</a>                   ✅ B1 CERRADO (flyway.repair() en WebConfig:127 neutraliza el checksum)
├── service-contracts/src/main/java/.../dto/
│   └── <a href="../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/DoughnutSlice.java">DoughnutSlice.java</a>                               ⚠️ campo label muerto (siempre null)
├── services/src/main/java/.../services/
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java">ProductServiceImpl.java</a>                          ❌ S1 (replicate IDOR), A1 (totalCount), M1 · ✅ C2 CERRADO
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java">BlockServiceImpl.java</a>                            ❌ M2 (createManualBlock sin overlap)
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java">RentServiceImpl.java</a>                             ❌ M3 (TOCTOU), M5 (expireRent muerto)
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java">FavoriteServiceImpl.java</a>                         ✅ L6 CERRADO (ownership → @PreAuthorize)
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java">ReportServiceImpl.java</a>                           ✅ L6 CERRADO (ownership → @PreAuthorize)
│   └── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java">EmailServiceImpl.java</a>                            ✅ L2 CERRADO (local escapeHtml)
├── webapp/src/main/java/.../webapp/
│   ├── auth/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthSupport.java">AuthSupport.java</a>                            ❌ S2 (autoLogin sin rotar session id)
│   ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java">ProductController.java</a>               ❌ L4 (try-catch business exc. en quote)
│   ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java">ProductControllerAdvice.java</a>         ❌ L5 (extractProductId parsea URI a mano)
│   ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java">DashboardController.java</a>             ❌ L3 (ensambla 2 services en el controller)
│   ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java">FavoritesController.java</a>             ✅ B2 CERRADO
│   └── controller/(9 controllers con @PreAuthorize)                  ✅ C1 CERRADO (#id resuelve vía -parameters)
├── webapp/src/main/webapp/WEB-INF/views/
│   ├── edit/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp">editProduct.jsp</a>                            ✅ V1 CERRADO (data-image-ids)
│   ├── replicate/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/replicate/replicateProduct.jsp">replicateProduct.jsp</a>                  ✅ V1 CERRADO (idem)
│   ├── pauses/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/pauses/manage.jsp">manage.jsp</a>                              ✅ V2 CERRADO (getBlockFromDisplay)
│   └── admin/*.jsp, my-listings/*.jsp                                ✅ I1 CERRADO (getXDisplay vía DisplayFormat)
├── webapp/src/main/webapp/css/<a href="../../../../webapp/src/main/webapp/css/typography.css">typography.css</a>                  ✅ V3 CERRADO (reglas cyan-* borradas)
├── webapp/src/main/resources/i18n/                                   ⚠️ I2 (key reviewImages en en/fr), I3 (~143 orphans)
└── persistence/src/test/java/.../
    ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJpaDaoTest.java">RentJpaDaoTest.java</a> (+5 más)                       ❌ T2 (writes sin em.flush — sistémico)
    ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java">RentJdbcDaoTest.java</a>                              ⚠️ C3 (stub muerto de 4 líneas, sin clase)
    └── services/.../<i>(falta AdminActionServiceImplTest)</i>          ❌ T1 (service con lógica sin test)
</pre>

---

## TABLA DE HALLAZGOS

| ID | Sev | Área | Descripción corta | Archivo:línea | Origen |
|----|-----|------|-------------------|---------------|--------|
| **S1** | ALTA | Seguridad | `replicateProduct` copia bytes de cualquier `imageId` sin verificar pertenencia al source (usa `findById`, no `findViewableById`) | `ProductServiceImpl.java:848-852` | NUEVO |
| **S2** | ALTA | Seguridad | `autoLogin` manual no rota el session id → session fixation | `AuthSupport.java:44-58` | NUEVO |
| **A1** | ALTA | Paginación | Filtro de precio por rango de fechas aplicado en Java tras paginar en SQL → `totalCount` corrupto | `ProductServiceImpl.java:686-703` | NUEVO |
| ~~**B1**~~ | **CERRADO** | Build/Migr. | ~~`V41` editada post-apply → checksum mismatch~~ — **ya remediado**: `WebConfig.flyway()` llama `flyway.repair()` en cada arranque (commit `1480b0c3`); el `V41` actual ya contiene los `ALTER TABLE products` | `WebConfig.java:127` | reclasif. V5 |
| **L1** | MEDIA | Layering | `BlockJpaDao` consulta la tabla `rents` en 3 métodos (una tabla → un DAO) | `BlockJpaDao.java:37-72` | NUEVO |
| ~~**L2**~~ | **CERRADO** | Layering | ~~`services` depende de `spring-web` por un solo `HtmlUtils.htmlEscape`~~ — `escapeHtml` reimplementado local; `spring-web` quitado del pom | `services/pom.xml`, `EmailServiceImpl.java:1872` | prev-V5 L1 |
| **L3** | MEDIA | Layering | `DashboardController` ensambla `rentService`+`reviewService` en cada GET | `DashboardController.java` | NUEVO |
| **L4** | MEDIA | Layering | `quote` hace `try/catch` de `NoPriceForRentRangeException` (excepción de negocio en controller) | `ProductController.java:122-127` | NUEVO |
| **L5** | MEDIA | Layering | `extractProductId` parsea el URI a mano con `split("/")` | `ProductControllerAdvice.java` | NUEVO |
| ~~**L6**~~ | **CERRADO** | Layering | ~~`ForbiddenException` para self-action en service~~ — gate quitado de `FavoriteServiceImpl`+`ReportServiceImpl`; `@PreAuthorize("!@productAccessHandler.isOwner")` en `FavoritesController`+`ReportController` | commit `203ab7a2` | NUEVO |
| ~~**C1**~~ | **CERRADO** | Seguridad | ~~`@P` ausente~~ — corregido con `<parameters>true</parameters>` en `maven-compiler-plugin`. Spring Security SpEL resuelve `#id`/`#productId`/`#reportId`/`#rentId` desde metadatos de parámetros de bytecode, sin depender de debug-info. | 10 clases controller | prev-V5 S1 |
| **M1** | MEDIA | Modelo/Perf | `updateProduct` recibe `ProductStatus` siempre re-leído → param muerto + `getProductDetail` caro | `ProductServiceImpl.java`, `EditProductController` | NUEVO |
| **M2** | MEDIA | Dominio | `createManualBlock` no chequea solapamiento con rents activos ni otras pausas | `BlockServiceImpl.java:72-81` | NUEVO |
| **M3** | MEDIA | Atomicidad | `createRent` re-chequea overlap sin lock/UNIQUE → TOCTOU residual bajo READ_COMMITTED | `RentServiceImpl.java` | parcial M-06 |
| **M4** | MEDIA | Modelo | `Product` muta estado con setters genéricos (`setStatus`/`setStatusBeforeReview`) sin métodos de intención (`Rent` **no** expone setters — transiciona vía DAO, no aplica) | `Product.java:168-169` | NUEVO |
| **A3** | MEDIA | Persistencia | `grantAccess(Collection)` + `ProductImagesJpaDao.addImages/setOrder` = INSERT individual en loop (N+1) | `ImageJpaDao.java:68-76` | prev A-17 |
| **T1** | MEDIA | Testing | `AdminActionServiceImpl` (4 ramas de validación) sin `AdminActionServiceImplTest` | `services/src/test/...` | NUEVO |
| **T2** | MEDIA | Testing | ~40 writes JPA sin `em.flush()` antes del assert (creates mitigados por IDENTITY; riesgo en update/delete) | `RentJpaDaoTest`, `BlockJpaDaoTest`, … | prev B-10 (ampliado) |
| ~~**V1**~~ | **CERRADO** | Vista/XSS | ~~raw EL `${img.id}` en `<script type="application/json">`~~ — JSON de ids serializado en `PublicationFormOptionsHelper`, pasado al modelo y emitido en `data-image-ids` (escapado); `edit-images.js` lee `gallery.dataset.imageIds` con `JSON.parse`. `<script type="application/json">` eliminado de ambos JSP | commits `f471e9c6` | parcial M-34 |
| ~~**I1**~~ | **CERRADO** | i18n/Vista | ~~~18 sitios formatean `LocalDateTime` con `fn:substring+fn:replace`~~ — función EL `pawfn:fmtDateTime`/`fmtDate` (`webapp.util.DisplayFormat` + `paw-functions.tld`) sobre el getter temporal crudo; JSP/tags usan `${pawfn:fmtDateTime(x.createdAt)}`. Substrings de iniciales de email intactos | commits `5b68993b` → reubicado a `webapp` | extiende M-05 |
| ~~**B2**~~ | **CERRADO** | Build/Estilo | ~~`@PathVariable` sin nombre en `addFavorite`/`removeFavorite`~~ — `@PathVariable("productId")` explícito + extraído a `RefererResolver` + retorno `ModelAndView` | `FavoritesController.java` | prev B-06 |
| **B3** | BAJA | Build | Jetty `<path>8080</path>` inválido + versión del plugin hardcodeada | `webapp/pom.xml:223,217` | prev B-11 |
| **B4** | BAJA | Build/Estilo | `final` inconsistente en params de interfaces DAO | `RentDao`/`UserDao` | prev B-07b |
| ~~**B5**~~ | **CERRADO** | Testing | ~~`Mockito.lenient()` ×10 como default~~ — eliminados de `PriceServiceImplTest` y `ProductServiceImplTest` | commit `de1c182d` | prev B-12 |
| **B6** | BAJA | Logging | `logback.xml` con path `logs/` relativo sin `LOG_DIR`, sin `totalSizeCap` | `logback.xml:16,26` | NUEVO |
| ~~**C2**~~ | **CERRADO** | Código | ~~`ProductServiceImpl` inyecta `userService` y nunca lo usa~~ — campo + param + asignación eliminados | commit `79156946` | NUEVO |
| **C3** | BAJA | Código | `RentJdbcDaoTest.java` es un stub de 4 líneas sin clase ni `@Test` (`RentJdbcDao` no existe) | `RentJdbcDaoTest.java` | NUEVO |
| **C4** | BAJA | Build | `<url>http://www.example.com</url>` + `FIXME` en los 6 poms hijos | `*/pom.xml` | NUEVO |
| **M5** | BAJA | Dominio | `RentStatus.RETURN_LATE` huérfano (sin transición que lo emita) + `expireRent` sin caller productivo (solo tests lo ejercitan) | `RentServiceImpl.java` | NUEVO |
| **M6** | BAJA | i18n/Modelo | `admin.action.target-type.*` (de `getMessageCode`) no existe en ningún bundle; el método no se usa hoy | `AdminActionTargetType.java:19-21` | residual M-33 |
| ~~**M7**~~ | **CERRADO** | Modelo | ~~`User.setRole` setter extra fuera de los 3 justificados de M-13~~ — eliminados los 4 setters (`setRole`, `setEnabled`, `setInvitedAsAdmin`, `setCbu`); `RentServiceImplTest` migrado a `User.builder().cbu(...)` | `User.java` | residual M-13 |
| **I2** | BAJA | i18n | `validation.reviewForm.reviewImages` (parent) falta en `_en` y `_fr` | `messages_en/fr.properties` | NUEVO |
| **I3** | BAJA | i18n | ~143 keys huérfanas en el bundle default | `messages.properties` | NUEVO |
| ~~**V2**~~ | **CERRADO** | Vista | ~~`pauses/manage.jsp` imprime `LocalDate` ISO~~ — JSP usa `${pawfn:fmtDate(pause.blockFrom)}` → `dd/MM/yyyy` (misma función EL de I1; `Block` solo expone el getter `LocalDate` crudo) | commit `438cf1f3` → reubicado a `webapp` | NUEVO |
| ~~**V3**~~ | **CERRADO** | CSS | ~~Clases `.text-color-cyan-*` muertas~~ — las 4 reglas eliminadas de `typography.css` | commit `9968e2ed` | residual B-08 |
| ~~**I4**~~ | **CERRADO** | i18n/Vista | ~~`landing.jsp:15` `<title>Rent The Slopes</title>` brand-only~~ (era OBSERVACIÓN H8 I-6, fuera del conteo vivo) — uniformado al patrón `<title><spring:message code="landing.title"/> — Rent The Slopes</title>`; key `landing.title` **creada** en los 3 bundles (es: `Inicio`, en: `Home`, fr: `Accueil`) — el audit asumía que ya existía, no existía | commit `f324e251` | obs. H8 I-6 |

---

## §B — HALLAZGOS NUEVOS (detalle)

## S1 — `replicateProduct` copia bytes de imágenes ajenas por ID sin scoping al producto fuente

**Severidad:** ALTA · **Estado:** ⬜ pendiente
**Localización:** [`ProductServiceImpl.java:835-867`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java)

**Problema:** El controller protege la **réplica del producto fuente** con `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")`, pero el service nunca valida que los `sourceImageIds` (lista del form) **pertenezcan** a `sourceProductId`. Itera cada id por `imageService.findById(imageId)` (no `findViewableById`, que respeta el flag `protected` + `image_access` de V16) y copia los bytes a un producto nuevo del atacante. Un usuario autenticado puede así clonar a su propio producto la imagen de **otro usuario** —incluida una imagen access-controlled— pasando IDs arbitrarios en `existingImageOrder[]`. Es un IDOR de exposición de datos: los IDs de imagen son `BIGINT` secuenciales servidos en `/images/{id}`. El impacto real depende de cuántas imágenes estén efectivamente `protected`, pero el control de autorización falta por completo.

**Código actual:**
```java
// :844-852
final Long providerId = productDao.findById(sourceProductId)
        .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + sourceProductId))
        .getProviderId();
final List<byte[]> keptBytes = new ArrayList<>();
if (sourceImageIds != null) {
    for (final Long imageId : sourceImageIds) {
        imageService.findById(imageId).ifPresent(img -> keptBytes.add(img.getBytes())); // ← sin scoping
    }
}
```

**Fix propuesto:** filtrar contra las imágenes del propio source product:
```java
final Set<Long> ownImageIds = new HashSet<>(productImageService.getImageIdsByProductId(sourceProductId));
for (final Long imageId : sourceImageIds) {
    if (!ownImageIds.contains(imageId)) continue;          // ignora ids ajenos
    imageService.findById(imageId).ifPresent(img -> keptBytes.add(img.getBytes()));
}
```

**Archivos a modificar:** [`ProductServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) `replicateProduct`.

**Justificación:**
- **`docs/security.md` §Ownership** — *"If a user can access a resource that belongs to another user, that's a security bug even if the role is correct."* La réplica chequea ownership del producto fuente pero no de las imágenes referenciadas.
- **`docs/security.md` §404 vs 403 disclosure** + `ImageService.findViewableById` (introducido en A-11) es justamente el método que aplica el ACL de imágenes; usar `findById` lo bypasea.
- **`docs/anti-patterns.md` §Validación de ownership** — la decisión de acceso a un recurso por ID debe verificarse; acá un id de otro dueño entra sin chequeo.

→ Plan: [`alta/plan_3_S1.md`](alta/plan_3_S1.md).

---

## S2 — `autoLogin` no rota el session id (session fixation)

**Severidad:** ALTA · **Estado:** ⬜ pendiente
**Localización:** [`AuthSupport.java:44-58`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthSupport.java)

**Problema:** El auto-login manual tras registro/verificación crea un `SecurityContext` y lo asocia a la **sesión existente** (`request.getSession().setAttribute(SPRING_SECURITY_CONTEXT_KEY, …)`) **sin invalidar ni rotar el id de sesión**. El `formLogin` normal de Spring Security aplica `SessionFixationProtection` (`changeSessionId`) automáticamente; este camino lo saltea. Si un atacante fija un `JSESSIONID` en el browser de la víctima antes de que ésta se registre/verifique, conserva una sesión válida ya autenticada tras el auto-login → session fixation.

**Código actual:**
```java
// :48-56
final UserDetails userDetails = userDetailsService.loadUserByUsername(email);
final Authentication auth = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
final SecurityContext context = SecurityContextHolder.createEmptyContext();
context.setAuthentication(auth);
SecurityContextHolder.setContext(context);
request.getSession().setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
```

**Fix propuesto:** rotar el id de sesión antes de asociar el contexto (Servlet 3.1+, el proyecto está en Servlet 4.0):
```java
request.getSession();              // asegura sesión
request.changeSessionId();         // rota el JSESSIONID — invalida el fijado
request.getSession().setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
```

**Archivos a modificar:** [`AuthSupport.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthSupport.java).

**Justificación:**
- **`docs/security.md` §Spring Security** — el equipo usa la API moderna de Spring Security; la protección de session fixation es parte del contrato que el `formLogin` aplica y este atajo omite.
- **wiki `concepts/spring-security.md`** — sección de manejo de sesión / autenticación programática.

→ Fix de 1 línea; documentado en el plan global. Sin plan separado (trivial).

---

## A1 — `searchCatalog` corrompe `totalCount` al filtrar precio-por-fechas en Java tras paginar en SQL

**Severidad:** ALTA · **Estado:** ⬜ pendiente
**Localización:** [`ProductServiceImpl.java:686-703`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java)

**Problema:** Con filtro de rango de fechas activo, el método trae la **página ya paginada en SQL**, y recién ahí excluye en Java los productos sin precio para el rango (`catch NoPriceForRentRangeException`, `excluded++`). Devuelve `new Page<>(items, …, partialPage.getTotalCount() - excluded)`. Dos problemas encadenados:
1. **`totalCount` inconsistente:** `getTotalCount()` es el total **global** (todas las páginas), pero `excluded` cuenta solo las exclusiones de **la página actual**. `totalCount - excluded` mezcla escalas → `totalPages` mal calculado, conteo mostrado erróneo, y páginas que pueden quedar vacías.
2. **Filtrado en memoria post-paginación:** la disponibilidad de precio para el rango se decide en Java sobre la página, no en SQL. `docs/pagination-and-search.md` lo marca explícitamente como anti-patrón.

**Código actual:**
```java
// :686-703
int excluded = 0;
for (final Product p : partialPage.getContent()) {
    try {
        final RentPriceResult rentTotal = computeRentPriceFromPrices(p.getId(), dateFrom, dateTo, prices);
        items.add(new CatalogItem(rebuild(p, ...), rentTotal));
    } catch (final NoPriceForRentRangeException e) {
        excluded++;                                    // ← solo de esta página
    }
}
return new Page<>(items, partialPage.getPageNumber(), partialPage.getPageSize(),
        partialPage.getTotalCount() - excluded);       // ← total global − excluidos locales
```

**Fix propuesto:** empujar el predicado "tiene precio para [from,to]" al `WHERE` de `ProductJpaDao` (subquery correlacionado sobre `prices` cubriendo el rango), de modo que `COUNT` y la página salgan consistentes de SQL. Mientras tanto, **no** restar `excluded` del total global (genera un número peor que el sin filtrar).

**Archivos a modificar:** [`ProductServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java), [`ProductJpaDao.java`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java).

**Justificación:**
- **`docs/pagination-and-search.md` §Anti-patterns** — *"Listing all 1000 records and filtering in Java instead of in SQL"* y *"Pagination metadata… JSPs need totalPages"* exacto y consistente.
- **`docs/guidelines.md` §Data Access & Performance** — *"Prefer fetching all required data in a single query… returning fully usable data."*

→ Plan: [`alta/plan_4_A1.md`](alta/plan_4_A1.md).

---

## B1 — colisión de número V41 / checksum mismatch de Flyway — **CERRADO (ya remediado)**

**Severidad:** ~~ALTA~~ → **CERRADO / observación** · **Estado:** ✅ ya remediado
**Localización:** [`WebConfig.java:120-128`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java) · [`V41__product_availability_and_delivery_spots.sql`](../../../../persistence/src/main/resources/db/migration/V41__product_availability_and_delivery_spots.sql) · [`V45__add_review_images.sql`](../../../../persistence/src/main/resources/db/migration/V45__add_review_images.sql)

**Corrección de la pasada inicial (anti-alucinación):** la pasada original reportó esto como ALTA pendiente — "V41 editada post-apply → checksum mismatch". El rechequeo contra el código a `d005ce61` lo **desmiente** en dos puntos:

1. **El root-cause estaba mal caracterizado.** El git muestra que NO hubo edición del cuerpo de `V41` ya aplicada, sino una **colisión de número de versión**: existían dos migraciones `V41` (`V41__add_review_images.sql` y `V41__product_availability_and_delivery_spots.sql`). El commit `1480b0c3` (`fix: replace broken V41 migration with V45, call flyway.repair()`) resolvió la colisión renumerando review_images a `V45` y agregando un `flyway.repair()`. El `V41` actual **sí contiene** los `ALTER TABLE products ADD COLUMN availability_from/to` (verificado en el archivo); la premisa "V41 quedó sin los ALTER TABLE" es el comentario histórico de `V45`, no el estado vigente.

2. **El fix recomendado ya está cableado.** B1 recomendaba `mvn flyway:repair`. Pero `WebConfig.flyway()` **ya llama `flyway.repair()` en cada arranque**, antes de migrar, así que cualquier checksum mismatch se auto-corrige en boot — el error que B1 pinta como ALTA **no puede ocurrir en runtime**.

**Código actual (la remediación ya presente):**
```java
// WebConfig.java:120-128
@Bean
public Flyway flyway(final DataSource ds) {
    final Flyway flyway = Flyway.configure()...
    flyway.repair();   // ← re-sincroniza checksums en cada arranque
    return flyway;
}
```
```sql
-- V45__add_review_images.sql — patch idempotente (red de seguridad)
ALTER TABLE products ADD COLUMN IF NOT EXISTS availability_from TIME;
ALTER TABLE products ADD COLUMN IF NOT EXISTS availability_to   TIME;
```

**Observación residual (no es ALTA):** que `flyway.repair()` corra **incondicionalmente en cada boot** es en sí un olor (enmascara migraciones rotas en vez de fallar fuerte). Si se quiere endurecer, restringir el `repair()` a entornos no productivos o quitarlo una vez confirmado que `flyway_schema_history` está sano. Eso sí sería un finding accionable; el checksum mismatch original **no lo es** hoy.

**Archivos a modificar:** ninguno (ya remediado). Opcional: documentar en `docs/setup.md` la inmutabilidad de migraciones + el porqué del `repair()`.

→ Sin plan. Mantener paridad `schema.sql` ↔ V45 (review_images) en el rechequeo de T2.

---

## L1 — `BlockJpaDao` consulta la tabla `rents` en 3 métodos

**Severidad:** MEDIA · **Estado:** ⬜ pendiente
**Localización:** [`BlockJpaDao.java:37-72`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java)

**Problema:** `getBlocksByProduct` es en realidad una query sobre `Rent` (`SELECT r.block FROM Rent r WHERE … AND r.status IN :statuses`), y `findPauseBlocksByProduct`/`findManualByProduct` referencian `Rent` en subqueries `NOT EXISTS`/`NOT IN`. El DAO de `Block` razona sobre el ciclo de vida de `Rent` (qué estados "ocupan" un block), lógica que pertenece a `RentDao`. Corroborado por 3 agentes (PERSISTENCE L-01, RENTS L-R20, PAUSES L-PAUSE-11).

**Código actual:**
```java
// :49-61 getBlocksByProduct
return em.createQuery(
    "SELECT r.block FROM Rent r WHERE r.block.product.id = :productId AND r.status IN :statuses", Block.class)
    .setParameter("statuses", List.of(PENDING, APPROVED, PAYMENT_PENDING, PAYMENT_ACCEPTED))...
```

**Fix propuesto:** mover las queries que parten de `Rent` a `RentDao` (`findActiveBlocksByProduct`) y que `BlockServiceImpl`/`BlockJpaDao` lean sus propios blocks; `BlockService` orquesta vía `RentService` si necesita ambos.

**Justificación:**
- **`docs/guidelines.md` §Layer Boundaries** — *"Each table has exactly one DAO."*
- **`docs/anti-patterns.md`** — *"Una tabla modificada por más de un DAO… ensucia los tests, viola SRP."* (acá es lectura, severidad MEDIA).

---

## L4 — `quote` hace `try/catch` de una excepción de negocio en el controller

**Severidad:** MEDIA · **Estado:** ⬜ pendiente
**Localización:** [`ProductController.java:122-127`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java)

**Problema:** El endpoint JSON `GET /products/{id}/quote` envuelve `productService.computeRentPrice` en `try { … } catch (NoPriceForRentRangeException e) { return unprocessableEntity() }`. `docs/guidelines.md` prohíbe el try-catch de excepciones de negocio en controllers. Es un caso con matiz: es un endpoint JSON y el `GlobalExceptionHandler` mapea esa excepción a `error/400` (HTML, vía M-04), que sería incorrecto para un caller AJAX. Pero el patrón que el corrector busca (`try/catch` de excepción de dominio en controller) está presente y fue finding nominal del TP1.

**Código actual:**
```java
try {
    final RentPriceResult result = productService.computeRentPrice(id, from, to);
    return ResponseEntity.ok(QuoteResponse.from(result));
} catch (NoPriceForRentRangeException e) {
    return ResponseEntity.unprocessableEntity().build();
}
```

**Fix propuesto:** un `@ExceptionHandler(NoPriceForRentRangeException.class)` **local al controller** que devuelva `ResponseEntity.unprocessableEntity().build()` para los endpoints JSON, sacando el try-catch del método.

**Justificación:**
- **`docs/guidelines.md` §Error Handling** — *"Controllers must not use try-catch for business errors. All exceptions must be handled via @ControllerAdvice / centralized exception handlers."*
- **`docs/correcciones-cohorte.md` §2.1** — try-catch de excepciones de negocio en controllers = error conceptual grave (TP1).

---

## ~~L6 — `ForbiddenException` para self-action en services (favoritear/reportar lo propio)~~

**Severidad:** ~~MEDIA~~ · **Estado:** ✅ CERRADO (commit `203ab7a2`)
**Fix aplicado:** gate de ownership quitado de `FavoriteServiceImpl` y `ReportServiceImpl`; `@PreAuthorize("!@productAccessHandler.isOwner(authentication, #productId)")` agregado en `FavoritesController.addFavorite` y `ReportController.submit`. Plan: `cross-cutting/fix-m-h3-02-ownership-preauthorize-favorite-report.md`.

**Problema:** Ambos services lanzan `ForbiddenException` cuando el usuario actúa sobre su propio recurso (favoritear/reportar un producto propio). A diferencia del ownership clásico (acceder a recurso ajeno), esto es una **regla de negocio de self-action**, no una decisión de ACL — pero usar `ForbiddenException` (403) la disfraza de autorización. `docs/security.md` pide que las decisiones de autorización vivan en la capa web; una regla "no podés reportar lo tuyo" encaja mejor como `ConflictException` (409) o excepción de dominio dedicada. **Matiz:** NO es el IDOR reincidente del TP1 (no hay acceso a recurso ajeno); es una elección semántica de excepción. Por eso MEDIA, no ALTA.

**Fix propuesto:** reemplazar `ForbiddenException` por una excepción de dominio (`ConflictException` o `SelfActionNotAllowedException`) mapeada a 409 en `GlobalExceptionHandler`. El resto de los services (`ProductServiceImpl.adminForce*`, `RentServiceImpl.cancelRent`) ya exponen ownership como **query** booleana, correcto.

**Justificación:**
- **`docs/security.md` §Exception convention** — `ForbiddenException` = 403 para acceso a recurso ajeno; una self-action rechazada no es eso.
- **`docs/correcciones-cohorte.md` §4.1 #11** — la autorización declarativa vive en la web; el service expone hechos, no decide ACL.

---

## M2 — `createManualBlock` no valida solapamiento con rents activos ni otras pausas

**Severidad:** MEDIA · **Estado:** ⬜ pendiente
**Localización:** [`BlockServiceImpl.java:70-81`](../../../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java)

**Problema:** La única validación es `blockFrom.isBefore(LocalDate.now())`. Un proveedor puede crear una pausa manual sobre fechas que ya tienen una reserva `APPROVED`/`PAYMENT_ACCEPTED`, generando blocks superpuestos y un estado inconsistente del calendario (fechas a la vez reservadas y "pausadas").

**Código actual:**
```java
// :72-80
public Block createManualBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId) {
    if (blockFrom.isBefore(LocalDate.now())) { throw new InvalidBlockDateException(blockFrom); }
    final Block block = blockDao.createBlock(blockFrom, blockTo, productId);
    ...
}
```

**Fix propuesto:** antes de persistir, consultar las fechas ocupadas (rents activos + pausas existentes) y rechazar con excepción de dominio si hay solape.

**Justificación:**
- **`docs/domain-and-layering.md` §Services** — toda regla de negocio (rangos de fechas, conflictos) vive en el service.
- **`docs/anti-patterns.md`** — estados de dominio inconsistentes posibles.

---

## M3 — TOCTOU residual en `createRent` (re-check sin lock/UNIQUE)

**Severidad:** MEDIA · **Estado:** ⬜ pendiente
**Localización:** [`RentServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) (`createRent`)

**Problema:** ESTADO M-06 agregó un re-check de overlap **dentro** de la tx (`rentDao.hasConflictingRent` → `ConflictException`). Pero bajo aislamiento `READ_COMMITTED` (default Postgres) dos requests concurrentes pueden ambos pasar el `hasConflictingRent` (ninguno ve el INSERT no committeado del otro) e insertar ambos → double-booking. El re-check reduce la ventana pero no la cierra sin un `UNIQUE`/exclusion constraint sobre el rango o un `SELECT … FOR UPDATE`. M-06 mitigó, no resolvió.

**Fix propuesto:** o bien un constraint de exclusión en la BD (Postgres `EXCLUDE USING gist` sobre el rango del block), o lock pesimista del producto/block en la tx. Para un proyecto de baja concurrencia, documentar el límite si no se implementa.

**Justificación:**
- **`docs/anti-patterns.md` §TP2 — Cron/idempotencia y race conditions**; **`docs/architecture.md` §Transaction management**.

---

## M4 — `Product` muta estado con setters genéricos (sin métodos de intención)

**Severidad:** MEDIA · **Estado:** ⬜ pendiente
**Localización:** [`Product.java:168-169`](../../../../models/src/main/java/ar/edu/itba/paw/models/Product.java)

**Corrección de la pasada inicial:** la pasada original agrupó `Rent` y `Product` como "mutan estado con setters genéricos". El rechequeo lo desmiente para `Rent`: **`Rent.java` no expone ningún setter** (solo constructor + `getStatus()`, líneas 72/77/89); sus transiciones de estado se hacen vía **bulk update del DAO** (`RentJpaDao`), no a través de un setter de la entidad — no hay nada que migrar a "métodos de intención" a nivel entidad. La crítica solo aplica a `Product`.

**Problema (solo `Product`):** M-12 (Report) y M-13 (User) migraron a métodos de dominio con intención. `Product` aún expone `setStatus`/`setStatusBeforeReview` genéricos (`Product.java:168-169`). Para consistencia con `Report`/`User`, sus transiciones de publicación (pausar, reactivar, `UNDER_REVIEW`…) podrían expresarse con verbos de dominio en vez de un `setStatus` crudo.

**Justificación:**
- **`docs/architecture.md` §Coding Style (Models)** — la superficie de mutación se mantiene en la capa de servicio y, donde aplica, con métodos de intención (patrón ya aplicado en `Report`/`User`).
- Consistencia con M-12/M-13 ya cerrados (aplica a `Product`; `Rent` ya no tiene setters).

---

## T1 — `AdminActionServiceImpl` (lógica de validación) sin test

**Severidad:** MEDIA · **Estado:** ⬜ pendiente
**Localización:** falta `services/src/test/java/.../AdminActionServiceImplTest.java` (impl: [`AdminActionServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/AdminActionServiceImpl.java))

**Problema:** `AdminActionServiceImpl.log(...)` tiene 4 ramas de validación + escritura + log, pero no existe test de servicio que lo cubra. `docs/testing.md` exige testear services con lógica (happy + unhappy), y la cátedra marca la falta de cobertura como error conceptual.

**Fix propuesto:** `AdminActionServiceImplTest` con Mockito sobre `AdminActionDao`: happy path + un test por rama de validación (`assertThrows`).

**Justificación:**
- **`docs/testing.md` §What to test in services / Required test coverage** — *"Test services only when they have business logic… one test per business rule that can reject the input."*

---

## L3 / L5 / M1 / V1 / I1 (resumen — MEDIA)

- **L3** — `DashboardController` llama `rentService` + `reviewService` para ensamblar el dashboard en cada GET. La regla de dominio (reviewable) ya está en `ReviewService` (correcto), pero el **ensamblado** de múltiples services debe orquestarse en el service. *Justif.: `docs/anti-patterns.md` — "llamar a múltiples services para ensamblar un resultado (mover la orquestación al service)".*
- **L5** — `ProductControllerAdvice.extractProductId` parsea el URI con `split("/")` para sacar el id. Lógica frágil de presentación/ruteo en un advice. *Justif.: `docs/domain-and-layering.md` §Controllers — "Controllers must not perform complex data transformations."*
- **M1** — `updateProduct` recibe `ProductStatus status` que el controller **siempre** re-lee de la BD (`product.getStatus()`), forzando un `getProductDetail` caro en `saveEdit` solo para extraerlo. Param muerto. *Justif.: `docs/guidelines.md` §Data Access & Performance; `docs/anti-patterns.md` §código muerto.*
- **V1** — ✅ **CERRADO** (`f471e9c6`). `${img.id}` crudo dentro de `<script type="application/json">` reemplazado: `PublicationFormOptionsHelper` serializa los ids a JSON, el controller lo pasa al modelo y el JSP lo emite en `data-image-ids` (escapado); `edit-images.js` lee `gallery.dataset.imageIds`. `<script type="application/json">` eliminado de `editProduct.jsp` + `replicateProduct.jsp`. *Justif.: `docs/views-and-jsp.md` §XSS.*
- **I1** — ✅ **CERRADO** (`5b68993b`, formateo reubicado a `webapp`). Los ~18 sitios de `admin/*` y `my-listings/*` ya no usan `fn:replace(fn:substring(...))`: función EL `pawfn:fmtDateTime`/`fmtDate` respaldada por `webapp.util.DisplayFormat` (`final` + ctor privado, toma `TemporalAccessor`) + `WEB-INF/paw-functions.tld`. El JSP formatea sobre el getter temporal crudo: `${pawfn:fmtDateTime(report.createdAt)}`. Los modelos/DTOs (`AdminAction`/`Report`/`ReviewView`/`ProductReportSummary`/`Block`) **no** exponen getters de presentación — el formateo vive 100% en la capa view. Substrings de iniciales de email intactos. Convención en `docs/views-and-jsp.md` §Formateo de fechas. *Justif.: `docs/views-and-jsp.md` §Antipatterns.*

---

## §C — FUERA DE LO CORRIENTE (anomalías)

- **C3 — `RentJdbcDaoTest.java` es un fantasma:** 4 líneas (`package` + comentario que redirige a `RentJpaDaoTest`), sin `class`, sin `@Test`, sin `import`. `RentJdbcDao.java` **no existe** en `src/main` (solo `RentJpaDao`). No compila como test ni rompe el build, pero es un archivo `*Test.java` muerto que ensucia el árbol. Acción: `git rm`. (Confirmado por H2-B01 y H7.)
- **B1 — checksum mismatch de Flyway — CERRADO** (ver §B): NO fue una edición post-apply sino una colisión de número `V41` ya resuelta (commit `1480b0c3` → review_images renumerado a `V45`); `WebConfig.flyway()` llama `flyway.repair()` en cada boot, así que no es un finding vivo. La única observación residual es que ese `repair()` corra incondicionalmente en producción.
- **C2 — inyección muerta:** `ProductServiceImpl` declara e inyecta `userService` y nunca lo usa.
- **C4 — scaffolding sucio:** los 6 poms hijos conservan `<url>http://www.example.com</url>` + un `FIXME` del arquetipo Maven.
- **M5 — estados huérfanos del ciclo de rent:** `RentStatus.RETURN_LATE` no es emitido por ninguna transición (solo aparece en `computeProgressBar`/badge/categorización, nunca se *setea*) y `expireRent` **no tiene caller productivo** — solo lo ejercitan tests (`RentServiceImplTest.java:634,649,658`), no hay wiring de producción. Corrobora la auditoría ad-hoc `rent-lifecycle-backend-audit.md`.
- **M6 — contrato i18n muerto:** `AdminActionTargetType.getMessageCode()` apunta a `admin.action.target-type.{USER,PRODUCT,REPORT}`, keys que **no existen en ningún bundle**; la UI usa otras keys (`admin.actions.target.{user,product,report}`, sí presentes), así que `getMessageCode()` nunca se invoca. O se agregan las keys o se elimina el método.
- **Mezcla `IDENTITY`/`BIGSERIAL`** entre migraciones (V27 `GENERATED BY DEFAULT AS IDENTITY` vs V41 `BIGSERIAL`) — ambas válidas en Postgres, pero inconsistencia de estilo (observación).
- **`Page.getTotalPages()` devuelve 1 con `totalCount=0`** — borde que puede mostrar "página 1 de 1" en un listado vacío (observación).

---

## §D — HALLAZGOS DE AUDITORÍAS ANTERIORES AÚN SIN CORREGIR (rechequeo real vs código)

> Verificado leyendo el código a `d005ce61`, no copiado de ESTADO.md. ESTADO.md marcaba varios como ☑ "Pendiente rechequeo"; acá el veredicto real.

| ID previo | Estado real | Evidencia | Mapea a |
|---|---|---|---|
| **A-17** (N+1 `grantAccess`) | **VIVO** | `ImageJpaDao.java:68-76` sigue siendo loop INSERT; + `ProductImagesJpaDao.addImages/setOrder` igual | **A3** |
| **B-06** (`@PathVariable` sin nombre) | **CERRADO** | `@PathVariable("productId")` explícito en los 2 métodos | ~~**B2**~~ |
| **B-11** (Jetty `<path>8080`) | **VIVO** | `webapp/pom.xml:223` | **B3** |
| **B-07b** (`final` en interfaces DAO) | **VIVO** (parcial) | mezcla interna en `RentDao`/`UserDao` | **B4** |
| **B-10** (creates JPA sin `em.flush`) | **VIVO** (ampliado) | ~40 writes en 6 test classes; creates mitigados por IDENTITY, riesgo en update/delete | **T2** |
| **B-12** (`Mockito.lenient` ×10) | **VIVO** (acotado) | solo `PriceServiceImplTest`+`ProductServiceImplTest`; **NO** en Report/Image/ProductImage (esos ya limpios) | **B5** |
| **prev-V5 S1** (`@P` ausente) | **CERRADO** | 0 `@P`, pero build corregido con `<parameters>true</parameters>`; ya no depende de debug-info `-g` | **C1** |
| **prev-V5 L1** (`spring-web` en services) | **VIVO** (recalibrado a MEDIA) | `services/pom.xml:91-93`, `EmailServiceImpl.java:22` (`HtmlUtils`) | **L2** |
| **M-34** (raw EL en JSON inline) | **CERRADO** | `editProduct.jsp`+`replicateProduct.jsp` migrados a `data-image-ids` (`f471e9c6`); detail/availability ya estaban | ~~**V1**~~ |
| **M-05** (DTO temporal types) | **CERRADO** | `DisplayFormat` + getters `getXDisplay()` en los `*View`/modelos; admin/my-listings ya no usan `fn:substring` (`5b68993b`) | ~~**I1**~~ |
| **M-33** (keys `target-type`) | **VIVO** (inocuo) | keys faltan pero `getMessageCode` no se usa | **M6** |
| **M-13** (setters de `User`) | **CERRADO** | 4 setters eliminados; test migrado a builder | ~~**M7**~~ |
| **B-08** (hex/clase CSS muerta) | **CERRADO** | `.text-color-cyan-*` borradas de `typography.css` (`9968e2ed`) | ~~**V3**~~ |
| **B-02** `.gitignore` | **CERRADO** | cubre `*.iml`/`.vscode/`/`bin/`/`out/`; `git ls-files` limpio | — |
| **B-03** AGENTS.md | **FALSO POSITIVO** | `AGENTS.md` no existe | — |
| **B-05** Jackson sin declarar | **CERRADO** | `webapp/pom.xml:92-100` lo declara | — |
| **B-04** V27 IDENTITY | **NO ES BUG** | ISO válido en PG y HSQLDB-pgs | — |

---

## §A — ERRORES YA CORREGIDOS (verificados en código)

Confirmados cerrados leyendo el código (no asumidos). Refuerza que esta V5 **valida** los cierres de V1→V4:

**Seguridad / Layering / Ownership**
- `A-01` magic-bytes → `ImageService.detectContentType`; `A-02` `ErrorController` `@GetMapping`+`@ResponseStatus`; `A-11`/`@PreAuthorize` ownership 100% declarativa vía `ProductAccessHandler`/`ReportAccessHandler`/`RentAccessHandler`; **cero `@PreAuthorize`/`SecurityContextHolder`/`LocaleContextHolder` en services** (solo en `CurrentUserAdvice`/`webapp.auth`); `C-01` catálogo filtra `provider.enabled`; `parseCategoryFilters`/`buildFilterQueryString`/`detectContentType` migrados fuera de los controllers.

**Persistencia / Hibernate**
- `A-15`/`M-15` los 5 `*JdbcDao` + `ImageJdbcDao` **borrados** (cero `*Jdbc*.java` vivos); paginación **1+1** sistemática (12 métodos); `LIKE` con `ESCAPE` de `%`/`_`/`\`; `@ManyToOne(LAZY)` + `@Enumerated(STRING)` universal; `M-31` `Price.EFFECTIVE_ORDER` con tiebreaker `getId` + sin fallback peligroso; `M-11` `User.deactivatedBy` `@ManyToOne(LAZY)`; review_images modelo 1+1 anti-N+1.

**Services / Modelo**
- `M-09` `getCurrentEffectivePrices`; `M-10` excepciones en `service-contracts`; `M-18` `LocationDao.findFeatured` en SQL; `M-19` `LocaleUtils` (1 sola constante `DEFAULT_LOCALE`); `M-12` `Report` con métodos de intención; `M-13` `User` con 18 métodos de dominio; `M-14` sin `now()` en ctores; `A-05`/`A-13` `EmailServiceImpl` `@Async` con `try/catch`+`LOGGER.error` (los 29 métodos) y locale del **destinatario**; Review pre-check transaccional + `catch(DataIntegrityViolation)` → 409.

**Services / Layering (post-audit — commit 2026-06-05)**
- `L2` `services/pom.xml`: `spring-web` quitado; `escapeHtml` reimplementado local en `EmailServiceImpl` sin `HtmlUtils` (commit `c053845a`).
- `L6` self-action ownership declarativa: gates quitados de `FavoriteServiceImpl`+`ReportServiceImpl`; `@PreAuthorize("!@productAccessHandler.isOwner")` en `FavoritesController.addFavorite`+`ReportController.submit` (commit `203ab7a2`).
- `C2` `UserService` dead-injected en `ProductServiceImpl`: campo + param + asignación + import eliminados (commit `79156946`).
- `B5` `Mockito.lenient()` ×10 eliminados de `PriceServiceImplTest`+`ProductServiceImplTest` (commit `de1c182d`).
- `M-H3-01` (H3 raw — no en este TODO): `LocationServiceImpl.approve/reject` cambiado de `ForbiddenException` → `ConflictException` (commit `e4517238`); test actualizado (`d45a5f4d`).

**Vistas / i18n / Testing**
- `M-21` `lang` dinámico **41/41**; `M-22` search-bar preserva sort+fechas+minRating; `M-24` JS i18n vía config; `M-25` pluralización `choice` (sin ICU); `M-26` admin message-code validado; `M-16` sin ES hardcodeado en stats; `M-27` sin stubs-trampa; `M-28` sin `assertDoesNotThrow` como contrato; `M-29` read tests solo `populator`; `M-30` sin tests comentados; `B-09` sin duplicadas en `_fr`; `B-13` `messages_es` vacío canónico; cero `Mockito.verify/spy`, cero JUnit3/4.

---

## Apéndice A — Hallazgos descartados / observaciones (no entraron como hallazgo)

| Propuesto por | Severidad inicial | Razón del descarte / observación |
|---|---|---|
| **T-01** `LocationServiceImplTest` `thenAnswer`+`ReflectionTestUtils.setField` | ALTA (H7) | **Descartado como "verify encubierto".** Re-leído (`:97-114`,`:133-145`): el `thenAnswer` **simula** que el DAO asigna el `id` al persistir, y el test asserta el **valor de retorno** del service (comportamiento), NO captura args para assertarlos. No es el patrón nominal `AtomicReference+doAnswer` (captura externa de args). Sugerencia menor (BAJA): construir el `Location` esperado y `thenReturn`-earlo en vez de mutar el arg por reflexión. |
| **C1 `#id` sin `@P`** | ALTA (prev-V5 S1, H4-P1) | **Cerrado.** El build ahora configura `<parameters>true</parameters>` en `maven-compiler-plugin`, por lo que `DefaultParameterNameDiscoverer` puede resolver `#id` desde `MethodParameters` sin depender de `LocalVariableTable`/debug-info. |
| **M-H3-03** `services` → `persistence` compile | MEDIA (H3) | **Falso positivo** (ya en ESTADO A-08): el scope es `runtime` vía `<dependencyManagement>` del padre. |
| **`DateRangeValidator` rechaza rangos de 1 día** | BAJA (RENTS) | Observación: verificar si una reserva de un solo día es válida en el dominio; si lo es, `isBefore` debería ser `!isAfter`. |
| **`Image.getBytes().clone()` aloca 10 MB/request** | BAJA (PRODUCT-MGMT) | Observación de performance; el clone es copia defensiva legítima. |
| **CSRF disabled** | — | Excluido por **regla §5** (decisión del equipo). |
| **`application.properties`** | — | Excluido por **regla §6** (fuera de scope). |
| **B-02 / B-03 / B-05 / B-04** | — | Stale / falso positivo (ver §D); listados solo para cerrarlos en ESTADO.md. |

---

## Apéndice B — Verificación de build

```text
mvn clean test  → BUILD SUCCESS (exit 0)
                  todos los tests verdes (15 clases de persistencia + 17 de servicios)
                  los stack-traces en el log son de tests unhappy-path que ejercitan
                  excepciones a propósito (p.ej. EmailServiceImpl "Email not sent (invalid input)").
```

> Ningún hallazgo de esta V5 produce failures hoy. **T2** son *falsos-OK potenciales* (los creates pasan por la generación IDENTITY que fuerza el INSERT antes del assert), no failures — por eso es deuda de robustez, no un test roto.

---

## Apéndice C — Glosario de referencias canónicas usadas

- **`CLAUDE.md`** — instrucciones top-level del repo.
- [`docs/security.md`](../../../../docs/security.md) — citado en S1, S2, L6, C1.
- [`docs/guidelines.md`](../../../../docs/guidelines.md) — citado en A1, L1, L4, M1, B4.
- [`docs/pagination-and-search.md`](../../../../docs/pagination-and-search.md) — citado en A1.
- [`docs/domain-and-layering.md`](../../../../docs/domain-and-layering.md) — citado en L3, L5, M2.
- [`docs/architecture.md`](../../../../docs/architecture.md) — citado en M3, M4.
- [`docs/testing.md`](../../../../docs/testing.md) — citado en T1, T2.
- [`docs/views-and-jsp.md`](../../../../docs/views-and-jsp.md) — citado en V1, V2, I1.
- [`docs/setup.md`](../../../../docs/setup.md) — citado en B1, T2 (paridad schema).
- [`docs/anti-patterns.md`](../../../../docs/anti-patterns.md) — citado en L1, L3, L6, M1, M2, M3.
- [`docs/correcciones-cohorte.md`](../../../../docs/correcciones-cohorte.md) — citado en L4, L6.
- **Wiki:** `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/` — `concepts/spring-security.md` (S2), `concepts/hibernate-jpa.md` (A3, L1), `analyses/errores-comunes-tp1.md`.

---

## Navegación

| Querés… | Mirá… |
|---|---|
| Estado vivo consolidado V1→V4 | [`../ESTADO.md`](../ESTADO.md) |
| Planes ALTA de esta pasada | [`alta/`](alta/) — `plan_3_S1.md`, `plan_4_A1.md` (+ `plan_2_L1.md` recalibrado a MEDIA, ver §D; `plan_1_S1.md` descartado — C1 cerrado) |
| Outputs crudos de los 17 agentes | [`meta/raw-agent-outputs/`](meta/raw-agent-outputs/) |
| V5 previa (pisada) | [`meta/_prev-v5/`](meta/_prev-v5/) |
| Formato canónico de auditoría | [`../../AUDIT_GUIDE.md`](../../AUDIT_GUIDE.md) |
