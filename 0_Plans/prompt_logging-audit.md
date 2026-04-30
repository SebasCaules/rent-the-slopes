# Prompt — Auditoría de Logging (PAW 2026A-10)

> Pegale esto a Claude tal cual. Está pensado para que haga una auditoría completa de logging en el repo y devuelva un reporte accionable.

---

## Contexto que tenés que leer ANTES de empezar

Antes de tocar nada, leé estos archivos en este orden:

1. `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md` — reglas vigentes de la cátedra, estado del Sprint, bugs conocidos y convenciones del equipo.
2. `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/index.md` — índice de la wiki, para navegar.
3. `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/concepts/logging-logback.md` — página específica de logging con la doctrina del proyecto (SLF4J facade, dev vs prod, patrones).
4. La config actual de Logback en el repo:
   - `webapp/src/main/resources/logback.xml` (prod / runtime)
   - `webapp/src/main/resources/logback-test.xml` (tests / dev)

Si después de leer eso necesitás más detalle de un patrón específico, buscá la página correspondiente en `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/concepts/`.

---

## Tarea

Hacer una **auditoría exhaustiva de logging** en `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/` y reportar TODA violación de las reglas de abajo. No arregles nada todavía: primero el reporte, después esperás luz verde para tocar.

Buscar en:
- `services/src/main/java/**/*.java`
- `webapp/src/main/java/**/*.java`
- `persistence/src/main/java/**/*.java`
- `models/src/main/java/**/*.java`
- `webapp/src/main/resources/logback*.xml`
- Cualquier `pom.xml` que aporte deps de logging.

---

## Reglas que tenés que verificar

### R1 — No loguear a nivel DEBUG en producción (excesivo)

- En `logback.xml` (prod), el `<root level="...">` y los `<logger>` específicos NO deben quedar en `DEBUG` (ni `TRACE`) por default.
- El nivel por default de `ar.edu.itba` debe ser `INFO` o `WARN`. DEBUG solo se habilita en dev vía system property (`-Dar.edu.itba.log.level=DEBUG`) o vía `logback-test.xml`.
- **Estado actual esperado:** `logback.xml` usa `${ar.edu.itba.log.level:-WARN}` — si encontrás esto, está OK. Si encontrás `level="DEBUG"` hardcodeado, es violación.
- En `logback-test.xml` el `level="DEBUG"` es válido (es solo para tests).

### R2 — No loguear a archivos genéricos (ERROR CONCEPTUAL GRAVE)

Esta es la regla **más severa**. Cada equipo / proyecto debe escribir a archivos con nombre identificable, NO a archivos genéricos como `app.log`, `application.log`, `spring.log`, `default.log`, `catalina.out` (cuando se puede evitar), `log.txt`, etc.

- En `logback.xml`, los `<fileNamePattern>` deben llevar prefijo del proyecto. **Convención aceptada:** `logs/paw.%d{yyyy-MM-dd}.log` y `logs/warnings.%d{yyyy-MM-dd}.log` (donde `paw` identifica al proyecto).
- Si encontrás `application.log`, `app.log`, `spring.log`, `myapp.log`, `log.txt`, `default.log` o cualquier nombre que no identifique al proyecto/equipo → **VIOLACIÓN GRAVE**, marcala con `[CRÍTICO]`.
- También revisá que no haya múltiples appenders distintos compartiendo el mismo archivo "genérico" (anti-patrón clásico).

### R3 — No loguear con salida estándar — siempre el logger

- Prohibido: `System.out.println(...)`, `System.out.print(...)`, `System.err.println(...)`, `System.err.print(...)`, `e.printStackTrace()`.
- Excepción única: archivos de `src/test/` (tests) donde un `System.out` puntual de debugging no es bloqueante — igual reportalo como `[NICE-TO-FIX]`.
- Toda clase que loguea debe usar:
  ```java
  import org.slf4j.Logger;
  import org.slf4j.LoggerFactory;
  private static final Logger LOGGER = LoggerFactory.getLogger(MiClase.class);
  ```
- Verificar también que el import sea de **SLF4J** y NO de `org.apache.log4j`, `java.util.logging`, ni `ch.qos.logback.classic.Logger` directamente. SLF4J es la facade del proyecto.
- Los mensajes deben usar placeholders `{}`, NO concatenación con `+` (lo dice la wiki: si el nivel está deshabilitado, Logback se ahorra el formateo).

### R4 — Prefijos de log se configuran en el template, no en cada llamada

