# 01 — Infraestructura: setup de Jersey (JAX-RS)

> Plan de implementación (overseer). Solo planifica — **no toca código de producción**.
> Es la **primera** fase de la migración REST: deja andando el contenedor Jersey
> (deps + `web.xml` + Spring config + JSON provider) para que las fases siguientes
> (`02-resources-dtos`, `03-exception-mappers`, `04-auth-jwt`, `05-spa-frontend`)
> escriban recursos `@Path` sobre una base que arranca y responde JSON.
>
> Contrato compartido: [`API_DOCUMENTATION.md`](API_DOCUMENTATION.md) (§0 resumen, §2 principios,
> §8 setup técnico, §10 preguntas abiertas). Fuente de la cátedra:
> `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/concepts/rest-api-jersey.md §5`.

## Objetivo

Reemplazar **solo la capa de routing/controllers** (`DispatcherServlet` + Spring MVC) por el contenedor **Jersey 2.43** montado como filtro en `/*`, dejando intactos services, persistence (JPA/Hibernate), models, Spring Security, `MessageSource` y transacciones. Al terminar esta fase, `curl -v http://localhost:8080/...` contra un recurso `@Path` de prueba devuelve JSON con status correcto.

## Tabla resumen

| Fase | Qué | Archivos | Riesgo |
|---|---|---|---|
| 1 | Dependencias Jersey | `pom.xml` (padre, `<dependencyManagement>` + `<property>`), `webapp/pom.xml` (`<dependencies>`) | Choque `validation-api` (mitigado con exclusión) |
| 2 | `web.xml` — sacar `DispatcherServlet`, meter filtro Jersey | `webapp/src/main/webapp/WEB-INF/web.xml` | Orden de filtros |
| 3 | Spring config — `WebConfig` pierde lo MVC, mantiene infra | `webapp/.../config/WebConfig.java` | Beans MVC huérfanos / `@EnableWebMvc` |
| 4 | JSON provider — Jackson sobre MOXy | `pom.xml` + `webapp/pom.xml` + (opt.) `JacksonObjectMapperProvider` | Serialización de `LocalDate`/lazy |
| 5 | Estrategia de coexistencia (JSP + API) | `web.xml` (`forwardOn404`) | Doble routing transicional |

**Regla CLAUDE.md aplicada en todo el plan:** versiones de dependencias **solo en el POM padre** (`<dependencyManagement>` con `<property>`); los hijos declaran únicamente `groupId` + `artifactId`. **Cero** `spring-boot-*` (`docs/setup.md` → "Dependencies — Spring 5 only, NO Spring Boot").

---

## Fase 1 — Dependencias

### 1.1 POM padre — `pom.xml`

Agregar la `<property>` de versión en el bloque `<properties>` (junto a las demás, ej. después de `<jackson.version>` en la línea 41):

```xml
<jersey.version>2.43</jersey.version>
```

> **Por qué 2.43 y no 3.x.** Jersey 3.x migra al namespace **`jakarta.*`**; el proyecto está en **`javax.*`** (Servlet 4.0.1, `javax.validation`, `javax.persistence`, Spring 5.3.33). Jersey 2.43 es la última 2.x, sigue en `javax.*` y trae `jersey-spring5` (puente a Spring 5). El apunte (`rest-api-jersey.md §5`) confirma `jersey.version = 2.43` + `jersey-spring5` como la combinación real; la prosa del PDF que menciona "Jersey 3.0-SNAPSHOT / Spring 4" es de una versión vieja y se descarta — el POM es la fuente de verdad.

Agregar al `<dependencyManagement><dependencies>` del padre (todas con `<version>${jersey.version}</version>`):

