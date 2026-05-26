# Horizontal Audit — Infrastructure / Config (cross-features)

Auditoría: 2daEntrega/V2 · Branch `main` · Commit `38f6d5f`
Auditor: agente horizontal Infrastructure / Config
Scope: poms, logback, web.xml, gitignore, WebConfig, WebAuthConfig (wiring only — NO CSRF), dependencias, i18n bundle existence. **EXCLUIDO**: `application.properties` (fuera de scope por contener credenciales).

---

## Resumen ejecutivo

| Sev | Cant. | Items |
|---|---|---|
| Crítica (C) | 2 | C-1 (hibernate.show_sql=true en prod), C-2 (services depende de persistence — viola layering) |
| Alta (A) | 3 | A-1 (.gitignore laxo — falta `*.iml`, `.vscode/`, `bin/`, `out/`, `webapp/logs/`), A-2 (Jackson usado en WebConfig pero NO declarado en ningún pom), A-3 (drift de keys i18n es/en/fr) |
| Media (M) | 4 | M-1 (service-contracts importa `spring-web` — smell), M-2 (`MultipartFilter` configurado en `web.xml` con comentario CSRF aunque CSRF está disabled — basura/dead config), M-3 (`<url>http://www.example.com</url>` FIXME en todos los hijos), M-4 (`logback-ext-spring` 0.1.1 muy viejo, irrelevante para Spring 5 — dead dep) |
| Bajo (B) | 1 | B-1 (`<finalName>webapp</finalName>` overridea el default, OK pero documentar) |
| Info (I) | 1 | I-1 (Jetty plugin `<path>8080</path>` — `path` no es opción válida, debería ser `<httpConnector><port>8080</port></httpConnector>` o `<scanIntervalSeconds>`) |

**Buenas noticias** (verificadas, sin hallazgos):
- ✅ Cero `<version>` en hijos (todas las versiones viven en parent `<dependencyManagement>`).
- ✅ Cero dependencias `spring-boot-*`.
- ✅ `servlet-api` `provided`, `mockito-*` / `spring-test` / `hsqldb` / `junit-jupiter-*` `test` en parent (heredan correctamente).
- ✅ `services` declarado como `runtime` en parent → webapp lo hereda correctamente.
- ✅ `logback.xml` (prod): root WARN, `ar.edu.itba` INFO, `additivity="false"`, `RollingFileAppender` con `maxHistory=7`, archivo único `logs/paw-2026a-10.YYYY-MM-DD.log`. Sin DEBUG.
- ✅ `logback-test.xml` excluido del WAR (`<packagingExcludes>**/logback-test.xml</packagingExcludes>` en `webapp/pom.xml:169`).
- ✅ Sin credenciales hardcodeadas en `WebConfig.java`: todo vía `@Value("${db.url}")`, `${mail.username}`, etc.
- ✅ `web.xml` usa schema 3.0 (no DTD 2.3).
- ✅ `CharacterEncodingFilter` solo en `web.xml`, no duplicado como bean.
- ✅ `DelegatingFilterProxy` correctamente cableado para Spring Security.
- ✅ `messages*.properties`: los 3 archivos (es/en/fr) existen.
- ✅ `application.properties` está en `.gitignore`.

---

## HALLAZGOS

---

### C-1 — `hibernate.show_sql=true` y `format_sql=true` en `WebConfig.java` (prod) — ANTI-PATTERN

**Archivo**: `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:196-197`

```java
props.setProperty("hibernate.hbm2ddl.auto", "validate");
props.setProperty("hibernate.dialect", "org.hibernate.dialect.PostgreSQL92Dialect");
props.setProperty("hibernate.show_sql", "true");   // ← CRÍTICO en prod
props.setProperty("format_sql", "true");           // ← debería ser `hibernate.format_sql`
```

**Por qué es grave**:
1. `hibernate.show_sql=true` imprime CADA query SQL a `System.out` — bypaseando logback, llenando archivos genéricos del contenedor (catalina.out), violando `docs/logging.md` (ERROR CONCEPTUAL GRAVE).
2. `docs/anti-patterns.md` lista explícitamente: *"`hibernate.show_sql=true` o `hibernate.format_sql=true` en producción → ANTI-PATTERN (V1 lo marcó CRÍTICO)"*.
3. La V1 audit ya marcó esto como CRÍTICO y no se arregló — el grader del TP2 va a descontar igual o peor.
4. La key `format_sql` está mal: debería ser `hibernate.format_sql` (sin el prefijo `hibernate.`, Hibernate la ignora silenciosamente, así que el formato bonito ni siquiera se está aplicando — es ruido sin beneficio).

