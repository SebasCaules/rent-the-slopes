# PAW — Buenas Prácticas para Claude Code
> Proyecto de Aplicaciones Web · ITBA  
> Referencia canónica. Leer antes de escribir cualquier línea de código.

> **⚠️ Estado actual (2026-07) — leer esto primero.** Este documento es la **canónica de Sprint 1/2** (Spring MVC + JSP + `JdbcTemplate`) y **algunas partes quedaron desactualizadas** respecto del código actual:
> - **Persistencia → JPA/Hibernate.** El proyecto migró de Spring JDBC a **JPA/Hibernate**: los DAOs son `*JpaDao` (`EntityManager` + JPQL/Criteria), con `OpenEntityManagerInViewFilter` y paginación **1+1** (native query de ids → JPQL `WHERE id IN (:ids)` con `JOIN FETCH`). La **§7 (Spring JDBC)** y la regla "No ORM" quedan como **referencia histórica de Sprint 1**, no como estado actual. Ver la clase 7 (Hibernate/JPA).
> - **Entrega final → API REST + SPA.** La final reemplaza JSP por una **API REST (Jersey/JAX-RS) + SPA React**. **Entrar por [`0_Plans/rest-migration/PLAN_MAESTRO.md`](0_Plans/rest-migration/PLAN_MAESTRO.md)**: es el checklist único de todo lo que falta, con las guidelines duras inline y el estado verificado. Los docs de `0_Plans/rest-migration/final/` son su material de referencia — el contrato/SSOT es [`final/00-decisiones-y-convenciones.md`](0_Plans/rest-migration/final/00-decisiones-y-convenciones.md) (donde viven las respuestas a las 14 preguntas que **ya se cerraron** con los profes) y el texto literal de cada paso está en el runbook [`05`](0_Plans/rest-migration/final/05-execution-runbook.md). El diseño previo y los docs absorbidos por el maestro quedaron archivados en `0_Plans/legacy-plans/rest-migration/`. **Estado (2026-07-26):** la SPA (módulo Maven `frontend/`) está **completa y verde** (36 pantallas, 1058 tests en 122 archivos); el **backend REST está en 0 %** y es todo lo que falta; el JSP sigue sirviendo la demo (`main` todavía tiene el `DispatcherServlet`, y la copia congelada está en la rama `legacy-jsp`).

---

## 1. ESTRUCTURA DEL PROYECTO MAVEN

### Cómo se genera el proyecto (orden obligatorio)

```bash
# 1. Pom padre
mvn archetype:generate -DarchetypeGroupId=org.codehaus.mojo.archetypes \
    -DarchetypeArtifactId=pom-root

# 2. Módulo webapp
mvn archetype:generate -DarchetypeGroupId=org.apache.maven.archetypes \
    -DarchetypeArtifactId=maven-archetype-webapp

# 3. Módulos quickstart — repetir para: services, persistence, interfaces, model
mvn archetype:generate -DarchetypeGroupId=org.apache.maven.archetypes \
    -DarchetypeArtifactId=maven-archetype-quickstart
```

Después de cada cambio en poms: `mvn eclipse:eclipse` y refrescar en Eclipse.

### Módulos y arquetipos

```
(raíz)        → pom-root                    → pom padre, solo gestión de versiones
model         → maven-archetype-quickstart  → POJOs / entidades de dominio
interfaces    → maven-archetype-quickstart  → interfaces UserService, UserDao, etc.
services      → maven-archetype-quickstart  → implementaciones @Service
persistence   → maven-archetype-quickstart  → implementaciones @Repository (JDBC)
webapp        → maven-archetype-webapp      → @Controller, JSPs, WebConfig, web.xml
```

### Dependencias entre módulos

```xml
<!-- interfaces/pom.xml: depende de model -->
<dependency>
  <groupId>ar.edu.itba.paw</groupId>
  <artifactId>model</artifactId>
  <version>${parent.version}</version>
</dependency>

<!-- services/pom.xml: depende de interfaces -->
<dependency>
  <groupId>ar.edu.itba.paw</groupId>
  <artifactId>interfaces</artifactId>
  <version>${parent.version}</version>
</dependency>

<!-- webapp/pom.xml: interfaces en compile, services en runtime -->
<dependency>
  <groupId>ar.edu.itba.paw</groupId>
  <artifactId>interfaces</artifactId>
  <version>${parent.version}</version>
</dependency>
<dependency>
  <groupId>ar.edu.itba.paw</groupId>
  <artifactId>services</artifactId>
  <version>${parent.version}</version>
  <scope>runtime</scope>
</dependency>
```

> ⚠️ El `scope runtime` de services en webapp es **intencional y obligatorio**. Eclipse compila igual (no entiende de scopes), pero `mvn clean compile` falla si se usa `new UserServiceImpl()` directamente — forzando el uso de inyección de dependencias.

### Regla de versiones

- **Todas** las versiones se declaran en el pom padre en `<properties>` + `<dependencyManagement>`.
- Los poms hijos **nunca** incluyen `<version>`. Solo `groupId` + `artifactId`.

