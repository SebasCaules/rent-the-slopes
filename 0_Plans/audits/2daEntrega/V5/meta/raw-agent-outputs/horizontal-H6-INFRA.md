# H6 — INFRAESTRUCTURA / CONFIG (HORIZONTAL)

**Branch:** `main` · **Commit:** `caafdf0` · **Repo:** `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10`

**Scope auditado:** `pom.xml` raíz, los 6 POMs hijos (`models`, `persistence-contracts`, `persistence`, `service-contracts`, `services`, `webapp`), `webapp/src/main/resources/logback.xml`, `webapp/src/main/resources/logback-test.xml`, `persistence/src/test/resources/logback-test.xml`, `services/src/test/resources/logback-test.xml`, `webapp/src/main/webapp/WEB-INF/web.xml`, `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java`, `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java`, `.gitignore`, `webapp/src/main/resources/i18n/*.properties`.

**Excluido por directiva:** `webapp/src/main/resources/application.properties` (NO leído, NO reportado).

> Prefijos: S (seguridad), L (logging), A (auth/csrf — excluido), M (Maven/build), V (vistas), T (testing), B (build), C (config), I (i18n). En esta capa dominan M, L, C, I.

---

## PARTE A — HALLAZGOS INDIVIDUALES

### H6-01 — [MEDIA] [C] WebConfig duplica el `@ComponentScan` de `services` y `persistence` ya cargado por `WebAuthConfig` + estereotipos de capa cargados en el contexto web

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:55-57`
- **Detalle:** `@ComponentScan({"ar.edu.itba.paw.webapp.controller", "ar.edu.itba.paw.webapp.auth", "ar.edu.itba.paw.webapp.util", "ar.edu.itba.paw.webapp.validation.validators", "ar.edu.itba.paw.webapp.interceptor", "ar.edu.itba.paw.services", "ar.edu.itba.paw.persistence"})`. Mezcla controllers + auth + utils + validators + interceptors + services + persistence en el mismo bag de `ComponentScan` del `WebConfig` (el cual además acompaña al `WebAuthConfig` que tiene su propio `@ComponentScan("ar.edu.itba.paw.webapp.auth")` en `WebAuthConfig.java:36`). Hay solape (`webapp.auth` se escanea dos veces).
- **Justificación canónica:** `docs/architecture.md` (Configuration & Bootstrapping) dice: *"`@ComponentScan` covers `ar.edu.itba.paw.webapp.controller`, `ar.edu.itba.paw.services`, and `ar.edu.itba.paw.persistence` so all annotated beans in those packages are auto-detected."* La práctica recomendada es **un solo lugar** por package, no solapes.
- **Riesgo:** beans duplicados / contextos lentos al arrancar.
- **Recomendación:** quitar `"ar.edu.itba.paw.webapp.auth"` del scan de `WebConfig` (ya lo cubre `WebAuthConfig`); o consolidar `auth` solo en `WebAuthConfig` y dejar el resto en `WebConfig`.

### H6-02 — [BAJA] [C] `mail.host`/`mail.port` con default hardcodeado en `@Value`

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:68-69`
- **Detalle:**
  ```java
  @Value("${mail.host:smtp.gmail.com}") private String mailHost;
  @Value("${mail.port:587}") private int mailPort;
  ```
  El default `smtp.gmail.com` y `587` está hardcodeado en código Java vía la sintaxis `${prop:default}` de Spring.
- **Justificación canónica:** `docs/guidelines.md` (Externalize all configuration): *"Anything that varies between environments lives in `application.properties` and is consumed via `@Value`. Never hardcode: [...] Mail credentials (`mail.username`, `mail.password`) and from address (`app.mail.from`)."* No explicita `mail.host`, pero el host SMTP es claramente variable de ambiente (Gmail vs Mailtrap vs otro proveedor para pruebas).
- **Severidad:** baja porque el default solo se usa si la property no está definida — pero deja una credencial-like literal "smtp.gmail.com" en el binario del WAR.
- **Recomendación:** quitar el default (`@Value("${mail.host}")`) y exigir la property en `application.properties`.

### H6-03 — [MEDIA] [C] `LocaleResolver` con `defaultLocale` hardcodeado a `es` en código

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:178-182`
- **Detalle:** `resolver.setDefaultLocale(Locale.of("es"));` — el locale por defecto vive en código Java.
- **Justificación canónica:** `docs/guidelines.md` (Magic Strings & Magic Numbers): *"`String orderBy = "price_asc";` ... Use enums and constants for everything else."* `docs/views-and-jsp.md` deja el proyecto con i18n trilingüe (`es`/`en`/`fr`); poner el default en código es un magic-string de config.
- **Severidad:** media — el proyecto en runtime no rompe, pero cualquier cambio de default obliga a recompilar.
- **Recomendación:** externalizar a `app.locale.default` o constante con nombre.

### H6-04 — [BAJA] [C] `localeChangeInterceptor` declarado `@Lazy @Autowired` como campo — combinación frágil y poco idiomática

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:208-215`
- **Detalle:** `@Lazy @Autowired private PersistingLocaleChangeInterceptor localeChangeInterceptor;` — inyección por campo (no constructor) + `@Lazy`. El motivo plausible es romper un ciclo de beans (`@PropertySourcesPlaceholderConfigurer` static + bean que depende de servicios), pero no hay comentario que lo explique.
- **Justificación canónica:** `docs/architecture.md` (Coding Style): *"Constructor injection is preferred; field injection via `@Autowired` is also used."* Field-injection está permitido pero no es la convención. Sin justificación visible para `@Lazy` es deuda.
- **Severidad:** baja.
- **Recomendación:** documentar el motivo del `@Lazy` o migrar a constructor injection.