**Justificación**: violación directa del checklist negativo de `docs/anti-patterns.md` + repite hallazgo CRÍTICO de V1.

**Fix**:
- Eliminar las dos líneas (196-197) de `WebConfig.java`. Si se necesita SQL trace en dev, usar `logback-test.xml` con `<logger name="org.hibernate.SQL" level="DEBUG"/>` y `<logger name="org.hibernate.type.descriptor.sql" level="TRACE"/>` que enrutan a SLF4J en lugar de System.out.

---

### C-2 — `services/pom.xml` declara dependencia directa con `persistence` — viola layering

**Archivo**: `services/pom.xml:45-48`

```xml
<dependency>
  <groupId>ar.edu.itba.paw</groupId>
  <artifactId>persistence</artifactId>
</dependency>
```

**Por qué es grave**:
1. `docs/setup.md` (Maven Module Structure) y `docs/guidelines.md` (Layer Boundaries) son explícitos:
   > "The `services` module depends only on persistence interfaces (from `persistence-contracts`), not on the concrete DAO classes."
   > "services: May import service-contracts, persistence-contracts, models. Must NOT import: persistence implementations."
2. El parent `<dependencyManagement>` declara `persistence` con `scope=runtime`, por lo que `services` lo hereda como `runtime` — es decir, los `*ServiceImpl.java` NO compilan contra clases de `persistence`, pero el classpath de runtime sí las trae. Esto:
   - Permite que un dev futuro escriba `new UserJdbcDao(...)` en un service y solo se entere al compilar webapp (donde `persistence` está como compile vía parent).
   - Hace que los tests de service (que cargan transitivamente `persistence`) puedan accidentalmente instanciar implementaciones reales de DAOs en lugar de mocks.
3. El módulo `services` ya tiene `persistence-contracts` en línea 41-43 — la dependencia con `persistence` es redundante: webapp ya se encarga de juntar `services` (runtime) + `persistence` (runtime) al armar el WAR.

**Justificación**: regla explícita en dos docs (`setup.md`, `guidelines.md`) — la cátedra explícitamente penaliza esta dirección de dependencia.

**Fix**:
- Borrar el bloque `services/pom.xml:45-48` (la dep con `persistence`). Verificar con `mvn -pl services test` que sigue compilando — debería, porque los tests de service usan mocks de las interfaces, no implementaciones.

---

### A-1 — `.gitignore` laxo — falta IDE/Logs/Build dirs

**Archivo**: `.gitignore` (raíz)

**Faltantes detectados**:
- `*.iml` (JetBrains module files — `.idea/` está ignorado, pero los `.iml` viven en cada módulo si IntelliJ no los pone en `.idea`).
- `.vscode/` (VSCode workspace config).
- `bin/` (Eclipse output dir).
- `out/` (IntelliJ output dir).
- `webapp/logs/` (rolling file appender escribe ahí; en local genera archivos `paw-2026a-10.YYYY-MM-DD.log` que NO deben commitearse).
- `*.iws`, `*.ipr` (legacy IntelliJ).
- `PVS-Studio/` (cache de análisis estático).

**Por qué**: `docs/guidelines.md` (Repository hygiene) lista explícitamente:
> "Estos nunca deberían ser commiteados: IDE configuration: `.idea/`, `.vscode/`, `*.iml`, `bin/`, `out/`, `target/`, `webapp.iml`. Static-analysis caches: `PVS-Studio/`, `.sonar/`. Logs: `logs/`, `*.log`."

Además, `docs/anti-patterns.md` (Severidad: estilo / mejorable) marca `Pushear archivos de IDE / configs vacíos / artifacts` como falta a revisar antes de cada commit.

Confirmé que actualmente NO hay `*.iml`, `bin/`, `out/`, `.vscode/`, `PVS-Studio/` en el repo — pero un colaborador con IntelliJ puede commitearlos sin que git los marque como warning. Mejor preventivo.

**Fix**: agregar al `.gitignore`:

```
# JetBrains module files
*.iml
*.iws
*.ipr

# VSCode
.vscode/

# Eclipse / IntelliJ output
bin/
out/

# Static analysis
PVS-Studio/
.sonar/

# Local logs from RollingFileAppender
webapp/logs/
**/logs/
```

(Notar: `*.log` ya está en línea 17, pero `webapp/logs/` directorio entero conviene ignorar.)

---