```xml
<!-- pom padre: <properties> -->
<org.springframework.version>5.3.33</org.springframework.version>
<org.postgresql.version>42.2.5</org.postgresql.version>
<mockito.version>2.25.1</mockito.version>
<org.hsqldb.version>2.3.1</org.hsqldb.version>
<javax.validation-api.version>2.0.1.Final</javax.validation-api.version>
<org.hibernate.validator>6.2.4.Final</org.hibernate.validator>
<servlet-api.version>2.5</servlet-api.version>
<jstl.version>1.2</jstl.version>
```

### Todas las dependencias del pom padre (`<dependencyManagement>`)

```xml
<!-- Spring -->
<dependency>
  <groupId>org.springframework</groupId>
  <artifactId>spring-webmvc</artifactId>
  <version>${org.springframework.version}</version>
</dependency>
<dependency>
  <groupId>org.springframework</groupId>
  <artifactId>spring-jdbc</artifactId>
  <version>${org.springframework.version}</version>
</dependency>
<dependency>
  <groupId>org.springframework</groupId>
  <artifactId>spring-test</artifactId>
  <version>${org.springframework.version}</version>
  <scope>test</scope>
</dependency>

<!-- Servlet / JSTL -->
<dependency>
  <groupId>javax.servlet</groupId>
  <artifactId>servlet-api</artifactId>
  <version>${servlet-api.version}</version>
  <scope>provided</scope>
</dependency>
<dependency>
  <groupId>javax.servlet</groupId>
  <artifactId>jstl</artifactId>
  <version>${jstl.version}</version>
</dependency>

<!-- Base de datos -->
<dependency>
  <groupId>org.postgresql</groupId>
  <artifactId>postgresql</artifactId>
  <version>${org.postgresql.version}</version>
</dependency>
<dependency>
  <groupId>org.hsqldb</groupId>
  <artifactId>hsqldb</artifactId>
  <version>${org.hsqldb.version}</version>
  <scope>test</scope>
</dependency>

<!-- Validación JSR-303 -->
<dependency>
  <groupId>javax.validation</groupId>
  <artifactId>validation-api</artifactId>
  <version>${javax.validation-api.version}</version>
</dependency>
<dependency>
  <groupId>org.hibernate</groupId>
  <artifactId>hibernate-validator</artifactId>
  <version>${org.hibernate.validator}</version>
</dependency>

<!-- Testing -->
<dependency>
  <groupId>org.mockito</groupId>
  <artifactId>mockito-core</artifactId>
  <version>${mockito.version}</version>
  <scope>test</scope>
</dependency>
```

### Scopes resumen

| Dependencia | Scope | Motivo |
|---|---|---|
| `services` en `webapp` | `runtime` | En el WAR pero no en classpath de compilación. Fuerza DI. |
| `servlet-api` | `provided` | El servidor de aplicaciones ya lo provee |
| `spring-test`, `hsqldb`, `mockito-core` | `test` | Solo en tests |
| Todo lo demás | (default = compile) | Disponible en compilación y runtime |

---

## 2. CONFIGURACIÓN SPRING

### WebConfig — clase completa

```java
@EnableWebMvc
@ComponentScan({
  "ar.edu.itba.paw.webapp.controller",
  "ar.edu.itba.paw.service",
  "ar.edu.itba.paw.persistence"
})
@Configuration
public class WebConfig {

  // --- Vista ---
  @Bean
  public ViewResolver viewResolver() {
    InternalResourceViewResolver vr = new InternalResourceViewResolver();
    vr.setViewClass(JstlView.class);
    vr.setPrefix("/WEB-INF/jsp/");
    vr.setSuffix(".jsp");
    return vr;
  }

  // --- Base de datos ---
  @Bean
  public DataSource dataSource() {
    SimpleDriverDataSource ds = new SimpleDriverDataSource();
    ds.setDriverClass(org.postgresql.Driver.class);
    ds.setUrl("jdbc:postgresql://localhost/paw");
    ds.setUsername("root");
    ds.setPassword("root");
    return ds;
  }

  // --- Mensajes i18n + mensajes de validación ---
  @Bean
  public MessageSource messageSource() {
    ReloadableResourceBundleMessageSource ms =
        new ReloadableResourceBundleMessageSource();
    ms.setBasename("classpath:i18n/messages");
    ms.setDefaultEncoding(StandardCharsets.UTF_8.displayName());
    ms.setCacheSeconds(5);
    return ms;
  }

  // --- Inicializar schema al arrancar la app ---
  @Value("classpath:schema.sql")
  private Resource schemaSql;

  @Bean
  public DataSourceInitializer dataSourceInitializer(DataSource ds) {
    DataSourceInitializer dsi = new DataSourceInitializer();
    dsi.setDataSource(ds);
    dsi.setDatabasePopulator(databasePopulator());
    return dsi;
  }

  private DatabasePopulator databasePopulator() {
    ResourceDatabasePopulator dbp = new ResourceDatabasePopulator();
    dbp.addScript(schemaSql);
    return dbp;
  }
}
```

