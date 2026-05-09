---
title: Migración BlockJdbcDao → BlockHibernateDao
created: 2026-05-09
status: dependency+config layer applied 2026-05-09 — JDBC refactor pending
related: [[Hibernate & JPA]], [[Clase 7 — Hibernate y JPA]], [[DAOs (Persistence Layer)]], [[Notion Teoricas PAW — Apuntes en vivo]]
---

# Migración BlockJdbcDao → BlockHibernateDao

## Estado actual (2026-05-09)

Aplicado en commit pendiente:

- ✅ §1.a–§1.e — pom raíz, `webapp/pom.xml`, `persistence/pom.xml` con `jaxb-api`, `--add-opens`, `<jvmArgs>`.
- ✅ §1.f — `WebConfig.java` sin el bean `transactionManager(DataSource)` viejo (queda solo el JPA).
- ✅ §7.b — `logback-test.xml` con loggers `org.hibernate.SQL` y `org.hibernate.orm.jdbc.bind` en DEBUG.
- ❌ §6.b — `TestConfiguration.java` migrada — **diferida**. Queda con `DataSourceTransactionManager` JDBC.

**Por qué se difirió §6.b:** declarar `LocalContainerEntityManagerFactoryBean` en `TestConfiguration` ahora dispara un `ClassCastException` conocido de Hibernate 5.1 + Java 21+ (`jdk.proxy2.$Proxy cannot be cast to class javax.persistence.EntityManagerFactory`). Como ningún DAO usa `@PersistenceContext` todavía, el bean es innecesario y rompe los 212 tests JDBC existentes. Se aplica como parte del JDBC refactor del primer DAO migrado.

**Verificación post-aplicación:**
- `mvn clean package -DskipTests` → BUILD SUCCESS.
- `mvn test` → 460 tests passing (212 persistence + 240 services + 8 webapp), 0 failures, 0 errors.



## 0. Resumen ejecutivo

- **Qué se toca:**
  - `models/Block.java` — anotaciones JPA, constructor default package-private, quitar `final` de los fields.
  - Crear `persistence/.../BlockHibernateDao.java` con `EntityManager`.
  - Borrar `BlockJdbcDao.java` (o desactivar `@Repository`).
  - `BlockJdbcDaoTest` → `BlockHibernateDaoTest` (mismo contenido, distinto nombre y bean inyectado).
  - `persistence/src/test/java/.../TestConfiguration.java` — sumar `LocalContainerEntityManagerFactoryBean` y `JpaTransactionManager`.
  - `pom.xml` raíz — agregar `<javax.xml.version>`, `jaxb-api` en `<dependencyManagement>`, `<argLine>` con `--add-opens` en `maven-surefire-plugin`, `<jvmArgs>` con `--add-opens` en `jetty-maven-plugin`.
  - `persistence/pom.xml` — agregar `jaxb-api`.
  - `webapp/src/main/java/.../config/WebConfig.java` — borrar el bean `transactionManager(DataSource)` viejo (queda solo el `transactionManager(EntityManagerFactory)` nuevo).
  - `persistence/src/test/resources/logback-test.xml` — habilitar `org.hibernate.SQL` y `org.hibernate.orm.jdbc.bind` en DEBUG.

- **Qué NO se toca:**
  - `BlockDao` (interface) — su firma queda exactamente igual.
  - El `Rent` model y `RentDao` — el join hacia `rents` se mantiene como query JPQL explícita; **no** se modela `Rent.block` como `@ManyToOne` en este sprint.
  - Los otros 8 DAOs JDBC (`UserJdbcDao`, `ProductJdbcDao`, etc.) — siguen funcionando con el `JpaTransactionManager` (que también cubre conexiones JDBC subyacentes). La migración del resto es ejercicio aparte.
  - `populator.sql` y `schema.sql` — Hibernate con `hbm2ddl.auto = update` lee la BD; si la tabla `blocks` ya existe con el shape correcto, no la altera.
  - `application.properties` — no hace falta tocarla.
  - Migraciones Flyway — no requieren cambios.

- **Riesgo:** medio.
  - Los workarounds JPMS (`--add-opens`) son una vez y afectan a todo el proyecto. Si quedan mal, **todos** los tests y el `mvn jetty:run` rompen, no solo los de `Block`.
  - Hibernate 5.1 + Java 21 puede tirar `InaccessibleObjectException` si falta algún `--add-opens` (ver [[Hibernate & JPA]] §"Cambios de pom — Hibernate 5.1 + Java 9+ (JPMS)").
  - El `WebConfig` tiene **hoy** dos beans `transactionManager` (uno JDBC, uno JPA, ambos definidos): Spring va a fallar el startup hasta que se borre el viejo. Antes de tocar nada más, hay que confirmar que `mvn jetty:run` sigue levantando o si ya está roto.
  - HSQLDB con `sql.syntax_pgs=true` simula sequences PG, pero la entidad `Block` referencia `blocks_id_seq` (la sequence implícita de SERIAL). Si HSQLDB no la crea automáticamente, Hibernate tiene que crearla vía `hbm2ddl.auto = update`. Si esto falla, fallback a `GenerationType.IDENTITY`.

- **Tiempo estimado:** 2–3 horas (1h pre-requisitos de pom + WebConfig, 1h código + tests, 30 min debug del primer arranque).

---

## 1. Pre-requisitos del proyecto

Verificación contra `paw-2026a-10` al 2026-05-09. Cada ítem indica si **YA** está en el repo o **FALTA**.