### A-2 — `WebConfig.java` usa `com.fasterxml.jackson.databind.ObjectMapper` pero Jackson NO está declarado en ningún pom

**Archivos**:
- Uso: `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:49,161-163`
  ```java
  import com.fasterxml.jackson.databind.ObjectMapper;
  ...
  @Bean public ObjectMapper objectMapper() { return new ObjectMapper(); }
  ```
- Búsqueda: `grep -rn 'jackson' pom.xml */pom.xml` → **ZERO matches**.

**Por qué es grave**:
1. Jackson llega solo como **dependencia transitiva** (probablemente de `spring-webmvc` u `Hibernate`). Esta dependencia transitiva puede cambiar (o desaparecer) entre versiones menores de Spring. Si pasa, `WebConfig` deja de compilar sin que el dev local haya cambiado nada en su codebase.
2. `docs/setup.md` dice explícitamente que **las versiones viven en parent `<dependencyManagement>`** — la dep está usándose sin estar ahí, con versión "lo que sea que la transitiva traiga".
3. Si el `@Bean ObjectMapper` se inyecta en algún `@RestController` futuro (o ya lo hace en algún controller `@ResponseBody`), un downgrade de Jackson transitiva podría romper la serialización silenciosamente.

**Fix**: agregar al parent `pom.xml`:

```xml
<!-- en <properties> -->
<jackson.version>2.15.4</jackson.version>

<!-- en <dependencyManagement> -->
<dependency>
  <groupId>com.fasterxml.jackson.core</groupId>
  <artifactId>jackson-databind</artifactId>
  <version>${jackson.version}</version>
</dependency>
```

Y declararla en `webapp/pom.xml` (groupId+artifactId sin version).

---

### A-3 — Drift de keys entre i18n bundles (es/en/fr)

**Archivos**:
- `webapp/src/main/resources/i18n/messages.properties` — 1300 keys
- `webapp/src/main/resources/i18n/messages_en.properties` — 1272 keys
- `webapp/src/main/resources/i18n/messages_fr.properties` — 1282 keys
- `webapp/src/main/resources/i18n/messages_es.properties` — vacío (correcto: hereda del default ES)

**Por qué**:
- `docs/views-and-jsp.md` regla i18n: "**messages_es.properties debe existir, aunque esté vacío.**". ✅ existe.
- Pero hay **28 keys en `messages.properties` que faltan en `messages_en.properties`** y **18 que faltan en `messages_fr.properties`**. Cuando un usuario con `lang=en` o `lang=fr` aterrice en una JSP que use esas keys, Spring va a:
  - Hacer fallback a `messages.properties` (que está en español) — el usuario ve la cadena en español.
  - O peor, mostrar el código de la key (`???catalog.search.placeholder???`) si la fallback no está bien configurada.
- Tu MEMORY explícitamente marca: *"SIEMPRE traducir al francés también (messages_fr.properties), no solo es/en — el proyecto soporta 3 locales"*.

**Justificación**: violación de tu propia regla y de `docs/views-and-jsp.md` ("No internacionalizar a medias").

**Fix**:
- Correr `/i18n` skill para identificar keys exactas faltantes y traducirlas en `messages_en.properties` y `messages_fr.properties`.
- Plan: armar un fix en `0_Plans/cross-cutting/plan_i18n-sync-en-fr.md`.

---

### M-1 — `service-contracts/pom.xml` importa `spring-web` — smell de capa

**Archivo**: `service-contracts/pom.xml:24-27`

```xml
<dependency>
  <groupId>org.springframework</groupId>
  <artifactId>spring-web</artifactId>
</dependency>
```

**Por qué es smell**:
- `docs/guidelines.md` Layer Boundaries: `service-contracts: May import models, exception types. Must NOT import: Spring infrastructure; webapp`.
- `spring-web` trae `org.springframework.http.HttpStatus`, `HttpHeaders`, `org.springframework.web.multipart.MultipartFile`, `ResponseEntity`, etc. Si los services declaran métodos que reciben `MultipartFile` (probable, para uploads de imágenes), el contrato del service queda "atado al protocolo HTTP". Eso es exactamente lo que el módulo `service-contracts` debe evitar.
- Es la única dependencia "web" en un módulo que se supone es technology-agnostic.

**Cómo verificar**: buscar imports de `org.springframework.web.*` o `org.springframework.http.*` en `service-contracts/src/main/java/`. Si hay `MultipartFile` en una interfaz de service, mover esa firma a recibir `byte[]` + `String contentType` + `String filename` (DTOs neutros) y hacer la conversión en el controller.