> El `@ComponentScan` debe incluir los tres paquetes. Sin `"ar.edu.itba.paw.service"` y `"ar.edu.itba.paw.persistence"` Spring no encuentra los beans y la inyección falla en runtime.

### web.xml — estructura completa y correcta

```xml
<web-app id="PAW" version="2.4"
  xmlns="http://java.sun.com/xml/ns/j2ee"
  xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="http://java.sun.com/xml/ns/j2ee
    http://java.sun.com/xml/ns/j2ee/web-app_2_4.xsd">

  <display-name>PAW Application</display-name>

  <!-- Contexto raíz: necesario para que ContextLoaderListener levante Spring -->
  <context-param>
    <param-name>contextClass</param-name>
    <param-value>
      org.springframework.web.context.support.AnnotationConfigWebApplicationContext
    </param-value>
  </context-param>
  <context-param>
    <param-name>contextConfigLocation</param-name>
    <param-value>ar.edu.itba.paw.webapp.config.WebConfig</param-value>
  </context-param>

  <!-- Inicializa el contexto de Spring al deploy; lo destruye al undeploy -->
  <listener>
    <listener-class>
      org.springframework.web.context.ContextLoaderListener
    </listener-class>
  </listener>

  <!-- Front Controller de Spring MVC -->
  <servlet>
    <servlet-name>dispatcher</servlet-name>
    <servlet-class>
      org.springframework.web.servlet.DispatcherServlet
    </servlet-class>
    <!-- El servlet también necesita saber que la config es por anotaciones -->
    <init-param>
      <param-name>contextClass</param-name>
      <param-value>
        org.springframework.web.context.support.AnnotationConfigWebApplicationContext
      </param-value>
    </init-param>
    <load-on-startup>1</load-on-startup>
  </servlet>
  <servlet-mapping>
    <servlet-name>dispatcher</servlet-name>
    <url-pattern>/</url-pattern>
  </servlet-mapping>
</web-app>
```

> ⚠️ El `contextClass` aparece **dos veces**: una en `<context-param>` (para el listener raíz) y otra en `<init-param>` dentro del `<servlet>` (para el DispatcherServlet). Ambas son necesarias.  
> ⚠️ El web.xml por defecto usa DTD 2.3 — siempre reemplazarlo por la versión 2.4 con XML Schema.

### Ubicación de archivos

```
src/main/webapp/WEB-INF/jsp/        ← todas las vistas .jsp
src/main/webapp/css/                ← hojas de estilo
src/main/webapp/js/                 ← scripts
src/main/resources/schema.sql       ← schema PostgreSQL (producción)
src/main/resources/i18n/messages.properties  ← mensajes default
src/test/resources/schema.sql       ← schema HSQLDB (tests)
```

---

## 3. INYECCIÓN DE DEPENDENCIAS

### Estereotipos por módulo

| Anotación | Módulo | Uso |
|---|---|---|
| `@Controller` | webapp | Controllers de Spring MVC |
| `@Service` | services | Implementaciones de servicio |
| `@Repository` | persistence | Implementaciones de DAO |
| `@Configuration` | webapp / persistence | Clases de configuración |

> Para que `@Service` y `@Repository` funcionen, el módulo debe tener `spring-context` disponible. Es transitivo de `spring-webmvc`, pero si el módulo no depende de webapp hay que declararlo explícitamente en su pom.

### Regla fundamental

**NUNCA** instanciar dependencias con `new` dentro de controllers o servicios.

```java
// ❌ MAL — Eclipse compila, pero mvn clean compile falla (scope runtime)
private UserService us = new UserServiceImpl();

// ✅ BIEN
@Autowired
private UserService us;
```

### Conflictos de beans (múltiples implementaciones del mismo tipo)

```java
// Opción 1: marcar la implementación preferida con @Primary
@Primary
@Service
public class UserServiceImpl implements UserService { ... }

// Opción 2: elegir con @Qualifier en el punto de inyección
@Autowired
@Qualifier("anotherUserServiceImpl")   // nombre autogenerado = clase en camelCase
private UserService us;

// Opción 3: nombre semántico explícito
@Service("myUserService")
public class UserServiceImpl implements UserService { ... }

@Autowired
@Qualifier("myUserService")
private UserService us;
```

### @Autowired en constructor de DAO

```java
@Autowired
public UserJdbcDao(final DataSource ds) {
    jdbcTemplate = new JdbcTemplate(ds);
    jdbcInsert   = new SimpleJdbcInsert(jdbcTemplate)
        .withTableName("users")
        .usingGeneratedKeyColumns("userid");
}
```

---

## 4. CONTROLLERS

### Estructura completa