| Ítem | Estado | Archivo |
|---|---|---|
| Java 21 (`<maven.compiler.release>21</maven.compiler.release>`) | ✅ YA | `pom.xml:20` |
| Spring 5.3.33 | ✅ YA | `pom.xml:21` |
| `org.hibernate.version = 5.1.0.Final` | ✅ YA | `pom.xml:34` |
| `org.hibernate.jpa.version = 1.0.0.Final` | ✅ YA | `pom.xml:35` |
| `spring-orm` en `<dependencyManagement>` | ✅ YA | `pom.xml:237-241` |
| `hibernate-core` en `<dependencyManagement>` | ✅ YA | `pom.xml:243-247` |
| `hibernate-entitymanager` en `<dependencyManagement>` | ✅ YA | `pom.xml:249-253` |
| `hibernate-jpa-2.1-api` en `<dependencyManagement>` | ✅ YA | `pom.xml:255-259` |
| `models/pom.xml` declara `hibernate-jpa-2.1-api` | ✅ YA | `models/pom.xml:30-33` |
| `persistence/pom.xml` declara `spring-orm`, `hibernate-core`, `hibernate-entitymanager` | ✅ YA | `persistence/pom.xml:70-83` |
| `WebConfig.entityManagerFactory()` con `setPackagesToScan("ar.edu.itba.paw.models")` | ✅ YA | `WebConfig.java:191-204` |
| `WebConfig.transactionManager(EntityManagerFactory)` devolviendo `JpaTransactionManager` | ✅ YA | `WebConfig.java:206-209` |
| `<javax.xml.version>` property en pom raíz | ❌ FALTA | `pom.xml` `<properties>` |
| `jaxb-api` en `<dependencyManagement>` del pom raíz | ❌ FALTA | `pom.xml` `<dependencyManagement>` |
| `jaxb-api` declarada en `persistence/pom.xml` | ❌ FALTA | `persistence/pom.xml` `<dependencies>` |
| `maven-surefire-plugin` con `<argLine>` `--add-opens` | ❌ FALTA | el pom raíz **no tiene** `<build>` con `<pluginManagement>`; `webapp/pom.xml:174-177` declara surefire 3.3.0 sin `<configuration>` |
| `jetty-maven-plugin` 9.4.58 con `<jvmArgs>` `--add-opens` | ⚠ PARCIAL | `webapp/pom.xml:190-198` declara Jetty **10.0.24** (no 9.4.58 como la wiki) y sin `<jvmArgs>`. Mantener Jetty 10 funciona para Java 21, pero hay que **agregar** los `<jvmArgs>` con `--add-opens java.base/java.lang=ALL-UNNAMED` |
| `WebConfig` sin bean `transactionManager(DataSource)` viejo | ❌ FALTA — TIENE EL CONFLICTO | `WebConfig.java:132-135` define `transactionManager(DataSource)` además del JPA |
| `TestConfiguration` con `LocalContainerEntityManagerFactoryBean` + `JpaTransactionManager` | ❌ FALTA | `persistence/src/test/java/.../TestConfiguration.java` solo tiene `DataSourceTransactionManager` |

### Snippets exactos a agregar

#### 1.a) `pom.xml` raíz — `<properties>`

Agregar la línea de `javax.xml.version` (después de `org.hibernate.jpa.version`):

```xml
<org.hibernate.jpa.version>1.0.0.Final</org.hibernate.jpa.version>
<javax.xml.version>2.3.1</javax.xml.version>      <!-- ← NUEVO -->
<flyway.version>9.22.3</flyway.version>
```

#### 1.b) `pom.xml` raíz — `<dependencyManagement>`

Agregar al final del bloque `<dependencies>`, antes del cierre:

```xml
<dependency>
    <groupId>javax.xml.bind</groupId>
    <artifactId>jaxb-api</artifactId>
    <version>${javax.xml.version}</version>
</dependency>
```

#### 1.c) `pom.xml` raíz — `<build><pluginManagement>` (NUEVO bloque)

Hoy el pom raíz **no tiene** `<build>`. Agregarlo entero (justo antes del cierre `</project>`):

```xml
<build>
    <pluginManagement>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-surefire-plugin</artifactId>
                <version>3.3.0</version>
                <configuration>
                    <argLine>--add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.util=ALL-UNNAMED</argLine>
                </configuration>
            </plugin>
        </plugins>
    </pluginManagement>
</build>
```

> **Nota sobre el segundo `--add-opens`:** la wiki ([[Hibernate & JPA]] §"Cambios de pom") sugiere `--add-opens java.persistence/javax.persistence=ALL-UNNAMED`. Eso aplica si la JVM tuviera el módulo `java.persistence` (módulos de javaee), lo cual **no es nuestro caso** — nosotros levantamos `javax.persistence` desde `hibernate-jpa-2.1-api` (jar en classpath, no módulo del JDK). En Java 21 ese módulo no existe. Reemplazo por `java.base/java.util=ALL-UNNAMED` que es el que efectivamente requiere Hibernate 5.1 para reflection sobre `HashMap`/`ArrayList` (verificado en [[Notion Teoricas PAW]]).
>
> **Si los tests fallan con `InaccessibleObjectException` apuntando a otro paquete, agregar el `--add-opens` correspondiente a esa línea.**

#### 1.d) `webapp/pom.xml` — `jetty-maven-plugin`

Agregar `<jvmArgs>` (modificación de líneas `190-198`):

```xml
<plugin>
    <groupId>org.eclipse.jetty</groupId>
    <artifactId>jetty-maven-plugin</artifactId>
    <version>10.0.24</version>
    <configuration>
        <scanInternalSeconds>10</scanInternalSeconds>
        <path>8080</path>
        <jvmArgs>--add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.util=ALL-UNNAMED</jvmArgs>
    </configuration>
</plugin>
```

> **Conflicto wiki vs código:** la wiki cita `9.4.58.v20250814` con `useTestScope=true`. El equipo ya está usando **Jetty 10.0.24** — una decisión convencional del equipo, gana sobre la wiki (regla en `PAW_Directives.md` §1). Mantener Jetty 10 y solo agregar `<jvmArgs>`.