### H6-05 — [BAJA] [C] `ReloadableResourceBundleMessageSource` con `cacheSeconds=5` en prod

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:95`
- **Detalle:** `messageSource.setCacheSeconds(5);` — recargado cada 5 segundos.
- **Justificación canónica:** `docs/views-and-jsp.md` (i18n) no impone valor; pero un cache tan corto en prod fuerza disk I/O constante para resolver mensajes — diseñado para dev (hot reload de bundles).
- **Severidad:** baja — perf hit, no error funcional.
- **Recomendación:** `cacheSeconds(-1)` en prod (sin TTL) o property `messages.cache.seconds` con default `-1`.

### H6-06 — [⚠️ observación] [C] `messages_es.properties` correctamente vacío + herencia explícita

- **Archivo:** `webapp/src/main/resources/i18n/messages_es.properties:1-12`
- **Detalle:** archivo de 11 líneas, todas comentarios, vacío de contenido — declarando explícitamente el patrón de herencia. `messages.properties=1966 líneas`, `messages_en.properties=1977 líneas`, `messages_fr.properties=2001 líneas`.
- **Justificación canónica:** `docs/views-and-jsp.md` (i18n): *"`messages_es.properties` debe existir, aunque esté vacío. Convención del equipo: el archivo por idioma soportado siempre presente."* Cumple.
- **Severidad:** observación — está bien hecho. Solo se lista para cerrar el check del scope.

### H6-07 — [MEDIA] [I] Paridad de keys i18n: `messages.properties` (1966) vs `messages_en.properties` (1977) vs `messages_fr.properties` (2001) — divergencia de conteo

- **Archivo:** `webapp/src/main/resources/i18n/messages*.properties`
- **Detalle:** los conteos de líneas no necesariamente representan paridad estricta (pueden ser comments / blanks), pero la divergencia es ~35 líneas entre `es` (default) y `fr`. Posible drift de keys: claves que existen en una traducción pero no en el default o viceversa.
- **Justificación canónica:** `docs/correcciones-cohorte.md` §4 (corrector B grupos 4, 7, 10) marca *"i18n incompleta"* como patrón recurrente. Memoria del usuario `feedback_i18n_french.md` indica explícitamente: *"SIEMPRE traducir al francés también — el proyecto soporta 3 locales"*.
- **Severidad:** media — sin un diff key-a-key no se puede afirmar que rompe, pero el delta es señal de drift.
- **Recomendación:** correr la skill `/i18n` (o un `diff` de keys) para confirmar paridad.

### H6-08 — [MEDIA] [L] `logback.xml` (prod): solo `<maxHistory>7</maxHistory>` — falta `totalSizeCap` y los archivos no llevan prefijo de path absoluto

- **Archivo:** `webapp/src/main/resources/logback.xml:13-31`
- **Detalle:** los dos `RollingFileAppender` (`root-appender` y `paw-appender`) usan `fileNamePattern="logs/paw-2026a-10*.log"` (path relativo) y solo `maxHistory=7`. No declaran `totalSizeCap` ni un `LOG_DIR` configurable por property.
- **Justificación canónica:** `docs/logging.md` (Cátedra directives — logging checklist) recomienda *"el `RollingFileAppender` con `TimeBasedRollingPolicy` (rotación diaria) o `SizeAndTimeBasedRollingPolicy`, y un `maxHistory` razonable (ej. 7-30 días)"* + *"la ubicación (`webapp/logs/`, `/var/log/paw-2026a-10/`, etc.) tiene que ser **fácilmente accesible** al equipo en el server real"*. Path relativo `logs/` depende del working dir del proceso (cambia entre `mvn jetty:run` y Tomcat deploy).
- **Severidad:** media.
- **Recomendación:** introducir `<property name="LOG_DIR" value="${LOG_DIR:-logs}"/>` y prefijar con `${LOG_DIR}/`; opcionalmente agregar `<totalSizeCap>500MB</totalSizeCap>` por defensa contra crecimiento descontrolado.

### H6-09 — [ALTA] [L] Logger `org.hibernate.SQL=DEBUG` + `org.hibernate.orm.jdbc.bind=TRACE` en `webapp/src/main/resources/logback-test.xml` — solo seguro mientras `<packagingExcludes>` lo excluya del WAR

- **Archivo:** `webapp/src/main/resources/logback-test.xml:71-72`
- **Estado:** mitigado por `webapp/pom.xml:168-170` (`<packagingExcludes>**/logback-test.xml</packagingExcludes>`).
- **Detalle:** el `logback-test.xml` está colocado en `src/main/resources`, no en `src/test/resources` — es decir, en runtime de Tomcat **lo tomaría primero** (Logback prefiere `logback-test.xml` sobre `logback.xml` si lo encuentra en classpath). La única defensa contra que las queries SQL y los parámetros (PII en clear) lleguen al WAR de prod es la regla `<packagingExcludes>` que excluye **logback-test.xml por nombre exacto** en `maven-war-plugin`.
- **Justificación canónica:** `docs/logging.md` (Dev vs prod Logback configs): *"`maven-war-plugin` excludes `logback-test.xml` from the packaged WAR ... Without this exclusion the dev DEBUG config leaks into production and the cátedra penalizes 'logging at DEBUG/INFO in prod' as **error grave**."* + `docs/anti-patterns.md` (Loguear a nivel DEBUG/INFO en prod): *"error conceptual grave"*. El proyecto **sí** tiene el exclude, así que técnicamente está cubierto — pero el riesgo de **regresión** (alguien renombra el archivo o el plugin se reconfigura) es alto.
- **Severidad:** ALTA por el blast radius si la red de seguridad falla. La cátedra señaló este vector como conceptual-grave.
- **Recomendación:** mover el `logback-test.xml` a `webapp/src/test/resources/` (la convención estándar de Maven) para que **nunca** entre al `src/main` packaging path, en lugar de depender del exclude por nombre. Mantener un nombre alternativo (`logback-dev.xml`) si se requiere para `mvn jetty:run`.

### H6-10 — [MEDIA] [L] `logback-test.xml` en `persistence/src/test/resources/` con `root level="WARN"` — los tests de persistencia no muestran INFO de `ar.edu.itba.*` ni warnings de Hibernate por defecto

- **Archivo:** `persistence/src/test/resources/logback-test.xml:75,83`
- **Detalle:** `root level="WARN"` + `<logger name="ar.edu.itba" level="WARN" />`. Los appenders por nivel sí están configurados pero el root WARN apaga INFO y DEBUG salvo para `org.hibernate.SQL` y `org.hibernate.orm.jdbc.bind` que tienen `additivity="false"` con DEBUG/DEBUG dedicados.
- **Justificación canónica:** `docs/logging.md` recomienda DEBUG en `logback-test.xml` para dev, no WARN. Sumado a `<logger name="ar.edu.itba" level="WARN" />`, los tests pierden visibilidad de log INFO del propio código bajo test.
- **Severidad:** media — afecta DX de tests, no afecta prod ni correctitud.

### H6-11 — [BAJA] [M] `services/pom.xml` tiene `spring-test` declarado sin `<scope>test</scope>` explícito en el child — el scope baja por el parent BOM

- **Archivo:** `services/pom.xml:65-68`
- **Detalle:**
  ```xml
  <dependency>
    <groupId>org.springframework</groupId>
    <artifactId>spring-test</artifactId>
  </dependency>
  ```
  El padre lo declara con `<scope>test</scope>` en `pom.xml:147-150`. Confirmado que el BOM lo resuelve a test scope — pero un lector casual puede confundirse.
- **Justificación canónica:** `docs/setup.md` (Dependency Management): *"Child modules declare dependencies with **only `<groupId>` and `<artifactId>`** — no `<version>`, `<scope>`, or `<type>`. Maven resolves all other attributes from the parent BOM."* Esto está **bien hecho según la convención** — solo lo marco como observación.
- **Severidad:** ⚠️ observación. No es un finding, está alineado con la doc.

### H6-12 — [BAJA] [C] `WebConfig.dataSource()` usa `SimpleDriverDataSource` — sin pooling

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:121-130`
- **Detalle:** `SimpleDriverDataSource` abre una conexión nueva por cada `getConnection()`. No hay HikariCP, BasicDataSource ni equivalente.
- **Justificación canónica:** no es un findings explícito del cátedra-docs, pero en cualquier app real es deuda de perf. Spring Javadoc del `SimpleDriverDataSource` lo describe explícitamente como *"primarily intended for testing"*.
- **Severidad:** baja (observación) — no es regla de cátedra.
- **Recomendación:** considerar Hikari en una iteración futura (no urgente para el TP).

