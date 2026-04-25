# [M7] `WebConfig.java` con `DataSourceInitializer` comentado (código zombi) — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 5 min.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

`WebConfig.java` tiene **dos bloques de código comentado** (líneas 126-132 y 142-146) que pertenecen al patrón antiguo de inicialización de schema (`DataSourceInitializer` + `DatabasePopulator` que ejecuta `schema.sql`). Sprint 1 migró a Flyway (`@Bean(initMethod = "migrate")` en líneas 100-108). Los bloques comentados quedaron como código zombi.

```java
//    @Bean
//    public DataSourceInitializer dataSourceInitializer(final DataSource dataSource) { // DataSourceInitializer: inicializa la base de datos con el script de schema.sql.
//        final DataSourceInitializer initializer = new DataSourceInitializer();
//        initializer.setDataSource(dataSource);
//        initializer.setDatabasePopulator(databasePopulator());
//        return initializer;
//    }
...
//    private DatabasePopulator databasePopulator() {
//        final ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
//        populator.addScript(new ClassPathResource("/schema.sql")); // Le digo que ejecute el script de schema.sql para crear la tabla users
//        return populator;
//    }
```

PAW_Directives:
> *Eliminar código zombi. Si la decisión de arquitectura ya se tomó (Flyway en este caso), borrar definitivamente. Comentado no es backup — git history es el backup.*

Riesgo concreto: alguien del equipo puede descomentar accidentalmente y agregar un segundo mecanismo de schema init que conflicte con Flyway, o creer que es código activo y depender de él. Mejor borrarlo limpio.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java` (líneas 126-146)
```java
//    @Bean
//    public DataSourceInitializer dataSourceInitializer(final DataSource dataSource) { // DataSourceInitializer: inicializa la base de datos con el script de schema.sql.
//        final DataSourceInitializer initializer = new DataSourceInitializer();
//        initializer.setDataSource(dataSource);
//        initializer.setDatabasePopulator(databasePopulator());
//        return initializer;
//    }

    //Sin este bean, cuando Spring ve @Value("${db.url}") no sabe que tiene que ir a buscar ese valor en el application.properties. Con este bean, Spring sabe que tiene que reemplazar ${db.url} con el valor real del archivo de propiedades.
    //Es static porque Spring necesita que esté disponible muy temprano en el proceso de inicialización, antes de crear los otros beans — si no fuera estático, podría no estar listo a tiempo cuando intenta inyectar los @Value.
    @Bean
    public static PropertySourcesPlaceholderConfigurer propertySourcesPlaceholderConfigurer() {
        return new PropertySourcesPlaceholderConfigurer();
    }


//    private DatabasePopulator databasePopulator() {
//        final ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
//        populator.addScript(new ClassPathResource("/schema.sql")); // Le digo que ejecute el script de schema.sql para crear la tabla users
//        return populator;
//    }
```

Y líneas 100-108 (Flyway activo, NO tocar):
```java
@Bean(initMethod = "migrate")
public Flyway flyway(final DataSource ds) {
    return Flyway.configure()
            .dataSource(ds)
            .locations("classpath:db/migration")
            .baselineOnMigrate(true)
            .baselineVersion("0")
            .load();
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java` — eliminar los 2 bloques comentados (líneas 126-132 y 142-146).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Borrar el bloque `dataSourceInitializer` (líneas 126-132)

ANTES:
```java
    @Bean
    public PlatformTransactionManager transactionManager(final DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

//    @Bean
//    public DataSourceInitializer dataSourceInitializer(final DataSource dataSource) { // DataSourceInitializer: inicializa la base de datos con el script de schema.sql.
//        final DataSourceInitializer initializer = new DataSourceInitializer();
//        initializer.setDataSource(dataSource);
//        initializer.setDatabasePopulator(databasePopulator());
//        return initializer;
//    }

    //Sin este bean, cuando Spring ve @Value("${db.url}") no sabe que tiene que ir a buscar ese valor en el application.properties. Con este bean, Spring sabe que tiene que reemplazar ${db.url} con el valor real del archivo de propiedades.
```

DESPUÉS:
```java
    @Bean
    public PlatformTransactionManager transactionManager(final DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    //Sin este bean, cuando Spring ve @Value("${db.url}") no sabe que tiene que ir a buscar ese valor en el application.properties. Con este bean, Spring sabe que tiene que reemplazar ${db.url} con el valor real del archivo de propiedades.
```

### Paso 4.2 — Borrar el bloque `databasePopulator` (líneas 142-146)

ANTES:
```java
    @Bean
    public static PropertySourcesPlaceholderConfigurer propertySourcesPlaceholderConfigurer() {
        return new PropertySourcesPlaceholderConfigurer();
    }


//    private DatabasePopulator databasePopulator() {
//        final ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
//        populator.addScript(new ClassPathResource("/schema.sql")); // Le digo que ejecute el script de schema.sql para crear la tabla users
//        return populator;
//    }

    @Bean
    public JavaMailSender mailSender() {
```

DESPUÉS:
```java
    @Bean
    public static PropertySourcesPlaceholderConfigurer propertySourcesPlaceholderConfigurer() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    @Bean
    public JavaMailSender mailSender() {
```

### Paso 4.3 — Verificar imports

Después del borrado, los imports que solo servían para esos métodos quedan unused. Verificar:
```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10
grep -n "DataSourceInitializer\|DatabasePopulator\|ResourceDatabasePopulator\|ClassPathResource" webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java
# Esperado: 0 matches
```

(Los imports respectivos NO existen en el archivo actual — fueron limpiados antes. Verificar que sigan ausentes.)

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero líneas con `//    @Bean` o `//    public DataSource` en WebConfig
grep -n "^//    @Bean\|^//    public.*DataSource\|^//    private DatabasePopulator" webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java
# Esperado: 0 matches

# B. Flyway sigue activo
grep -n "Flyway\|@Bean.*flyway" webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java
# Esperado: 1+ matches

# C. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Arrancar la app por primera vez (DB vacía) | Flyway corre V1..V5 | igual |
| 2 | Reiniciar (DB ya migrada) | Flyway no hace nada | igual |
| 3 | View source de `WebConfig.java` | bloques comentados visibles | bloques eliminados |

### 5.3 Tests a agregar

No aplica.

## 6. RIESGOS Y EDGE CASES

- **El "backup" estaba en git history desde el commit que migró a Flyway**. Si en el futuro se quiere recuperar, `git log -- webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java` lo encuentra.
- **Comentarios pedagógicos**. La línea 134-135 (`//Sin este bean, cuando Spring ve @Value...`) NO se borra — son comentarios sobre código activo. Solo se borran los bloques de código comentado.
- **Coordinación**: ningún plan depende de éste; es atómico y trivial.

## 7. DEFINICIÓN DE HECHO

- [ ] Líneas 126-132 (`dataSourceInitializer` comentado) eliminadas de `WebConfig.java`.
- [ ] Líneas 142-146 (`databasePopulator` comentado) eliminadas.
- [ ] Comentarios pedagógicos sobre `PropertySourcesPlaceholderConfigurer` se mantienen.
- [ ] Imports unused (si los hubiera) eliminados.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] La app arranca normal (Flyway sigue inicializando schema).