```java
@Controller
public class UserController {

  @Autowired
  private UserService us;

  // Se ejecuta antes de CADA request mapeado en este controller.
  // Uso típico: adjuntar datos del usuario logueado al modelo.
  @ModelAttribute("loggedUserId")
  public Integer loggedUser(final HttpSession session) {
    return (Integer) session.getAttribute(LOGGED_USER_ID);
  }

  // GET / — muestra el formulario vacío
  @RequestMapping("/")
  public ModelAndView index(
      @ModelAttribute("registerForm") final UserForm form) {
    return new ModelAndView("index");
  }

  // POST /create — procesa el formulario
  @RequestMapping(value = "/create", method = { RequestMethod.POST })
  public ModelAndView create(
      @Valid @ModelAttribute("registerForm") final UserForm form,
      final BindingResult errors) {   // ← SIEMPRE justo después de @Valid
    if (errors.hasErrors()) {
      return index(form);   // volver al formulario conservando los errores
    }
    final User u = us.create(form.getUsername(), form.getPassword());
    return new ModelAndView("redirect:/user?userId=" + u.getId());
  }

  // GET /user?userId=5
  @RequestMapping("/user")
  public ModelAndView getUser(
      @RequestParam(value = "userId", required = true) final int userId) {
    final ModelAndView mav = new ModelAndView("user");
    mav.addObject("user", us.findById(userId));
    return mav;
  }

  // GET /user/5
  @RequestMapping("/user/{userId}")
  public ModelAndView getUserByPath(
      @PathVariable("userId") final int userId) {
    final ModelAndView mav = new ModelAndView("user");
    mav.addObject("user", us.findById(userId));
    return mav;
  }
}
```

### Parámetros de request — referencia rápida

| Anotación | Declaración | Ejemplo de URL |
|---|---|---|
| `@RequestParam` obligatorio | `@RequestParam(value="id", required=true) int id` | `/user?id=5` |
| `@RequestParam` opcional | `@RequestParam(value="page", required=false, defaultValue="1") int page` | `/list` o `/list?page=2` |
| `@PathVariable` | `@PathVariable("id") int id` + `@RequestMapping("/user/{id}")` | `/user/5` |
| `@ModelAttribute` | `@ModelAttribute("form") UserForm form` | (body del POST) |
| `@Valid` + `BindingResult` | `@Valid @ModelAttribute("form") UserForm form, BindingResult errors` | (body del POST) |

> ⚠️ Spring convierte automáticamente entre tipos estándar (`int`, `long`, `String`, etc.) en `@RequestParam` y `@PathVariable`.  
> ⚠️ `BindingResult` debe ser el parámetro **inmediatamente siguiente** a `@Valid`. Cualquier otro orden lanza excepción.

### Redirect post-procesamiento (patrón PRG)

```java
// Siempre redirigir después de un POST exitoso
return new ModelAndView("redirect:/user?userId=" + u.getId());
```

---

## 5. VALIDACIÓN DE FORMULARIOS (JSR-303)

### Dependencias en pom de `webapp`

```xml
<dependency>
  <groupId>javax.validation</groupId>
  <artifactId>validation-api</artifactId>
</dependency>
<dependency>
  <groupId>org.hibernate</groupId>
  <artifactId>hibernate-validator</artifactId>
</dependency>
```

### Form Objects

- Crear un POJO por formulario en `ar.edu.itba.paw.webapp.form`.
- **No reutilizar las entidades del modelo** (`User`, etc.).
- Getters y setters obligatorios (convención JavaBean).

```java
public class UserForm {

  @Size(min = 6, max = 100)
  @Pattern(regexp = "[a-zA-Z0-9]+")
  private String username;

  @Size(min = 6, max = 100)
  private String password;

  @Size(min = 6, max = 100)
  private String repeatPassword;

  // getters y setters de todos los campos
}
```

### Mensajes de validación personalizados

Archivo: `src/main/resources/i18n/messages.properties`

```properties
# Genérico: aplica a TODOS los campos con @Size en cualquier form
# {0}=nombre del campo, {1}=max, {2}=min
Size=El campo debe tener entre {2} y {1} caracteres

# Específico: solo @Pattern en UserForm.username
# Formato: AnnotationName.formObjectName.fieldName
Pattern.UserForm.username=Solo letras y números

# Mensajes de vista (usados con <spring:message>)
user.greeting=Hola {0}!
user.id=Tu ID es {0}
```

Jerarquía de resolución (de más específico a más general):
```
Pattern.UserForm.username  →  Pattern.username  →  Pattern.String  →  Pattern
```

Archivos por locale (Spring busca el más específico disponible):
```
messages_en_US.properties  →  messages_en.properties  →  messages.properties
```

---

## 6. VISTAS: JSP + JSTL

### Regla absoluta

**NUNCA** usar scriptlets (`<% %>`) ni expresiones Java (`<%= %>`) en JSPs. **Solo JSTL + Expression Language (`${...}`).**

### Taglibs — declarar siempre al inicio del archivo

```jsp
<%@ taglib prefix="c"      uri="http://java.sun.com/jstl/core_rt" %>
<%@ taglib prefix="spring"  uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form"    uri="http://www.springframework.org/tags/form" %>
```

### Recursos estáticos — siempre con `<c:url>`

