---
title: Migración BlockJdbcDao → BlockJpaDao (Hibernate)
created: 2026-05-09
updated: 2026-05-12
status: APPLIED — primer DAO migrado a JPA, app arranca limpia, 467 tests verdes
scope: dependencias + config + entidad Block + DAO JPA + tests + hbm2ddl=validate
---

# Migración Block → JPA / Hibernate

Migración del primer DAO del proyecto desde JDBC plano (`BlockJdbcDao`) a JPA con Hibernate como proveedor (`BlockJpaDao`). Sirve como **caso piloto** para los próximos DAOs.

Este documento consolida:

- El plan original (preflight, decisiones de diseño).
- El changelog aplicado (qué cambió y por qué cada cambio).
- Las desviaciones de la Clase 7 de la cátedra y las respuestas que dieron.
- El fix posterior `hbm2ddl.auto: update → validate` con todo su detalle técnico (mismatch INTEGER↔BIGINT, lección sobre `columnDefinition`, ordering de Flyway vs EMF).
- El patrón a seguir cuando se migre el próximo DAO.

---

## 1. Estado final

| Capa | Estado |
|---|---|
| Dependencias (`pom.xml` raíz, `models`, `persistence`, `webapp`) | ✅ Hibernate 5.6.15.Final + `javax.persistence-api:2.2` + `jaxb-api 2.3.1` + `--add-opens java.base/java.lang=ALL-UNNAMED` |
| Config webapp (`WebConfig.java`) | ✅ `entityManagerFactory()` con `hbm2ddl.auto=validate` + `@DependsOn("flyway")`; `transactionManager(EntityManagerFactory)` JPA |
| Config tests (`TestConfiguration.java`) | ✅ `LocalContainerEntityManagerFactoryBean` con `hbm2ddl.auto=validate` + `@DependsOn("dataSourceInitializer")`; `JpaTransactionManager` |
| Entidad `Block.java` | ✅ `@Entity`, `@Table("blocks")`, `@Id` con `GenerationType.IDENTITY`, `@Column`; campo `productId` como `Integer` (la columna SQL sigue INTEGER) pero API pública en `Long` |
| DAO (`BlockJpaDao`) | ✅ `@PersistenceContext EntityManager`; `em.persist`, `em.find`, `createNativeQuery` para el JOIN a `rents` (Rent aún no JPA) |
| `BlockJdbcDao` | ✅ Borrado |
| Tests (`BlockJpaDaoTest`) | ✅ 14 tests verdes con HSQLDB |
| Schema test (`schema.sql`) | ✅ `blocks.id` y `rents.block_id` ampliados a `BIGINT` |
| Schema prod (Flyway) | ✅ Migración `V20__widen_block_ids_to_bigint.sql` con `ALTER TABLE` equivalente |

**Verificación:**

```bash
mvn clean test                # 467 tests verdes
cd webapp && mvn jetty:run    # MavenWebAppContext ... AVAILABLE
                              # Flyway corre V1..V20 antes de que Hibernate valide
                              # Hibernate "Using dialect: PostgreSQL92Dialect"
                              # Schema-validation pasa
curl http://localhost:8080/   # HTTP 200
```

---

## 2. Cambios aplicados

### 2.1 Dependencias

**`pom.xml` raíz** — properties + `dependencyManagement`:

```xml
<org.hibernate.version>5.6.15.Final</org.hibernate.version>
<javax.persistence-api.version>2.2</javax.persistence-api.version>
<javax.xml.version>2.3.1</javax.xml.version>
```

`dependencyManagement` agrega:
- `org.hibernate:hibernate-core` + `org.hibernate:hibernate-entitymanager` (ambos en `5.6.15.Final`).
- `javax.persistence:javax.persistence-api:2.2`.
- `javax.xml.bind:jaxb-api:2.3.1` (JAXB fue removido del JDK en Java 11).