```xml
<!-- ===== JERSEY (JAX-RS) — solo capa de controllers ===== -->
<dependency>
  <groupId>org.glassfish.jersey.containers</groupId>
  <artifactId>jersey-container-servlet-core</artifactId>
  <version>${jersey.version}</version>
</dependency>
<dependency>
  <groupId>org.glassfish.jersey.ext</groupId>
  <artifactId>jersey-spring5</artifactId>
  <version>${jersey.version}</version>
</dependency>
<dependency>
  <groupId>org.glassfish.jersey.core</groupId>
  <artifactId>jersey-server</artifactId>
  <version>${jersey.version}</version>
  <exclusions>
    <!-- CRÍTICO: jersey-server arrastra javax.validation:validation-api 2.x;
         el proyecto ya gestiona esa dep (padre, prop javax.validation-api.version=2.0.1.Final).
         Sin la exclusión hay dos validation-api en el classpath -> choque de versiones,
         exactamente el gotcha que marca rest-api-jersey.md §5. -->
    <exclusion>
      <groupId>javax.validation</groupId>
      <artifactId>validation-api</artifactId>
    </exclusion>
  </exclusions>
</dependency>

<!-- ===== JERSEY JSON / XML (serialización) ===== -->
<dependency>
  <groupId>org.glassfish.jersey.media</groupId>
  <artifactId>jersey-media-moxy</artifactId>
  <version>${jersey.version}</version>
</dependency>
<dependency>
  <groupId>org.glassfish.jersey.media</groupId>
  <artifactId>jersey-media-jaxb</artifactId>
  <version>${jersey.version}</version>
</dependency>

<!-- ===== JERSEY BEAN VALIDATION (clave para que @Valid se enforce) ===== -->
<dependency>
  <groupId>org.glassfish.jersey.ext</groupId>
  <artifactId>jersey-bean-validation</artifactId>
  <version>${jersey.version}</version>
</dependency>

<!-- ===== JERSEY MULTIPART (uploads: producto, comprobante de pago, foto de perfil) ===== -->
<dependency>
  <groupId>org.glassfish.jersey.media</groupId>
  <artifactId>jersey-media-multipart</artifactId>
  <version>${jersey.version}</version>
</dependency>
```

Notas sobre cada una:

- `jersey-container-servlet-core` — el contenedor servlet (provee `org.glassfish.jersey.servlet.ServletContainer`, la clase del filtro en `web.xml`).
- `jersey-spring5` — puente Jersey↔Spring: hace que los recursos `@Path @Component` reciban DI de los beans Spring (`@Autowired` de los services). **Sin esto, los recursos no ven el `ApplicationContext`.**
- `jersey-server` — el core de runtime JAX-RS. Excluir `javax.validation:validation-api` (ver comentario inline y §Riesgos).
- `jersey-media-moxy` / `jersey-media-jaxb` — providers de JSON/XML que trae el apunte. **Los agregamos al management pero en la Fase 4 se decide reemplazar MOXy por Jackson como provider efectivo** (jersey-media-jaxb se mantiene por si se quiere XML; ver §Fase 4 para el trade-off).
- `jersey-bean-validation` — **obligatoria** si los recursos usan `@Valid` (la usaremos en fase `02`). Es el gotcha del video (`rest-api-jersey.md §8`): sin esta dep, `@Valid` "pasa de largo" y un POST inválido da **500 en vez de 400**. La incluimos ya en infra para que la fase de validación no tenga que tocar POMs.
- `jersey-media-multipart` — necesaria para los 3 surfaces de upload del proyecto (publicar producto, comprobante de pago, foto de perfil). Su uso concreto (`@FormDataParam` vs base64) es **PREGUNTA 11** del contrato; la dep se deja lista.

### 1.2 POM hijo — `webapp/pom.xml`

Agregar al `<dependencies>` (sin `<version>`, sin `<scope>`, solo `groupId` + `artifactId` — herencia del padre):

```xml
<!-- Jersey -->
<dependency>
  <groupId>org.glassfish.jersey.containers</groupId>
  <artifactId>jersey-container-servlet-core</artifactId>
</dependency>
<dependency>
  <groupId>org.glassfish.jersey.ext</groupId>
  <artifactId>jersey-spring5</artifactId>
</dependency>
<dependency>
  <groupId>org.glassfish.jersey.core</groupId>
  <artifactId>jersey-server</artifactId>
</dependency>
<dependency>
  <groupId>org.glassfish.jersey.media</groupId>
  <artifactId>jersey-media-jaxb</artifactId>
</dependency>
<dependency>
  <groupId>org.glassfish.jersey.ext</groupId>
  <artifactId>jersey-bean-validation</artifactId>
</dependency>
<dependency>
  <groupId>org.glassfish.jersey.media</groupId>
  <artifactId>jersey-media-multipart</artifactId>
</dependency>
```

> **`jersey-media-moxy` en el hijo: depende de la Fase 4.** Si en la Fase 4 se elige Jackson como provider JSON (recomendado), **no** se agrega `jersey-media-moxy` al `webapp/pom.xml` (solo queda en el management del padre, sin uso) y en su lugar se agrega `jersey-media-json-jackson` (ver §Fase 4). Si se quisiera quedar con MOXy, sí se agrega `jersey-media-moxy` acá. Mantenerlos a ambos en el classpath del WAR provoca ambigüedad de `MessageBodyWriter` para `application/json` → elegir uno.

### 1.3 `spring-webmvc` — qué pasa con él

