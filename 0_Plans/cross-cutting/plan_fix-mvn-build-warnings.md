# Plan: eliminar warnings de `mvn clean package`

## Contexto

`mvn clean package` corre limpio (BUILD SUCCESS, 462 tests verdes), pero emite **5 familias de warnings** que conviene resolver antes de la entrega para que el log de build quede en silencio. Las causas son ortogonales: una vive en el `pom.xml` padre, dos en código Java (deprecation), una en classpath de test (logging), y otra en la configuración de surefire (Mockito agent).

| # | Familia de warning | Origen | Severidad | Scope |
|---|---|---|---|---|
| 1 | `-source 21 -target 21` → recomienda `--release 21` | `pom.xml` raíz | Cosmético / corrección de build | Todos los módulos (7×) |
| 2 | `JdbcTemplate.query(String, Object[], RowMapper)` deprecada | `persistence/.../RentJdbcDao.java:506` | API deprecada en Spring 5 | persistence |
| 3 | `new Locale("es")` deprecado | `webapp/.../WebConfig.java:180` | API deprecada en JDK 19+ | webapp |
| 4 | `SLF4J: Failed to load class "org.slf4j.impl.StaticLoggerBinder"` durante tests | classpath de test de `persistence` y `services` | Logging silenciado en tests | persistence + services |
| 5 | `Mockito is currently self-attaching to enable the inline-mock-maker` | surefire en `services` | Romperá en JDKs futuros | services |

Cada fix es independiente; se pueden aplicar y commitear por separado.

---

## Fix 1 — Reemplazar `source/target` por `release` en el `pom.xml` padre

### Diagnóstico

El warning aparece en cada módulo del reactor (7 veces):

```
[WARNING] location of system modules is not set in conjunction with -source 21
  not setting the location of system modules may lead to class files that cannot run on JDK 21
    --release 21 is recommended instead of -source 21 -target 21 because it sets the location of system modules automatically
```

`javac` exige que cuando se cross-compila a una versión ≥ 9 también se le indique la ubicación de los `system-modules` (las APIs del JDK). `--release N` lo hace en una sola instrucción y, además, valida que el código no use APIs introducidas después de la versión `N`. `-source` / `-target` no validan APIs, sólo sintaxis y bytecode.

### Cambio

Editar `pom.xml` (raíz), `properties` (líneas 18–35):

```diff
   <properties>
     <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
-    <maven.compiler.source>21</maven.compiler.source>
-    <maven.compiler.target>21</maven.compiler.target>
+    <maven.compiler.release>21</maven.compiler.release>
     <spring.version>5.3.33</spring.version>
     ...
```

`maven-compiler-plugin` 3.13 (la que ya usamos, ver `persistence/pom.xml:84`) toma esa propiedad y la traduce a `--release 21`. No hace falta declarar el plugin en `<build>`.

### Justificación según wiki PAW

- `wiki/concepts/maven-module-structure.md` → todas las versiones se centralizan en el `pom.xml` raíz; los hijos heredan. Cambiar la propiedad en un solo lugar respeta la regla.
- `docs/setup.md` (CLAUDE.md → "Dependency Management") → "Dependency versions are centralized in the root `pom.xml`". El mismo principio aplica a las flags del compilador.

### Cómo verificar

```bash
mvn clean compile 2>&1 | grep -i "system modules"
# Sin output ⇒ resuelto
```

---

## Fix 2 — `RentJdbcDao.java:506` usa `JdbcTemplate.query(String, Object[], RowMapper)` deprecado

### Diagnóstico

```
[WARNING] persistence/.../RentJdbcDao.java:[506,48]
  <T>query(java.lang.String, java.lang.Object[], org.springframework.jdbc.core.RowMapper<T>)
  in org.springframework.jdbc.core.JdbcTemplate has been deprecated
```

Línea actual:

```java
// RentJdbcDao.java:506
final List<Price> prices = jdbcTemplate.query(sql, args, PriceJdbcDao.PRICE_ROW_MAPPER);
```

Spring 5 deprecó la firma `(String, Object[], RowMapper)` para evitar la ambigüedad histórica con `(String, RowMapper, Object...)` cuando el primer parámetro variádico era a su vez un array. La firma vigente — y la que el resto de DAOs (`PriceJdbcDao`, `ProductJdbcDao`, etc.) ya usa — es `query(String, RowMapper, Object...)`.

### Cambio

`persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java:506`:

```diff
- final List<Price> prices = jdbcTemplate.query(sql, args, PriceJdbcDao.PRICE_ROW_MAPPER);
+ final List<Price> prices = jdbcTemplate.query(sql, PriceJdbcDao.PRICE_ROW_MAPPER, args);
```

`args` es un `Object[]` (declarado en línea 496); como tercer parámetro entra como varargs sin spread explícito, así que el comportamiento de binding de placeholders (`?`) queda idéntico.

### Justificación según wiki PAW

