# [B1+B2+B3] Reparar build: Flyway duplicados, schema duplicado, hibernate.show_sql en prod — CRÍTICAS

> Auditor: General Audit V1. Severidad: **CRÍTICA** (3 hallazgos consolidados).
> Tiempo estimado: 1.5 h.
> Bloquea: `mvn jetty:run` contra Postgres limpio (Flyway aborta).

Este plan consolida tres CRÍTICOS de build/config porque son interdependientes:
- **B1** — Flyway V24×2 y V25×2
- **B2** — `CREATE TABLE reports` duplicado en HSQLDB schema
- **B3** — `hibernate.show_sql=true` en config de producción

Conviene resolverlos juntos en una sola PR de "fix-build".

---

## 1. ANÁLISIS DE FALLA

### B1 — Flyway V24/V25 duplicados (BUILD-BREAKER)

```
V24__add_product_views.sql                  (feature: product-views,  2026-05-19 12:34)
V24__add_user_deactivation_columns.sql      (feature: moderation,     2026-05-19 19:02)
V25__add_return_statuses.sql                (feature: rents/return,   2026-05-19 12:34)
V25__create_admin_actions_table.sql         (feature: moderation,     2026-05-19 19:02)
```

Flyway tira `FlywayException: Found more than one migration with version 24` al primer `mvn jetty:run` contra una base PostgreSQL limpia. Es un merge sin resolver: la rama `moderation` y la rama `product-views`/`return-statuses` agregaron migraciones en paralelo y nadie renumera.

### B2 — `reports` table duplicado en HSQLDB test schema

`persistence/src/test/resources/schema.sql:188` y `:227` declaran ambos `CREATE TABLE IF NOT EXISTS reports`. La segunda se ignora silenciosamente; si las columnas divergen, HSQLDB usa la primera y los tests pasan/fallan sin razón aparente. Síntoma de merge mal resuelto similar a B1.

### B3 — `hibernate.show_sql=true` + `format_sql=true` en `WebConfig` (PROD)

```java
// WebConfig.java:196-197
props.setProperty("hibernate.show_sql", "true");
props.setProperty("format_sql", "true");
```

`hibernate.show_sql=true` hace que cada query SQL salga por `System.out`. Implicaciones:
- Bypass total de Logback → los logs no salen donde se espera.
- Termina en `catalina.out` (archivo genérico del contenedor) — `docs/anti-patterns.md` lo marca como **error conceptual grave**.
- Bajo carga, serializar cada query a string + flush es caro.
- Parámetros (PII potencial) se loguean a stdout sin filtros.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

### B1
```
$ ls persistence/src/main/resources/db/migration/V24* V25*
V24__add_product_views.sql           529 bytes
V24__add_user_deactivation_columns.sql  244 bytes
V25__add_return_statuses.sql         352 bytes
V25__create_admin_actions_table.sql  886 bytes
```

### B2
```
$ grep -n "CREATE TABLE.*reports\b" persistence/src/test/resources/schema.sql
188:CREATE TABLE IF NOT EXISTS reports (
227:CREATE TABLE IF NOT EXISTS reports (
```

### B3
```java
// webapp/.../config/WebConfig.java:194-198
final Properties props = new Properties();
// ...
props.setProperty("hibernate.show_sql", "true");
props.setProperty("format_sql", "true");
```

## 3. OBJETIVOS

1. Renumerar las migraciones de `moderation` para que la secuencia Flyway sea V24, V25, V26, V27, V28 sin conflictos.
2. Eliminar el segundo `CREATE TABLE reports` del HSQLDB schema.
3. Quitar las dos líneas de `hibernate.show_sql` / `format_sql` del `WebConfig`. Loggers Hibernate van a `logback-test.xml` (dev) si se necesita.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Renumerar migraciones de `moderation`

Orden cronológico real:
- `V24__add_product_views.sql` ← se queda (commit más viejo: 12:34)
- `V25__add_return_statuses.sql` ← se queda (12:34)

Renombrar:
```bash
cd persistence/src/main/resources/db/migration/
git mv V24__add_user_deactivation_columns.sql V26__add_user_deactivation_columns.sql
git mv V25__create_admin_actions_table.sql V27__create_admin_actions_table.sql
git mv V26__create_reports_table.sql V28__create_reports_table.sql
```

Verificar que el orden semántico tiene sentido:
- V24: product_views (necesita `products` y `users`)
- V25: return_statuses (extiende RentStatus enum)
- V26: user_deactivation_columns (extiende `users` con `is_enabled`, `deactivated_at`, etc.)
- V27: admin_actions (referencia `users.id`)
- V28: reports (referencia `users.id` + `products.id`)