El POM hijo declara hoy `spring-webmvc` (líneas 40-42) y `jstl` (31-32). Mientras coexistan JSP + API (Fase 5, opción transición) **se mantienen**: el `viewResolver` necesita `spring-webmvc` para renderizar las JSP que sigan vivas. En el **big-bang final** (cuando la SPA reemplace todo el front) se pueden quitar `spring-webmvc`, `jstl`, `javax.el`, `spring-security-taglibs` y `commons-fileupload` (si se usa multipart de Jersey). **Esta fase NO los toca** — los deja como están.

> **`hsqldb` scope.** El padre ya declara `hsqldb` con `<scope>test</scope>` (línea 181) y el `webapp/pom.xml` **no** lo incluye — correcto. Verificar que ninguna dep Jersey lo arrastre transitivamente a `compile` (no lo hace). Es el gotcha "hsqldb scope compile en webapp" de `docs/correcciones-cohorte.md §4.1.10`.

---

## Fase 2 — `web.xml`: sacar `DispatcherServlet`, meter el filtro de Jersey

### 2.1 Qué se elimina

Del `webapp/src/main/webapp/WEB-INF/web.xml` actual:

1. **El `<servlet>` `dispatcher`** (líneas 110-118) y su **`<servlet-mapping>`** (líneas 120-123). Esto es lo que hoy enruta `/` a Spring MVC; lo reemplaza el filtro de Jersey.
2. Decisión transicional sobre `<error-page>` 403/404/500 (líneas 125-138) — ver §Fase 5. (En API pura los errores los maneja `ExceptionMapper` de la fase `03`; las `<error-page>` solo sirven a las JSP que queden.)

> **No tocar** en esta fase: `contextConfigLocation` (WebConfig + WebAuthConfig, líneas 18-24), `ContextLoaderListener` (32-36), `openEntityManagerInViewFilter` (46-53), `characterEncodingFilter` (55-70), `resourceUrlEncodingFilter` (78-85), `springSecurityFilterChain` (99-106), `<session-config>` (145-147). Spring Security se reconfigura a stateless en la fase `04`, no acá.

### 2.2 Qué se agrega — bloque XML del filtro Jersey

```xml
<!--
 Jersey (JAX-RS) montado como FILTRO en /* (no como servlet), reemplazando al DispatcherServlet.
 - provider.packages: dónde escanea los recursos @Path / providers @Provider.
 - forwardOn404=true: si Jersey/App devuelve 404, PASA al siguiente eslabón de la cadena
   (el contenedor sirve estáticos / la SPA). Es lo que habilita la coexistencia JSP+API
   y el hosting de la SPA. Ver 01-infra §Fase 5 y API_DOCUMENTATION §0/P13.
 - MAPPING al final de la cadena: openEntityManagerInView y springSecurityFilterChain
   deben aplicarse PRIMERO (sesión Hibernate abierta + SecurityContext poblado) antes de
   que Jersey ejecute el recurso. Ver rest-api-jersey.md §5.
-->
<filter>
    <filter-name>jersey</filter-name>
    <filter-class>org.glassfish.jersey.servlet.ServletContainer</filter-class>
    <init-param>
        <param-name>jersey.config.server.provider.packages</param-name>
        <param-value>ar.edu.itba.paw.webapp.controller</param-value>
    </init-param>
    <init-param>
        <param-name>jersey.config.servlet.filter.forwardOn404</param-name>
        <param-value>true</param-value>
    </init-param>
</filter>
<filter-mapping>
    <filter-name>jersey</filter-name>
    <url-pattern>/*</url-pattern>
</filter-mapping>
```

> **Sobre `provider.packages`:** apunta al paquete donde van a vivir los recursos REST. El apunte usa `ar.edu.itba.paw.webapp.controller` (donde ya están los `@Controller` MVC actuales). Decisión: durante la transición, los recursos Jersey pueden convivir en un **sub-paquete dedicado** `ar.edu.itba.paw.webapp.controller` o, más limpio, `ar.edu.itba.paw.webapp.api` para no mezclar `@Controller` MVC con `@Path` JAX-RS. **Recomendado: apuntar `provider.packages` a `ar.edu.itba.paw.webapp.api`** y crear los recursos ahí (lo define la fase `02`). Esto también evita que Jersey intente escanear los `@Controller` MVC como recursos. Si se hace big-bang, da igual el paquete.

### 2.3 Orden final de filtros (CRÍTICO)

El `<filter-mapping>` se evalúa en **orden de aparición** en el `web.xml`. El de Jersey debe quedar **último**. Orden resultante:

```
1. openEntityManagerInViewFilter   (/*)  — abre la sesión Hibernate (lazy-safe durante el request)
2. characterEncodingFilter         (/*)  — UTF-8 forzado
3. resourceUrlEncodingFilter       (/*)  — cache-busting de /css, /assets (sirve a la SPA estática también)
4. springSecurityFilterChain       (/*)  — SecurityContext poblado ANTES del recurso
5. jersey  (NUEVO)                 (/*)  — ejecuta el recurso @Path; si 404 -> forwardOn404 al contenedor
```