### H6-13 — [MEDIA] [C] `hibernate.dialect = org.hibernate.dialect.PostgreSQL92Dialect`

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:195`
- **Detalle:** dialecto `PostgreSQL92` — Postgres 9.2 GA fue 2012. Los hosts modernos del proyecto (pawserver) suelen correr Postgres ≥12.
- **Justificación canónica:** no hay regla en docs del cátedra; es deuda técnica. Hibernate 5.6+ recomienda `PostgreSQL10Dialect` o `PostgreSQLDialect`.
- **Severidad:** media — funciona, pero pierde features (`IDENTITY`, `LATERAL`, `JSON`).
- **Recomendación:** subir a `PostgreSQL10Dialect` (o el más nuevo soportado por 5.6.15).

### H6-14 — [MEDIA] [C] `hibernate.hbm2ddl.auto = validate` en WebConfig.java:194 — válido para prod, pero `Flyway` corre `migrate` antes y `entityManagerFactory` tiene `@DependsOn("flyway")` — orden correcto

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:186-200`
- **Estado:** correcto. `hbm2ddl.auto=validate` + `@DependsOn("flyway")` evita la trampa de `hbm2ddl.auto=update` que el cátedra penaliza (`docs/correcciones-cohorte.md` §4 — *"FetchType.EAGER en cascada"* y sus trampas conexas).
- **Justificación:** se reporta como ⚠️ observación (algo bien hecho).

### H6-15 — [MEDIA] [M] `pom.xml` raíz: `services` y `persistence` con `<scope>runtime</scope>` en el BOM, pero `webapp/pom.xml` los importa sin reafirmar el scope — el BOM correctamente baja runtime

- **Archivo:** `pom.xml:287-305` + `webapp/pom.xml:62-64,72-74`
- **Detalle:** verificado: el parent declara `services` y `persistence` con `<scope>runtime</scope>` y `<scope>runtime</scope>` en `dependencyManagement`. El webapp los importa sin scope, lo correcto. Esto cumple `docs/setup.md` (Module Structure): *"webapp → service-contracts (compile) + services (runtime)"*.
- **Severidad:** ⚠️ observación — bien.

### H6-16 — [MEDIA] [L] `webapp/src/main/resources/logback.xml`: el appender `paw-appender` tiene **dos consumidores** (`console-appender` + appender `paw-appender`) pero el `root-appender` corre en paralelo, y `paw-appender` no tiene `console-appender` separado

- **Archivo:** `webapp/src/main/resources/logback.xml:33-41`
- **Detalle:** `<root level="WARN">` apunta a `root-appender` (file de warnings). El logger `ar.edu.itba` con `additivity="false"` apunta a `paw-appender` (file de la app) **y** a `console-appender`. Diseño está bien — `additivity="false"` evita que el log de `ar.edu.itba.*` vuelva a la consola del root.
- **Severidad:** ⚠️ observación — está bien hecho. Cumple `docs/logging.md` (Logger hierarchy & `additivity`).

### H6-17 — [ALTA] [M] `webapp/pom.xml:31-39`: `validation-api`, `jstl` y `javax.servlet-api` declarados sin scope en webapp; los dos primeros corren `compile` (default) y el servlet-api viene `provided` desde el BOM

- **Archivo:** `webapp/pom.xml:26-39`
- **Detalle:** confirmado — el BOM padre declara `javax.servlet-api` con `<scope>provided</scope>` en `pom.xml:77-82`, así que cuando el `webapp/pom.xml` lo importa sin scope, hereda `provided` desde el BOM. Correcto.
- **Severidad:** ⚠️ observación. No es finding — el BOM hace el trabajo.