```jsp
<%-- ❌ MAL: rompe cuando la app no está en el root context --%>
<link rel="stylesheet" href="/css/style.css" />

<%-- ✅ BIEN: respeta el context path --%>
<c:url value="/css/style.css" var="cssPath" />
<link rel="stylesheet" href="${cssPath}" />

<%-- O inline --%>
<link rel="stylesheet" href="<c:url value='/css/style.css'/>" />
```

### Tags JSTL Core

```jsp
<%-- Salida con escape XSS automático y valor por defecto --%>
<c:out value="${user.name}" default="visita" />

<%-- Condicional simple (no tiene else — usar c:choose para eso) --%>
<c:if test="${user.age >= 18}">
  <p>Mayor de edad</p>
</c:if>

<%-- Switch/case --%>
<c:choose>
  <c:when test="${score == 1}">Malo</c:when>
  <c:when test="${score == 2}">Regular</c:when>
  <c:otherwise>Desconocido</c:otherwise>
</c:choose>

<%-- Iteración sobre colección --%>
<c:forEach var="user" items="${users}">
  <li><c:out value="${user.name}" /></li>
</c:forEach>

<%-- Variable en scope (default=page; otros: request, session, application) --%>
<c:set var="inc" value="${x + 1}" scope="session" />

<%-- Generar URL con context path y parámetros --%>
<c:url value="/user" var="userUrl">
  <c:param name="userId" value="${user.id}" />
</c:url>
<a href="${userUrl}">Ver usuario</a>

<%-- Mensaje i18n con argumentos posicionales --%>
<spring:message code="user.greeting" arguments="${user.username}" />
```

### Formularios con Spring Form Taglib

```jsp
<%-- Generar la URL del action con context path --%>
<c:url value="/create" var="postPath" />

<form:form modelAttribute="registerForm" action="${postPath}" method="post">
  <div>
    <form:label path="username">Username:</form:label>
    <form:input type="text" path="username" />
    <%-- element="p" define el tag HTML que envuelve el mensaje de error --%>
    <form:errors path="username" cssClass="formError" element="p" />
  </div>
  <div>
    <form:label path="password">Password:</form:label>
    <form:input type="password" path="password" />
    <form:errors path="password" cssClass="formError" element="p" />
  </div>
  <div>
    <form:label path="repeatPassword">Repetir password:</form:label>
    <form:input type="password" path="repeatPassword" />
    <form:errors path="repeatPassword" cssClass="formError" element="p" />
  </div>
  <input type="submit" value="Registrar" />
</form:form>
```

> El `modelAttribute` de `<form:form>` debe coincidir **exactamente** con el nombre en `@ModelAttribute` del controller.

---

## 7. PERSISTENCIA CON SPRING JDBC

> ⚠️ **Sprint 1 — superado.** El proyecto usa **JPA/Hibernate** (`*JpaDao` + `EntityManager`, JPQL/Criteria, `OpenEntityManagerInViewFilter`, paginación 1+1). Esta sección queda como **referencia histórica**; ver la nota "Estado actual" al inicio y la clase 7 (Hibernate/JPA).

### Dependencias en pom de `persistence`

```xml
<dependency>
  <groupId>org.springframework</groupId>
  <artifactId>spring-jdbc</artifactId>
</dependency>
<dependency>
  <groupId>org.postgresql</groupId>
  <artifactId>postgresql</artifactId>
</dependency>
```

### Estructura de un DAO

```java
@Repository
public class UserJdbcDao implements UserDao {

  private JdbcTemplate jdbcTemplate;
  private SimpleJdbcInsert jdbcInsert;

  // RowMapper como constante estática final — nunca instanciar por request
  private static final RowMapper<User> ROW_MAPPER =
      (rs, rowNum) -> new User(
          rs.getLong("userid"),
          rs.getString("username"),
          rs.getString("password"));

  @Autowired
  public UserJdbcDao(final DataSource ds) {
    jdbcTemplate = new JdbcTemplate(ds);
    jdbcInsert   = new SimpleJdbcInsert(jdbcTemplate)
        .withTableName("users")
        .usingGeneratedKeyColumns("userid");
    // ❌ NO crear tablas aquí. Usar schema.sql + DataSourceInitializer en WebConfig.
  }

  @Override
  public Optional<User> findById(final long id) {
    List<User> list = jdbcTemplate.query(
        "SELECT * FROM users WHERE userid = ?",
        ROW_MAPPER, id);
    return list.stream().findFirst();
  }

  @Override
  public Optional<User> findByUsername(final String username) {
    List<User> list = jdbcTemplate.query(
        "SELECT * FROM users WHERE username = ?",
        ROW_MAPPER, username);
    return list.stream().findFirst();
  }

  @Override
  public User create(final String username, final String password) {
    Map<String, Object> args = new HashMap<>();
    args.put("username", username);   // la key es el nombre de la columna
    args.put("password", password);
    Number userId = jdbcInsert.executeAndReturnKey(args);
    return new User(userId.longValue(), username, password);
  }
}
```

### Schema SQL — dos archivos separados