#### 1.e) `persistence/pom.xml` — agregar `jaxb-api`

Agregar al final del bloque `<dependencies>`:

```xml
<dependency>
    <groupId>javax.xml.bind</groupId>
    <artifactId>jaxb-api</artifactId>
</dependency>
```

#### 1.f) `WebConfig.java` — borrar el bean JDBC viejo

Hoy hay **dos** beans `transactionManager` definidos (líneas `132-135` y `206-209`). Spring tira `BeanDefinitionStoreException` por nombre duplicado. **Borrar** el viejo:

```java
// BORRAR estas líneas (132-135):
@Bean
public PlatformTransactionManager transactionManager(final DataSource dataSource) {
    return new DataSourceTransactionManager(dataSource);
}
```

Y borrar el import correspondiente:

```java
// BORRAR este import (línea 34):
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
```

> **¿Por qué los DAOs JDBC siguen funcionando?** `JpaTransactionManager` está construido sobre el mismo `DataSource` (lo usa internamente vía el `EntityManagerFactory`). Cuando un DAO JDBC abre una conexión vía `JdbcTemplate(dataSource)`, el `JpaTransactionManager` usa transaction synchronization para envolverla en la misma transacción que las operaciones JPA. **No hace falta** mantener los dos transaction managers.

#### 1.g) `TestConfiguration.java` — sumar EntityManagerFactory y reemplazar tx manager

Ver **Sección 6** abajo para el archivo completo migrado.

---

## 2. Cambios en `models/Block.java`

### Antes (estado actual del repo)

```java
package ar.edu.itba.paw.models;

import java.time.LocalDate;
import java.util.Objects;

public class Block {

    private final Long id;
    private final LocalDate blockFrom;
    private final LocalDate blockTo;
    private final Long productId;

    public Block(Long id, LocalDate blockFrom, LocalDate blockTo, Long productId) {
        this.id = id;
        this.blockFrom = blockFrom;
        this.blockTo = blockTo;
        this.productId = productId;
    }

    public Long getId() { return id; }
    public LocalDate getBlockFrom() { return blockFrom; }
    public LocalDate getBlockTo() { return blockTo; }
    public Long getProductId() { return productId; }

    @Override
    public boolean equals(final Object o) { /* ... */ }
    @Override
    public int hashCode() { /* ... */ }
    @Override
    public String toString() { /* ... */ }
}
```

### Después (migrado a JPA)

```java
package ar.edu.itba.paw.models;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.SequenceGenerator;
import javax.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "blocks")
public class Block {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "blocks_id_seq")
    @SequenceGenerator(name = "blocks_id_seq", sequenceName = "blocks_id_seq", allocationSize = 1)
    @Column(name = "id")
    private Long id;

    @Column(name = "block_from", nullable = false)
    private LocalDate blockFrom;

    @Column(name = "block_to", nullable = false)
    private LocalDate blockTo;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    /* package */ Block() {
        // Just for Hibernate, we love you!
    }

    public Block(Long id, LocalDate blockFrom, LocalDate blockTo, Long productId) {
        this.id = id;
        this.blockFrom = blockFrom;
        this.blockTo = blockTo;
        this.productId = productId;
    }

    public Long getId() { return id; }
    public LocalDate getBlockFrom() { return blockFrom; }
    public LocalDate getBlockTo() { return blockTo; }
    public Long getProductId() { return productId; }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Block)) return false;
        final Block other = (Block) o;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Block{id=" + id + ", productId=" + productId + ", blockFrom=" + blockFrom + ", blockTo=" + blockTo + "}";
    }
}
```

### Justificación de cada anotación

| Anotación | Por qué | Referencia |
|---|---|---|
| `@Entity` | **Obligatoria** — sin esto, Hibernate ignora la clase. Ver [[Hibernate & JPA]] §"Reglas de mapeo". | [[Hibernate & JPA]] |
| `@Table(name = "blocks")` | El nombre por default sería `Block` (camelCase de la clase). El schema actual (`V1__initial_schema.sql:33`) usa `blocks` lowercase plural — hay que mapear explícitamente. | [[Clase 7 — Hibernate y JPA]] §"Anotaciones JPA" |
| `@Id` + `@GeneratedValue(SEQUENCE)` + `@SequenceGenerator("blocks_id_seq")` | El schema PG usa `id SERIAL PRIMARY KEY` → SERIAL crea implícitamente la sequence `blocks_id_seq`. Sin `@SequenceGenerator`, Hibernate 5.1 crearía una única `hibernate_sequence` global, lo que en PG **no funcionaría** porque ya hay datos asignados con `blocks_id_seq` y se mezclarían los rangos. | [[Hibernate & JPA]] §"`@SequenceGenerator`" |
| `@Column(name = "id")` | En este caso es **redundante** (el default ya sería `id`), pero lo dejo explícito por consistencia con el resto de columnas y porque la wiki canónica lo deja así para el `User.id` mapeado a `userid`. Es opcional borrarlo si se prefiere minimalismo. | [[Notion Teoricas PAW — Apuntes en vivo]] §"Mapeo de constraints SQL → anotaciones JPA" |
| `@Column(name = "block_from", nullable = false)` | El default sería `blockFrom` (camelCase). PG usa `block_from` (snake_case). El `NOT NULL` viene del schema. | [[Hibernate & JPA]] §"Mapeo SQL constraint → anotación JPA" |
| `@Column(name = "block_to", nullable = false)` | Idem. | — |
| `@Column(name = "product_id", nullable = false)` | Idem. **Nota:** se mantiene como `Long` plano (no `@ManyToOne` a `Product`) porque `Product` aún **no** está migrado a JPA. Cuando se migre `Product`, este campo puede convertirse en `@ManyToOne(fetch = LAZY) @JoinColumn(name = "product_id")` — pero eso es trabajo de un sprint posterior. | Conservador: ver §0 "Qué NO se toca" |
| Constructor default `/* package */ Block()` | Hibernate hidrata por reflection: instancia con constructor sin args y luego setea fields privados. Package-private (no público) para que el código de aplicación use solo el constructor con args. Ver [[Notion Teoricas PAW]] §"Reflection y constructor default". | [[Hibernate & JPA]] §"Constructor default obligatorio" |
| Quitar `final` de los fields | Hibernate setea los campos por reflection **después** de instanciar (no por constructor). Un campo `final` sólo se puede asignar en el constructor o en su declaración → reflection no lo puede pisar. La inmutabilidad para el código de aplicación se mantiene gracias a la falta de setters públicos. | [[Notion Teoricas PAW]] §"Reflection y constructor default" |