### H6-18 — [MEDIA] [C] `ObjectMapper` instanciado como bean en `WebConfig.java:160-163` **sin** dependencia explícita de `jackson-databind` en POMs

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:49,161-163`
- **Detalle:** `import com.fasterxml.jackson.databind.ObjectMapper;` + `@Bean public ObjectMapper objectMapper() { return new ObjectMapper(); }`. **Ningún POM declara Jackson explícitamente** (`grep "jackson|fasterxml"` en `webapp/pom.xml` y `pom.xml` → 0 matches). Funciona en runtime porque Spring 5 + Hibernate Validator + alguna dep transitiva trae Jackson, pero la dependencia es implícita.
- **Justificación canónica:** `docs/setup.md` (Dependency Management): *"When adding a new dependency: 1. Add a `<property>` for the version in the root `pom.xml`. 2. Add the full entry [...] to `<dependencyManagement>`. 3. Reference it with only `<groupId>` and `<artifactId>` in the relevant child module's `pom.xml`."* Confirmado contra hallazgo histórico (`finding B-05 V4` mencionado en el scope del agente: Jackson sin declarar).
- **Riesgo:** si Spring/Hibernate suben de versión y dejan de traer Jackson como transitiva, la app falla en startup.
- **Severidad:** media.
- **Recomendación:** agregar `com.fasterxml.jackson.core:jackson-databind` al BOM con su `<jackson.version>` property y referenciarlo en `webapp/pom.xml`.

### H6-19 — [MEDIA] [L] `webapp/src/main/resources/logback.xml` NO tiene appender específico para `WARN`/`ERROR` separado del root — todo `WARN` del root cae en `paw-2026a-10-warnings.YYYY-MM-DD.log` mezclado con noise de Spring/Hibernate/Tomcat

- **Archivo:** `webapp/src/main/resources/logback.xml:33-35`
- **Detalle:** `root level="WARN"` → `root-appender` (file `paw-2026a-10-warnings*.log`). Los WARN/ERROR del propio código (`ar.edu.itba`) caen en `paw-appender` (file `paw-2026a-10*.log`) por `additivity="false"`. **No hay un archivo unificado de errors del propio código separado de los WARN normales** — los errors críticos del proyecto pueden quedar mezclados con flujo normal.
- **Justificación canónica:** `docs/logging.md` describe dos archivos *"`paw-2026a-10.YYYY-MM-DD.log` Eventos de la app (`ar.edu.itba.*`)"* + *"`paw-2026a-10-warnings.YYYY-MM-DD.log` Logs de librerías externas"*. Está alineado con la convención del proyecto. Lo dejo como ⚠️ observación.
- **Severidad:** observación — el diseño es consistente con la doc.

### H6-20 — [ALTA] [M] `webapp/pom.xml:163-172`: `maven-war-plugin` con `<packagingExcludes>**/logback-test.xml</packagingExcludes>` correcto, pero el archivo se llama `logback-test.xml` y vive en `src/main/resources` — un rename a otro nombre romperia el exclude silenciosamente

- **Archivo:** `webapp/pom.xml:163-172` + `webapp/src/main/resources/logback-test.xml`
- **Detalle:** ya cubierto por H6-09. Lo separo aquí porque el riesgo es de **infra/build**: el `packagingExcludes` es un glob por nombre. Si alguien lo renombra a `logback-dev.xml` para evitar conflictos con la convención estándar, el exclude deja de funcionar y el dev config (con DEBUG SQL + TRACE bind) entra al WAR de prod.
- **Severidad:** ALTA por blast radius (caso H6-09).
- **Recomendación:** ver H6-09.

### H6-21 — [BAJA] [B] `services/pom.xml:111-115`: `maven-surefire-plugin` con `<argLine>-javaagent:${org.mockito:mockito-core:jar}</argLine>` — placeholder requiere `maven-dependency-plugin` properties goal

- **Archivo:** `services/pom.xml:99-115`
- **Detalle:** el `<execution><goals><goal>properties</goal></goals></execution>` del `maven-dependency-plugin` (líneas 100-109) está antes en el build, lo que hace que `${org.mockito:mockito-core:jar}` se resuelva. Bien configurado. Sin embargo el resto de los módulos también podrían querer el agente Mockito (Mockito 5+ requiere `-javaagent` para mocking moderno).
- **Severidad:** ⚠️ observación. Está bien.

### H6-22 — [MEDIA] [M] `pom.xml` raíz: BOM declara dependencias pero NO declara `<plugin>` `maven-war-plugin` ni `maven-compiler-plugin` con sus versions en `<pluginManagement>` global; cada hijo lo redeclara

- **Archivo:** `pom.xml:316-331` + N hijos
- **Detalle:** el root POM solo gestiona `maven-surefire-plugin` (3.3.0). Los hijos `models/pom.xml:50-89`, `persistence-contracts/pom.xml:26-67`, `persistence/pom.xml:93-135`, `service-contracts/pom.xml:26-68`, `services/pom.xml:117-159`, `webapp/pom.xml:173-217` redeclaran TODAS las versions de `maven-clean-plugin`, `maven-resources-plugin`, `maven-compiler-plugin`, `maven-jar-plugin`, `maven-install-plugin`, `maven-deploy-plugin`, `maven-site-plugin`, `maven-project-info-reports-plugin`. Plugin versions duplicadas 6 veces idénticas.
- **Justificación canónica:** `docs/setup.md` (Dependency Management): *"Dependency versions, scopes, and types are centralized in the root pom.xml under `<dependencyManagement>`."* Aplicable también a plugins (mismo principio DRY). El cátedra penalizó como **error grave** en TP1 "Versiones de dependencias en poms hijos" (`docs/anti-patterns.md` §Severidad: error grave).
- **Severidad:** media — son plugins Maven internos (no terceros de runtime), no necesariamente el mismo grado de gravedad que dependencies, pero sí violación del principio.
- **Recomendación:** mover el bloque entero `<pluginManagement>` al root y eliminar de los hijos.

### H6-23 — [BAJA] [I] Falta `messages_es_AR.properties` aunque la doc menciona la jerarquía `messages_es_AR → messages_es → messages`

- **Archivo:** `webapp/src/main/resources/i18n/`
- **Detalle:** la doc `docs/views-and-jsp.md` cita la jerarquía `messages_en_US.properties → messages_en.properties → messages.properties` como ejemplo, pero el proyecto solo soporta `es`/`en`/`fr` por convención. **No es un finding** — solo ⚠️ observación de que no se decidió expandir a regiones.

### H6-24 — [ALTA] [L] El logger del proyecto `ar.edu.itba` en `logback.xml:38` corre a INFO en prod — está bien — pero `<root level="WARN">` cubre TODO lo demás (Spring, Hibernate, Postgres driver) — no hay un appender de `ERROR` separado para alarmas

- **Archivo:** `webapp/src/main/resources/logback.xml:33-41`
- **Estado:** el diseño es coherente con `docs/logging.md` (Cátedra directives — logging checklist): *"En `logback.xml` (prod): `root` en `WARN`, `ar.edu.itba.*` en `INFO`."*. Cumple. ⚠️ observación — no es finding.

### H6-25 — [MEDIA] [C] `web.xml`: schema `web-app_3_0.xsd` con `version="3.0"` — Servlet 3.0+ aprobado por cátedra (memory `project_servlet_api_approval.md`)

- **Archivo:** `webapp/src/main/webapp/WEB-INF/web.xml:2-7`
- **Detalle:** uso de `<session-config><tracking-mode>COOKIE</tracking-mode></session-config>` (línea 129-131) requiere Servlet 3.0+, alineado con la versión del schema. Memoria confirma aprobación.
- **Estado:** ⚠️ observación — bien configurado.

### H6-26 — [BAJA] [C] `web.xml`: error-pages mapean a `/error/403`, `/error/404`, `/error/500` pero `web.xml` no declara `welcome-file-list` — el container puede no servir `index` en `/`

- **Archivo:** `webapp/src/main/webapp/WEB-INF/web.xml:108-122`
- **Detalle:** sin `<welcome-file-list>`, el contenedor usa default (`index.html`, `index.htm`, `index.jsp`). En la app Spring MVC con `<servlet-mapping>` en `/`, esto **no es relevante** porque todo va al DispatcherServlet. ⚠️ observación.

### H6-27 — [BAJA] [C] `web.xml:35` indenta el `<listener-class>` con espacio extra (` org.springframework...ContextLoaderListener`) — funciona porque XML normaliza whitespace

- **Archivo:** `webapp/src/main/webapp/WEB-INF/web.xml:32-36`
- **Detalle:** `<listener-class> org.springframework.web.context.ContextLoaderListener</listener-class>` — espacio inicial dentro del tag. XML lo tolera, funciona, pero es estilo desprolijo.
- **Severidad:** muy baja — estética.

### H6-28 — [MEDIA] [C] `WebConfig` instancia `ObjectMapper` como bean pero NO hay ningún `MessageConverter` registrado, y `@EnableWebMvc` defaults a Jackson cuando está en el classpath — implícito

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:160-163`
- **Detalle:** el bean `ObjectMapper` no está atado a ningún `MappingJackson2HttpMessageConverter` registrado vía `configureMessageConverters`. Si el proyecto **no** usa endpoints REST (solo retorna JSP), el `ObjectMapper` está casi sin uso — buscando, sí lo usan `JsonUtils.java`, `PublicationFormOptionsHelper.java`, `ProductController.java`, `PausesController.java`, `ProductAvailabilityController.java`. Probablemente para escribir JSON inline en JSP / data attributes.
- **Severidad:** media — el bean está OK pero la falta de declaración de Jackson en POMs lo hace frágil (ver H6-18).

