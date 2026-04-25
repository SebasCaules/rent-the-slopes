# [M-LOG] `ar.edu.itba` en DEBUG en producción — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 30 min.
> Dependencias: ninguna. Coordina con plan_20_M-PERF (que elimina `LOGGER.debug` con `User` PII).

---

## 1. ANÁLISIS DE FALLA

`logback.xml:31` configura `ar.edu.itba` con `level="DEBUG"`:

```xml
<root level="WARN">
    <appender-ref ref="root-appender"/>
</root>

<logger name="ar.edu.itba" level="DEBUG" additivity="false">
    <appender-ref ref="paw-appender"/>
</logger>
```

El root está en `WARN` (correcto), pero `ar.edu.itba` lo override a `DEBUG`. Significa que **en producción** se logean todos los `LOGGER.debug(...)` de la app — incluyendo:

- `CurrentUserAdvice:32` — `LOGGER.debug("Logged user is {}", user)` que serializa el `User.toString()` completo (email, nombre, address, CBU).
- Otros `LOGGER.debug` posiblemente dispersos.

**Riesgos concretos**:

1. **PII en logs**. `User.toString()` (autogenerado o manual) puede incluir email, nombre, dirección, CBU bancario. Cumplimiento GDPR/LGPD: PII no debe estar en logs persistentes. Si los logs se rotan a un backup centralizado o se mandan a Datadog/Splunk, el dato está expuesto a más equipos de los que deberían verlo.
2. **Log explosion**. `paw.YYYY-MM-DD.log` rota cada día con `maxHistory=5` (líneas 17-19). Una request GET genera ~5 líneas DEBUG (entrada de controller, advice, locale, etc.). Para una app con tráfico real, son 100s de MB/día. El día 6 se pierden los logs históricos sin posibilidad de auditar.
3. **Performance**. SLF4J con DEBUG enabled evalúa los argumentos de `LOGGER.debug("... {} ...", arg)`. Si el `arg` es un `toString()` costoso, se ejecuta en cada request — overhead innecesario en prod.

PAW Wiki (`concepts/Logging.md`):
> *En producción usar WARN o INFO. DEBUG está reservado para desarrollo. Usar perfiles Spring (`<springProfile name="dev">`) o profile-aware logback (`logback-spring.xml`) para diferenciar. Nunca loggear PII (email, nombre, contraseña, token, CBU).*

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/resources/logback.xml` (archivo entero, 35 líneas)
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

    <logger name="ar.edu.itba" level="DEBUG" additivity="false">     <!-- ← OFENSIVO -->
        <appender-ref ref="paw-appender"/>
    </logger>

</configuration>
```

Archivo: `webapp/src/main/resources/logback-test.xml` (referencia — está en INFO/DEBUG OK para tests):
```xml
<!-- ya verificado: STDOUT en DEBUG, OK para tests -->
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/resources/logback.xml` — cambiar `level="DEBUG"` a `INFO` (o `WARN`). Conservar `paw-appender` separado para que los logs de la app no se mezclen con los de Spring/Hibernate.
- (Opcional) Cambiar a `logback-spring.xml` para soporte de perfiles Spring si la cátedra acepta dependencia de spring-boot. Sino, mantener `logback.xml` y documentar en README cómo activar DEBUG en dev (override por env var).
- (Coordinación) Aplicar plan_20_M-PERF para eliminar el `LOGGER.debug("Logged user is {}", user)` que es la principal fuente de PII.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Cambiar nivel a `INFO` en `logback.xml`

Archivo: `webapp/src/main/resources/logback.xml`

ANTES (líneas 31-33):
```xml
<logger name="ar.edu.itba" level="DEBUG" additivity="false">
    <appender-ref ref="paw-appender"/>
</logger>
```

DESPUÉS:
```xml
<!-- Production logging level for ar.edu.itba.
     For local development, override with: -Dar.edu.itba.log.level=DEBUG -->
<logger name="ar.edu.itba" level="${ar.edu.itba.log.level:-INFO}" additivity="false">
    <appender-ref ref="paw-appender"/>
</logger>
```

(Usa property substitution con default `INFO` — en local se puede override sin tocar el archivo.)

### Paso 4.2 — Asegurar `logback-test.xml` mantiene DEBUG

Archivo: `webapp/src/main/resources/logback-test.xml`

Verificar que tenga `ar.edu.itba` en `DEBUG` para que los tests sigan loggeando todo. Si no:
```xml
<logger name="ar.edu.itba" level="DEBUG"/>
```

(Cuando `mvn test` corre, Logback detecta `logback-test.xml` automáticamente y lo prefiere sobre `logback.xml`.)

### Paso 4.3 (recomendado) — Migrar a `logback-spring.xml` con perfiles

Si el proyecto usa Spring Boot (no este caso) o quiere agregar un perfil-switch sin Spring Boot, dejar el archivo como está y usar `-Dar.edu.itba.log.level=DEBUG` para sobrescribir en dev.

Si se quiere algo más sofisticado, crear `webapp/src/main/resources/logback-spring.xml`:
```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <include resource="org/springframework/boot/logging/logback/defaults.xml"/>

    <property name="defaultPattern"
              value="%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n"/>

    <appender name="paw-appender" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
            <maxHistory>5</maxHistory>
            <fileNamePattern>logs/paw.%d{yyyy-MM-dd}.log</fileNamePattern>
        </rollingPolicy>
        <encoder><pattern>${defaultPattern:-}</pattern></encoder>
    </appender>

    <root level="WARN">
        <appender-ref ref="paw-appender"/>
    </root>

    <springProfile name="dev">
        <logger name="ar.edu.itba" level="DEBUG"/>
    </springProfile>
    <springProfile name="!dev">
        <logger name="ar.edu.itba" level="INFO"/>
    </springProfile>
</configuration>
```