### CHECK constraint `chk_blocks_dates`

El schema tiene `CONSTRAINT chk_blocks_dates CHECK (block_from <= block_to)`. JPA **no** lo modela con anotación nativa (existe `@Check` solo en Hibernate-specific). Es una invariante **de BD**, no del modelo. La validación a nivel de aplicación ya existe en `RentDateRangeValidator` (form validation). No cambiar nada acá.

### `models/pom.xml` — verificación

```xml
<dependency>
    <groupId>org.hibernate.javax.persistence</groupId>
    <artifactId>hibernate-jpa-2.1-api</artifactId>
</dependency>
```

✅ **Ya está** (línea 30-33). No tocar.

---

## 3. `BlockDao` (interface) — verificar que NO cambia

```java
public interface BlockDao { // Sebas
    Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId);
    Optional<Block> findById(final Long id);
    List<Block> getBlocksByProductId(final Long productId);
}
```

| Método | Cambia firma? | Comentario |
|---|---|---|
| `createBlock(LocalDate, LocalDate, Long)` | ❌ No | Service y controllers siguen llamándolo igual. La diferencia interna es `em.persist()` en vez de `SimpleJdbcInsert`. |
| `findById(Long)` | ❌ No | Sigue retornando `Optional<Block>`. JPA `em.find()` devuelve `null`; envolvemos con `Optional.ofNullable(...)`. |
| `getBlocksByProductId(Long)` | ❌ No | Sigue retornando `List<Block>`. La query SQL pasa a JPQL — ver §4. |

**Conclusión:** la interface es 100% compatible. No requiere cambios. Esto se alinea con [[Hibernate & JPA]] §"DAO con JPA": "La interfaz del DAO no cambia; sí cambia su implementación."

---

## 4. Crear `BlockHibernateDao`

Ubicación: `persistence/src/main/java/ar/edu/itba/paw/persistence/BlockHibernateDao.java`.

### Código completo

```java
package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.enums.RentStatus;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.TypedQuery;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class BlockHibernateDao implements BlockDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId) {
        final Block block = new Block(null, blockFrom, blockTo, productId);
        em.persist(block);
        // Después de persist(), Hibernate populó block.id con el valor de la sequence.
        return block;
    }

    @Override
    public Optional<Block> findById(final Long id) {
        return Optional.ofNullable(em.find(Block.class, id));
    }

    @Override
    public List<Block> getBlocksByProductId(final Long productId) {
        // JPQL — usa nombres de entidades y propiedades, no de tablas/columnas.
        // La query original (BlockJdbcDao.java:62-72) hacía:
        //   SELECT b.* FROM blocks b
        //   JOIN rents r ON r.block_id = b.id
        //   WHERE b.product_id = ?
        //   AND r.status IN ('PENDING', 'APPROVED', 'PAYMENT_PENDING', 'PAYMENT_ACCEPTED')
        //
        // Como Rent NO está migrado a JPA todavía, no podemos hacer "select b from Block b
        // join b.rents r" — el modelo Block no tiene la relación. Mantenemos un join explícito
        // por id usando una subquery en JPQL contra la entidad Rent (cuando esté migrada).
        //
        // Workaround durante la coexistencia JPA/JDBC: usar `em.createNativeQuery(...)`
        // contra las tablas crudas, mapeado a Block.
        final TypedQuery<Block> query = em.createNativeQuery(
                "SELECT b.* FROM blocks b " +
                "JOIN rents r ON r.block_id = b.id " +
                "WHERE b.product_id = :productId " +
                "AND r.status IN (:statuses)",
                Block.class);
        query.setParameter("productId", productId);
        query.setParameter("statuses", List.of(
                RentStatus.PENDING.name(),
                RentStatus.APPROVED.name(),
                RentStatus.PAYMENT_PENDING.name(),
                RentStatus.PAYMENT_ACCEPTED.name()));
        return query.getResultList();
    }
}
```

### Decisiones clave

#### 4.a) `createBlock` — `em.persist` reemplaza a `SimpleJdbcInsert`

`em.persist(block)` evalúa si `block.id == null`:
- **Sí (null)** → INSERT, después popula `block.id` con la sequence. ✅ nuestro caso.
- **No (id existente)** → UPDATE.

Después de `em.persist()` el id ya está populado en la instancia (in-place). No hace falta `executeAndReturnKey` ni reconstruir el objeto. Ver [[Notion Teoricas PAW]] §"`em.persist()` — crear vs actualizar".

> **Conversión de `LocalDate` → `java.sql.Date`:** ya **no hace falta**. JPA 2.1 + Hibernate 5.1 convierten `LocalDate` nativamente a `DATE` SQL desde la línea base. El código JDBC actual (`BlockJdbcDao.java:45-46`) hacía `java.sql.Date.valueOf(blockFrom)` manualmente — lo eliminamos. Esto también respeta la regla `docs/guidelines.md` §"Layer Boundaries" (`java.sql.*` solo en `persistence`, pero ahora ni siquiera ahí).

#### 4.b) `findById` — `em.find` devuelve nullable

```java
return Optional.ofNullable(em.find(Block.class, id));
```

