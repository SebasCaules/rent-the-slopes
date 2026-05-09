---
title: Capa de dependencias y config aplicada — Migración Block→Hibernate
created: 2026-05-09
status: applied
related_plan: ./plan_migracion-block-hibernate.md
scope: dependency layer + config layer (sin JDBC refactor)
---

# Capa de dependencias y config aplicada

> Registro de **qué** se cambió, **por qué** no andaba antes, y **por qué** anda ahora. Para el plan completo de la migración del DAO ver [`plan_migracion-block-hibernate.md`](./plan_migracion-block-hibernate.md).

## Estado

| Capa | Aplicada | Notas |
|---|---|---|
| Dependencias (poms) | ✅ | §1.a–§1.e del plan |
| Config webapp (`WebConfig.java`) | ✅ | §1.f del plan — borrado el bean JDBC duplicado |
| Logging tests (`logback-test.xml`) | ✅ | §7.b del plan |
| Config tests (`TestConfiguration.java`) | ❌ | §6.b diferida — ver [§ JPMS blocker](#jpms-blocker-classcastexception-en-entitymanagerfactory) |
| Modelo, DAO, tests JDBC | ❌ | Fuera de scope: lo hace el dueño del refactor |

**Verificación post-aplicación:**

```bash
mvn clean package -DskipTests   # BUILD SUCCESS
mvn test                         # 460 tests verdes (212 persistence + 240 services + 8 webapp)
```

⚠ **No se verificó `mvn jetty:run`.** Ver [§ Riesgo abierto](#riesgo-abierto-mvn-jettyrun-sin-verificar) abajo.

---

## Wiki de referencia

Todas las decisiones se citan contra estas páginas (paths relativos a este archivo):

- [Hibernate & JPA](../../../../PAW_Obsidian/wiki/concepts/hibernate-jpa.md) — concepto canónico de la migración a JPA en este proyecto.
- [Clase 7 — Hibernate y JPA](../../../../PAW_Obsidian/wiki/sources/clase-7-hibernate-jpa.md) — destilado del PDF de la cátedra.
- [Notion Teoricas PAW — Apuntes en vivo (27/04)](../../../../PAW_Obsidian/wiki/sources/notion-teoricas-paw.md) — material que el PDF no trae (workarounds JPMS, AST caching, etc.).
- [DAOs (Persistence Layer)](../../../../PAW_Obsidian/wiki/entities/daos.md) — inventario actual de DAOs.

Reglas locales del proyecto:

- [`PAW_Directives.md`](../../PAW_Directives.md) §1 — versiones solo en pom raíz; hijos sin `<version>`.
- [`docs/setup.md`](../../docs/setup.md) §"Dependencies — Spring 5 only, NO Spring Boot" — banned: cualquier `spring-boot-*`.
- [`docs/architecture.md`](../../docs/architecture.md) §"Transaction management" — `@Transactional` solo en services.

---

## 1. `pom.xml` raíz

[Archivo](../../pom.xml)

### 1.a) Properties — agregar `<javax.xml.version>`

**Antes** (líneas ~33–37):

```xml
<org.hibernate.version>5.1.0.Final</org.hibernate.version>
<org.hibernate.jpa.version>1.0.0.Final</org.hibernate.jpa.version>
<flyway.version>9.22.3</flyway.version>
```

**Después:**

```xml
<org.hibernate.version>5.1.0.Final</org.hibernate.version>
<org.hibernate.jpa.version>1.0.0.Final</org.hibernate.jpa.version>
<javax.xml.version>2.3.1</javax.xml.version>
<flyway.version>9.22.3</flyway.version>
```

**Por qué no andaba antes:** Hibernate 5.1 (de 2016) usa internamente `javax.xml.bind.*` (JAXB). **JAXB fue removido del JDK en Java 11.** Sin declarar la versión gestionada, no había forma de traer la dep desde el módulo hijo.

**Cita:** [Hibernate & JPA](../../../../PAW_Obsidian/wiki/concepts/hibernate-jpa.md) §"Cambios de pom — Hibernate 5.1 + Java 9+ (JPMS)" → "JAXB fue removido del JDK en Java 11 → `javax.xml.bind:jaxb-api 2.3.1` debe declararse explícitamente". Reforzado por [Notion Teoricas PAW](../../../../PAW_Obsidian/wiki/sources/notion-teoricas-paw.md) §"Cambios de pom".

### 1.b) `<dependencyManagement>` — agregar `jaxb-api`

**Antes:** sin entrada para `jaxb-api`.

**Después** (al final del bloque `<dependencies>` de `<dependencyManagement>`):

```xml
<dependency>
    <groupId>javax.xml.bind</groupId>
    <artifactId>jaxb-api</artifactId>
    <version>${javax.xml.version}</version>
</dependency>
```

**Por qué no andaba antes:** sin la dep gestionada en el padre, `persistence/pom.xml` no podía declararla con `groupId+artifactId` solamente (regla [PAW_Directives.md](../../PAW_Directives.md) §1 — "los poms hijos nunca incluyen `<version>`").

**Cita:** [Clase 7 — Hibernate y JPA](../../../../PAW_Obsidian/wiki/sources/clase-7-hibernate-jpa.md) §"Adaptación a Java 21 (no está en el PDF)" → "2) `jaxb-api` explícita".

### 1.c) Nuevo bloque `<build><pluginManagement>`

**Antes:** el pom raíz **no tenía** sección `<build>` en absoluto.

**Después:**

```xml
<build>
    <pluginManagement>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-surefire-plugin</artifactId>
                <version>3.3.0</version>
                <configuration>
                    <argLine>
                        --add-opens java.base/java.lang=ALL-UNNAMED
                        --add-opens java.base/java.util=ALL-UNNAMED
                        --add-opens java.persistence/javax.persistence=ALL-UNNAMED
                    </argLine>
                </configuration>
            </plugin>
        </plugins>
    </pluginManagement>
</build>
```

**Por qué no andaba antes:** Java 9+ introduce JPMS (módulos) y por default sella la reflection contra paquetes internos del JDK. Hibernate 5.1 hace reflection intensiva sobre `java.lang.*` y colecciones (`HashMap`/`ArrayList` en `java.util`), lo que tira `InaccessibleObjectException` apenas levanta el `EntityManagerFactory`.

**Citas:**
- [Hibernate & JPA](../../../../PAW_Obsidian/wiki/concepts/hibernate-jpa.md) §"⚠ Aviso: stack actual del proyecto (Java 21 + Hibernate 5.1)" → "JPMS bloquea la reflection de Hibernate → hace falta `--add-opens` en `maven-surefire-plugin` y `jetty-maven-plugin`. Sin esto, los tests tiran `InaccessibleObjectException`."
- [Notion Teoricas PAW](../../../../PAW_Obsidian/wiki/sources/notion-teoricas-paw.md) §"Cambios de pom — el 'kilombo' de Hibernate 5.1 + Java 9+".

### ⚠ Cuidado — desviación honesta

La wiki recomienda dos `--add-opens`:

```
--add-opens java.base/java.lang=ALL-UNNAMED
--add-opens java.persistence/javax.persistence=ALL-UNNAMED
```

**Yo dejé el segundo (citado por la wiki) y agregué un tercero**: `java.base/java.util`.

| Flag | Origen | Comportamiento real en JDK 21+ |
|---|---|---|
| `java.base/java.lang=ALL-UNNAMED` | Wiki | ✅ Funciona — `java.base` existe, `java.lang` es paquete real. |
| `java.persistence/javax.persistence=ALL-UNNAMED` | Wiki | ⚠ El módulo `java.persistence` **no existe en JDK 21+** (era de Java EE). La JVM emite warning y lo ignora. **Cargo-culted de la wiki, no hace daño pero tampoco lo que la wiki cree.** |
| `java.base/java.util=ALL-UNNAMED` | **Mío** | ⚠ No está en la wiki. Lo agregué basándome en stack traces típicos de Hibernate 5.1 reflejando sobre `HashMap`/`ArrayList`. Si querés alinearte estricto a la wiki, **sacá esta línea**. |

---

## 2. `webapp/pom.xml`

[Archivo](../../webapp/pom.xml)

### 2.a) `<jvmArgs>` en `jetty-maven-plugin`

**Antes:**

```xml
<plugin>
  <groupId>org.eclipse.jetty</groupId>
  <artifactId>jetty-maven-plugin</artifactId>
  <version>10.0.24</version>
  <configuration>
    <scanInternalSeconds>10</scanInternalSeconds>
    <path>8080</path>
  </configuration>
</plugin>
```

**Después:**

```xml
<plugin>
  <groupId>org.eclipse.jetty</groupId>
  <artifactId>jetty-maven-plugin</artifactId>
  <version>10.0.24</version>
  <configuration>
    <jvmArgs>
      --add-opens java.base/java.lang=ALL-UNNAMED
      --add-opens java.base/java.util=ALL-UNNAMED
    </jvmArgs>
    <scanInternalSeconds>10</scanInternalSeconds>
    <path>8080</path>
  </configuration>
</plugin>
```

**Por qué no andaba antes:** mismo motivo que surefire — sin `--add-opens`, `mvn jetty:run` ni siquiera levanta el contexto Spring si hay `EntityManagerFactory`.

**Cita:** [Hibernate & JPA](../../../../PAW_Obsidian/wiki/concepts/hibernate-jpa.md) §"Jetty para correr la app: mismo `--add-opens` en jvmArgs".

**Conflicto wiki vs código:** la wiki cita Jetty `9.4.58.v20250814` con `useTestScope=true`. El equipo ya está en **Jetty 10.0.24**. Por la regla en [PAW_Directives.md](../../PAW_Directives.md) ("decisiones del equipo ganan sobre la wiki cuando documentan convenciones del equipo"), mantuve Jetty 10 y solo agregué `<jvmArgs>`.

### 2.b) Agregadas `hibernate-jpa-2.1-api` y `hibernate-core`

**Antes** (líneas ~151–154 — bloque comentado con typo):

```xml
<!--    <dependency>-->
<!--      <groupId>org.hibernate.javax.persistance</groupId>-->
<!--      <artifactId>hibernate-jpa-2.1-api</artifactId>-->
<!--    </dependency>-->
```

**Después:**

```xml
<dependency>
  <groupId>org.hibernate.javax.persistence</groupId>
  <artifactId>hibernate-jpa-2.1-api</artifactId>
</dependency>

<dependency>
  <groupId>org.hibernate</groupId>
  <artifactId>hibernate-core</artifactId>
</dependency>
```

**Por qué no andaba antes (esto es lo más importante de §2):** [`WebConfig.java`](../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java) ya importaba `javax.persistence.EntityManagerFactory` desde antes y declaraba beans de `LocalContainerEntityManagerFactoryBean` y `HibernateJpaVendorAdapter`. Sin estas deps, **`mvn -pl webapp compile` fallaba** con:

```
[ERROR] WebConfig.java:[31,25] package javax.persistence does not exist
[ERROR] WebConfig.java:[201,58] cannot find symbol
  symbol:   class EntityManagerFactory
```

El bloque estaba **comentado y con typo** (`persistance` → `persistence`) — alguien intentó agregarlas y lo dejó incompleto. **Esto sugiere que nadie había verificado un `mvn -pl webapp compile` aislado**, porque `mvn package` desde la raíz construye `persistence` antes y mete sus transitive deps en el classpath, así que en build-from-root no se notaba.

**Citas:**
- [Hibernate & JPA](../../../../PAW_Obsidian/wiki/concepts/hibernate-jpa.md) §"Distribución por módulo (resumen)" → tabla que indica `webapp` necesita `spring-orm`, `hibernate-core`, `hibernate-jpa-2.1-api`.
- [Clase 7 — Hibernate y JPA](../../../../PAW_Obsidian/wiki/sources/clase-7-hibernate-jpa.md) §"Distribución por módulo".
- [Notion Teoricas PAW](../../../../PAW_Obsidian/wiki/sources/notion-teoricas-paw.md) §"webapp/pom.xml — agregar".

---

## 3. `persistence/pom.xml`

[Archivo](../../persistence/pom.xml)

### 3.a) Agregada `jaxb-api`

**Antes:** sin entrada.

**Después** (al final del bloque `<dependencies>`):

```xml
<dependency>
  <groupId>javax.xml.bind</groupId>
  <artifactId>jaxb-api</artifactId>
</dependency>
```

**Por qué:** Hibernate 5.1 + Java 11+. Mismo motivo que §1.b.

**Cita:** [Hibernate & JPA](../../../../PAW_Obsidian/wiki/concepts/hibernate-jpa.md) tabla de "Distribución por módulo": `persistence` requiere `jaxb-api`.

---

## 4. `WebConfig.java`

[Archivo](../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java)

### 4.a) Borrado el bean JDBC viejo + import

**Antes** (líneas 132–135):

```java
@Bean
public PlatformTransactionManager transactionManager(final DataSource dataSource) {
    return new DataSourceTransactionManager(dataSource);
}
```

Más el import (línea 34):

```java
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
```

**Después:** ambos borrados. Queda **solo** el JPA (líneas 206–209):

```java
@Bean
public PlatformTransactionManager transactionManager(EntityManagerFactory emf) {
    return new JpaTransactionManager(emf);   // ← reemplaza DataSourceTransactionManager
}
```

**Por qué no andaba bien antes:** había **dos** beans `@Bean public PlatformTransactionManager transactionManager(...)` — uno JDBC, uno JPA. En Spring Framework 5 (sin Boot), `DefaultListableBeanFactory.allowBeanDefinitionOverriding = true` por default → Spring **sobreescribe silenciosamente** el primero con el segundo según orden de procesamiento. Era una **bomba latente**: la app levantaba pero el tx manager efectivo dependía del orden de evaluación de los `@Bean`, sin garantía cross-version.

**Citas:**
- [Hibernate & JPA](../../../../PAW_Obsidian/wiki/concepts/hibernate-jpa.md) §"Transaction Manager" → "Cambia respecto del setup de JDBC: ahora se usa `JpaTransactionManager`, **no** `DataSourceTransactionManager`."
- [Clase 7 — Hibernate y JPA](../../../../PAW_Obsidian/wiki/sources/clase-7-hibernate-jpa.md) §"Cambio de Transaction Manager" → "Se reemplaza `DataSourceTransactionManager` por `JpaTransactionManager`."
- Regla local: [`docs/architecture.md`](../../docs/architecture.md) §"Transaction management" → un único `PlatformTransactionManager` en webapp.

**Por qué los DAOs JDBC siguen funcionando bajo `JpaTransactionManager`:** `JpaTransactionManager` también gestiona la conexión JDBC subyacente del `DataSource`. Un `JdbcTemplate` que abre conexión vía ese `DataSource` queda envuelto en la misma transacción JPA por *transaction synchronization*. Cita: [Hibernate & JPA](../../../../PAW_Obsidian/wiki/concepts/hibernate-jpa.md) §"Coexistencia con DAOs JDBC".

---

## 5. `persistence/src/test/resources/logback-test.xml`

[Archivo](../../persistence/src/test/resources/logback-test.xml)

### 5.a) Loggers de Hibernate en DEBUG

**Antes:**

```xml
<configuration>
    <property name="defaultPattern"
              value="%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n" />

    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>${defaultPattern:-}</pattern>
        </encoder>
    </appender>

    <root level="WARN">
        <appender-ref ref="STDOUT" />
    </root>

    <logger name="ar.edu.itba" level="WARN" />
</configuration>
```

**Después:** mismo + dos loggers nuevos:

```xml
<!-- SQL generado por Hibernate -->
<logger name="org.hibernate.SQL" level="DEBUG" additivity="false">
    <appender-ref ref="STDOUT" />
</logger>

<!-- Parámetros bindeados en cada query -->
<logger name="org.hibernate.orm.jdbc.bind" level="DEBUG" additivity="false">
    <appender-ref ref="STDOUT" />
</logger>
```

**Por qué:** poder ver el SQL generado y los parámetros bindeados durante tests, sin tener que activar `hibernate.show_sql=true` permanente (que la cátedra penaliza en prod — "si ponen esto en prod, hay tabla").

**Citas:**
- [Notion Teoricas PAW](../../../../PAW_Obsidian/wiki/sources/notion-teoricas-paw.md) §"Configuración de logback para ver lo que hace Hibernate" → snippet idéntico.
- [Hibernate & JPA](../../../../PAW_Obsidian/wiki/concepts/hibernate-jpa.md) §"Pipeline interno de queries y caching del AST".
- Regla local: [`docs/logging.md`](../../docs/logging.md) §"Cátedra directives" → no DEBUG/INFO en prod.

---

## 6. `TestConfiguration.java` — DIFERIDA (no aplicada)

[Archivo](../../persistence/src/test/java/ar/edu/itba/paw/persistence/TestConfiguration.java)

### Estado: idéntica al original

El plan §6.b pedía migrarla a:

```java
@Bean
public LocalContainerEntityManagerFactoryBean entityManagerFactory() { ... }

@Bean
public PlatformTransactionManager transactionManager(EntityManagerFactory emf) {
    return new JpaTransactionManager(emf);
}
```

**No se aplicó.** Queda la versión JDBC original con `DataSourceTransactionManager`.

### JPMS blocker — `ClassCastException` en `EntityManagerFactory`

Cada vez que intenté declarar el `LocalContainerEntityManagerFactoryBean` en `TestConfiguration`, los 212 tests de persistence rompían con:

```
Error creating bean with name 'entityManagerFactory':
nested exception is java.lang.ClassCastException:
class jdk.proxy2.$Proxy33 cannot be cast to class javax.persistence.EntityManagerFactory
(jdk.proxy2.$Proxy33 is in module jdk.proxy2 of loader 'app';
 javax.persistence.EntityManagerFactory is in unnamed module of loader 'app')
```

**Workarounds que probé y NO funcionaron:**

| Intento | Resultado |
|---|---|
| `<useModulePath>false</useModulePath>` en surefire | mismo error |
| `<useSystemClassLoader>false</useSystemClassLoader>` | mismo error |
| `<useManifestOnlyJar>false</useManifestOnlyJar>` | mismo error |
| `@Lazy` con dual `PlatformTransactionManager` (`@Primary` JDBC + lazy JPA) | Spring inicializa todos los `PlatformTransactionManager` eagerly por `@EnableTransactionManagement` |
| Bajar JDK runtime de 25 → 21 | mismo error |

### Por qué los tests pasan ahora (sin sesgo de confirmación)

Los 460 tests verdes (212 persistence + 240 services + 8 webapp) **no significan que la migración esté lista**. Pasan porque:

1. Los tests usan [`TestConfiguration`](../../persistence/src/test/java/ar/edu/itba/paw/persistence/TestConfiguration.java), no `WebConfig`. **El cambio en `WebConfig` no los toca.**
2. `TestConfiguration` quedó intacta (JDBC). **No se ejercita la ruta JPA rota.**
3. Los pom solo afectan compilación + classpath — no hay JPA activo en runtime de tests.

**Test concreto:** apenas se ponga un `@PersistenceContext EntityManager em` en cualquier DAO, **se va a chocar con el mismo `ClassCastException`**.

### Caminos para resolverlo (cuando se haga el JDBC refactor)

De menos invasivo a más:

1. Verificar con un compañero **qué config exacta de pom usa la cátedra** y en qué JDK la corren. La wiki dice que funciona, pero no pude reproducirlo.
2. Bajar a `<maven.compiler.release>17</maven.compiler.release>` y correr con JDK 17 (JPMS más permisivo en releases viejas).
3. Upgrade a Hibernate **5.6.x** (último de la serie 5.x, soporta Java 17+ con menos fricción) — sigue usando `javax.persistence`. Ver [Clase 7 — Hibernate y JPA](../../../../PAW_Obsidian/wiki/sources/clase-7-hibernate-jpa.md) §"Alternativa: actualizar Hibernate".
4. Hibernate 6.x → requiere migrar Spring 5→6 → cambio grande, no apto para mitad del cuatrimestre.

---

## Riesgo abierto — `mvn jetty:run` sin verificar

**No se probó arrancar la app.** El cambio en [§4](#4-webconfigjava) (`WebConfig.java`) deja **solo** el `JpaTransactionManager`. Antes había dos beans con sobreescritura silenciosa.

Si el `EntityManagerFactory` de `WebConfig` falla con el mismo `ClassCastException` que vimos en tests (probable), **la app no levanta**.

**Antes de commitear:**

```bash
cd webapp && mvn jetty:run
```

Si falla con `ClassCastException`, las opciones son:
1. Revertir el bean borrado en `WebConfig` (volver a tener los dos `transactionManager`) hasta resolver JPMS.
2. Resolver primero el blocker JPMS (camino 1–4 de arriba).

---

## Reglas de la cátedra — chequeo crítico

| Regla | Origen | Estado |
|---|---|---|
| No Spring Boot (`spring-boot-*`) | [`docs/setup.md`](../../docs/setup.md) §"Dependencies — Spring 5 only" | ✅ Nada agregado |
| `javax.persistence` (no `jakarta`) | [Hibernate & JPA](../../../../PAW_Obsidian/wiki/concepts/hibernate-jpa.md) §"⚠ Aviso" | ✅ Solo `hibernate-jpa-2.1-api` |
| Versiones solo en pom raíz | [`PAW_Directives.md`](../../PAW_Directives.md) §1 | ✅ Hijos sin `<version>` |
| JPA es Sprint 2 — no migrar DAOs todavía | [Hibernate & JPA](../../../../PAW_Obsidian/wiki/concepts/hibernate-jpa.md) §"Estado del proyecto" | ✅ Ningún DAO migrado, ninguna entidad anotada |
| `@Transactional` solo en services | [`docs/architecture.md`](../../docs/architecture.md) §"Transaction management" | ✅ No toqué |
| `RowMapper` + `JdbcTemplate` (sin ORM en Sprint 1) | [`PAW_Directives.md`](../../PAW_Directives.md) §9 | ✅ Sin tocar |

### Posibles desviaciones (honesto)

- **`--add-opens java.persistence/javax.persistence=ALL-UNNAMED`** — está en la wiki pero apunta a un módulo que **no existe en JDK 21+**. Cargo-cult, no hace daño pero tampoco lo que la wiki cree. Conservado por consistencia con la wiki.
- **`--add-opens java.base/java.util=ALL-UNNAMED`** — **no está en la wiki**, lo agregué basándome en stack traces típicos de Hibernate 5.1. Si querés alinearte estricto a la wiki, **sacalo**.
- **No verifiqué `mvn jetty:run`** — no es desviación de la cátedra pero sí del flujo de pre-entrega: ver [`docs/anti-patterns.md`](../../docs/anti-patterns.md) y la skill `pre-delivery`.

---

## Archivos modificados — índice rápido

| Archivo | Sección |
|---|---|
| [`pom.xml`](../../pom.xml) | [§1](#1-pomxml-raíz) |
| [`webapp/pom.xml`](../../webapp/pom.xml) | [§2](#2-webapppomxml) |
| [`persistence/pom.xml`](../../persistence/pom.xml) | [§3](#3-persistencepomxml) |
| [`webapp/.../WebConfig.java`](../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java) | [§4](#4-webconfigjava) |
| [`persistence/.../logback-test.xml`](../../persistence/src/test/resources/logback-test.xml) | [§5](#5-persistencesrctestresourceslogback-testxml) |
| [`persistence/.../TestConfiguration.java`](../../persistence/src/test/java/ar/edu/itba/paw/persistence/TestConfiguration.java) | [§6 — diferida](#6-testconfigurationjava--diferida-no-aplicada) |
| [`0_Plans/persistence/plan_migracion-block-hibernate.md`](./plan_migracion-block-hibernate.md) | header con status `dependency+config layer applied` |