- Si ves cosas como:
  ```java
  LOGGER.info("[EmailService] mail enviado a {}", to);
  LOGGER.warn("[RentService][TX] failed to expire rent {}", rentId);
  ```
  → violación. El prefijo (clase, módulo, timestamp, thread, nivel) ya viene del **pattern** del appender:
  ```
  %d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n
  ```
- El nombre de la clase ya sale por `%logger{36}`. Repetirlo en el mensaje es ruido.
- Si hace falta más contexto estructurado (request id, user id, rent id), se usa **MDC** (`org.slf4j.MDC`) o se agrega al pattern del appender, NO se mete a mano en cada `LOGGER.info`.
- Reportá toda ocurrencia de `LOGGER.X("[...]...", ...)` o concatenación tipo `"PREFIX " + msg`.

### R5 — RollingFileAppender (no acumular logs infinitos)

- Todos los appenders que escriben a archivo en `logback.xml` deben ser `ch.qos.logback.core.rolling.RollingFileAppender` con un `<rollingPolicy>`.
- La `rollingPolicy` debe tener `<maxHistory>` configurado (cuántos días/archivos conservar) y `<fileNamePattern>` con `%d{yyyy-MM-dd}` (o equivalente) para rotar por tiempo, **o** `SizeAndTimeBasedRollingPolicy` con `<maxFileSize>` y `<totalSizeCap>` para deploys con mucho volumen.
- **Prohibido:** `FileAppender` plano (sin rotación) en prod, o `RollingFileAppender` SIN `<maxHistory>` ni `<totalSizeCap>` (acumula infinito).
- Validá que la ruta `logs/` sea **relativa al cwd del server** y que sea fácilmente accesible en deploy (no rutas absolutas tipo `/var/tmp/random/...` que después nadie encuentra).
- **Estado actual esperado:** los dos appenders del proyecto (`root-appender`, `paw-appender`) usan `RollingFileAppender` + `TimeBasedRollingPolicy` + `<maxHistory>5</maxHistory>`. Si está así, OK. Si encontrás `<maxHistory>` ausente o muy grande sin `totalSizeCap`, marcalo.

---

## Contexto de las clases relevantes (para no buscar a ciegas)

### `webapp/src/main/resources/logback.xml` (config de prod — referencia de "lo correcto")

```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>

    <property name="defaultPattern"
              value="%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n"/>

    <appender name="root-appender" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
            <maxHistory>5</maxHistory>
            <fileNamePattern>logs/warnings.%d{yyyy-MM-dd}.log</fileNamePattern>
        </rollingPolicy>
        <encoder>
            <pattern>${defaultPattern:-}</pattern>
        </encoder>
    </appender>

    <appender name="paw-appender" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
            <maxHistory>5</maxHistory>
            <fileNamePattern>logs/paw.%d{yyyy-MM-dd}.log</fileNamePattern>
        </rollingPolicy>
        <encoder>
            <pattern>${defaultPattern:-}</pattern>
        </encoder>
    </appender>

    <root level="WARN">
        <appender-ref ref="root-appender"/>
    </root>

    <!-- Production level for ar.edu.itba. Override in dev with -Dar.edu.itba.log.level=DEBUG -->
    <logger name="ar.edu.itba" level="${ar.edu.itba.log.level:-WARN}" additivity="false">
        <appender-ref ref="paw-appender"/>
    </logger>

</configuration>
```

Cosas que tienen que cumplirse acá:
- `<root level="WARN">` (R1).
- `fileNamePattern` con prefijo `paw.` y `warnings.` — proyecto identificado (R2).
- Ambos appenders son `RollingFileAppender` con `TimeBasedRollingPolicy` y `<maxHistory>5</maxHistory>` (R5).
- El pattern centraliza `[%thread]`, `%-5level`, `%logger{36}` — **acá es donde se configuran prefijos**, no en cada `LOGGER.info(...)` (R4).
- `${ar.edu.itba.log.level:-WARN}` → DEBUG solo se activa en dev por flag (R1).

### `webapp/src/main/resources/logback-test.xml` (config de tests — `DEBUG` permitido)

```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>

    <property name="defaultPattern"
              value="%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n" />

    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>${defaultPattern:-}</pattern>
        </encoder>
    </appender>

    <root level="DEBUG">
        <appender-ref ref="STDOUT" />
    </root>

</configuration>
```

`ConsoleAppender` y `level="DEBUG"` están OK porque este archivo SOLO se usa en `src/test/`. Si lo ves replicado en `src/main/resources/`, mal.

### Clases que ya usan logger correctamente (ejemplos de "cómo se hace")

- `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java`
  ```java
  private static final Logger LOGGER = LoggerFactory.getLogger(EmailServiceImpl.class);
  // ...
  LOGGER.warn("Failed to build mail message for subject={}", cleanSubject, e);
  ```