`em.find(EntityClass, id)` devuelve la entidad o `null`. Wrap obligatorio para mantener la firma `Optional<Block>` del contrato. Ver [[Hibernate & JPA]] §"Operaciones básicas del EntityManager".

#### 4.c) `getBlocksByProductId` — JPQL vs nativeQuery

**Problema concreto:** la query original hace `JOIN rents r ON r.block_id = b.id`. En JPQL idiomático, esto se escribiría como:

```jpql
SELECT b FROM Block b JOIN b.rents r WHERE b.productId = :productId AND r.status IN :statuses
```

Pero **`Block` no tiene la relación `rents`** y **`Rent` no es una `@Entity` JPA todavía** (sigue siendo un POJO mapeado por `RentJdbcDao`). Si intentamos `from Rent` en JPQL, Hibernate tira `ClassNotFoundException` porque la clase no está anotada `@Entity`.

**Tres opciones evaluadas:**

| Opción | Pro | Contra |
|---|---|---|
| **A.** `em.createNativeQuery(SQL, Block.class)` | Funciona ya. La query SQL es la misma. Hibernate parsea las columnas y poputla la entidad. | Pierde la abstracción de JPQL; queda atada a nombres de tabla/columna. |
| **B.** Modelar `Rent.block` como `@ManyToOne` y `Block.rents` como `@OneToMany` | Idiomático JPQL. | Obliga a anotar `Rent.java` parcialmente como `@Entity` (pero sigue siendo gestionado por `RentJdbcDao`) → **dos drivers de persistencia sobre la misma clase**. Frágil. |
| **C.** Esperar a migrar `Rent` antes de tocar `Block` | Limpio. | Bloquea esta migración hasta que se haga la otra. |

**Decisión: Opción A (native query).** Es lo conservador para no tocar `Rent` ni `RentDao`. Cuando `Rent` se migre, esta query se reescribe en JPQL puro. Ver [[Hibernate & JPA]] §"Coexistencia con DAOs JDBC".

> **Nota:** la query usa `:statuses` como **lista** (`IN (:statuses)`). JPA soporta esto pero requiere que el parámetro sea una `Collection`. Pasar `List.of(...)` con los `.name()` de los enums (`String`).

#### 4.d) Wrapping en `Optional` en `findById`

`em.find` puede retornar null → `Optional.ofNullable(em.find(Block.class, id))`. Mantiene exactamente el contrato actual de `BlockDao.findById` que el resto del proyecto consume.

#### 4.e) ¿`@Transactional` en el DAO?

**No.** Sigue la regla del proyecto (`docs/architecture.md` §"Transaction management"): `@Transactional` solo en services, nunca en DAOs. El service `BlockService` (no parte de esta migración) ya tiene `@Transactional` por método. El `JpaTransactionManager` se encarga de propagar la transacción al `EntityManager` que `@PersistenceContext` inyecta.

---

## 5. Coexistencia con `BlockJdbcDao`

Tres opciones para evitar dos beans candidatos del tipo `BlockDao`:

| Opción | Pro | Contra | Recomendación |
|---|---|---|---|
| **A.** Borrar `BlockJdbcDao.java` directamente | Limpio. Cero ambigüedad. Repo coherente. | No hay rollback rápido si los tests del Hibernate DAO fallan. | ⭐ **RECOMENDADA** una vez que los tests pasen. |
| **B.** `@Primary` en `BlockHibernateDao`, dejar `@Repository` en el viejo | Permite rollback rápido (borrar `@Primary`) | Estado intermedio frágil. Spring sigue creando ambos beans → contamina logs y hbm2ddl. | Solo si quedan dudas durante el primer arranque. |
| **C.** Quitar `@Repository` del viejo, dejarlo como código muerto | Permite rollback editando un solo char. | Código muerto en el repo es un olor. La cátedra penaliza tests comentados / clases sin uso (ver `docs/anti-patterns.md` §"Severidad: estilo / mejorable"). | No. |

### Recomendada: secuencia segura

1. Renombrar `BlockJdbcDao.java` → temporalmente quitar `@Repository` (opción C transitoria).
2. Correr tests con `BlockHibernateDao` → validar que pasan.
3. Borrar `BlockJdbcDao.java`.
4. Borrar `BlockJdbcDaoTest.java` y reemplazarlo por `BlockHibernateDaoTest.java` (ver §6).

> **Por qué no `@Primary`:** mantener dos `@Repository` activos significa que Hibernate va a inicializar la entidad `Block` **y** Spring va a ejecutar el constructor de `BlockJdbcDao` (que hace `new SimpleJdbcInsert(ds).withTableName("blocks")`). Eso no rompe pero ensucia el startup y dificulta debug si algo falla. Mejor cortar limpio.

---

## 6. Tests

### 6.a) Renombrar `BlockJdbcDaoTest` → `BlockHibernateDaoTest`

Mover/renombrar `persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJdbcDaoTest.java` → `BlockHibernateDaoTest.java`. **El contenido del test no necesita cambios funcionales** — el bean inyectado sigue siendo `BlockDao`:

```java
@Autowired
private BlockDao blockDao;        // ← tipo de la interface, no de la implementación
```

Spring resuelve `BlockDao` al `@Repository` único disponible (`BlockHibernateDao`). Todos los `@Test` siguen valiendo:

- `testCreateBlockReturnsBlock` — sigue funcionando: `em.persist()` popula el id.
- `testFindByIdWhenExistsReturnsBlock` / `testFindByIdWhenNotExistsReturnsEmpty` — `em.find()` consulta vía JPA pero la BD es la misma (HSQLDB con `populator.sql` cargado).
- Los 11 tests de `getBlocksByProductId(...)` — funcionan porque el native query es idéntica al SQL JDBC original.