**`src/main/resources/schema.sql`** (PostgreSQL — producción):
```sql
CREATE TABLE IF NOT EXISTS users (
  userid   SERIAL PRIMARY KEY,
  username VARCHAR(100),
  password VARCHAR(100)
);
```

**`src/test/resources/schema.sql`** (HSQLDB — tests):
```sql
CREATE TABLE IF NOT EXISTS users (
  userid   INTEGER IDENTITY PRIMARY KEY,
  username VARCHAR(100),
  password VARCHAR(100)
);
```

> ⚠️ PostgreSQL usa `SERIAL`. HSQLDB usa `INTEGER IDENTITY`. Son incompatibles. Por eso existen **dos** archivos `schema.sql` en paths distintos.

---

## 8. UNIT TESTING

### Tests de servicio con Mockito

```java
@RunWith(MockitoJUnitRunner.class)
public class UserServiceImplTest {

  private static final String PASSWORD = "passwordpassword";
  private static final String USERNAME  = "username";

  @InjectMocks
  private UserServiceImpl userService = new UserServiceImpl();
  // @InjectMocks entiende los @Autowired de Spring e inyecta los @Mock

  @Mock
  private UserDao mockDao;
  // @Mock crea un mock nuevo antes de CADA test (equivale a Mockito.mock(UserDao.class) en @Before)

  @Test
  public void testCreate() {
    // 1. Setup
    Mockito.when(mockDao.create(
        Mockito.eq(USERNAME), Mockito.eq(PASSWORD)))
      .thenReturn(new User(1, USERNAME, PASSWORD));

    // 2. Ejercitación — UNA sola llamada a la class under test
    Optional<User> maybe = userService.create(USERNAME, PASSWORD);

    // 3. Asserts
    Assert.assertNotNull(maybe);
    Assert.assertTrue(maybe.isPresent());
    Assert.assertEquals(USERNAME, maybe.get().getUsername());
  }

  @Test
  public void testCreateEmptyPassword() {
    // Setup vacío — la lógica rechaza antes de llamar al DAO
    Optional<User> maybe = userService.create(USERNAME, "");
    Assert.assertNotNull(maybe);
    Assert.assertFalse(maybe.isPresent());
  }

  @Test
  public void testCreateAlreadyExists() {
    Mockito.when(mockDao.findByUsername(Mockito.eq(USERNAME)))
      .thenReturn(Optional.of(new User(1, USERNAME, PASSWORD)));

    Optional<User> maybe = userService.create(USERNAME, PASSWORD);
    Assert.assertFalse(maybe.isPresent());
  }
}
```

### Tests de DAO con HSQLDB

```java
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration(classes = TestConfig.class)
@Sql("classpath:schema.sql")   // ejecuta schema.sql (HSQLDB) antes de cada test
public class UserJdbcDaoTest {

  @Autowired private DataSource ds;
  @Autowired private UserJdbcDao userDao;
  private JdbcTemplate jdbcTemplate;

  @Before
  public void setUp() {
    jdbcTemplate = new JdbcTemplate(ds);
    // Limpiar tablas para garantizar estado inicial conocido
    JdbcTestUtils.deleteFromTables(jdbcTemplate, "users");
  }

  @Test
  public void testCreate() {
    User user = userDao.create("Username", "Password");

    assertNotNull(user);
    assertEquals("Username", user.getUsername());
    assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "users"));
  }
}
```

### TestConfig

```java
// En src/test/java, mismo paquete que UserJdbcDaoTest
@ComponentScan({ "ar.edu.itba.paw.persistence" })
@Configuration
public class TestConfig {

  @Bean
  public DataSource dataSource() {
    SimpleDriverDataSource ds = new SimpleDriverDataSource();
    ds.setDriverClass(org.hsqldb.jdbcDriver.class);
    ds.setUrl("jdbc:hsqldb:mem:paw");   // en memoria → siempre empieza vacía
    ds.setUsername("ha");
    ds.setPassword("");
    return ds;
  }
}
```

### Dependencias de test por módulo

```xml
<!-- persistence/pom.xml -->
<dependency>
  <groupId>org.springframework</groupId>
  <artifactId>spring-test</artifactId>
</dependency>
<dependency>
  <groupId>org.hsqldb</groupId>
  <artifactId>hsqldb</artifactId>
</dependency>

<!-- services/pom.xml -->
<dependency>
  <groupId>org.mockito</groupId>
  <artifactId>mockito-core</artifactId>
</dependency>
```

### Principios de buen test unitario

1. **Una sola cosa por test.** Un escenario = un método `@Test`.
2. **Determinístico.** Mismo resultado siempre, sin importar orden de ejecución.
3. **Sucinto.** Una sola llamada a la class under test. Pocos asserts.
4. **Estructura fija:** Setup → Ejercitación → Asserts (con comentarios `// 1. Arrange` / `// 2. Exercise` / `// 3. Assert`).
5. `@Mock` reinicializa el mock antes de cada test.
6. `@InjectMocks` inyecta los `@Mock` respetando los `@Autowired` de Spring.
7. `JdbcTestUtils.deleteFromTables()` en `@Before` garantiza estado inicial limpio.
8. Mockear JDBC directamente (`Connection`, `Statement`, `ResultSet`) es inviable. Usar siempre HSQLDB en memoria.
9. Usar la base de datos real en tests es inviable: el estado previo es no determinístico.