`build/pluginManagement` del `maven-surefire-plugin`:

```xml
<argLine>--add-opens java.base/java.lang=ALL-UNNAMED</argLine>
```

Análogo en el `jetty-maven-plugin` (`webapp/pom.xml`) como `<jvmArgs>`.

**Módulos hijos:**
- `models/pom.xml` declara `javax.persistence:javax.persistence-api` (sin versión).
- `persistence/pom.xml` declara `org.hibernate:hibernate-core`, `org.hibernate:hibernate-entitymanager`, `javax.xml.bind:jaxb-api`.
- `webapp/pom.xml` declara `org.hibernate:hibernate-core` (para que la app encuentre las clases de Hibernate en runtime) + `javax.persistence:javax.persistence-api`.

### 2.2 Modelo `models/Block.java`

```java
@Entity
@Table(name = "blocks")
public class Block {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "block_from", nullable = false)
    private LocalDate blockFrom;

    @Column(name = "block_to", nullable = false)
    private LocalDate blockTo;

    @Column(name = "product_id", nullable = false)
    private Integer productId;             // ← internal; columna SQL es INTEGER

    /* package */ Block() { /* Hibernate */ }

    public Block(Long id, LocalDate blockFrom, LocalDate blockTo, Long productId) {
        this.id = id;
        this.blockFrom = blockFrom;
        this.blockTo = blockTo;
        this.productId = productId == null ? null : Math.toIntExact(productId);
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId == null ? null : productId.longValue(); }
    /* … */
}
```

Notas:
- `final` removido de los campos: Hibernate los setea por reflection después de instanciar (el constructor sin args es el que llama).
- Constructor default `/* package */` para que solo Hibernate lo use; el código de aplicación pasa por el constructor con args.
- `productId` interno como `Integer`: matchea la columna `product_id INTEGER` que apunta a `products.id INTEGER` (la API pública sigue `Long` para no romper el resto del proyecto). Ver §5.2 para el porqué.

### 2.3 DAO `persistence/.../BlockJpaDao.java`

```java
@Repository
public class BlockJpaDao implements BlockDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Block createBlock(LocalDate blockFrom, LocalDate blockTo, Long productId) {
        final Block block = new Block(null, blockFrom, blockTo, productId);
        em.persist(block);   // tras persist(), block.id queda populado con IDENTITY
        return block;
    }

    @Override
    public Optional<Block> findById(Long id) {
        return Optional.ofNullable(em.find(Block.class, id));
    }

    @Override
    public List<Block> getBlocksByProductId(Long productId) {
        // Native query porque Rent todavía no es entidad JPA.
        // Cuando se migre Rent, esto se reescribe como JPQL contra Block.rents.
        final TypedQuery<Block> q = em.createNativeQuery(
            "SELECT b.* FROM blocks b " +
            "JOIN rents r ON r.block_id = b.id " +
            "WHERE b.product_id = :productId " +
            "AND r.status IN (:statuses)", Block.class);
        q.setParameter("productId", productId);
        q.setParameter("statuses", List.of(
            RentStatus.PENDING.name(), RentStatus.APPROVED.name(),
            RentStatus.PAYMENT_PENDING.name(), RentStatus.PAYMENT_ACCEPTED.name()));
        return q.getResultList();
    }
}
```

Reglas:
- Sin `@Transactional` en el DAO (vive en el service, regla del proyecto).
- `em.find` envuelto en `Optional.ofNullable` para mantener el contrato del `BlockDao`.

### 2.4 Config webapp (`WebConfig.java`)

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