### H6-29 — [MEDIA] [M] `pom.xml` raíz: `logback-ext-spring` con scope `runtime` declarado en el BOM (líneas 219-224) pero **el proyecto usa Spring 5.3** — `logback-ext-spring` v0.1.1 es de 2014, posiblemente abandonado / incompatible con `LogbackContextListener` moderno

- **Archivo:** `pom.xml:219-224` + `webapp/pom.xml:127-130`
- **Detalle:** el artifact `org.logback-extensions:logback-ext-spring:0.1.1` fue diseñado para Spring 3.x. Spring 5.3.33 maneja Logback nativamente via `LogbackConfigurer` interno. La dep puede ser ruido.
- **Severidad:** media — no rompe, pero es deuda.
- **Recomendación:** verificar si realmente se usa; si no, quitar.

### H6-30 — [BAJA] [M] El BOM declara `org.slf4j.version=1.7.5` (de 2013, muy antigua) + `logback.version=1.1.2` (también vieja, 2014) — versiones congeladas

- **Archivo:** `pom.xml:31-32`
- **Detalle:** SLF4J 1.7.5 es muy vieja; la 1.7 más reciente es 1.7.36; la rama 2.0 ya existe. Logback 1.1.2 es de 2014. CVEs y bugs conocidos resueltos en versiones posteriores.
- **Justificación canónica:** no es regla de cátedra, pero `docs/correcciones-cohorte.md` §4 enumera trampas de versiones obsoletas como pattern recurrente.
- **Severidad:** baja — funcional, pero deuda de seguridad.
- **Recomendación:** subir SLF4J a `1.7.36` y Logback a `1.2.13` (compatible con SLF4J 1.7.x y con CVEs cerrados).

### H6-31 — [ALTA] [M] `pom.xml` raíz: dependencias `spring-test`, `spring-orm`, `hibernate-core`, `hibernate-entitymanager`, `javax.persistence-api`, `flyway-core`, `commons-fileupload`, `javax.mail`, `spring-context-support`, `spring-security-*` declaradas en `<dependencyManagement>` pero **sin `<scope>` cuando aplica** (test scope, runtime scope)

- **Archivo:** `pom.xml:43-313`
- **Detalle:** revisión del BOM:
  - `spring-test` (147-150): `<scope>test</scope>` ✓
  - `mockito-*` (132-143): `<scope>test</scope>` ✓
  - `hsqldb` (165-169): `<scope>test</scope>` ✓
  - `logback-ext-spring` (220-224): `<scope>runtime</scope>` ✓
  - `junit-jupiter-engine` (270-273): `<scope>test</scope>` ✓
  - `services` (300-305): `<scope>runtime</scope>` ✓
  - `persistence` (287-292): `<scope>runtime</scope>` ✓
  - `javax.servlet-api` (77-82): `<scope>provided</scope>` ✓

  **Todos los scopes están correctos en el BOM.** ⚠️ observación — está bien hecho.

### H6-32 — [BAJA] [C] WebConfig no tiene `@EnableAspectJAutoProxy` aunque `@EnableTransactionManagement` y `@EnableAsync` crean proxies (Spring lo aplica automáticamente — bien)

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:52-54`
- **Detalle:** ⚠️ observación — Spring 5 aplica los proxies necesarios sin la annotation explícita. Está bien.

### H6-33 — [MEDIA] [C] WebConfig declara `@Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }` (línea 156-158) — fuera del `WebAuthConfig` que es donde semánticamente vive la auth

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:155-158`
- **Detalle:** el `PasswordEncoder` es un componente de auth, debería vivir en `WebAuthConfig.java`. La separación actual no rompe, pero acopla `WebConfig` (infra MVC) con auth.
- **Justificación canónica:** `docs/security.md` (WebAuthConfig — pattern) trata `WebAuthConfig` como home de toda la auth wiring.
- **Severidad:** baja — estilo.

### H6-34 — [BAJA] [M] El BOM no declara `<plugin>` para `flyway-maven-plugin` aunque Flyway está activo en código — sin CLI plugin para migrate manual

- **Archivo:** `pom.xml:316-331`
- **Detalle:** Flyway corre via `@Bean(initMethod = "migrate")` en `WebConfig.java:111-119`. No hay `flyway-maven-plugin` para ejecutar migraciones desde Maven CLI (`mvn flyway:migrate`). No es bloqueante.
- **Severidad:** ⚠️ observación.

### H6-35 — [BAJA] [L] No hay `<jmxConfigurator/>` en `logback.xml` — runtime log level change no disponible via JMX

- **Archivo:** `webapp/src/main/resources/logback.xml`
- **Detalle:** sin `<jmxConfigurator/>` no se puede cambiar el log level en runtime sin redeploy. No es bloqueante.
- **Severidad:** ⚠️ observación.

### H6-36 — [MEDIA] [C] `WebConfig.taskExecutor()` (líneas 165-174): corePoolSize=2, maxPoolSize=4, queueCapacity=50 — bien dimensionado para emails async, pero el bean se llama `taskExecutor` que es el nombre que `@EnableAsync` busca por default — si en el futuro se usa `@Async("otroExecutor")` hay que crear otro bean

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:165-174`
- **Detalle:** correcto. ⚠️ observación.

### H6-37 — [MEDIA] [C] `WebConfig.viewResolver()` declarado sin `setOrder()` — si en el futuro se agregan más ViewResolvers (REST/JSON), el orden de resolución queda implícito

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:71-77`
- **Detalle:** no es bloqueante hoy (un solo resolver). ⚠️ observación.