### Reglas adicionales del corrector (Sprint 2 en adelante)

- **PROHIBIDO `Mockito.verify()` y `Mockito.spy()`** — validan implementación, no comportamiento. Todo assert va en `Assertions.*` sobre el valor de retorno.
- Testear services **sólo cuando tienen lógica de negocio real**. Si el service es un pasamanos al DAO, testear el DAO directamente.
- Si un método devuelve `void` y necesita test, se puede cambiar a que retorne `boolean` para poder assertar.
- Todos los flujos que impactan la BD deben tener test (casos felices e infelices).
- El proyecto usa **JUnit 5** (`@ExtendWith(MockitoExtension.class)`, no `@RunWith(MockitoJUnitRunner.class)`). Los ejemplos de arriba muestran JUnit 4 como referencia histórica; usar JUnit 5 en código nuevo.

---

---

## 9. SPRINT 2 — NOVEDADES Y REGLAS NUEVAS

### Estado del dominio

#### `ProductStatus` (nuevo)
Enum `models/.../enums/ProductStatus.java`:

| Valor | Significado |
|-------|-------------|
| `ACTIVE` | Visible y rentable |
| `PAUSED` | Oculto temporalmente; el provider puede despausarlo |
| `DELETED` | Soft delete — nunca se borra físicamente |

Catálogo y búsquedas deben mostrar **sólo `ACTIVE`**.

#### `RentStatus` — valores completos (9 en total)

```
PENDING → APPROVED → PAYMENT_PENDING → PAYMENT_ACCEPTED (completada)
                   ↘ PAYMENT_REJECTED → PAYMENT_PENDING (renter reintenta)
       ↘ REJECTED
       ↘ CANCELLED
       ↘ EXPIRED
```

#### Cambios en BD

```sql
-- Tabla products: campo status
ALTER TABLE products ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';

-- Tabla rents: comprobante de pago
ALTER TABLE rents ADD COLUMN payment_image_id INTEGER REFERENCES images(id);
```

---

### Arquitectura de validaciones (clarificación del corrector)

| Capa | Responsabilidad |
|------|----------------|
| Controller | Validar tipos de dato con `@Valid` (Bean Validation estándar) |
| Custom Validator | Validar lógica de negocio que requiere llamar al service (email único, disponibilidad) |
| Service | Contiene la lógica; el validator la invoca. Si es solo pasamanos al DAO → no valida. |

- Los errores deben existir en **client-side Y en Spring** (no solo HTML5 validation).
- Si se puede hacer un custom validator, es preferible (permite mostrar error en el form).
- Un validator inyecta un **Service**, nunca un DAO directamente.

#### Ejemplo canónico: validar email único

```java
// webapp/validation/validators/NewUserValidator.java
public class NewUserValidator implements ConstraintValidator<NewUser, String> {

    @Autowired
    private UserService userService;

    @Override
    public boolean isValid(String email, ConstraintValidatorContext ctx) {
        return userService.findByEmail(email).isEmpty();
    }
}
```

#### Validación cross-field (anotación a nivel de clase)

```java
@PasswordsMatch          // anotación en la clase del form, no en un campo
public class RegisterForm {
    private String password;
    private String confirmPassword;
    // ...
}

// En el validator, atar el error a un campo específico:
context.buildConstraintViolationWithTemplate(message)
       .addPropertyNode("confirmPassword")
       .addConstraintViolation();
```

---

### Controller Advice

`@ControllerAdvice` actúa como controller padre:

```java
@ControllerAdvice
public class CurrentUserAdvice {

    @Autowired
    private UserService userService;

    // Expone el usuario logueado a TODAS las vistas
    @ModelAttribute("loggedUser")
    public User loggedUser(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) return null;
        return userService.findByEmail(auth.getName()).orElse(null);
    }
}

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handleNotFound() {
        return new ModelAndView("error/404");
    }

    @ExceptionHandler(ForbiddenException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ModelAndView handleForbidden() {
        return new ModelAndView("error/403");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ModelAndView handleFileTooLarge() {
        return new ModelAndView("error/400");
    }
}
```

Reglas HTTP:
- **404** — recurso no encontrado.
- **403** — recurso de otro usuario (sin revelar si existe o no).
- **400** — archivo >10 MB (Spring lanza `MaxUploadSizeExceededException`).

---

### Ownership — patrón centralizado en el service