Es decir: el bloque `<filter>`+`<filter-mapping>` de Jersey se inserta **después** del bloque `springSecurityFilterChain` (hoy líneas 99-106) y **donde antes estaba** el `<servlet>` dispatcher (que se borra). Spring Security primero (la authz por token de la fase `04` puebla el `SecurityContext`), Jersey después.

> **Por qué importa.** Si Jersey corriera antes que `openEntityManagerInViewFilter`, un acceso lazy en el armado de un DTO explotaría con `LazyInitializationException` (igual que en MVC — `web.xml` líneas 38-45). Si corriera antes que Spring Security, los `@PreAuthorize`/access handlers que reusamos (`API_DOCUMENTATION §3`) no tendrían `SecurityContext`. El orden es el mismo que pide `rest-api-jersey.md §5`.

---

## Fase 3 — Spring config (`WebConfig`)

Jersey reemplaza la capa MVC, así que `WebConfig` **pierde todo lo que es Spring MVC** y **mantiene la infraestructura** (DataSource, JPA, tx, mail, validación, i18n, async). El `ApplicationContext` lo sigue cargando el `ContextLoaderListener` del `web.xml` (no se toca).

### 3.1 Qué se quita de `WebConfig.java`

| Elemento | Línea(s) actual | Por qué se va |
|---|---|---|
| `@EnableWebMvc` | 60 | Es la anotación que activa Spring MVC. Con Jersey enrutando, no va. |
| `implements WebMvcConfigurer` | 70 | Interfaz MVC; sin MVC no aplica. |
| `viewResolver()` | 81-87 | Resuelve JSP. **Se mantiene solo si hay JSP en transición** (Fase 5 opción A) — ver nota abajo. |
| `extendMessageConverters(...)` | 183-190 | Converters de Spring MVC. Jersey usa sus propios `MessageBodyWriter` (Jackson en Fase 4). |
| `addInterceptors(...)` + los 2 interceptores | 243-248 (+ campos 235-241) | Interceptores MVC (`PersistingLocaleChangeInterceptor`, `PickupSpotOnboardingInterceptor`). No corren bajo Jersey. El onboarding wall y el locale-change se rehacen como **filtros JAX-RS** (`ContainerRequestFilter`) en fases posteriores si se necesitan. |
| `addResourceHandlers(...)` | 250-269 | Resource handlers MVC (cache-busting `/css`, `/assets`). En API+SPA, los estáticos los sirve el contenedor vía `forwardOn404` + un `UnconditionalCacheFilter` del plan `05`. **Se mantiene solo si hay JSP en transición.** |
| `getValidator()` override | 116-119 | Override de `WebMvcConfigurer.getValidator()`. Sin la interfaz, se borra (el `validator()` bean queda). |
| `localeResolver()` (`CookieLocaleResolver`) | 204-210 | Resolver de locale por cookie (MVC). REST usa `Accept-Language` (`API_DOCUMENTATION §0`). Se reemplaza por resolución de locale en un filtro JAX-RS (fase `03`, junto al `ConstraintViolationMapper`). |
| `CommonsMultipartResolver` (`multipartResolver`) | 89-97 | Resolver multipart de Spring MVC. Jersey parsea multipart con `jersey-media-multipart`. **Se mantiene solo si hay JSP que suben archivos en transición.** |

### 3.2 Qué se mantiene (sobrevive intacto)

```
dataSource()                       (134-142)  — infra DB
entityManagerFactory()             (212-228)  — JPA/Hibernate (hbm2ddl=validate, dialect PG)
transactionManager(emf)            (230-233)  — JpaTransactionManager (las tx siguen en services)
messageSource()                    (99-107)   — i18n; lo reusa el ConstraintViolationMapper (fase 03)
validator()                        (109-114)  — LocalValidatorFactoryBean con MessageSource
flyway(ds)                         (121-131)  — migraciones
passwordEncoder()                  (167-170)  — BCrypt (lo usa UserService + auth)
objectMapper()                     (172-181)  — Jackson con JavaTimeModule (reusado en Fase 4)
mailSender()                       (151-165)  — SMTP
taskExecutor()                     (192-201)  — pool @Async
propertySourcesPlaceholderConfigurer (146-149) — @Value
```

> Estos beans **no dependen de MVC**: son infra que vive en el `ApplicationContext` raíz y los consumen services/persistence. `@EnableTransactionManagement` (61), `@EnableAsync` (62), `@EnableScheduling` (63) **se mantienen**.