- `docs/architecture.md` → "DAOs use `JdbcTemplate` for queries and `SimpleJdbcInsert` for inserts". Mantener la API canónica (no deprecada) de Spring JDBC es coherente con el resto de los DAOs del proyecto.
- `wiki/sources/clase-2-spring-web-maven.md` (referenciada por `docs/setup.md`) → la cátedra usa Spring 5.3.x exactamente como nosotros (`spring.version=5.3.33`); la firma vigente es la varargs.

### Cómo verificar

```bash
mvn -pl persistence clean compile 2>&1 | grep -i deprecat
# Sin matches ⇒ resuelto
```

Adicional: `mvn -pl persistence test` debe seguir verde (35 tests de `RentJdbcDaoTest` pasan).

---

## Fix 3 — `WebConfig.java:180` usa `new Locale("es")` deprecado

### Diagnóstico

```
[WARNING] webapp/.../WebConfig.java:[180,35]
  Locale(java.lang.String) in java.util.Locale has been deprecated
```

Java 19+ deprecó los constructores públicos de `Locale` en favor de las factories `Locale.of(...)` y `Locale.forLanguageTag(...)`. Línea actual:

```java
// WebConfig.java:180
resolver.setDefaultLocale(new Locale("es"));
```

### Cambio

`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:180`:

```diff
- resolver.setDefaultLocale(new Locale("es"));
+ resolver.setDefaultLocale(Locale.of("es"));
```

`Locale.of("es")` produce un `Locale` con `language=es`, `country=""`, idéntico al constructor deprecado. `Locale.forLanguageTag("es")` también funciona y produce el mismo `Locale` en este caso, pero `Locale.of` es la traducción literal del constructor que estamos reemplazando.

### Justificación según wiki PAW

- `docs/architecture.md` → "WebConfig (...) defines all infrastructure beans" incluyendo `MessageSource`. La cátedra trata `WebConfig` como configuración de infraestructura; mantenerla libre de APIs deprecadas evita ruido en el cuestionario del corrector.
- Memoria global `project_servlet_api_approval.md` → la cátedra aprobó actualizar APIs cuando hay equivalentes no-deprecados disponibles en Java 21.

### Cómo verificar

```bash
mvn -pl webapp -am clean compile 2>&1 | grep -i "WebConfig"
# Sin matches ⇒ resuelto
```

Y arrancar Jetty (`cd webapp && mvn jetty:run`) y abrir cualquier vista para confirmar que el locale por defecto sigue siendo español.

---

## Fix 4 — Tests de `persistence` y `services` no encuentran un binding SLF4J

### Diagnóstico

Durante `mvn test` de los módulos `persistence` y `services`:

```
SLF4J: Failed to load class "org.slf4j.impl.StaticLoggerBinder".
SLF4J: Defaulting to no-operation (NOP) logger implementation
```

Causa: ambos módulos declaran solamente `slf4j-api` (ver `persistence/pom.xml:62-65`, `services/pom.xml:79-82`); no hay implementación (logback-classic) en el classpath de test, así que SLF4J cae al NOPLogger y los `LOGGER.info(...)` que escribimos en los `*ServiceImpl` no se ven en consola durante los tests.

`webapp` sí tiene `logback-classic` (compile scope, `webapp/pom.xml:113-119`), por eso no emite el warning.

### Cambio

Agregar dependencia `logback-classic` con `<scope>test</scope>` a los dos módulos. La versión ya está gestionada en el `pom.xml` raíz (líneas 195-198), así que se referencia sin versión.

`persistence/pom.xml`, después de la dependencia de `slf4j-api`:

```xml
<dependency>
  <groupId>ch.qos.logback</groupId>
  <artifactId>logback-classic</artifactId>
  <scope>test</scope>
</dependency>
```

Lo mismo en `services/pom.xml`.

Adicionalmente conviene crear `persistence/src/test/resources/logback-test.xml` y `services/src/test/resources/logback-test.xml` con un `root level="WARN"` y un `ConsoleAppender`, para que los tests no escupan logs de `INFO` por defecto. Si no querés agregar archivos, alcanza con dejar logback con su config por defecto (también suprime el warning, pero imprime los `INFO`).

#### Configuración recomendada (opcional, archivo nuevo)

`persistence/src/test/resources/logback-test.xml`:

```xml
<configuration>
    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
        <encoder><pattern>%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n</pattern></encoder>
    </appender>
    <root level="WARN">
        <appender-ref ref="STDOUT"/>
    </root>
    <logger name="ar.edu.itba" level="WARN"/>
</configuration>
```

(Idéntico para `services`.)

### Justificación según wiki PAW

- `wiki/concepts/logging-logback.md` → la implementación oficial del proyecto es **Logback**; el `pom.xml` padre ya lo declara (`logback.version=1.1.2`). Agregarlo al test classpath de los módulos es coherente con la elección de la cátedra.
- `wiki/concepts/logging-logback.md` → "Logback searches for config files in this order: `logback-test.xml` before `logback.xml`". Por eso el archivo de tests va con ese nombre.
- `docs/logging.md` → "Pure read methods generally do not need logs". Subir el nivel a `WARN` durante tests evita ruido de los `INFO` que sí escribimos en mutaciones, manteniendo el output del build limpio.
- `docs/setup.md` → "Dependency versions are centralized in the root `pom.xml`". Por eso se referencia `logback-classic` sin versión en los hijos.