Requiere `spring-boot-starter-logging` o equivalente. **Probablemente fuera de scope para este sprint** — usar la opción simple del Paso 4.1.

### Paso 4.4 — Auditar `LOGGER.debug/info` con PII

Buscar todos los lugares donde se loggea data sensible:
```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10
grep -rn "LOGGER\.\(debug\|info\)" webapp/src/main/java/ services/src/main/java/

# Filtrar candidatos a PII
grep -rn "LOGGER\.\(debug\|info\)" webapp/src/main/java/ services/src/main/java/ | grep -iE "user|email|password|token|cbu|address"
```

Para cada hit, decidir:
- **Eliminar** si es claramente PII (e.g., `LOGGER.debug("User {} logged in", user)` con full toString).
- **Reemplazar por id/email** truncado (e.g., `LOGGER.debug("User id={} logged in", user.getId())`).
- **Conservar** si es necesario para auditoría.

Sitios conocidos que necesitan revisión:
- `CurrentUserAdvice:32` — `LOGGER.debug("Logged user is {}", user)`. Eliminar (cubierto por plan_20_M-PERF).
- Cualquier otro `LOGGER.debug` con `user`, `auth.getName()`, `email`, `token`.

### Paso 4.5 — Verificar `User.toString()`

Archivo: `models/src/main/java/ar/edu/itba/paw/models/User.java`

Si `User` tiene un `toString()` que incluye campos sensibles, cambiarlo:
```java
@Override
public String toString() {
    return "User{id=" + id + "}";
}
```

Si no tiene `toString()`, Java usa el default `User@hashCode` — ya es seguro.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. logback.xml en producción no es DEBUG estático
grep -n "level=\"DEBUG\"\|level=DEBUG" webapp/src/main/resources/logback.xml
# Esperado: 0 matches (o solo dentro de comentario)

# B. logback-test.xml mantiene DEBUG (los tests siguen visibles)
grep -n "level=\"DEBUG\"" webapp/src/main/resources/logback-test.xml
# Esperado: match (tests siguen en DEBUG)

# C. Auditoría de LOGGER.debug con PII
grep -rn "LOGGER\.debug.*user\|LOGGER\.debug.*email\|LOGGER\.debug.*token" webapp/src/main/java/ services/src/main/java/
# Esperado: 0 matches con PII (post-fix)

# D. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Login + abrir 5 páginas autenticadas | logs/paw.YYYY-MM-DD.log llena de DEBUG con users | logs solo INFO/WARN, sin PII |
| 2 | Forzar un error (e.g., editar producto ajeno) | log "Forbidden access: ..." sin PII detallada | igual + WARN visible |
| 3 | Reiniciar la app con `-Dar.edu.itba.log.level=DEBUG` | (mismo) | logs en DEBUG (override) |
| 4 | `tail -f logs/paw.YYYY-MM-DD.log` durante uso normal | crecimiento rápido | crecimiento moderado |

### 5.3 Tests a agregar

No aplica directamente — es config. Si se quiere validar en CI que no se loggea con DEBUG, mock un appender de tests y assert.

## 6. RIESGOS Y EDGE CASES

- **`logback-test.xml`**. Logback detecta este archivo automáticamente cuando ejecuta tests. Verificar que esté presente y configurado en DEBUG para que los `LOGGER.debug(...)` que son útiles en tests sigan visibles. Si no existe, los tests pierden info de debug — crear con la config previa.
- **Property substitution `${ar.edu.itba.log.level:-INFO}`**. Si la sintaxis no funciona en la versión de Logback del proyecto (verificar `pom.xml` — Logback 1.2+), usar:
  ```xml
  <if condition='isDefined("ar.edu.itba.log.level")'>
      <then>
          <logger name="ar.edu.itba" level="${ar.edu.itba.log.level}"/>
      </then>
      <else>
          <logger name="ar.edu.itba" level="INFO"/>
      </else>
  </if>
  ```
  (Requiere `janino` en dependencies — más complejo. Mejor la opción simple `${...:-INFO}` si funciona.)
- **`maxHistory=5`** sigue siendo bajo. Para producción real, considerar `30` días. Sprint actual: aceptable.
- **WARN nunca se pierde**. Cualquier `LOGGER.warn(...)` o `LOGGER.error(...)` sigue funcionando — son nivel superior a INFO.
- **Coordinación con plan_20_M-PERF**. M-PERF elimina el `LOGGER.debug("Logged user is {}", user)`. Si M-PERF se aplica primero, el riesgo principal de PII desaparece independiente de M-LOG.
- **Coordinación con plan_5_C2**. Tests de service no requieren cambio.

## 7. DEFINICIÓN DE HECHO

- [ ] `logback.xml` no tiene `level="DEBUG"` literal en `ar.edu.itba` (usa property substitution o INFO).
- [ ] `logback-test.xml` mantiene DEBUG para tests.
- [ ] `User.toString()` no expone PII (id solo, o default Java).
- [ ] `LOGGER.debug("Logged user is {}", user)` eliminado o sanitizado.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: tras 5 minutos de uso, `paw.log` está mucho más liviano que pre-fix.
- [ ] Manual: con `-Dar.edu.itba.log.level=DEBUG` se vuelve a tener verbose en local.