### 3.3 `@ComponentScan` — ajuste

El scan actual (líneas 64-67) incluye paquetes MVC que dejan de tener sentido bajo Jersey:

- **Se mantienen:** `ar.edu.itba.paw.services`, `ar.edu.itba.paw.persistence`, `ar.edu.itba.paw.webapp.auth` (access handlers + `UserDetailsService`, que se reutilizan), `ar.edu.itba.paw.webapp.util`.
- **Se evalúa/quita:** `ar.edu.itba.paw.webapp.interceptor`, `ar.edu.itba.paw.webapp.onboarding` (interceptores MVC, salvo que se reescriban como filtros JAX-RS), `ar.edu.itba.paw.webapp.validation.validators` (los custom validators `ConstraintValidator` **se mantienen** — Bean Validation los usa igual bajo Jersey; ojo: si `webapp.validation.validators` se quita del scan pero los validators necesitan beans Spring, deben seguir siendo `@Component` escaneados).
- **Se agrega:** el paquete de recursos REST si se eligió `ar.edu.itba.paw.webapp.api` (los `@Path @Component` necesitan ser beans Spring para que `jersey-spring5` les inyecte los services). Alternativamente, Jersey los descubre por `provider.packages`, pero para que reciban DI de Spring deben estar en el scan **o** registrarse vía `ResourceConfig` (ver 3.4).

### 3.4 Decisión: escaneo por package (web.xml) vs `ResourceConfig`/`Application`

Dos formas de decirle a Jersey qué recursos/providers cargar:

**Opción A — Package scanning vía `web.xml` (RECOMENDADA para esta etapa).**
Es lo del apunte (`rest-api-jersey.md §5`): `jersey.config.server.provider.packages` en el `<init-param>` del filtro (Fase 2). Jersey escanea el paquete y registra todo lo anotado con `@Path` y `@Provider`.
- Cero clase Java de config extra; todo en `web.xml`.
- Es exactamente lo que muestra la clase → menor riesgo con el corrector.
- La DI Spring funciona porque `jersey-spring5` integra el `ApplicationContext` (los recursos son `@Component` escaneados por Spring).
- En contra: Menos control programático (no se pueden registrar features condicionalmente).

**Opción B — `ResourceConfig` en Java (`extends org.glassfish.jersey.server.ResourceConfig`).**
Una clase `@ApplicationPath` que en su constructor hace `packages("ar.edu.itba.paw.webapp.api")` + `register(MultiPartFeature.class)` + registra los providers/mappers explícitamente.
- A favor: Control fino (registrar `MultiPartFeature`, `ContainerRequestFilter`s, property `forwardOn404`, etc. en código).
- A favor: Necesaria de todos modos para registrar `MultiPartFeature` de forma limpia y, más adelante (fase `04`), el filtro JWT.
- En contra: Más superficie; un punto más donde algo puede quedar sin registrar.

→ **Recomendación:** **arrancar con Opción A** (package scanning en `web.xml`, igual que la clase) para que el contenedor levante con el mínimo de piezas. **Migrar a Opción B (`ResourceConfig`) en la fase que introduce multipart o el filtro JWT**, cuando haga falta `register(MultiPartFeature.class)` y registro de filtros. Documentar el cambio en `04-auth-jwt.md`. Las dos coexisten mal (elegir una fuente de registro), así que el salto A→B es un reemplazo, no un agregado.

### 3.5 Cómo integra Jersey con Spring

`jersey-spring5` provee el `SpringComponentProvider`: cuando Jersey instancia un recurso `@Path`, delega en el `ApplicationContext` de Spring (el que carga el `ContextLoaderListener`). Por eso los recursos van anotados **`@Path` + `@Component`** y reciben los services por **inyección de constructor** `@Autowired` (patrón del video real, `rest-api-jersey.md §7`). El `@Context UriInfo` lo inyecta Jersey (no Spring). Resultado: los recursos consumen exactamente los mismos beans `@Service` que hoy consumen los `@Controller`, sin tocar la capa de servicios.

---

## Fase 4 — JSON provider: Jackson sobre MOXy

### 4.1 El trade-off

El apunte (`rest-api-jersey.md §5`) usa **`jersey-media-moxy`** (EclipseLink MOXy) como provider JSON/XML por default. Pero el proyecto **ya tiene un `ObjectMapper` Jackson configurado** en `WebConfig.objectMapper()` (líneas 172-181) con `JavaTimeModule` + `WRITE_DATES_AS_TIMESTAMPS=false` — exactamente la config necesaria para serializar `LocalDate`/`LocalDateTime` como `"2026-06-23"` en vez de un array `[2026,6,23]` o epoch millis.