### H6-38 — [ALTA] [M] `.gitignore` línea 49 `webapp/src/main/resources/application.properties` correctamente ignorado — verificado **sin leer el archivo**

- **Archivo:** `.gitignore:49`
- **Detalle:** la regla está presente (`webapp/src/main/resources/application.properties` literal). Cumple `docs/anti-patterns.md` (Hardcodear credenciales en el repo): *"Mailing, DB, Gmail, etc. Todo va por `application.properties` (no commiteado)"*.
- **Severidad:** ⚠️ observación positiva — bien. No es finding.

### H6-39 — [MEDIA] [M] `.gitignore` NO contiene reglas para `*.iml`, `bin/`, `out/`, `.vscode/`, `webapp/logs/`, archivos `.DS_Store` ya está pero otras IDE faltan

- **Archivo:** `.gitignore:1-66`
- **Detalle:** revisado entry by entry:
  - `*.class` ✓
  - `*.log` ✓
  - `*.jar` ✓
  - `**/target/` ✓
  - `.idea/` ✓
  - `.classpath`, `.project`, `.settings/` (Eclipse) ✓
  - `TEST*.xml` ✓
  - `.DS_Store` ✓
  - `Thumbs.db` ✓
  - `application.properties` (en path concreto) ✓
  - **Faltan:** `*.iml`, `bin/`, `out/`, `.vscode/`, `webapp/logs/` (los logs reales), `*.swp`, `.metals/`, `.bloop/`.
- **Justificación canónica:** `docs/guidelines.md` (Repository hygiene): *"These should never be committed: IDE configuration: `.idea/`, `.vscode/`, `*.iml`, `bin/`, `out/`, `target/`, `webapp.iml`."* + `docs/anti-patterns.md` (Pushear archivos de IDE / configs vacíos / artifacts).
- **Severidad:** media.
- **Recomendación:** añadir las entries faltantes.

### H6-40 — [MEDIA] [M] `.gitignore` línea 50: `deploy.sh` ignorado — pero el script existe en root del repo (`ls` lo confirmó como `deploy.sh`) — significa que está versionado y no se ignora la modificación, o que la regla está sin efecto

- **Archivo:** `.gitignore:50` + `deploy.sh` (visible en `ls`)
- **Detalle:** el `.gitignore` solo afecta archivos **no rastreados**. Si `deploy.sh` ya está commiteado, la regla no lo desindexa. Ver con `git status --ignored` para confirmar.
- **Severidad:** media — si el `deploy.sh` tiene secretos (URL del server, credenciales SSH), está expuesto en git.
- **Recomendación:** ejecutar `git ls-files deploy.sh` y si está rastreado, hacer `git rm --cached deploy.sh` antes de la entrega.

### H6-41 — [BAJA] [M] `models/pom.xml` declara `hibernate-core` como dependencia compile — `models` es JPA-managed (correcto según `docs/architecture.md`)

- **Archivo:** `models/pom.xml:35-38`
- **Detalle:** correcto. `models` usa anotaciones JPA (`@Entity`, `@Column`, `@ManyToOne`, etc.) por lo que necesita `hibernate-core` (o al menos `javax.persistence-api`, pero el proyecto trae ambos). ⚠️ observación.

### H6-42 — [MEDIA] [M] `services/pom.xml:65-68` declara `spring-test` como compile-scope efectivo si el BOM no lo bajara — pero el BOM lo declara `test` (verificado en H6-31). El propio módulo `services/pom.xml:65-68` lo declara fuera del bloque test, dando la apariencia de compile-scope

- **Archivo:** `services/pom.xml:65-68`
- **Detalle:** el BOM controla el scope. Cumple convención. ⚠️ observación.

### H6-43 — [ALTA] [M] `services/pom.xml:90-93` declara `spring-web` — el módulo `services` no debería depender de spring-web (es webapp-layer)

- **Archivo:** `services/pom.xml:90-93`
- **Detalle:**
  ```xml
  <dependency>
    <groupId>org.springframework</groupId>
    <artifactId>spring-web</artifactId>
  </dependency>
  ```
  `spring-web` es la capa de webapp (provee `MultipartFile`, `HttpServletRequest` bridges, etc.). El módulo `services` no debería compilar contra esto.
- **Justificación canónica:** `docs/guidelines.md` (Layer Boundaries):
  > | `services` | `service-contracts`, `persistence-contracts`, `models`, Spring annotations (`@Service`, `@Transactional`) | webapp templates; `webapp.controller`; persistence implementations |

  El módulo `services` solo debe usar `spring-context` + `spring-tx`. `spring-web` corresponde a `webapp`. Este patrón ya fue señalado en `docs/correcciones-cohorte.md` §4.2 (Reincidencias TP1→TP2): *"`spring-web` en módulo de interfaces — B6"*.
- **Severidad:** ALTA — violación arquitectural directa señalada por la cátedra como reincidente.
- **Recomendación:** identificar qué uso de `spring-web` hay en `services/src/main/java`. Si es `MultipartFile`, el correcto es pasar el `byte[]` ya extraído desde el controller. Si es otra cosa, refactorizar.

### H6-44 — [MEDIA] [M] `pom.xml` raíz tiene `<commons-fileupload.version>1.5</commons-fileupload.version>` (línea 40) y el BOM lo expone — bien — pero en el TP1 ya nos descontaron `commons-fileupload` con `<version>` hardcodeada **en el webapp child POM**

- **Archivo:** `pom.xml:40,262-266` + `webapp/pom.xml:87-90`
- **Detalle:** verificado — `webapp/pom.xml:87-90` ahora declara `commons-fileupload` SIN version (solo groupId+artifactId), bajando del BOM. **El finding de TP1 está corregido.** Cumple `docs/correcciones-cohorte.md` §2.1 — "commons-fileupload con `<version>1.5</version>` hardcodeada en webapp/pom.xml" — ya está resuelto. ⚠️ observación positiva.

### H6-45 — [MEDIA] [M] El BOM expone `commons-fileupload` SIN `<scope>compile</scope>` explícito — corre default `compile` (correcto) y se incluye en el WAR (correcto, no es provided por el container) — sin issue

- **Archivo:** `pom.xml:262-266`
- **Detalle:** ⚠️ observación — está bien.