**Fix sugerido** (no crítico, pero del corrector): mover la conversión `MultipartFile → byte[]` a un controller y dejar las interfaces de service sin `spring-web`.

---

### M-2 — `web.xml` configura `MultipartFilter` con comentario sobre CSRF, pero CSRF está disabled

**Archivos**:
- `webapp/src/main/webapp/WEB-INF/web.xml:64-81`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:122` (`.csrf(AbstractHttpConfigurer::disable)`)

**Cita** (`web.xml:64-69`):
```xml
<!--
 MultipartFilter must run BEFORE springSecurityFilterChain so that multipart
 parameters (incl. the CSRF token) are parsed before Spring Security's CsrfFilter
 inspects the request. Without this, multipart POSTs (e.g. uploading a payment
 proof) get a 403 because the CSRF token in the body is not yet readable.
 -->
```

**Por qué es smell**:
- La razón documentada del filtro es habilitar CSRF en uploads multipart. **Pero CSRF está disabled en `WebAuthConfig.java:122`**. Por lo tanto el `MultipartFilter` no resuelve ningún problema actual — es dead config con un comentario engañoso.
- Aún así, `MultipartFilter` antes de Spring Security tiene un efecto secundario: hace que la resolución multipart suceda fuera del `DispatcherServlet`, lo cual cambia el ciclo de vida del `MultipartHttpServletRequest`. Si no estás usando ese flow, es ruido.
- Si CSRF se reactiva en el futuro, este filtro es necesario — pero entonces hay que arreglar el comentario y la realidad simultáneamente. Actualmente el `web.xml` documenta una funcionalidad que NO está activa.

**Fix**: O bien:
1. Si CSRF va a quedar disabled de forma definitiva → eliminar `MultipartFilter` y su mapping (lineas 70-81 en `web.xml`).
2. Si CSRF se va a reactivar pronto → dejar el filtro pero actualizar el comentario para reflejar la situación actual ("currently CSRF is disabled, this filter is preserved for re-enablement").

---

### M-3 — `<url>http://www.example.com</url>` con FIXME en TODOS los hijos

**Archivos**: cada `pom.xml` hijo tiene:
```xml
<!-- FIXME change it to the project's website -->
<url>http://www.example.com</url>
```

**Por qué**: vestigio del scaffold de Maven que nadie tocó nunca. Aparece en TODOS los módulos. Cosmético pero el corrector lo nota. Cambiar a algo como `<url>https://github.com/ITBA/paw-2026a-10</url>` o eliminar el tag.

---

### M-4 — `logback-ext-spring` 0.1.1 — dep antigua, no necesaria para Spring 5

**Archivo**: `pom.xml:32, 219-224`

```xml
<logback-ext-spring.version>0.1.1</logback-ext-spring.version>
...
<dependency>
  <groupId>org.logback-extensions</groupId>
  <artifactId>logback-ext-spring</artifactId>
  <version>${logback-ext-spring.version}</version>
  <scope>runtime</scope>
</dependency>
```

**Por qué**:
- `logback-ext-spring` 0.1.1 es del 2015 y solo aporta `LogbackConfigListener` para cargar `logback.xml` desde Spring (útil en Spring 3.x). En Spring 5 + Logback moderno, esto se hace automáticamente.
- No vi `<listener-class>ch.qos.logback.ext.spring.web.LogbackConfigListener</listener-class>` en `web.xml`, por lo que la dep no se está usando.
- Es ruido en el classpath: 6+ años sin actualizar.

**Fix**: borrar las líneas 32, 219-224 del parent `pom.xml`, y la dep correspondiente en `webapp/pom.xml:127-130`.

---

### B-1 — `webapp/pom.xml` overridea `<finalName>webapp</finalName>`

**Archivo**: `webapp/pom.xml:164`

```xml
<finalName>webapp</finalName>
```

**Por qué**: el WAR generado se llama `webapp.war` en lugar del default `webapp-1.0-SNAPSHOT.war`. Esto es deliberado (más facil de deployar) y está OK. Mencionarlo solo porque puede sorprender a un dev nuevo que `target/webapp.war` no tiene la versión.

**No requiere fix** — solo documentar en README.

---

### I-1 — Jetty plugin tiene `<path>8080</path>` en `pluginManagement` — opción inválida

**Archivo**: `webapp/pom.xml:204-215`