| | MOXy (apunte) | Jackson (RECOMENDADO) |
|---|---|---|
| Setup | Plug-and-play con `jersey-media-moxy` | Agregar `jersey-media-json-jackson` |
| Fechas `java.time` | Requiere config extra; default feo | Reusa `JavaTimeModule` ya configurado |
| Consistencia | Otro serializador distinto al del resto del proyecto | **Mismo Jackson que ya usa el proyecto** |
| Familiaridad | Menos conocido | El equipo ya lo usa (Jackson 2.15.2) |
| Lazy/relaciones | Hay que cuidar igual (por eso DTOs) | Igual (por eso DTOs) |

### 4.2 Recomendación: Jackson

Usar **`jersey-media-json-jackson`** como provider JSON de Jersey y **reusar la config de `ObjectMapper`** del proyecto.

POM padre — agregar al `<dependencyManagement>` (la versión de Jackson ya existe como `${jackson.version}` = 2.15.2, pero el artefacto de Jersey va con `${jersey.version}`):

```xml
<dependency>
  <groupId>org.glassfish.jersey.media</groupId>
  <artifactId>jersey-media-json-jackson</artifactId>
  <version>${jersey.version}</version>
</dependency>
```

`webapp/pom.xml` — agregar (sin versión):

```xml
<dependency>
  <groupId>org.glassfish.jersey.media</groupId>
  <artifactId>jersey-media-json-jackson</artifactId>
</dependency>
```

> **No agregar `jersey-media-moxy` al `webapp/pom.xml`.** Si Jackson y MOXy están ambos en el classpath, hay dos `MessageBodyWriter` candidatos para `application/json` → comportamiento ambiguo. Jackson gana en prioridad pero conviene no tener el conflicto. (Mantener `jersey-media-jaxb` solo es relevante si se quiere XML — `application/vnd.paw.*+xml`; para JSON puro se puede omitir también.)

### 4.3 Reusar el `ObjectMapper` del proyecto

Para que Jersey/Jackson use **la misma config de fechas** que ya tiene el bean `objectMapper()` (no un Jackson default), registrar un `ContextResolver<ObjectMapper>` como `@Provider` (lo escribe la fase `02`/`03`, no esta):

```java
@Provider
public class JacksonObjectMapperProvider implements ContextResolver<ObjectMapper> {
    private final ObjectMapper mapper; // inyectado del bean de WebConfig
    // @Override getContext(...) -> mapper
}
```

Esto evita el bug clásico de fechas serializadas como `[2026,6,23]` y mantiene **single source of truth** del `ObjectMapper` (el bean de `WebConfig.objectMapper()`, líneas 172-181, que sobrevive a la Fase 3). Esta fase solo deja la **dependencia** lista; el `@Provider` es trabajo de la fase de recursos/DTOs.

---

## Fase 5 — Estrategia de coexistencia (JSP + API)

El contrato lo deja abierto en **PREGUNTA 13** (`API_DOCUMENTATION §10`): big-bang vs coexistencia.

**Opción A — Coexistencia (transición incremental, RECOMENDADA para no romper la app).**
`forwardOn404=true` (Fase 2.2) hace que cuando un path **no** matchea ningún recurso `@Path`, Jersey devuelva 404 y **delegue al siguiente eslabón** de la cadena servlet. Si se mantiene el `DispatcherServlet`... no: el dispatcher se borra en la Fase 2. Para que las JSP sigan andando durante la transición, hay dos variantes:

- **A1 — Mantener `DispatcherServlet` mapeado a un sub-path** (ej. dejar el servlet pero mapearlo a `/legacy/*` o a las rutas JSP específicas) y Jersey en `/*` con `forwardOn404`. Las rutas no-API caen al dispatcher. Funciona pero es enredado (dos routers).
- **A2 — Servir las JSP directamente** (sin dispatcher) usando el `DefaultServlet` del contenedor + `forwardOn404`, migrando endpoint por endpoint de `@Controller` a `@Path`. A medida que un recurso REST cubre una ruta, el front correspondiente pasa a consumirla.

**Opción B — Big-bang (RECOMENDADA si el alcance del final lo permite — PREGUNTA 14).**
Se borra `DispatcherServlet`, todo el front pasa a la SPA (`05-spa-frontend.md`), Jersey enruta `/*` para la API y `forwardOn404` deja que el contenedor sirva los estáticos de la SPA (el `index.html` + el bundle JS/CSS). Sin JSP en runtime. Es el escenario que el contrato describe en §0 ("`DispatcherServlet` → filtro de Jersey en `/*` con `forwardOn404` para servir la SPA").