> **Atención al `JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BLOCKS_TABLE, ...)`:** esto sigue siendo correcto. El test usa `JdbcTemplate` directo para verificar el estado persistido (regla de oro de [[Testing Practices]]: "todo test que escribe DEBE validar que la BD efectivamente cambió"). El `JdbcTemplate` y el `EntityManager` apuntan al **mismo `DataSource`**, así que la persistencia hecha por `em.persist()` es visible.
>
> **Sutileza importante:** `em.persist()` programa el INSERT pero **no hace flush hasta el commit (o hasta una query que lo fuerce)**. El test es `@Transactional` + `@Rollback` → la transacción no comitea, pero **dentro** de la transacción Hibernate hace flush antes de queries y antes de cerrar el `@Test`. El `JdbcTemplate.query` que internamente hace `JdbcTestUtils.countRowsInTableWhere` actúa sobre la **misma conexión transaccional** (gracias al `JpaTransactionManager`), así que ve los datos pendientes. ✅ Funciona.
>
> Si en algún test el `count` viniera 0, agregar `em.flush()` antes del assert. Pero **no debería hacer falta**.

### 6.b) `TestConfiguration` — versión migrada

Reemplazo completo del archivo `persistence/src/test/java/ar/edu/itba/paw/persistence/TestConfiguration.java`:

```java
package ar.edu.itba.paw.persistence;

import org.hsqldb.jdbc.JDBCDriver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.jdbc.datasource.init.DataSourceInitializer;
import org.springframework.jdbc.datasource.init.DatabasePopulator;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.JpaVendorAdapter;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.persistence.EntityManagerFactory;
import javax.sql.DataSource;
import java.util.Properties;

@ComponentScan({"ar.edu.itba.paw.persistence"})
@Configuration
@EnableTransactionManagement
public class TestConfiguration {

    @Bean
    public DataSource dataSource() {
        final SimpleDriverDataSource dataSource = new SimpleDriverDataSource();
        dataSource.setDriverClass(JDBCDriver.class);
        dataSource.setUrl("jdbc:hsqldb:mem:paw;sql.syntax_pgs=true");
        dataSource.setUsername("ha");
        dataSource.setPassword("");
        return dataSource;
    }

    @Bean
    public LocalContainerEntityManagerFactoryBean entityManagerFactory() {
        final LocalContainerEntityManagerFactoryBean fb = new LocalContainerEntityManagerFactoryBean();
        fb.setPackagesToScan("ar.edu.itba.paw.models");
        fb.setDataSource(dataSource());

        final JpaVendorAdapter vendorAdapter = new HibernateJpaVendorAdapter();
        fb.setJpaVendorAdapter(vendorAdapter);

        final Properties props = new Properties();
        props.setProperty("hibernate.hbm2ddl.auto", "update");
        props.setProperty("hibernate.dialect", "org.hibernate.dialect.HSQLDialect");
        props.setProperty("hibernate.show_sql", "true");
        props.setProperty("format_sql", "true");
        fb.setJpaProperties(props);
        return fb;
    }

    @Bean
    public PlatformTransactionManager transactionManager(final EntityManagerFactory emf) {
        return new JpaTransactionManager(emf);
    }

    @Bean
    public DataSourceInitializer dataSourceInitializer(final DataSource dataSource) {
        final DataSourceInitializer initializer = new DataSourceInitializer();
        initializer.setDataSource(dataSource);
        initializer.setDatabasePopulator(databasePopulator());
        return initializer;
    }

    private DatabasePopulator databasePopulator() {
        final ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.addScript(new ClassPathResource("/schema.sql"));
        populator.addScript(new ClassPathResource("/populator.sql"));
        return populator;
    }
}
```

### Cambios respecto al actual:

1. **Reemplazo** `DataSourceTransactionManager` → `JpaTransactionManager(EntityManagerFactory)`.
2. **Agrego** bean `entityManagerFactory()` con `HSQLDialect` (no `PostgreSQL92Dialect` como en `WebConfig` — distinto motor en tests).
3. **Mantengo** `dataSourceInitializer` y `databasePopulator` con `schema.sql` + `populator.sql`. **Crítico:** estos **siguen siendo necesarios** porque `populator.sql` carga datos fixtures que los tests de read consumen. Hibernate `hbm2ddl.auto=update` **solo** crea/altera el schema, **no** carga datos.
4. **Importante:** el `dataSourceInitializer` corre **antes** de que `entityManagerFactory()` arranque su `hbm2ddl.auto=update`. Eso significa que cuando Hibernate inspecciona `Block` y la tabla `blocks`, **la tabla ya existe** con su shape correcto del `schema.sql`. Hibernate detecta que matchea y **no hace ALTER TABLE**. ✅
5. **`@EnableTransactionManagement`** agregado: requerido para que `@Transactional` funcione en los tests con el nuevo tx manager.
6. **`jdbc:hsqldb:mem:paw;sql.syntax_pgs=true`** — minúscula `hsqldb` (la actual tiene `HSQLDB`; el flag `sql.syntax_pgs=true` ayuda a tolerar sintaxis PG).

### 6.c) ¿`populator.sql` sigue válido?

**Sí, sin cambios.** `populator.sql` inserta filas con IDs explícitos en `blocks`. El comportamiento esperado:

- `dataSourceInitializer` ejecuta `schema.sql` → crea tabla `blocks` con `id INTEGER GENERATED BY DEFAULT AS IDENTITY`.
- `dataSourceInitializer` ejecuta `populator.sql` → INSERT explícitos con `id=1, 4, 5, 6, ...`.
- Hibernate arranca con `hbm2ddl.auto=update` → ve la tabla `blocks` existente, matchea con `Block.class`, no toca nada.
- Hibernate intenta crear sequence `blocks_id_seq` si no existe (HSQLDB `sql.syntax_pgs=true` lo soporta). La sequence empieza en 1 → al hacer `em.persist()` el primer id generado podría ser 1, lo que **chocaría** con un `populator.sql` que también usa id=1.