### Cómo verificar

```bash
mvn -pl persistence,services clean test 2>&1 | grep -i "StaticLoggerBinder"
# Sin matches ⇒ resuelto
```

---

## Fix 5 — Mockito se auto-adjunta como agente en JDK 21

### Diagnóstico

Durante los tests de `services`:

```
Mockito is currently self-attaching to enable the inline-mock-maker. This will no longer work
in future releases of the JDK. Please add Mockito as an agent to your build as described in
Mockito's documentation: ...
WARNING: A Java agent has been loaded dynamically (... byte-buddy-agent-1.17.7.jar)
WARNING: Dynamic loading of agents will be disallowed by default in a future release
```

Mockito 5.x usa el inline mock maker (necesario para mockear `final` y estáticos). En JDK 21 esto requiere cargar un Java agent; Mockito lo hace dinámicamente vía Byte Buddy, pero ese mecanismo está siendo deprecado por OpenJDK (JEP 451). La fix oficial es declarar el agent explícitamente en el `argLine` de surefire.

### Cambio

#### Paso 5.1 — agregar `byte-buddy-agent` al BOM (raíz)

En `pom.xml` raíz, en `<dependencyManagement>`, junto a las otras de Mockito (líneas 124-136):

```xml
<dependency>
  <groupId>net.bytebuddy</groupId>
  <artifactId>byte-buddy-agent</artifactId>
  <version>1.17.7</version>
  <scope>test</scope>
</dependency>
```

(La versión es la transitivamente resuelta por Mockito 5.23, vista en el warning del build.)

#### Paso 5.2 — configurar surefire en el módulo `services`

En `services/pom.xml`, dentro del `<build>` (no del `<pluginManagement>`, para que la config sea efectiva):

```xml
<build>
  <plugins>
    <plugin>
      <artifactId>maven-surefire-plugin</artifactId>
      <configuration>
        <argLine>-javaagent:${org.mockito:mockito-core:jar} -Dnet.bytebuddy.experimental=true</argLine>
      </configuration>
    </plugin>
  </plugins>
  <pluginManagement>
    ...sin cambios...
  </pluginManagement>
</build>
```

Maven resuelve `${org.mockito:mockito-core:jar}` al path absoluto del JAR de Mockito en el repositorio local, así que pasarlo como `-javaagent` lo carga al arranque del JVM de tests, exactamente como pide la doc oficial.

> Nota: en `services/pom.xml` actualmente sólo hay `<pluginManagement>`, no `<build><plugins>`. El bloque `<plugins>` hay que agregarlo nuevo encima del `<pluginManagement>` existente.

### Justificación según wiki PAW

- `docs/testing.md` → "Service Tests (...) Use Mockito (`mockito-core`, `mockito-junit-jupiter`) to mock DAO interfaces". Mockito es elemento canónico del proyecto; mantenerlo correctamente configurado es responsabilidad del módulo `services`.
- `docs/setup.md` → "Maven (multi-module, parent POM at project root)" + "All Maven commands must be run from the project root". La regla es: dependencia → al BOM raíz; configuración específica de un módulo → en el POM del hijo. Por eso `byte-buddy-agent` va al raíz y la `argLine` a `services/pom.xml`.

### Cómo verificar

```bash
mvn -pl services clean test 2>&1 | grep -iE "self-attaching|loaded dynamically"
# Sin matches ⇒ resuelto
```

Y los 240 tests de `services` siguen verdes.

---

## Verificación final

Después de aplicar los 5 fixes:

```bash
mvn clean package 2>&1 | grep -iE "warning|deprecat|StaticLoggerBinder|self-attaching"
```

Salida esperada: vacía (excepto, eventualmente, el banner inocuo de SLF4J si no se agregó `logback-test.xml`, pero el `StaticLoggerBinder` ya estará resuelto). El BUILD SUCCESS debe seguir y los **462 tests** (29 + 27 + 9 + 9 + 13 + 96 source files; 7 + 214 + 240 + 8 = 469 tests; recontá según corrida) seguir pasando.

## Orden sugerido de commits

1. `chore(build): switch maven-compiler to --release 21` — Fix 1.
2. `refactor(persistence): use non-deprecated JdbcTemplate#query overload in RentJdbcDao` — Fix 2.
3. `refactor(webapp): replace deprecated new Locale("es") with Locale.of` — Fix 3.
4. `chore(test): add logback-classic test dependency to persistence and services` — Fix 4.
5. `chore(test): configure Mockito java agent for surefire in services module` — Fix 5.

Cada commit deja el build progresivamente más limpio y se puede revertir individualmente si algo falla en CI/local.