→ **Recomendación:** si el equipo va a entregar la SPA completa, **big-bang (Opción B)** es más limpio y es el modelo que asume el contrato (`API_DOCUMENTATION §0` y §9). Si la migración se hace por etapas y hay que mantener pantallas JSP vivas mientras se construye la SPA, **Opción A2** (Jersey + estáticos por `forwardOn404`, migrando ruta por ruta). En ambos casos el `forwardOn404` ya queda configurado en la Fase 2, así que esta decisión **no cambia el `web.xml` de infra** — solo cambia si se conserva o no el bloque `<servlet>` dispatcher y las JSP. **Esta fase de infra deja el terreno listo para las dos; la elección se confirma con los profes (P13/P14).**

---

## Cómo probarlo

> Se asume que la app se compila/levanta sola; no listo "recompilar/reiniciar" como pasos.

1. **Build:** `mvn clean package` desde el root — debe compilar y empaquetar el WAR sin conflictos de dependencias (chequear que no haya dos `validation-api` ni doble provider JSON en el árbol: `mvn -pl webapp dependency:tree | grep -E 'validation-api|jersey-media'`).
2. **Levantar:** `cd webapp && mvn jetty:run` (Jetty en `localhost:8080`).
3. **Smoke test del contenedor Jersey** contra un recurso `@Path` de prueba (lo crea la fase `02`, ej. `GET /products` o un `GET /ping`):
   ```bash
   curl -v http://localhost:8080/products
   ```
   Esperado: `HTTP/1.1 200 OK`, `Content-Type: application/json`, body JSON (no HTML, no la landing JSP).
4. **404 + forwardOn404:** `curl -v http://localhost:8080/ruta-inexistente` → Jersey responde 404 y, con `forwardOn404`, el contenedor sirve el fallback (estático / SPA `index.html` / JSP según Fase 5). Verificar que **no** tira 500.
5. **Fechas (Fase 4):** un recurso que devuelva un objeto con `LocalDate`/`LocalDateTime` debe serializar `"2026-06-23"` / `"2026-06-23T14:30:00"`, no un array ni epoch millis → confirma que el `ContextResolver<ObjectMapper>` de Jackson está activo.
6. **Validación (depende de fase `02`/`03`, smoke acá):** `curl -v -H 'Content-Type: application/json' -d '{...inválido...}' http://localhost:8080/...` debe dar **400** (no 500) → confirma que `jersey-bean-validation` está en el classpath del WAR.

---

## Riesgos / gotchas

1. **Choque de `validation-api` (alta prioridad).** `jersey-server` arrastra `javax.validation:validation-api`; el proyecto ya gestiona esa dep (`${javax.validation-api.version}` = 2.0.1.Final) y usa Hibernate Validator 6.2.4. Dos `validation-api` en el classpath → `NoSuchMethodError`/comportamiento errático de Bean Validation. **Mitigación: la `<exclusion>` de la Fase 1.1.** Verificar con `dependency:tree` que queda **un solo** `validation-api`.
2. **Orden de filtros.** Si el `<filter-mapping>` de Jersey queda **antes** de `openEntityManagerInViewFilter` → `LazyInitializationException` al armar DTOs; si queda antes de `springSecurityFilterChain` → `SecurityContext` vacío y los access handlers reutilizados (`API_DOCUMENTATION §3`) fallan. **Mitigación: Jersey último** (Fase 2.3).
3. **`LocaleContextHolder.getLocale()` NPE en Jersey.** En el contexto Jersey el `LocaleContext` de Spring **no se puebla** como en MVC (no hay `LocaleResolver` interceptando). Cualquier código que llame `LocaleContextHolder.getLocale()` (ej. el `ConstraintViolationMapper` localizado de la fase `03`, o services que resuelven mensajes) puede tirar **NPE** (`rest-api-jersey.md §8`). **Mitigación:** resolver el locale desde el header `Accept-Language` en un `ContainerRequestFilter` y poblarlo (o pasarlo explícito al `MessageSource`). Esto lo implementa la fase `03`; mencionado acá para que no sorprenda.
4. **Doble provider JSON.** MOXy + Jackson ambos en el WAR → ambigüedad de `MessageBodyWriter` para `application/json`. **Mitigación:** elegir Jackson, **no** agregar `jersey-media-moxy` al `webapp/pom.xml` (Fase 4.2).
5. **`hsqldb` scope.** Confirmar que sigue en `<scope>test</scope>` (padre línea 181) y que ninguna dep Jersey lo sube a `compile`. Gotcha cátedra (`docs/correcciones-cohorte.md §4.1.10`).
6. **Beans MVC huérfanos.** Al quitar `@EnableWebMvc`/`implements WebMvcConfigurer` (Fase 3.1), los `@Override` (`getValidator`, `extendMessageConverters`, `addInterceptors`, `addResourceHandlers`) dejan de compilar si se borra la interfaz pero quedan los métodos con `@Override`. **Mitigación:** quitar `@Override` y/o el método entero en bloque, no a medias. Si se mantiene `viewResolver`/`resourceHandlers` para JSP en transición, **no** se puede quitar `WebMvcConfigurer` del todo → en ese caso se conserva `@EnableWebMvc` y se monta un esquema híbrido (Opción A de Fase 5). Decidir coherente con la Fase 5 elegida.
7. **`provider.packages` apuntando a `@Controller` MVC.** Si Jersey escanea el paquete donde viven los `@Controller` de Spring MVC, puede intentar tratarlos como recursos. **Mitigación:** recursos REST en un paquete propio (`ar.edu.itba.paw.webapp.api`) y `provider.packages` apuntando ahí (Fase 2.2).
8. **`maven-compiler-plugin` `<parameters>true</parameters>`** (padre líneas 387-389) — se mantiene. Jersey lo necesita para resolver nombres de `@PathParam`/`@QueryParam` sin anotar el nombre explícito; igual la convención del proyecto es nombrar siempre (`@PathParam("id")`), así que no se depende del flag, pero conviene dejarlo.