- `services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java`
  ```java
  private static final Logger LOGGER = LoggerFactory.getLogger(EmailVerificationServiceImpl.class);
  // ...
  LOGGER.debug("Verification resend cooldown hit for user {}: {}", user.getId(), e.getMessage());
  ```
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`
  ```java
  LOGGER.warn("Failed to auto-expire rent {}", rent.getId(), e);
  LOGGER.warn("Failed to send 24h reminder for rent {}", rent.getId(), e);
  ```
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java`
  ```java
  LOGGER.warn("Forbidden access: {}", ex.getMessage());
  LOGGER.error("Unhandled exception", ex);
  ```

Estos son la baseline. Cualquier clase que loguee y NO siga este patrón es candidata a violación.

---

## Cómo encontrar violaciones — comandos sugeridos

```bash
# R1 — DEBUG hardcodeado en logback.xml (no en logback-test.xml)
grep -n 'level="DEBUG"\|level="TRACE"' webapp/src/main/resources/logback.xml

# R2 — archivos genéricos
grep -rn 'fileNamePattern\|<file>' webapp/src/main/resources/logback*.xml
# luego revisá manualmente que cada nombre lleve "paw" o algún prefijo del proyecto

# R3 — System.out / System.err / printStackTrace en código de producción
grep -rn 'System\.out\|System\.err\|printStackTrace()' \
  services/src/main webapp/src/main persistence/src/main models/src/main 2>/dev/null

# R3 — imports de logger no-SLF4J
grep -rn 'import java\.util\.logging\|import org\.apache\.log4j\|import ch\.qos\.logback\.classic\.Logger' \
  services/src/main webapp/src/main persistence/src/main models/src/main

# R3 — concatenación con + dentro de LOGGER.x("..." + ...)
grep -rnE 'LOGGER\.(trace|debug|info|warn|error)\([^)]*"\s*\+\s*' \
  services/src/main webapp/src/main persistence/src/main models/src/main

# R4 — prefijos hardcodeados en mensajes
grep -rnE 'LOGGER\.(trace|debug|info|warn|error)\("\[' \
  services/src/main webapp/src/main persistence/src/main models/src/main

# R5 — FileAppender plano (sin rolling)
grep -n 'class="ch\.qos\.logback\.core\.FileAppender"' webapp/src/main/resources/logback*.xml

# R5 — RollingFileAppender sin maxHistory
# (revisar manualmente cada <rollingPolicy>)
```

---

## Formato del reporte

Devolvé **una sola tabla** + un resumen final. Nada de prosa larga.

### Tabla

| # | Regla | Severidad | Archivo:línea | Hallazgo (snippet 1 línea) | Fix sugerido |
|---|---|---|---|---|---|
| 1 | R2 | CRÍTICO | logback.xml:14 | `<fileNamePattern>logs/app.log</fileNamePattern>` | Renombrar a `logs/paw.%d{yyyy-MM-dd}.log` |
| 2 | R3 | ALTO | FooService.java:88 | `System.out.println("foo")` | Reemplazar por `LOGGER.debug("foo")` con SLF4J logger |
| ... | ... | ... | ... | ... | ... |

Severidades:
- **CRÍTICO** — toda violación de R2 (archivos genéricos).
- **ALTO** — R1 (DEBUG en prod), R3 (System.out / printStackTrace en código de main), R5 sin `maxHistory`.
- **MEDIO** — R4 (prefijos hardcodeados), concatenación con `+` en mensajes de log.
- **BAJO / NICE-TO-FIX** — `System.out` en tests, mejoras de pattern.

### Resumen final

- Total de hallazgos por severidad.
- Si hay 0 hallazgos en alguna regla, decirlo explícitamente (`R5: 0 violaciones — todos los appenders usan RollingFileAppender con maxHistory configurado`).
- Una recomendación de orden de fix (qué tocar primero).

### Reglas duras del reporte

- NO modifiques código todavía. Solo reportar.
- NO reportes hallazgos en `target/` ni en `node_modules/`.
- Cita siempre `archivo:línea` con paths relativos a la raíz del repo (`paw-2026a-10/...`).
- Si una regla no aplica a algún módulo, decilo.
- Si encontrás algo borderline, marcalo con `[REVISAR]` y explicá la duda en una línea.

---

## Después del reporte

Cuando entregues la tabla, **no avances**: esperá a que el humano te diga "fix X, Y, Z" o "fix all". Recién ahí aplicás cambios, uno por uno, mostrando el diff.