@Bean
@DependsOn("flyway")                     // ← ver §5.3
public LocalContainerEntityManagerFactoryBean entityManagerFactory() {
    final LocalContainerEntityManagerFactoryBean fb = new LocalContainerEntityManagerFactoryBean();
    fb.setPackagesToScan("ar.edu.itba.paw.models");
    fb.setDataSource(dataSource());
    fb.setJpaVendorAdapter(new HibernateJpaVendorAdapter());

    final Properties props = new Properties();
    props.setProperty("hibernate.hbm2ddl.auto", "validate");
    props.setProperty("hibernate.dialect", "org.hibernate.dialect.PostgreSQL92Dialect");
    props.setProperty("hibernate.show_sql", "true");
    props.setProperty("format_sql", "true");
    fb.setJpaProperties(props);
    return fb;
}

@Bean
public PlatformTransactionManager transactionManager(EntityManagerFactory emf) {
    return new JpaTransactionManager(emf);
}
```

El bean viejo `transactionManager(DataSource)` (que devolvía `DataSourceTransactionManager`) fue borrado: `JpaTransactionManager` ya cubre las conexiones JDBC subyacentes vía transaction synchronization, así que los DAOs JDBC restantes siguen funcionando.

### 2.5 Config tests (`persistence/.../TestConfiguration.java`)

Análogo a `WebConfig` pero apuntando a HSQLDB:

```java
@Bean
@DependsOn("dataSourceInitializer")
public LocalContainerEntityManagerFactoryBean entityManagerFactory() {
    final LocalContainerEntityManagerFactoryBean fb = new LocalContainerEntityManagerFactoryBean();
    fb.setPackagesToScan("ar.edu.itba.paw.models");
    fb.setDataSource(dataSource());
    fb.setJpaVendorAdapter(new HibernateJpaVendorAdapter());

    final Properties props = new Properties();
    props.setProperty("hibernate.hbm2ddl.auto", "validate");
    props.setProperty("hibernate.dialect", "org.hibernate.dialect.HSQLDialect");
    fb.setJpaProperties(props);
    return fb;
}

@Bean
public PlatformTransactionManager transactionManager(EntityManagerFactory emf) {
    return new JpaTransactionManager(emf);
}

@Bean
public DataSourceInitializer dataSourceInitializer(final DataSource dataSource) {
    final DataSourceInitializer initializer = new DataSourceInitializer();
    initializer.setDataSource(dataSource);
    initializer.setDatabasePopulator(new ResourceDatabasePopulator(
        new ClassPathResource("/schema.sql"),
        new ClassPathResource("/populator.sql")));
    return initializer;
}
```

`@EnableTransactionManagement` activado para que `@Transactional` funcione en los tests con el nuevo tx manager.

### 2.6 Schema (test + prod) — ampliar `blocks.id` a BIGINT

**`persistence/src/test/resources/schema.sql`:**

```sql
CREATE TABLE IF NOT EXISTS blocks (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,   -- ← era INTEGER
    block_from DATE NOT NULL,
    block_to DATE NOT NULL,
    product_id INTEGER NOT NULL,                              -- ← se queda INTEGER
    FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
    CONSTRAINT chk_blocks_dates CHECK (block_from <= block_to)
);

CREATE TABLE IF NOT EXISTS rents (
    ...
    block_id BIGINT NOT NULL,                                 -- ← era INTEGER
    ...
);
```

**`persistence/src/main/resources/db/migration/V20__widen_block_ids_to_bigint.sql`:**

```sql
ALTER TABLE rents ALTER COLUMN block_id TYPE BIGINT;
ALTER TABLE blocks ALTER COLUMN id TYPE BIGINT;
```

Ver §5.2 para la justificación completa (mismatch INTEGER↔BIGINT y por qué `blocks.product_id` no se amplía).

### 2.7 Logging de tests (`persistence/src/test/resources/logback-test.xml`)

Loggers para ver lo que hace Hibernate durante los tests:

```xml
<logger name="org.hibernate.SQL" level="DEBUG" additivity="false">
    <appender-ref ref="STDOUT"/>
</logger>
<logger name="org.hibernate.orm.jdbc.bind" level="DEBUG" additivity="false">
    <appender-ref ref="STDOUT"/>