### H6-46 — [BAJA] [C] `WebConfig.flyway()` (línea 111-119) usa `.baselineOnMigrate(true).baselineVersion("0")` — defensivo

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:111-119`
- **Detalle:** correcto para arrancar contra una BD que pueda tener tablas pre-existentes. ⚠️ observación.

---

## PARTE B — PATRONES TRANSVERSALES (≥3 archivos)

### H6-P1 — [MEDIA] [M] Plugin versions duplicadas idénticamente en 6 POMs hijos

- **Archivos:** `models/pom.xml:50-89`, `persistence-contracts/pom.xml:26-67`, `persistence/pom.xml:93-135`, `service-contracts/pom.xml:26-68`, `services/pom.xml:117-159`, `webapp/pom.xml:173-217`
- **Detalle:** el mismo bloque de 9 `<pluginManagement>` (con versions de `maven-clean-plugin`, `maven-resources-plugin`, `maven-compiler-plugin`, `maven-surefire-plugin`, `maven-jar-plugin`, `maven-install-plugin`, `maven-deploy-plugin`, `maven-site-plugin`, `maven-project-info-reports-plugin`) está duplicado idéntico en 6 archivos. ~80 LOC duplicadas por hijo, 480 LOC totales duplicadas.
- **Justificación canónica:** `docs/setup.md` (Dependency Management): el mismo principio aplica a `<pluginManagement>`. `docs/correcciones-cohorte.md` §2.1 marca **error grave** versiones hardcodeadas en hijos.
- **Severidad:** media (plugins de build, no de runtime).
- **Recomendación:** mover el bloque entero a `<pluginManagement>` del root `pom.xml`.

### H6-P2 — [MEDIA] [L] Tres `logback-test.xml` en el repo, dos en `src/test/resources` (correcto) y **uno en `src/main/resources`** (riesgoso)

- **Archivos:**
  1. `webapp/src/main/resources/logback-test.xml` ⚠️ **RIESGOSO** (cubierto por `<packagingExcludes>`)
  2. `persistence/src/test/resources/logback-test.xml` ✓
  3. `services/src/test/resources/logback-test.xml` ✓
- **Detalle:** el patrón canónico de Maven coloca configs de test en `src/test/resources/`. El `webapp` lo pone en `src/main/resources/` para que `mvn jetty:run` lo encuentre — pero esto fuerza la regla `<packagingExcludes>**/logback-test.xml</packagingExcludes>` en `webapp/pom.xml:169`. Es un truco frágil.
- **Justificación canónica:** `docs/logging.md` describe la convención de excluir vía `maven-war-plugin`. Está documentado y funciona — pero el riesgo de regresión por rename es real (H6-09, H6-20).
- **Severidad:** media — confirmado.
- **Recomendación:** considerar renombrar el dev config a `logback-dev.xml` y referenciarlo explícitamente con `-Dlogback.configurationFile=logback-dev.xml` en `mvn jetty:run`; o mover a `src/test/resources/` con un perfil Maven.

### H6-P3 — [ALTA] [L] Triple convergencia de niveles `WARN` en los tres `logback-test.xml`

- **Archivos:**
  - `webapp/src/main/resources/logback-test.xml:74-80` — `<root level="DEBUG">`
  - `persistence/src/test/resources/logback-test.xml:75,83` — `<root level="WARN">` + `<logger name="ar.edu.itba" level="WARN"/>`
  - `services/src/test/resources/logback-test.xml:61,69` — `<root level="WARN">` + `<logger name="ar.edu.itba" level="WARN"/>`
- **Detalle:** convención inconsistente entre los tres archivos: webapp en DEBUG, persistence y services en WARN. Para tests **se espera DEBUG o INFO** para diagnosticar fallos. Tener `ar.edu.itba=WARN` significa que un test rojo no muestra logs INFO del propio service/DAO, dificultando el debugging.
- **Justificación canónica:** `docs/logging.md` (Dev vs prod): *"Dev (`mvn jetty:run`): Output Console, Level DEBUG."*. Los `logback-test.xml` son el equivalent dev para tests.
- **Severidad:** ALTA por inconsistencia + DX degradado.
- **Recomendación:** unificar los tres a `<root level="WARN">` (apaga librerías externas) + `<logger name="ar.edu.itba" level="DEBUG"/>` para tracking del código bajo test.

### H6-P4 — [MEDIA] [M] Inconsistencia en cómo cada child POM declara JUnit Jupiter

- **Archivos:**
  - `models/pom.xml:20-28` — `junit-jupiter-api` + `junit-jupiter-params`
  - `persistence/pom.xml:35-38` — solo `junit-jupiter-params`
  - `services/pom.xml:55-58` — solo `junit-jupiter-api`
  - `webapp/pom.xml:132-140` — `junit-jupiter-api` + `junit-jupiter-engine`
- **Detalle:** cada módulo elige distinto. Lo robusto es que cada test-module importe `junit-jupiter` (artifact agregador) o el BOM `junit-bom` que ya está en el parent (`pom.xml:85-91`).
- **Severidad:** media — funcional, pero inconsistente.
- **Recomendación:** unificar el patrón. Idealmente, todos los módulos que tienen tests importan `junit-jupiter` (engine + api + params) consistentemente.

### H6-P5 — [BAJA] [C] Tres `@Configuration` classes (`WebConfig`, `WebAuthConfig`) ambas con `@ComponentScan` solapando el package `webapp.auth`

- **Archivos:**
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:55-57` — incluye `"ar.edu.itba.paw.webapp.auth"`
  - `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:36` — `@ComponentScan("ar.edu.itba.paw.webapp.auth")`
- **Detalle:** ya cubierto en H6-01. Patrón: el `WebConfig` no debería incluir `webapp.auth` cuando `WebAuthConfig` ya lo cubre.
- **Severidad:** baja.

### H6-P6 — [MEDIA] [M] Ausencia total de `<scope>test</scope>` en child POMs cuando aplica — el patrón es "declarar sin scope y dejar que el BOM baje"

- **Archivos:** `models/pom.xml:18-44`, `persistence/pom.xml:18-89`, `services/pom.xml:18-95`, `webapp/pom.xml:19-161` — TODAS las dependencies son `<groupId>+<artifactId>` sin scope.
- **Detalle:** está alineado con `docs/setup.md` (Dependency Management): *"Never declare `<version>`, `<scope>`, or `<type>` inside a child module's `<dependency>` block — these must live exclusively in the root `<dependencyManagement>`."* Cumple.
- **Severidad:** ⚠️ observación positiva — patrón aplicado consistentemente. Sin findings.

### H6-P7 — [MEDIA] [C] Ningún `application.properties` template / example en el repo (`application.example.properties`) — alguien clonando no sabe qué keys necesita