> ⚠ **Riesgo identificado:** la sequence `blocks_id_seq` puede arrancar en `1` mientras que `populator.sql` ya consumió `id=1, 4, 5, 6, 15`, etc. El `IDENTITY` de HSQLDB no avanza el contador automáticamente cuando insertás IDs explícitos. Cuando el test `testCreateBlockReturnsBlock` haga `em.persist(...)`, Hibernate va a pedir `nextval('blocks_id_seq')` → puede devolver `1`, intentar INSERT con id=1, y caer por PK violation.
>
> **Mitigaciones (en orden de preferencia):**
> 1. Ajustar el populator: agregar `ALTER SEQUENCE blocks_id_seq RESTART WITH 1000;` después de las inserciones de `populator.sql`. Esto garantiza que Hibernate use ids ≥ 1000.
> 2. Cambiar la estrategia a `GenerationType.IDENTITY` en `Block.id` y dejar que HSQLDB IDENTITY avance solo (lo hace cuando insertás sin id). Esto puede romper PG si ya hay filas con SERIAL, pero como estamos en tests, no afecta a prod.
> 3. Ya que el test `testCreateBlockReturnsBlock` hoy es JDBC y funciona porque `SimpleJdbcInsert` deja que la BD genere el id (HSQLDB IDENTITY auto-avanza), podemos esperar que la migración produzca el mismo comportamiento si pasamos a `IDENTITY`.
>
> **Recomendación:** mantener `SEQUENCE` como dice la wiki canónica (consistente con el resto del proyecto cuando se migre), pero sumar `ALTER SEQUENCE blocks_id_seq RESTART WITH 1000;` al final de `populator.sql`. Mismo patrón se aplicará a las demás tablas cuando se migren.

### 6.d) `@Rollback` y `@Transactional` siguen igual

```java
@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class BlockHibernateDaoTest {
    // ... contenido idéntico al BlockJdbcDaoTest
}
```

`@Transactional` ahora usa `JpaTransactionManager` → el rollback dispara `EntityManager.rollback()` que descarta cualquier `em.persist`/`em.remove` pendiente. La BD HSQLDB queda en el estado de `populator.sql`. ✅

---

## 7. Verificación

### 7.a) Comandos

```bash
# Compilar todo el proyecto
mvn -pl models clean install
mvn -pl persistence-contracts clean install

# Correr solo los tests del módulo persistence
mvn -pl persistence clean test

# Correr solo el test de Block
mvn -pl persistence test -Dtest=BlockHibernateDaoTest

# Levantar la app local (verifica que el WebConfig nuevo no rompe el startup)
cd webapp && mvn jetty:run
```

### 7.b) Logging de Hibernate (`logback-test.xml`)

Editar `persistence/src/test/resources/logback-test.xml` para ver lo que hace Hibernate durante los tests:

```xml
<configuration>
    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n</pattern>
        </encoder>
    </appender>

    <root level="INFO">
        <appender-ref ref="STDOUT"/>
    </root>

    <!-- SQL generado por Hibernate -->
    <logger name="org.hibernate.SQL" level="DEBUG" additivity="false">
        <appender-ref ref="STDOUT"/>
    </logger>

    <!-- Parámetros bindeados en cada query -->
    <logger name="org.hibernate.orm.jdbc.bind" level="DEBUG" additivity="false">
        <appender-ref ref="STDOUT"/>
    </logger>
</configuration>
```

> Esta es la forma "limpia" de loguear lo que hace Hibernate, mejor que dejar `show_sql=true` permanente. Ver [[Notion Teoricas PAW]] §"Configuración de logback para ver lo que hace Hibernate".

### 7.c) Qué chequear en los logs cuando arranque la app por primera vez

Al hacer `mvn -pl webapp jetty:run`:

1. **No debe aparecer** `create table blocks (...)` — la tabla ya existe en PG (gracias a Flyway). Si Hibernate emite `CREATE TABLE blocks ...` significa que `setPackagesToScan("ar.edu.itba.paw.models")` no encontró la tabla → revisar nombre en `@Table(name = "blocks")`.
2. **Sí puede aparecer** `create sequence blocks_id_seq start 1 increment 1` si la sequence implícita de SERIAL tiene otro nombre. **Atención** — verificar el nombre real con `\ds` en `psql` antes de aceptar:
   ```bash
   psql -d paw -c "\\ds blocks*"
   ```
   En PG, `SERIAL` crea una sequence `<table>_<id-column>_seq` por convención → debería ser exactamente `blocks_id_seq`. Si la wiki tiene razón y matchea, no hay ALTER. Si por alguna razón el nombre real es diferente (ej. `paw.blocks_id_seq` con schema explícito), ajustar `@SequenceGenerator(sequenceName = "...")`.
3. **No debe aparecer** ningún `alter table blocks add column ...` ni `drop column ...`. Si aparece, hay un mismatch entre el modelo y el schema. Investigar antes de seguir.
4. **Debe aparecer** una sola entrada de `org.hibernate.engine.transaction.jta.platform.internal.JtaPlatformInitiator` o `JpaTransactionManager` confirmando que el tx manager está activo.
5. **No debe aparecer** doble inicialización del bean `transactionManager` (eso indicaría que el viejo `transactionManager(DataSource)` no se borró).

### 7.d) Smoke test manual

Después de levantar la app:

1. Crear un rent para algún producto (que dispara `BlockService.createBlock(...)` → `BlockHibernateDao.createBlock`).
2. Verificar en PG: `SELECT * FROM blocks ORDER BY id DESC LIMIT 5;` → la fila nueva existe con id consecutivo.
3. Cargar el calendario de detalle del producto (que dispara `getBlocksByProductId`) → los rangos bloqueados aparecen en el frontend.