</logger>
```

El `maven-war-plugin` excluye `logback-test.xml` del WAR para que no se filtre a producción.

---

## 3. Desviaciones de la wiki / Clase 7

| # | Desviación | Justificación |
|---|---|---|
| 1 | **Hibernate `5.6.15.Final`** en vez de `5.1.0.Final` (más `javax.persistence-api:2.2` + `jaxb-api`) | Hibernate 5.1 (2016) sobre Java 21 tira `ClassCastException` al instanciar el `EntityManagerFactory` por un bug JPMS del JAR viejo `hibernate-jpa-2.1-api:1.0.0.Final` que no tiene `Automatic-Module-Name`. Workarounds intentados sin éxito: varios `--add-opens`, `useModulePath=false`, `useSystemClassLoader=false`, `@Lazy` en el EMF, bajar a JDK 21. La propia Clase 7 menciona Hibernate 5.6 como alternativa válida (sigue en `javax.persistence`, no migra a `jakarta`). |
| 2 | **Un solo `--add-opens java.base/java.lang=ALL-UNNAMED`** en vez de los dos de la wiki | El segundo flag de la wiki (`--add-opens java.persistence/javax.persistence=ALL-UNNAMED`) apunta al módulo `java.persistence` que **no existe en JDK 21+** (era de Java EE). La JVM lo ignora. Con Hibernate 5.6, alcanza con el de `java.base/java.lang`. |
| 3 | **`@GeneratedValue(IDENTITY)`** en vez de `SEQUENCE` + `@SequenceGenerator` | El schema usa `id SERIAL PRIMARY KEY`. `IDENTITY` mapea uno-a-uno con SERIAL (PostgreSQL crea la sequence implícita y la maneja internamente). `SEQUENCE` + `@SequenceGenerator("blocks_id_seq", allocationSize=1)` también funcionaría, pero `IDENTITY` evita declarar la sequence y coordinar el contador con los IDs explícitos del populator. |
| 4 | **`createNativeQuery` en `getBlocksByProductId`** en vez de JPQL | El método hace `JOIN rents r ON r.block_id = b.id`. JPQL idiomático sería `from Block b join b.rents r`, pero `Rent` todavía no es entidad JPA — sigue siendo POJO con `RentJdbcDao`. Hibernate no la reconoce como entidad y la query no compila. La native query es la solución intermedia mientras conviven los dos drivers; cuando se migre `Rent`, esa query se reescribe a JPQL puro. |

### Respuestas de la cátedra (2026-05-12)

| # | Veredicto | Acción |
|---|---|---|
| 1 (Hibernate 5.6) | **OK por ahora.** Posiblemente la guía tenga la versión incorrecta. Se discute en clase del miércoles. | Dejar como está; revisar tras la clase. |
| 2 (`--add-opens`) | **OK por ahora.** Debería resolverse cuando se acomoden las versiones de Hibernate. | Dejar como está. |
| (`JpaTransactionManager` en vez de `DataSourceTransactionManager`) | **OK.** Es la opción correcta cuando se usa JPA. | Sin cambios. |
| (`hbm2ddl.auto=update`) | **NO** — Flyway debe ser la **única** fuente de verdad para mutar el esquema. Tener dos fuentes (Flyway + Hibernate) es incorrecto. | **`hbm2ddl.auto=validate`** — Hibernate solo verifica que el mapeo coincida con el esquema, sin modificarlo. → ver §5. |

(`IDENTITY` y la native query no se preguntaron explícitamente; la cátedra no marcó nada.)

---

## 4. Bloqueador JPMS y resolución (Hibernate 5.1 → 5.6)

Cuando se aplicó el plan original, `mvn jetty:run` rompía con:

```
BeanCreationException: Error creating bean with name 'entityManagerFactory':
ClassCastException: class jdk.proxy4.$Proxy61 cannot be cast to class javax.persistence.EntityManagerFactory
(jdk.proxy4 module vs unnamed module — same WebAppClassLoader)
```

Diagnóstico: el JAR `hibernate-jpa-2.1-api:1.0.0.Final` (2014) no tiene `Automatic-Module-Name`. En JDK 9+ esto causa que el proxy del `EntityManagerFactory` quede en un módulo distinto que la interface, y el cast falla.

Workarounds que NO resolvieron:
- `<argLine>--add-opens java.persistence/javax.persistence=ALL-UNNAMED</argLine>` — el módulo no existe en JDK 21+.
- `<useModulePath>false</useModulePath>` y `<useSystemClassLoader>false</useSystemClassLoader>` en surefire.
- `@Lazy` en `entityManagerFactory()` (Spring ignora `@Lazy` en `FactoryBean`s).
- Bajar JDK.

**Resolución: subir Hibernate a `5.6.15.Final`.** Trae como dep transitiva `javax.persistence:javax.persistence-api:2.2`, el JAR oficial Eclipse con `Automatic-Module-Name` correcto. Resuelve el JPMS issue de raíz y permite quedarse en `javax.persistence` (no migrar a `jakarta` ni a Spring 6).

---

## 5. Fix `hbm2ddl.auto: update → validate` (2026-05-12)

Aplicación del feedback de la cátedra: Flyway debe ser la única fuente de verdad para mutar el schema; Hibernate solo verifica.

### 5.1 Lo que pasó al cambiar a `validate`

Hibernate falló con:

```
SchemaManagementException: Schema-validation: wrong column type encountered
in column [id] in table [blocks]; found [integer (Types#INTEGER)],
but expecting [bigint (Types#BIGINT)]
```

Y en una segunda iteración, lo mismo en `blocks.product_id`.

**Causa raíz.** Hibernate `validate` compara, columna por columna, el **tipo SQL declarado en la base** contra el **tipo SQL que infiere del campo Java de la entidad**, vía el dialect. El mapeo es estricto:

| Java | SQL esperado |
|---|---|
| `Integer` / `int` | `INTEGER` (4 bytes) |
| `Long` / `long` | `BIGINT` (8 bytes) |

`Block.id` declarado como `Long` ⇒ Hibernate espera `BIGINT`. La columna `blocks.id` era `SERIAL` ⇒ `INTEGER` en PostgreSQL / HSQLDB. Mismatch.

`update` ocultaba todo esto porque modificaba el schema silenciosamente para que matcheara con la entidad (justamente la "doble fuente de verdad" que la cátedra criticó).

### 5.2 Solución aplicada — cambio mínimo, alcance una tabla

`Block` es la **única** entidad migrada a JPA hoy. En vez de hacer una migración masiva (`SERIAL` → `BIGSERIAL` en toda la base), aplicamos una fix mínima:

#### `blocks.id` (PK) → BIGINT

Es PK con `GenerationType.IDENTITY` ⇒ Hibernate la valida estrictamente, no se puede engañar con `columnDefinition`. Las opciones eran:

1. **Cambiar la entidad a `Integer id`** — rompe la consistencia: el resto del proyecto usa `Long` para todos los IDs (`UserService.findById(Long)`, etc.). Mezclar `Integer` para Block introduce ruido y casteos.
2. **Ampliar `blocks.id` a BIGINT** ← elegida. El schema acompaña al código Java.
3. **`@Column(columnDefinition = "...")`** — no aplicable a `@Id` con IDENTITY (afecta DDL pero no schema-validation, ver §5.4).

Como `blocks.id` pasó a BIGINT, **todas las FKs entrantes** tuvieron que ampliarse también — PostgreSQL no permite FK entre tipos distintos:

```sql
CREATE TABLE a (id INTEGER PRIMARY KEY);
CREATE TABLE b (a_id BIGINT REFERENCES a(id));
-- ERROR: foreign key constraint cannot be implemented
-- Key columns "a_id" and "id" are of incompatible types: bigint and integer.
```

La única FK entrante hoy es `rents.block_id` ⇒ también BIGINT.

> HSQLDB en `sql.syntax_pgs=true` es laxo y acepta la FK incompatible. PostgreSQL no. Confiar en HSQLDB acá habría dejado un bug latente que aparecía recién en prod.

#### `blocks.product_id` (FK saliente) — se queda INTEGER

Apunta a `products.id INTEGER`. Si la amplíaramos a BIGINT, la regla de FK compatible nos forzaba a ampliar `products.id` también, y por cascada, **todas** las FKs entrantes de `products.id`: `prices.product_id`, `product_images.product_id`, `rents.product_id`, `favorites.product_id`, `reviews.product_id`, etc. Más cualquier tabla futura.

Para cortar el cascadeo: **dejar la columna en INTEGER y mapear la entidad a `Integer`**. La API pública (constructor y `getProductId()`) sigue siendo `Long` con conversión en los bordes:

```java
@Column(name = "product_id", nullable = false)
private Integer productId;             // ← campo interno: Integer ↔ INTEGER

public Block(Long id, ..., Long productId) {
    this.productId = productId == null ? null : Math.toIntExact(productId);
}

public Long getProductId() {
    return productId == null ? null : productId.longValue();
}
```

`Math.toIntExact(long)` tira `ArithmeticException` si llega un valor > 2.1B (no truncado silencioso).

### 5.3 Ordering de Flyway vs Hibernate `validate`

Después de aplicar todo lo anterior, los tests pasaban y la app arrancaba en frío contra una DB sin V20. Pero en una DB que ya tenía datos viejos (sin V20 aplicada), Hibernate `validate` corría **antes** de Flyway y veía la columna sin la migración aplicada:

```
Schema-validation: wrong column type encountered in column [id] in table [blocks];
found [serial (Types#INTEGER)], but expecting [int8 (Types#BIGINT)]
```

Causa: en `WebConfig`, el bean `entityManagerFactory` no declaraba dependencia con `flyway`. Ambos solo dependen de `dataSource`, así que Spring podía instanciarlos en cualquier orden.

Fix: `@DependsOn("flyway")` en `entityManagerFactory`. Replica el patrón que `TestConfiguration` ya tenía con `@DependsOn("dataSourceInitializer")`.

### 5.4 Lección sobre `columnDefinition`

Primer intento (descartado): `@Column(name = "product_id", columnDefinition = "integer")` con el campo en `Long`. Pasó en HSQLDB pero **falló en PostgreSQL**:

```
Schema-validation: wrong column type encountered in column [product_id];
found [int4 (Types#INTEGER)], but expecting [integer (Types#BIGINT)]
```

`columnDefinition` **solo afecta la generación de DDL** (cuando Hibernate corre en `create` o `update` y emite `CREATE TABLE`). En `validate`, el SchemaValidator **ignora `columnDefinition`** y compara contra el JDBC type code que inferió del tipo Java del campo (`Long` → `Types.BIGINT`). El nombre `"integer"` aparece en el mensaje porque Hibernate lo parsea para imprimirlo, pero internamente compara los códigos JDBC.

En HSQLDB pasó por una particularidad de su dialect (más laxo en la comparación). Bug latente que solo aparecía en prod.

**La única forma robusta de mapear `Long` (Java) ↔ `INTEGER` (SQL) en Hibernate 5.6 es:**

1. Cambiar el tipo del campo a `Integer`. Lo más simple, sin clases extra. ← nuestro caso.
2. `AttributeConverter<Long, Integer>` + `@Convert`. Más código, preserva `Long` también dentro de Hibernate. Excesivo para este caso.

---

## 6. Patrón para escalar a más DAOs

Cuando se migre el próximo DAO a JPA (User, Product, Rent, …), aplicar esta receta:

1. **Entidad.** Anotaciones JPA en los campos: `@Entity`, `@Table`, `@Id` + `@GeneratedValue(IDENTITY)`, `@Column` con `name` snake_case y `nullable=false` cuando corresponda. Constructor default package-private. Quitar `final` de los campos.

2. **DAO.** Crear `<Entity>JpaDao` con `@Repository` + `@PersistenceContext EntityManager`. Sin `@Transactional` (vive en services). `findBy*` envuelto en `Optional.ofNullable`. Para queries que toquen entidades aún no migradas, `createNativeQuery(..., Entity.class)`; cuando todas las entidades involucradas estén en JPA, reescribir a JPQL puro.

3. **Borrar** el `<Entity>JdbcDao` viejo y renombrar `<Entity>JdbcDaoTest` → `<Entity>JpaDaoTest`. El bean inyectado sigue siendo la interface `<Entity>Dao`.

4. **Resolver el mismatch INTEGER↔BIGINT.** Para cada entidad nueva con `Long id`:
   - **PK** (`<entity>.id`): ampliar la columna a BIGINT vía nueva migración Flyway. Y `schema.sql` en tests.
   - **FKs entrantes** (otras tablas con `<entity>_id`): ampliar a BIGINT en la misma migración Flyway (la regla de FK compatible obliga).
   - **FKs salientes** (campos `<other>Id` de la entidad que apuntan a tablas todavía INTEGER): declarar el campo Java como `Integer` interno con conversión a `Long` en los bordes (constructor + getter), usando `Math.toIntExact` para fallar ruidoso ante overflow.

5. **Verificar.** `mvn test` + `mvn jetty:run` arrancan limpios. Hibernate `validate` no se queja.

---

## 7. Riesgos conocidos / TODO

- **`--add-opens` y Hibernate 5.6.** Aprobado "por ahora" por la cátedra; van a aclarar en la clase del miércoles. Si la cátedra termina exigiendo 5.1 estrictamente, la única salida es bajar el proyecto a JDK 17 (lo cual es un problema mayor).
- **`Math.toIntExact` en `Block.productId`.** Es una salida defensiva — si alguna vez los IDs de products pasan de 2.1B, la conversión tira `ArithmeticException` y rompe la creación de bloques. Probabilidad muy baja en este proyecto, pero cuando se migre `Product` y `products.id` se amplíe a BIGINT (con su propia migración Flyway), `blocks.product_id` también va a BIGINT y `Block.productId` vuelve a `Long`, eliminando esta cuña.
- **Native query en `getBlocksByProductId`.** Se reescribe a JPQL puro cuando `Rent` se migre a JPA.

---

## 8. Archivos tocados (referencia)

```
pom.xml                                                                                    -- versions + jaxb-api + surefire argLine
models/pom.xml                                                                             -- javax.persistence-api
persistence/pom.xml                                                                        -- hibernate-core, hibernate-entitymanager, jaxb-api
webapp/pom.xml                                                                             -- hibernate-core, javax.persistence-api, jetty jvmArgs
models/src/main/java/ar/edu/itba/paw/models/Block.java                                     -- entidad JPA, productId Integer interno
persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java                     -- nuevo
persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java                    -- borrado
persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJpaDaoTest.java                 -- renombrado de BlockJdbcDaoTest
persistence/src/test/java/ar/edu/itba/paw/persistence/TestConfiguration.java               -- EMF + JpaTransactionManager + validate + @DependsOn
persistence/src/test/resources/schema.sql                                                  -- blocks.id, rents.block_id → BIGINT
persistence/src/test/resources/logback-test.xml                                            -- loggers Hibernate
persistence/src/main/resources/db/migration/V20__widen_block_ids_to_bigint.sql             -- nuevo (ALTER TABLE para prod)
webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java                          -- EMF validate + @DependsOn("flyway") + sin transactionManager(DataSource) viejo
```