---

## Checklist

- [ ] `<jersey.version>2.43</jersey.version>` agregado al `<properties>` del POM padre.
- [ ] 7 deps Jersey en `<dependencyManagement>` del padre, todas con `<version>${jersey.version}</version>` (+ `jersey-media-json-jackson` si se elige Jackson).
- [ ] `jersey-server` con `<exclusion>` de `javax.validation:validation-api`.
- [ ] Deps Jersey en `webapp/pom.xml` **sin** `<version>` ni `<scope>` (solo groupId+artifactId).
- [ ] **No** se agregó ninguna dep `spring-boot-*`.
- [ ] `<servlet>` `dispatcher` + su `<servlet-mapping>` eliminados del `web.xml`.
- [ ] Filtro `jersey` (`ServletContainer`) en `/*` con `provider.packages` + `forwardOn404=true`.
- [ ] `<filter-mapping>` de Jersey **último** (después de OEMIV, charEncoding, resourceUrlEncoding, springSecurity).
- [ ] `WebConfig`: quitados `@EnableWebMvc`, `WebMvcConfigurer`, `viewResolver`/resource handlers/interceptores/`extendMessageConverters`/`getValidator`/`localeResolver` (según Fase 5).
- [ ] `WebConfig`: mantenidos dataSource, EMF, txManager, messageSource, validator, flyway, passwordEncoder, objectMapper, mailSender, taskExecutor, `@Enable{Transaction,Async,Scheduling}`.
- [ ] `@ComponentScan` ajustado (services + persistence + auth + util + paquete de recursos REST; validators si siguen siendo beans).
- [ ] Estrategia de registro decidida: package scanning (web.xml) ahora; `ResourceConfig` cuando entre multipart/JWT.
- [ ] Provider JSON = Jackson (`jersey-media-json-jackson`), MOXy **no** en el WAR; `ContextResolver<ObjectMapper>` reusa el bean de `WebConfig` (lo escribe fase `02`/`03`).
- [ ] Estrategia de coexistencia (big-bang vs transición) confirmada con los profes (P13/P14).
- [ ] `mvn clean package` verde; `dependency:tree` con un solo `validation-api` y un solo provider JSON.
- [ ] `curl -v http://localhost:8080/<recurso>` devuelve JSON con status correcto; 404 no rompe (forwardOn404).

---

## Apéndice — Ver también

- Contrato: [`API_DOCUMENTATION.md`](API_DOCUMENTATION.md) (§0, §2, §8, §10 P11/P12/P13/P14).
- Wiki: `concepts/rest-api-jersey.md` (§5 setup, §6–7 recursos, §8 validación/errores), `concepts/spa-frontend.md` (hosting + `forwardOn404` + cache).
- Estado actual: `webapp/src/main/webapp/WEB-INF/web.xml`, `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java`, `pom.xml`, `webapp/pom.xml`.
- Fases siguientes (a escribir): `02-resources-dtos.md` (recursos `@Path` + DTOs + paginación `Link`), `03-exception-mappers.md` (`ExceptionMapper`s + `ConstraintViolationMapper` localizado), `04-auth-jwt.md` (Spring Security stateless + filtro JWT + `ResourceConfig`), `05-spa-frontend.md` (SPA).
- Reglas del proyecto aplicadas: `docs/setup.md` (Maven, NO Spring Boot, versiones en el padre), `docs/correcciones-cohorte.md §4.1.10` (hsqldb scope test).