```xml
<plugin>
  <groupId>org.eclipse.jetty</groupId>
  <artifactId>jetty-maven-plugin</artifactId>
  <version>10.0.24</version>
  <configuration>
    <jvmArgs>
      --add-opens java.base/java.lang=ALL-UNNAMED
    </jvmArgs>
    <scanInternalSeconds>10</scanInternalSeconds>
    <path>8080</path>   <!-- ← option name not valid for jetty-maven-plugin 10.x -->
  </configuration>
</plugin>
```

**Por qué**: `<path>` no es una opción válida del `jetty-maven-plugin` 10.0.24. Para fijar el puerto:

```xml
<httpConnector>
  <port>8080</port>
</httpConnector>
```

Jetty silenciosamente ignora la opción desconocida, así que de hecho está corriendo en el puerto default (8080 igual). Pero conviene corregir el XML para evitar confusión.

**Fix**: reemplazar `<path>8080</path>` por bloque `<httpConnector><port>8080</port></httpConnector>`. O eliminar si el default ya alcanza.

---

## Apéndice — Confirmaciones positivas

- `pom.xml:21` define `<spring.version>5.3.33</spring.version>` → cero Spring Boot.
- `pom.xml:81` `servlet-api` `provided`. ✅
- `pom.xml:97,104,135,142,149,168,272` todos `<scope>test</scope>` (junit-jupiter, mockito-*, spring-test, hsqldb). ✅
- `pom.xml:223,291,304` `<scope>runtime</scope>` (logback-ext-spring, persistence, services). ✅
- `pom.xml:38` `<javax.servlet-api.version>4.0.1</javax.servlet-api.version>` → confirma `MEMORY.md > project_servlet_api_approval.md` (cátedra aprobó Servlet 3.0+ features).
- `webapp/pom.xml:169` excluye `logback-test.xml` del WAR. ✅
- `web.xml:9-24` registra `WebConfig + WebAuthConfig` correctamente.
- `web.xml:83-90` mapea `springSecurityFilterChain` (`DelegatingFilterProxy`) a `/*`. ✅
- `WebConfig.java:55-57` `@ComponentScan` cubre los paquetes correctos (controller, auth, util, validation, interceptor, services, persistence). ✅
- `WebConfig.java:51-53` `@EnableWebMvc`, `@EnableTransactionManagement`, `@EnableAsync`, `@EnableScheduling`. ✅
- `WebConfig.java:84-85` `setMaxUploadSizePerFile(10MB)` y `setMaxUploadSize(30MB)` alineados con `docs/forms-and-validation.md`. ✅
- `WebConfig.java:62-67` keys de `@Value`: `db.url`, `db.username`, `db.password`, `mail.username`, `mail.password`, `mail.host`, `mail.port`. ✅
- `logback.xml` (prod): `RollingFileAppender` con `maxHistory=7`, root WARN, `ar.edu.itba` INFO con `additivity="false"`. Sin DEBUG. ✅

---

## Lista de hallazgos (prefijos canónicos)

- **C-1** — `hibernate.show_sql=true` y `format_sql=true` en `WebConfig.java:196-197` (anti-pattern repetido de V1)
- **C-2** — `services/pom.xml:45-48` declara dep directa con `persistence` (viola layering `docs/guidelines.md`)
- **A-1** — `.gitignore` laxo (faltan `*.iml`, `.vscode/`, `bin/`, `out/`, `webapp/logs/`, `PVS-Studio/`)
- **A-2** — Jackson usado en `WebConfig.java` pero NO declarado en ningún `pom.xml` (dep transitiva no controlada)
- **A-3** — Drift de keys i18n: `messages.properties` (1300) vs `messages_en.properties` (1272) vs `messages_fr.properties` (1282) — 28 keys EN missing, 18 FR missing
- **M-1** — `service-contracts/pom.xml:24-27` importa `spring-web` (smell — el contrato debería ser technology-agnostic)
- **M-2** — `web.xml:64-81` `MultipartFilter` con comentario "for CSRF" pero CSRF está disabled en `WebAuthConfig.java:122` (dead config)
- **M-3** — `<url>http://www.example.com</url>` con FIXME en todos los `pom.xml` hijos (cosmético)
- **M-4** — `logback-ext-spring:0.1.1` (parent `pom.xml:219-224`) es dep antigua sin uso real
- **B-1** — `<finalName>webapp</finalName>` (webapp/pom.xml:164) — deliberado, documentar
- **I-1** — Jetty plugin `<path>8080</path>` (webapp/pom.xml:213) — opción inválida, Jetty la ignora silenciosamente