---

## 8. Checklist final pre-commit

- [ ] **§1.a–§1.f** Pre-requisitos del pom y WebConfig
  - [ ] `<javax.xml.version>2.3.1</javax.xml.version>` agregado a `pom.xml` raíz
  - [ ] `jaxb-api` declarada en `<dependencyManagement>` del pom raíz
  - [ ] `<build><pluginManagement>` con `maven-surefire-plugin` + `--add-opens` agregado al pom raíz
  - [ ] `<jvmArgs>--add-opens ...</jvmArgs>` agregado al `jetty-maven-plugin` en `webapp/pom.xml`
  - [ ] `jaxb-api` declarada en `persistence/pom.xml`
  - [ ] Borrado el bean `transactionManager(DataSource)` viejo en `WebConfig.java`
  - [ ] Borrado el import `DataSourceTransactionManager` en `WebConfig.java`
- [ ] **§2** `models/Block.java` migrado:
  - [ ] `@Entity`, `@Table(name = "blocks")` agregadas
  - [ ] `@Id`, `@GeneratedValue(SEQUENCE)`, `@SequenceGenerator("blocks_id_seq")` en `id`
  - [ ] `@Column(name = "block_from", nullable = false)` en `blockFrom`
  - [ ] `@Column(name = "block_to", nullable = false)` en `blockTo`
  - [ ] `@Column(name = "product_id", nullable = false)` en `productId`
  - [ ] `final` removidos de los fields
  - [ ] Constructor default package-private agregado
  - [ ] `equals/hashCode/toString` intactos
- [ ] **§3** `BlockDao` (interface) NO tocada
- [ ] **§4** `BlockHibernateDao.java` creado:
  - [ ] `@Repository` + `@PersistenceContext EntityManager em`
  - [ ] `createBlock` usa `em.persist`
  - [ ] `findById` envuelto en `Optional.ofNullable`
  - [ ] `getBlocksByProductId` con `em.createNativeQuery(...)` + `Block.class` mapping
  - [ ] Sin `@Transactional` (vive en el service, no en el DAO)
- [ ] **§5** `BlockJdbcDao.java` borrado del repo
- [ ] **§6.a** `BlockJdbcDaoTest.java` renombrado a `BlockHibernateDaoTest.java`
- [ ] **§6.b** `TestConfiguration.java` migrada: `entityManagerFactory()` + `JpaTransactionManager` + `@EnableTransactionManagement`
- [ ] **§6.c** `populator.sql` con `ALTER SEQUENCE blocks_id_seq RESTART WITH 1000;` al final (mitigación PK clash)
- [ ] **§7.b** `logback-test.xml` con loggers de `org.hibernate.SQL` y `org.hibernate.orm.jdbc.bind` en DEBUG
- [ ] **§7.a** `mvn -pl persistence clean test` pasa todos los tests de `BlockHibernateDaoTest`
- [ ] **§7.c** `mvn -pl webapp jetty:run` arranca limpio (sin ALTER inesperados, sin doble bean `transactionManager`)
- [ ] **§7.d** Smoke test manual: crear rent + ver calendario funciona

---

## 9. Riesgos y rollback

### Si los tests de `BlockHibernateDaoTest` rompen

1. **PK clash entre `populator.sql` y la sequence** (síntoma: `IntegrityConstraintViolationException` con `unique constraint pk_blocks` en `testCreateBlockReturnsBlock`):
   - Fix rápido: agregar `ALTER SEQUENCE blocks_id_seq RESTART WITH 1000;` a `populator.sql` (ver §6.c).
   - Fix alternativo: cambiar `Block.id` a `@GeneratedValue(strategy = GenerationType.IDENTITY)` (sin `@SequenceGenerator`).

2. **`InaccessibleObjectException`** (síntoma: stack trace con `cannot make field accessible`):
   - El `--add-opens` no llegó al test runner. Verificar que `<argLine>` en `<configuration>` del `maven-surefire-plugin` está en el pom raíz `<pluginManagement>`, **y** que el módulo hijo no lo está pisando.
   - Comando para verificar: `mvn help:effective-pom -pl persistence | grep -A 5 surefire`.

3. **`NullPointerException` en `em.persist`**:
   - El `@PersistenceContext` no inyectó. Verificar que el `LocalContainerEntityManagerFactoryBean` está siendo creado por `TestConfiguration` y que `@ComponentScan("ar.edu.itba.paw.persistence")` cubre el paquete.

### Si la app no levanta (`mvn jetty:run`)

1. **`BeanDefinitionStoreException: Bean named 'transactionManager' is already defined`**:
   - No se borró el bean viejo `transactionManager(DataSource)` de `WebConfig`. Ver §1.f.

2. **`UnsatisfiedDependencyException` para `BlockDao`**:
   - El `BlockJdbcDao` viejo todavía tiene `@Repository` y hay dos candidatos. Borrar el archivo o quitar la anotación.

### Rollback completo

Si todo falla y se quiere volver al estado pre-migración:

```bash
git checkout HEAD~1 -- \
    pom.xml \
    persistence/pom.xml \
    webapp/pom.xml \
    models/src/main/java/ar/edu/itba/paw/models/Block.java \
    persistence/src/main/java/ar/edu/itba/paw/persistence/BlockHibernateDao.java \
    persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java \
    persistence/src/test/java/ar/edu/itba/paw/persistence/TestConfiguration.java \
    persistence/src/test/java/ar/edu/itba/paw/persistence/BlockHibernateDaoTest.java \
    persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJdbcDaoTest.java \
    persistence/src/test/resources/logback-test.xml \
    persistence/src/test/resources/populator.sql \
    webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java
```

> **Pre-flight obligatorio:** hacer la migración en **un único commit** atómico para que el rollback sea `git revert <sha>` limpio. No mezclar con otros cambios.