OK orden semántico válido.

### Paso 4.2 — Eliminar `CREATE TABLE reports` duplicado en HSQLDB schema

Archivo: `persistence/src/test/resources/schema.sql`

Identificar el rango del segundo bloque (líneas 227-249 aprox.). Eliminar todo el bloque.

Verificar que el primer bloque (línea 188) refleja exactamente la migración `V28__create_reports_table.sql` (después del rename de B1):
```bash
diff <(sed -n '188,210p' persistence/src/test/resources/schema.sql) persistence/src/main/resources/db/migration/V28__create_reports_table.sql
```

Si difieren, ajustar el de schema.sql al canónico de Flyway.

### Paso 4.3 — Quitar `hibernate.show_sql` y `format_sql` de WebConfig

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java`

ANTES (líneas 196-197):
```java
props.setProperty("hibernate.show_sql", "true");
props.setProperty("format_sql", "true");
```

DESPUÉS:
```java
// (líneas eliminadas — Hibernate SQL logging se configura en logback*.xml si se necesita)
```

### Paso 4.4 — (Opcional) Agregar loggers Hibernate en `logback-test.xml`

Si el equipo quiere ver SQL en dev:

```xml
<!-- webapp/src/main/resources/logback-test.xml -->
<logger name="org.hibernate.SQL" level="DEBUG"/>
<logger name="org.hibernate.orm.jdbc.bind" level="TRACE"/>
```

`logback-test.xml` ya está excluido del WAR de prod por `maven-war-plugin <packagingExcludes>` (verificar en `webapp/pom.xml`), así que esto NO se filtra a producción.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos
```bash
# 1. Confirmar nombres únicos en Flyway
ls persistence/src/main/resources/db/migration/V*.sql | awk -F'V|__' '{print $2}' | sort | uniq -d
# Debería estar vacío (sin duplicados).

# 2. Confirmar single CREATE TABLE reports
grep -c "CREATE TABLE IF NOT EXISTS reports\b" persistence/src/test/resources/schema.sql
# Debería ser 1.

# 3. Confirmar no hay show_sql en prod config
grep -n "show_sql\|format_sql" webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java
# Debería estar vacío.

# 4. Build limpio
mvn clean compile

# 5. Tests
mvn test
```

### 5.2 Pruebas manuales
| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | `mvn jetty:run` contra postgres BD vacía | FAIL (FlywayException) | OK (todas las migraciones corren V1→V28) |
| 2 | Logs en `webapp/logs/` muestran sentencias SQL en INFO? | sí (vía stdout, también) | no (solo eventos de app en INFO) |
| 3 | `stdout` de jetty:run muestra SQL? | sí | no |
| 4 | Tests `*JpaDaoTest` corren | OK | OK |

### 5.3 Tests a agregar
No aplica para B1/B2/B3 — son fixes de config/file rename. Los tests existentes deben seguir pasando.

## 6. RIESGOS

- **B1**: si alguien YA corrió `V24__add_user_deactivation_columns.sql` o `V25__create_admin_actions_table.sql` en una BD postgres local (con `mvn flyway:repair` o ignorando el error), la `flyway_schema_history` table tiene esas versiones con sus checksums. El rename romperá Flyway: `Validate failed: Migration checksum mismatch for migration V24__add_user_deactivation_columns.sql`. Solución: para devs que ya corrieron las migraciones, ejecutar `mvn flyway:repair` (o drop la BD local y re-correr todo).
- **B2**: si el bloque duplicado y el original divergen en columnas, el rename de B1 (paso 4.2) puede dejar el HSQLDB schema desincronizado de Postgres. **Verificar diff antes de borrar.**
- **B3**: si algún test depende de ver SQL para debugging puntual, ajustar `logback-test.xml` en lugar de re-habilitar `show_sql`. NUNCA volver a `WebConfig`.

## 7. DEFINICIÓN DE HECHO

- [ ] `ls persistence/src/main/resources/db/migration/` tiene 28 archivos con prefijos V1..V28 **únicos**
- [ ] `grep -c "CREATE TABLE IF NOT EXISTS reports" persistence/src/test/resources/schema.sql` → 1
- [ ] `grep "show_sql\|format_sql" WebConfig.java` → vacío
- [ ] `mvn clean compile` pasa
- [ ] `mvn test` pasa
- [ ] `mvn jetty:run` arranca contra postgres limpio sin FlywayException
- [ ] Logs en producción (simulado con war) NO contienen SQL crudo