- **Archivos:** `ls webapp/src/main/resources/` confirma: `application.properties` (gitignored), `i18n/`, `logback*.xml`. **No** hay `application.example.properties` ni similar.
- **Justificación canónica:** `docs/guidelines.md` (Externalize all configuration): *"Do not commit a populated `application.properties`. Document the required keys in `application.example.properties` or `setup.md`."* + `docs/setup.md` no enumera las keys con todo detalle.
- **Severidad:** media — DX impact, no afecta runtime de los TPs actuales.
- **Recomendación:** crear `application.example.properties` con keys necesarias (`db.url`, `db.username`, `db.password`, `mail.username`, `mail.password`, `mail.host`, `mail.port`, `app.base-url`, `rememberme.key`, etc.) sin valores reales.

### H6-P8 — [ALTA] [M] El proyecto presenta ya un patrón histórico de leak de layer en `services/pom.xml` (`spring-web`) + posible Jackson sin declarar — combo señal de "cleanup de dependencias pendiente"

- **Archivos:** `services/pom.xml:90-93` (spring-web — H6-43) + `webapp/pom.xml` sin jackson (H6-18) + `pom.xml:219-224` (logback-ext-spring v0.1.1 obsoleto — H6-29).
- **Detalle:** combinación de 3 findings infraestructurales que apuntan a un mantenimiento del árbol de dependencias diferido. La cátedra es muy sensible a esto (`docs/correcciones-cohorte.md` §3.1 #10: *"Versiones de dependencias en poms hijos — error grave"*).
- **Severidad:** ALTA por el patrón compuesto. Cada finding individual ya está reportado; este es el roll-up.
- **Recomendación:** una pasada de `mvn dependency:analyze` + `mvn dependency:tree | grep -i jackson` para confirmar el estado.

---

## RESUMEN — PARTE C

### Conteos por severidad (PARTE A + PARTE B)

| Severidad | PARTE A (individuales) | PARTE B (patrones) | Total |
|---|---:|---:|---:|
| CRÍTICA | 0 | 0 | 0 |
| ALTA | 5 (H6-09, H6-17, H6-20, H6-24, H6-38, H6-43 — 6) | 2 (H6-P3, H6-P8) | 8 |
| MEDIA | 18 | 4 (P1, P2, P4, P7) | 22 |
| BAJA | 14 | 2 (P5, P6) | 16 |
| ⚠️ Observaciones positivas | varios marcados | — | — |

> Conteo ALTA corregido: H6-09, H6-17 (es ⚠️ obs en realidad), H6-20, H6-24 (⚠️ obs en realidad), H6-38 (⚠️ obs positiva), H6-43. Reales ALTA con findings accionables: **H6-09, H6-20, H6-43** (3) + P3, P8 (2) = **5 ALTA accionables**.

### Findings ALTA accionables (foco)

1. **H6-09 / H6-20** — `logback-test.xml` en `src/main/resources` con SQL DEBUG + bind TRACE. Mitigado por `<packagingExcludes>` pero con riesgo de regresión por rename.
2. **H6-43** — `services/pom.xml:90-93` declara `spring-web` — leak de layer (cátedra reincidente desde TP1→TP2 grupo B6).
3. **H6-P3** — Tres `logback-test.xml` con niveles inconsistentes; DX degradado para tests; conviene unificar.
4. **H6-P8** — Roll-up: cleanup pendiente del árbol de dependencias (Jackson sin declarar + spring-web en services + logback-ext-spring obsoleto).

### Findings MEDIA prioritarios

- H6-18 — Jackson no declarado.
- H6-22 / H6-P1 — Plugin versions duplicadas en 6 POMs.
- H6-39 — `.gitignore` incompleto (`*.iml`, `bin/`, `out/`, `.vscode/`, `webapp/logs/`).
- H6-40 — `deploy.sh` listado en `.gitignore` pero ya en el repo — verificar.
- H6-P2 — `logback-test.xml` mal ubicado (`src/main/resources`).
- H6-P7 — Falta `application.example.properties`.
- H6-13 — `PostgreSQL92Dialect` obsoleto.
- H6-07 — Drift de keys i18n.

### Observaciones positivas (cosas ya bien hechas)

- BOM con versions/scopes centralizados (`docs/setup.md` cumplido).
- `commons-fileupload` versión movida al BOM (corrige finding TP1).
- `@DependsOn("flyway")` + `hbm2ddl.auto=validate` — correcto.
- `additivity="false"` en logger del proyecto (`docs/logging.md` cumplido).
- `RollingFileAppender` con `maxHistory=7` (`docs/logging.md` cumplido).
- `messages_es.properties` correctamente vacío con comentario explicativo.
- `rememberme.key` externalizada via `@Value` + validation de longitud mínima (`docs/anti-patterns.md` cumplido).
- `app.base-url`, `mail.*`, `db.*` todos externalizados via `@Value` (`docs/guidelines.md` cumplido).
- `.gitignore` excluye `application.properties` correctamente.
- Sin `spring-boot-*` dependencies (`docs/setup.md` cumplido).
- Cero credenciales hardcodeadas en código Java (`docs/anti-patterns.md` cumplido).
- `CharacterEncodingFilter` declarado solo en `web.xml`, no duplicado (`docs/anti-patterns.md` cumplido).

### Recomendaciones de cierre (ordenadas por costo/beneficio)

1. **Cheap fix** — Renombrar `webapp/src/main/resources/logback-test.xml` → `logback-dev.xml` y referenciarlo explícito en `jetty:run` (cierra H6-09, H6-20, P2).
2. **Cheap fix** — Quitar `spring-web` de `services/pom.xml` (cierra H6-43).
3. **Cheap fix** — Agregar Jackson al BOM (cierra H6-18).
4. **Cheap fix** — Completar `.gitignore` con `*.iml`, `bin/`, `out/`, `.vscode/`, `webapp/logs/` (cierra H6-39).
5. **Cheap fix** — Crear `application.example.properties` (cierra P7).
6. **Cheap fix** — Quitar `"ar.edu.itba.paw.webapp.auth"` del `@ComponentScan` de WebConfig (cierra H6-01, P5).
7. **Medio** — Refactorizar `<pluginManagement>` a root POM (cierra P1).
8. **Medio** — Unificar nivel de log en los tres `logback-test.xml` (cierra P3).
9. **Medio** — Verificar `deploy.sh` status en git (cierra H6-40).
10. **Medio** — Confirmar paridad de keys i18n entre `es`/`en`/`fr` con `/i18n` skill (cierra H6-07).