```java
// En RentServiceImpl (NO en el controller):
public Rent findOwnedByProvider(Long rentId, Long providerId) {
    Rent rent = rentDao.findById(rentId)
        .orElseThrow(ResourceNotFoundException::new);
    Product product = productDao.findById(rent.getProductId())
        .orElseThrow(ResourceNotFoundException::new);
    if (!product.getProviderId().equals(providerId))
        throw new ForbiddenException();
    return rent;
}

// En el controller: una línea, sin lógica
Rent rent = rentService.findOwnedByProvider(rentId, loggedUser.getId());
```

---

### Paginación + Filtros + Búsqueda

Tres formularios separados que comparten estado vía hidden fields (Opción A recomendada):

- Cambiar filtro → resetear página a 1, mantener búsqueda.
- Número de página inválido → clampear al más cercano válido.
- Parámetro basura → redirigir a página 1.
- **La paginación siempre impacta en la URL** (para que refrescar vuelva a la misma página).
- `location` como query param (`?location=PALERMO`), no como path variable.
- Son requests GET → validar query params a mano en el controller (no `@Valid`).

---

### Reglas de la cátedra — recordatorio

- ~~**No ORM**: solo `JdbcTemplate` y `SimpleJdbcInsert`.~~ → **Superado (Sprint 1):** el proyecto migró a **JPA/Hibernate**. Ver "Estado actual" al inicio.
- `RowMapper` como `private static final` en el DAO. *(Aplica sólo al código JDBC legacy.)*
- Modelos inmutables: constructor-only, sin setters.
- Enums en BD: `.name()` para persistir, `.getDisplayName()` para la UI.
- **XSS**: usar `<c:out>` para todo texto de usuario en JSPs. Obligatorio.
- Ningún método público del service puede quedar fuera de la interfaz.
- `@Transactional` en el service (nunca en el DAO ni en el controller).

---

## 10. CHECKLIST ANTES DE ENTREGAR

### Estructura y configuración
- [ ] Módulos generados con los arquetipos correctos (pom-root / webapp / quickstart)
- [ ] Versiones solo en pom padre; poms hijos sin `<version>`
- [ ] scope `runtime` para services en webapp
- [ ] scope `provided` para servlet-api
- [ ] scope `test` para spring-test, hsqldb, mockito-core
- [ ] `@ComponentScan` incluye los tres paquetes: controller, service, persistence
- [ ] web.xml versión 2.4 con `ContextLoaderListener`, `AnnotationConfigWebApplicationContext` en **ambos** lugares (context-param Y init-param del servlet)

### Inyección de dependencias
- [ ] Sin `new` para dependencias; siempre `@Autowired`
- [ ] `@Controller` / `@Service` / `@Repository` en las implementaciones
- [ ] `@Autowired` en constructor del DAO para recibir `DataSource`
- [ ] Si hay múltiples implementaciones: `@Primary` o `@Qualifier` resuelven el conflicto

### Controllers y validación
- [ ] `BindingResult` siempre inmediatamente después de `@Valid`
- [ ] Si hay errores → `return index(form)` (no redirect, para conservar el modelo con errores)
- [ ] Post-create exitoso → `redirect:/ruta` (patrón PRG)
- [ ] Form Objects en `ar.edu.itba.paw.webapp.form`, separados de entidades del modelo
- [ ] `@ModelAttribute` a nivel de método para datos comunes (usuario logueado, etc.)
- [ ] `@RequestParam` para query string; `@PathVariable` + `{placeholder}` en `@RequestMapping` para path

### Vistas JSP
- [ ] Sin scriptlets. Solo JSTL + EL (`${...}`)
- [ ] Taglibs declarados al inicio: `core_rt`, `spring`, `form`
- [ ] `<c:url>` para **todos** los recursos estáticos y links
- [ ] `<form:form modelAttribute="...">` con nombre que coincide con el controller
- [ ] `<form:errors>` por cada campo validado
- [ ] `<spring:message>` para todos los textos visibles al usuario
- [ ] `messages.properties` en `src/main/resources/i18n/`

### Persistencia
- [ ] `RowMapper` como constante `private static final` en el DAO
- [ ] `SimpleJdbcInsert` con `.withTableName()` y `.usingGeneratedKeyColumns()`
- [ ] Las keys del `Map` en `create()` son los nombres de las columnas
- [ ] Schema SQL en archivos `.sql` separados — **no** en código Java
- [ ] `schema.sql` en `src/main/resources` (PostgreSQL, `SERIAL`)
- [ ] `schema.sql` en `src/test/resources` (HSQLDB, `INTEGER IDENTITY`)
- [ ] `DataSourceInitializer` en `WebConfig` ejecuta el schema al arrancar

### Testing
- [ ] Tests de servicio: `MockitoJUnitRunner` + `@Mock` + `@InjectMocks`
- [ ] Tests de DAO: `SpringJUnit4ClassRunner` + `@ContextConfiguration(TestConfig.class)` + `@Sql`
- [ ] `TestConfig` en `src/test/java`, mismo paquete que el test, con HSQLDB en memoria
- [ ] `@Before` con `JdbcTestUtils.deleteFromTables()` en todos los tests de DAO
- [ ] Estructura Setup → Ejercitación → Asserts en cada test
- [ ] Un escenario por método `@Test`