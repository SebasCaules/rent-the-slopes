# Análisis de Warnings — Build `deploy.sh`

Hay **3 tipos distintos** de warnings en el build. A continuación se aíslan, explican y proponen fixes.

---

## 🟡 Warning 1: `-source 21 -target 21` en lugar de `--release 21` (6 ocurrencias, una por módulo)

```
[WARNING] location of system modules is not set in conjunction with -source 21
  not setting the location of system modules may lead to class files that cannot run on JDK 21
    --release 21 is recommended instead of -source 21 -target 21 because it sets the location of system modules automatically
```

### Qué significa
En el `pom.xml` raíz (`pom.xml:20-21`) está configurado:

```xml
<maven.compiler.source>21</maven.compiler.source>
<maven.compiler.target>21</maven.compiler.target>
```

Esto le dice al compilador qué nivel de sintaxis aceptar y qué bytecode generar, **pero no fija contra qué JDK linkear las APIs del sistema** (`java.lang`, `java.util`, etc.). Si compilás con un JDK 23 instalado, podrías estar usando APIs que existen en 23 pero no en 21, y el warning te avisa que el `.class` resultante puede no correr en un JRE 21 puro.

### Cómo solucionarlo
Reemplazar `source`/`target` por `release` en `pom.xml:18-21`:

```xml
<properties>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    <maven.compiler.release>21</maven.compiler.release>
    <!-- ... resto igual ... -->
</properties>
```

Eliminar las dos líneas viejas. `--release 21` es la forma moderna (Java 9+) y garantiza que solo se usen APIs disponibles en JDK 21.

> ⚠️ **Caveat para Pampero**: si el servidor de la cátedra corre con un JDK más viejo que 21, esto rompería el deploy. Verificar la versión en el server antes de cambiarlo (si Pampero ya corre el WAR sin problemas, está en 21+ y el cambio es seguro).

---

## 🟡 Warning 2: `JdbcTemplate.query(String, Object[], RowMapper)` deprecated

```
RentJdbcDao.java:[302,21] <T>query(java.lang.String,java.lang.Object[],org.springframework.jdbc.core.RowMapper<T>)
in org.springframework.jdbc.core.JdbcTemplate has been deprecated
```

### Qué significa
En `RentJdbcDao.java:302` se usa la sobrecarga `query(sql, Object[] args, RowMapper)`. Spring la deprecó en 5.3 porque su firma colisiona con `query(sql, RowMapper, Object... args)` cuando el `Object[]` se pasa como vararg, lo que generaba bugs sutiles. La reemplazaron por dos firmas más explícitas.

### Cómo solucionarlo
Cambiar `RentJdbcDao.java:302` de:

```java
jdbcTemplate.query(sql, args, (rs, rowNum) -> { ... });
```

a la firma nueva (RowMapper antes, args como vararg al final):

```java
jdbcTemplate.query(sql, (rs, rowNum) -> { ... }, args);
```

Equivalente funcional, sin deprecation. (La otra alternativa es `NamedParameterJdbcTemplate`, pero acá no aplica porque no es una query con `IN (...)` con tantos params como para justificar el refactor.)

---

## 🟡 Warning 3: `new Locale("es")` deprecated

```
WebConfig.java:[176,35] Locale(java.lang.String) in java.util.Locale has been deprecated
```

### Qué significa
En `WebConfig.java:176` se hace `new Locale("es")`. El constructor público de `Locale` está deprecated desde Java 19 — la JDK ahora prefiere los factory methods, que devuelven instancias cacheadas y manejan correctamente las normalizaciones BCP 47.

### Cómo solucionarlo
Cambiar `WebConfig.java:176` de:

```java
resolver.setDefaultLocale(new Locale("es"));
```

a:

```java
resolver.setDefaultLocale(Locale.forLanguageTag("es"));
```

> Alternativamente, `Locale.of("es")` funciona y es más corto, pero solo está disponible desde Java 19+ — como el proyecto está fijado a 21, ambas son válidas.

---

## Resumen

| # | Severidad | Archivo | Fix |
|---|-----------|---------|-----|
| 1 | Cosmético / portabilidad | `pom.xml:20-21` | Reemplazar `source`+`target` por `<maven.compiler.release>21</maven.compiler.release>` |
| 2 | Deprecation Spring | `RentJdbcDao.java:302` | Reordenar args: `query(sql, mapper, args)` |
| 3 | Deprecation JDK | `WebConfig.java:176` | `Locale.forLanguageTag("es")` |

Ninguno bloquea el deploy ni rompe nada en runtime — son todos avisos de "esto va a dejar de funcionar en una versión futura". Los tres fixes son cambios chicos y aislados.