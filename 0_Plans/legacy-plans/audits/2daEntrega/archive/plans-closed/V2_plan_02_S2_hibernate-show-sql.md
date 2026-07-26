# [S2] `hibernate.show_sql=true` cableado en `WebConfig` (prod) — CRÍTICA

> Auditor: General Audit V2. Severidad: **CRÍTICA**. Tiempo estimado: 15 min.
> Dependencias: ninguna. Repetido de V1 (no se cerró).

---

## 1. ANÁLISIS DE FALLA

`WebConfig.java:196-197` cablea `hibernate.show_sql=true` y `hibernate.format_sql=true` directamente en las properties de Hibernate. Estas se aplican en **producción**, no solo en dev. Esto vuelca todas las queries SQL ejecutadas por Hibernate a stdout (catalina.out / docker logs), con tres problemas:

1. **Performance**: formatear y serializar SQL para cada query es overhead constante en endpoints high-traffic (catalog, dashboard).
2. **Logs fuera del control de Logback**: `show_sql` escribe a stdout, no al `RollingFileAppender` que el equipo configuró en `logback.xml` para `paw-2026a-10.YYYY-MM-DD.log`. Los logs terminan mezclados con los logs del contenedor.
3. **Information disclosure**: queries pueden contener IDs internos, fragmentos de WHERE, parámetros que sirven a un atacante con acceso a `catalina.out`.

V1 ya marcó esto como CRÍTICO. El fix correcto (que NO se aplicó) es: borrar las dos líneas y usar los loggers SLF4J de Hibernate (`org.hibernate.SQL`, `org.hibernate.orm.jdbc.bind`) solo en `logback-test.xml` (dev/test, excluido del WAR).

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:194-198`:

```java
props.setProperty("hibernate.hbm2ddl.auto", "validate");
props.setProperty("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
props.setProperty("hibernate.show_sql", "true");          // ← QUITAR
props.setProperty("hibernate.format_sql", "true");        // ← QUITAR
```

## 3. OBJETIVOS DE INTERVENCIÓN

1. Borrar las dos líneas de `show_sql` y `format_sql` de `WebConfig`.
2. Verificar que `logback-test.xml` ya tiene los loggers DEBUG para `org.hibernate.SQL` y `org.hibernate.orm.jdbc.bind` (si no, agregarlos). Estos son los reemplazos canónicos para debuggear queries en dev.
3. Confirmar que `logback-test.xml` está excluido del WAR (debería estarlo por `<packagingExcludes>` en `maven-war-plugin`).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Borrar las dos líneas en `WebConfig.java`

ANTES (líneas 194-198):
```java
props.setProperty("hibernate.hbm2ddl.auto", "validate");
props.setProperty("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
props.setProperty("hibernate.show_sql", "true");
props.setProperty("hibernate.format_sql", "true");
```

DESPUÉS:
```java
props.setProperty("hibernate.hbm2ddl.auto", "validate");
props.setProperty("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
```

### Paso 4.2 — Confirmar/agregar loggers en `logback-test.xml`

`webapp/src/main/resources/logback-test.xml` (verificar que tiene, sino agregar):
```xml
<logger name="org.hibernate.SQL" level="DEBUG"/>
<logger name="org.hibernate.orm.jdbc.bind" level="TRACE"/>
```

Si el equipo quiere debug en dev por flag, también:
```xml
<logger name="ar.edu.itba" level="${ar.edu.itba.log.level:-DEBUG}"/>
```

### Paso 4.3 — Confirmar exclusion del WAR

`webapp/pom.xml` — verificar que `maven-war-plugin` tiene:
```xml
<packagingExcludes>**/logback-test.xml</packagingExcludes>
```

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# 1. show_sql no aparece en código activo
grep -rn "hibernate.show_sql\|hibernate.format_sql" webapp/src/main/java
# (esperado: 0 matches)

# 2. logback-test.xml tiene loggers de Hibernate
grep -n "org.hibernate.SQL\|org.hibernate.orm.jdbc.bind" webapp/src/main/resources/logback-test.xml
# (esperado: ambos presentes)

# 3. logback-test.xml excluido del WAR
grep -n "logback-test" webapp/pom.xml
# (esperado: <packagingExcludes>**/logback-test.xml</packagingExcludes>)

# 4. Build limpio
mvn clean compile

# 5. Ningún test rompe
mvn test
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | `mvn jetty:run` y ver consola al hacer `GET /catalog` | ✅ queries SQL impresas en stdout | ❌ ninguna query SQL impresa por defecto |
| 2 | Idem con `-Dar.edu.itba.log.level=DEBUG` (o equivalente) | ✅ idem stdout (innecesario) | ✅ queries SQL impresas vía Logback (no stdout) si dev escogió |
| 3 | Empaquetar WAR (`mvn clean package`) y inspeccionar `target/webapp.war` | (no aplica) | ❌ no debe contener `logback-test.xml` |

### 5.3 Tests a agregar

Ninguno requerido. Este fix es de configuración.

## 6. RIESGOS Y EDGE CASES

- **Si alguien en el equipo dependía de las queries en consola**, ahora deben usar `mvn jetty:run` con `logback-test.xml` activo (es lo que pasa por default cuando se corre desde IDE/CLI con `mvn jetty:run`).
- **Si en `application.properties` hay alguna key relacionada** (`spring.jpa.show-sql`, `app.hibernate.show-sql`), también borrarla. NO se inspeccionó el archivo por skill rule §5; el equipo debe revisar.
- **No afecta a tests**: HSQLDB en tests no usa esta config porque `TestConfiguration` declara su propio `EntityManagerFactory`.

## 7. DEFINICIÓN DE HECHO

- [ ] `hibernate.show_sql` y `hibernate.format_sql` borradas de `WebConfig.java`.
- [ ] `logback-test.xml` tiene loggers DEBUG/TRACE para Hibernate.
- [ ] `maven-war-plugin` excluye `logback-test.xml` del WAR.
- [ ] `mvn clean compile` y `mvn test` verde.
- [ ] Verificación manual #1 pasa (consola sin queries en `mvn jetty:run` default).
