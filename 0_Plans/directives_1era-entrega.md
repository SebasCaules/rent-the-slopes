# Directrices — 1era Entrega (versión detallada)

> Síntesis expandida de los tips de cátedra, con racional, ejemplos de código (correcto vs incorrecto), patrones específicos de Spring 5 + Logback + JdbcTemplate, y referencias a los archivos del repo donde aplica cada regla.
>
> Esta guía complementa `PAW_Directives.md` (no la reemplaza). Cuando haya conflicto, manda `PAW_Directives.md`.

---

## Índice

1. [Internacionalización (i18n)](#1-internacionalización-i18n)
2. [Dependencias](#2-dependencias)
3. [Emails — separación de responsabilidades](#3-emails--separación-de-responsabilidades)
4. [Estilo de código](#4-estilo-de-código)
5. [Logs](#5-logs)
6. [Tests](#6-tests)
7. [Enunciado y proceso de entrega](#7-enunciado-y-proceso-de-entrega)
8. [Checklist final consolidado](#8-checklist-final-consolidado)

---

## 1. Internacionalización (i18n)

### 1.1 Cómo resuelve Spring el locale

Spring busca la traducción de una clave en este orden, dado un `Locale` requerido (ej. `en_US`):

1. `messages_en_US.properties`
2. `messages_en.properties`
3. `messages.properties` (fallback default)

Si la clave no aparece en ninguno, Spring tira `NoSuchMessageException` (o devuelve la clave entre `??...??` según el `useCodeAsDefaultMessage` configurado).

### 1.2 Bug clásico

**Escenario:**
- `messages.properties` tiene contenido en **español**.
- El usuario llega con browser en **inglés** (`Accept-Language: en-US,en;q=0.9`).
- Spring busca `messages_en_US.properties` → no existe.
- Spring busca `messages_en.properties` → no existe.
- Spring cae a `messages.properties` → texto en **español**, pero el usuario esperaba inglés.

**Síntomas en runtime:** warnings en log, mensajes mezclados (algunos traducidos, otros no), fallback inconsistente entre keys.

### 1.3 Solución correcta

- Cada locale soportado tiene su propio archivo `.properties`, **aunque sea vacío**.
- El default (`messages.properties`) contiene **todas** las keys con su valor canónico.
- Los demás archivos contienen las **traducciones** de esas keys (no claves nuevas — las claves nuevas siempre van primero al default).
- Estado actual del repo (verificado): `webapp/src/main/resources/i18n/` tiene `messages.properties`, `messages_en.properties`, `messages_es.properties`, `messages_fr.properties`. ✅

### 1.4 Configuración de `MessageSource` y `LocaleResolver`

En `WebConfig.java` (estructura típica para Spring 5):

```java
@Bean
public MessageSource messageSource() {
    final ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    ms.setBasename("classpath:i18n/messages");
    ms.setDefaultEncoding(StandardCharsets.UTF_8.name());
    ms.setCacheSeconds(5);             // dev: 5; prod: -1 (cache infinito)
    ms.setFallbackToSystemLocale(false); // ← clave: no caer al locale del SO del server
    return ms;
}

@Bean
public LocaleResolver localeResolver() {
    final AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
    resolver.setDefaultLocale(new Locale("es"));   // último fallback si Accept-Language no llega
    resolver.setSupportedLocales(Arrays.asList(
        new Locale("es"),
        new Locale("en"),
        new Locale("fr")
    ));
    return resolver;
}
```

**Por qué `setFallbackToSystemLocale(false)`:** sin esto, si el server corre en una máquina con `LANG=en_US.UTF-8` y nadie pasa locale, Spring tomaría inglés. Más insidioso: comportamiento distinto entre tu máquina (español) y el server (inglés). Apagarlo hace el fallback explícito y predecible.

### 1.5 Reglas de uso en JSPs

Toda cadena visible al usuario va con `<spring:message>`:

```jsp
<%-- ✓ correcto --%>
<spring:message code="product.detail.title" />

<%-- ✓ correcto, con argumentos --%>
<spring:message code="rent.summary.days" arguments="${rent.totalDays}" />

<%-- ✗ incorrecto: texto hardcodeado --%>
<h1>Detalle del producto</h1>
```

### 1.6 Testing de i18n

**No alcanza con probarlo en local.** El deploy del server compartido del cuatri puede tener un `LANG` distinto, y los browsers ahí pueden negociar locale distinto. Matriz mínima de prueba **sobre el deploy**:

| Browser | Idioma del SO/browser | Comportamiento esperado |
|---|---|---|
| Chrome | Español (Argentina) | Español, con currencies en `es-AR` |
| Chrome | Inglés (US) | Inglés, currencies `en-US` |
| Safari | Español | Español |
| Firefox | Inglés | Inglés |
| Edge | Español | Español |

Para forzar idioma sin cambiar el browser entero: en Chrome → Settings → Languages → arrastrar el idioma deseado al tope de la lista. Hace falta **reiniciar el browser** para que el header `Accept-Language` cambie.

### 1.7 Ponderaciones del header

`Accept-Language: es-AR,es;q=0.9,en;q=0.8,fr;q=0.7`

El `q=` (quality value) define preferencia. Spring (`AcceptHeaderLocaleResolver`) elige el de mayor `q` que esté en `setSupportedLocales(...)`. Si nada del header está soportado → usa `defaultLocale`.

---

## 2. Dependencias

### 2.1 Regla central

**Spring 5 puro, sin Spring Boot.** Antes de agregar una dep nueva, verificá:

1. ¿Está documentada en docs.spring.io de Spring **Framework** (no Spring **Boot**)?
2. ¿Su artifactId empieza con `spring-boot-starter-*`? → **prohibido**.
3. ¿Arrastra transitivas de `org.springframework.boot:*`? Verificá con:
   ```bash
   mvn dependency:tree | grep -i 'spring-boot'
   ```
   Cualquier match → mal.

### 2.2 Deps prohibidas (ejemplos concretos)

```xml
<!-- ✗ NO -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-mail</artifactId>
</dependency>

<!-- ✗ NO -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-thymeleaf</artifactId>
</dependency>

<!-- ✗ NO — incluso aunque no sea "starter" -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-autoconfigure</artifactId>
</dependency>
```

### 2.3 Equivalentes Spring 5 puros

| Necesidad | Spring Boot (prohibido) | Spring 5 (correcto) |
|---|---|---|
| Mail | `spring-boot-starter-mail` | `org.springframework:spring-context-support` + `com.sun.mail:jakarta.mail` |
| Vistas | `spring-boot-starter-thymeleaf` | JSP + JSTL (`javax.servlet.jsp.jstl:jstl`) |
| Security | `spring-boot-starter-security` | `org.springframework.security:spring-security-{core,web,config,taglibs}` |
| Web | `spring-boot-starter-web` | `org.springframework:spring-webmvc` |

### 2.4 Auditoría rápida

Antes de cada entrega, correr en cada `pom.xml` de cada módulo:

```bash
grep -rn '<groupId>org\.springframework\.boot</groupId>' \
  /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/**/pom.xml
```

Output esperado: **vacío**. Si aparece algo, eliminar.

---

## 3. Emails — separación de responsabilidades

### 3.1 Principio

> El controller **no decide** cuándo, a quién, ni con qué template se manda un mail. El service es el único dueño de esa decisión y de esa información.

### 3.2 Antipatrón: controller que conoce mails

```java
// ✗ MAL — el controller sabe demasiado
@PostMapping("/register")
public ModelAndView register(@Valid @ModelAttribute("registerForm") final RegisterForm form,
                             final BindingResult errors) {
    if (errors.hasErrors()) return new ModelAndView("auth/register").addObject("registerForm", form);

    final User user = userService.create(form.getEmail(), form.getPassword(), form.getName());

    // ✗ El controller decide que se manda un mail.
    // ✗ El controller arma el contexto del template.
    // ✗ El controller conoce la "subject" key del template.
    final Map<String, Object> ctx = new HashMap<>();
    ctx.put("user", user);
    ctx.put("verifyUrl", urlBuilder.build("/verify?token=" + user.getVerificationToken()));
    emailService.sendEmail(
        user.getEmail(),
        messageSource.getMessage("email.register.subject", null, locale),
        "registration-template",
        ctx
    );

    return new ModelAndView("redirect:/login");
}
```

### 3.3 Patrón correcto

```java
// ✓ BIEN — el controller solo orquesta entrada/salida
@PostMapping("/register")
public ModelAndView register(@Valid @ModelAttribute("registerForm") final RegisterForm form,
                             final BindingResult errors) {
    if (errors.hasErrors()) return new ModelAndView("auth/register").addObject("registerForm", form);

    userService.register(form.getEmail(), form.getPassword(), form.getName());
    // El service decide internamente: crear usuario + mandar mail de verificación.
    // El controller no sabe que se mandó un mail.

    return new ModelAndView("redirect:/login");
}
```

```java
// services/.../UserServiceImpl.java
@Override
@Transactional
public User register(final String email, final String password, final String name) {
    final User user = userDao.create(email, passwordEncoder.encode(password), name);
    emailService.sendRegistrationEmail(user);   // ← decisión del service
    return user;
}
```

### 3.4 Email service: interfaz específica, no genérica

```java
// ✗ MAL — método genérico expuesto
public interface EmailService {
    void sendEmail(String to, String subject, String templateName, Map<String, Object> context);
}
```

Problemas:
- El que llama tiene que conocer el nombre del template, las keys del context, y el subject.
- No hay forma de testear "manda el mail correcto" sin replicar todo el conocimiento.
- Cualquier code review es imposible: "¿este mail está bien armado?" → "no sé, fijate qué hace el caller".

```java
// ✓ BIEN — un método por tipo de mail, con dominio en la firma
public interface EmailService {
    void sendRegistrationEmail(User newUser);
    void sendPasswordResetEmail(User user, String resetToken);
    void sendRentRequestEmail(Rent rent);
    void sendRentDecisionToRenter(Rent rent, RentDecision decision);
    void sendPaymentInitiated(Rent rent);
    void sendPaymentAccepted(Rent rent);
    void sendRentCancelled(Rent rent, User canceller);
    void sendPaymentCancelled(Rent rent);
}
```

Beneficios:
- El service es **el único** que conoce templates, subjects y construcción del context.
- Refactorizar un template no rompe call-sites.
- En tests, mockear `emailService.sendRegistrationEmail(user)` es trivial y autoexplicativo.
- En i18n, las subject keys viven en el service, no esparcidas por controllers.

### 3.5 Dónde puede vivir lo "genérico" (privado)

Adentro del impl, podés tener un helper privado:

```java
@Service
public class EmailServiceImpl implements EmailService {

    @Override
    public void sendRegistrationEmail(final User newUser) {
        final Map<String, Object> ctx = new HashMap<>();
        ctx.put("user", newUser);
        ctx.put("verifyUrl", buildVerifyUrl(newUser));
        sendTemplate(newUser.getEmail(), "email.register.subject", "registration", ctx);
    }

    private void sendTemplate(final String to, final String subjectKey,
                              final String templateName, final Map<String, Object> ctx) {
        // arma el MimeMessage, resuelve subject por i18n, renderiza template, envía
    }
}
```

El método `sendTemplate(...)` es **`private`** — no pertenece a la interfaz pública.

---

## 4. Estilo de código

### 4.1 Modificadores de acceso

**Nunca omitir.** Sin modificador es package-private (visible solo dentro del mismo package), y eso casi nunca es lo que querés.

```java
// ✗ MAL — package-private silenciosamente
class UserDaoImpl implements UserDao {
    UserDaoImpl(JdbcTemplate jdbcTemplate) { ... }
    User findById(long id) { ... }
}
```

```java
// ✓ BIEN — modificadores explícitos
public class UserDaoImpl implements UserDao {
    public UserDaoImpl(final JdbcTemplate jdbcTemplate) { ... }
    public User findById(final long id) { ... }
}
```

### 4.2 Tabla rápida de cuándo usar qué

| Modificador | Cuándo |
|---|---|
| `public` | Métodos de interfaces, métodos llamados desde otros packages, controllers, services, DAOs (los DAOs son `public` aunque solo los use el service del mismo package — son parte de la API entre módulos). |
| `protected` | Métodos a sobreescribir por subclases (raro en este proyecto). |
| `private` | Métodos helpers internos a la clase, fields. **Default para fields.** |
| (default / package-private) | Casi nunca. Solo cuando explícitamente querés acotar a un package y eso está documentado como decisión consciente (ej. tests internos). |

### 4.3 Antipatrón típico del corrector

```java
// ✗ MAL — DAOs sin modificador "porque solo los usa el service del mismo package"
class UserDaoImpl implements UserDao { ... }
```

Razón por la que es malo:
- La interface `UserDao` (público) es accesible desde el módulo `services`.
- El `Impl` es package-private en `persistence` → Spring puede instanciarlo via reflection, pero el **lector humano** del código no puede saber que el bean existe sin grep.
- Inconsistencia: la API pública dice "este DAO existe", el impl dice "soy interno". Confuso.

### 4.4 Utility classes

Si una clase es 100% métodos estáticos (helpers, holders de constantes, builders sin estado):

```java
// ✓ BIEN — utility class canónica
public final class StringUtils {

    private StringUtils() {
        // utility class — instances are not allowed
    }

    public static String slugify(final String input) {
        if (input == null) return "";
        return input.toLowerCase().replaceAll("\\s+", "-");
    }
}
```

Reglas:
1. **`final`** — la clase no se hereda.
2. **Constructor `private` sin parámetros** — no se instancia.
3. **Todos los métodos `public static`** (o `private static` los helpers).
4. **Sin fields no estáticos.** Si tiene fields no estáticos, no es utility class — es un servicio mal modelado.
5. Comentario en el constructor explicando por qué es privado (para code review y para el que rompa la regla en el futuro).

### 4.5 `final` en parámetros y locales

Convención del proyecto (visible en el codebase): **todos los parámetros de método y todas las variables locales declaradas como `final`** salvo que necesiten reasignarse. Mejora la legibilidad y previene reasignaciones accidentales.

```java
public User register(final String email, final String password, final String name) {
    final User user = userDao.create(email, passwordEncoder.encode(password), name);
    emailService.sendRegistrationEmail(user);
    return user;
}
```

---

## 5. Logs

### 5.1 Niveles — qué va dónde

| Nivel | Uso | Permitido en prod |
|---|---|---|
| `TRACE` | Detalle ultra-fino, muy raro | ✗ |
| `DEBUG` | Diagnóstico de desarrollo | ✗ (solo dev / tests) |
| `INFO` | Eventos importantes esperados (startup, login exitoso, batch terminado) | ✓ con moderación |
| `WARN` | Algo raro pero la app sigue (validación fallida, retry exitoso, deprecation) | ✓ |
| `ERROR` | Falla real (excepción no esperada, dependencia caída) | ✓ |

**En prod la mayoría de los logs útiles son `WARN` y `ERROR`.** Si tenés que poner muchos `INFO`, probablemente sea mejor un endpoint de métricas o un dashboard.

### 5.2 ERROR CONCEPTUAL GRAVE: archivos genéricos compartidos

En el server del cuatri **todos los grupos comparten el mismo Tomcat** (o instancia de servlet container). Si tu app loguea a `catalina.out` o `application.log`, tus logs se mezclan con los de los otros 30 grupos. **No vas a poder leer nada.**

```xml
<!-- ✗ MAL — archivo genérico, se mezcla con otros equipos -->
<appender name="FILE" class="ch.qos.logback.core.FileAppender">
    <file>application.log</file>
    ...
</appender>

<!-- ✗ MAL — también genérico -->
<file>app.log</file>
<file>spring.log</file>
<file>catalina-app.log</file>
```

```xml
<!-- ✓ BIEN — archivo identificable del grupo/proyecto -->
<file>logs/paw-G10.log</file>
<fileNamePattern>logs/paw-G10.%d{yyyy-MM-dd}.log</fileNamePattern>
```

**Convención del repo:** ya usa `logs/paw.%d{yyyy-MM-dd}.log` y `logs/warnings.%d{yyyy-MM-dd}.log`. Está bien — `paw` identifica al proyecto. Si querés reforzar, agregale el número de grupo (`paw-g10.%d{yyyy-MM-dd}.log`).

### 5.3 No `System.out` / `System.err` / `printStackTrace()`

```java
// ✗ MAL — output va a catalina.out, no rota, no tiene nivel, no se puede filtrar
System.out.println("Usuario creado: " + user.getEmail());
System.err.println("Error: " + e.getMessage());
e.printStackTrace();
```

```java
// ✓ BIEN — usa el logger SLF4J
private static final Logger LOGGER = LoggerFactory.getLogger(UserServiceImpl.class);

LOGGER.info("Usuario creado: {}", user.getEmail());                 // info con placeholder
LOGGER.warn("Falló validación de email para {}: {}", email, e.getMessage());
LOGGER.error("No se pudo crear usuario", e);                        // error con stack
```

Reglas:
- **Placeholders `{}`**, no concatenación con `+`. Si el nivel está deshabilitado, Logback se ahorra el formateo (significativo en logs frecuentes).
- **El último argumento puede ser un `Throwable`** — Logback lo detecta y dumpea el stack.
- **Imports siempre de SLF4J:** `import org.slf4j.Logger; import org.slf4j.LoggerFactory;`. Nunca `org.apache.log4j` ni `java.util.logging` ni `ch.qos.logback.classic.Logger`.

### 5.4 Prefijos van en el pattern

**Antipatrón:** repetir info en cada log.

```java
// ✗ MAL — el [G10] y [UserService] se repiten en cada llamada
LOGGER.info("[G10][UserService] usuario creado: {}", id);
LOGGER.warn("[G10][UserService] validación falló: {}", err);
```

El pattern del appender ya define qué metadata aparece:

```xml
<property name="defaultPattern"
          value="%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n"/>
```

Output con ese pattern:
```
14:23:01.234 [http-nio-8080-exec-3] INFO  a.e.i.p.s.UserServiceImpl - usuario creado: 42
```

Ya viene con timestamp, thread, nivel y nombre de la clase (que reemplaza al `[UserService]`). El `[G10]` se puede agregar al pattern una sola vez:

```xml
<property name="defaultPattern"
          value="%d{HH:mm:ss.SSS} [G10] [%thread] %-5level %logger{36} - %msg%n"/>
```

O mejor, configurable por system property:
```xml
<property name="groupId" value="${paw.group.id:-G??}"/>
<property name="defaultPattern"
          value="%d{HH:mm:ss.SSS} [${groupId}] [%thread] %-5level %logger{36} - %msg%n"/>
```

Y se levanta con `-Dpaw.group.id=G10`.

### 5.5 Contexto dinámico → MDC (no concatenar)

Si necesitás contexto por request (request-id, user-id, rent-id), usá **MDC** (Mapped Diagnostic Context):

```java
// en un Filter o Interceptor
MDC.put("requestId", UUID.randomUUID().toString());
MDC.put("userId", currentUser.getId().toString());
try {
    chain.doFilter(req, res);
} finally {
    MDC.clear();
}
```

```xml
<!-- pattern incluye los valores de MDC -->
<pattern>%d{HH:mm:ss.SSS} [%X{requestId}] [user=%X{userId}] %-5level %logger{36} - %msg%n</pattern>
```

Ahora **toda** llamada al logger lleva esos campos sin tocar el código del logger.

### 5.6 RollingFileAppender — config mínima válida

```xml
<appender name="paw-appender" class="ch.qos.logback.core.rolling.RollingFileAppender">
    <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
        <fileNamePattern>logs/paw.%d{yyyy-MM-dd}.log</fileNamePattern>
        <maxHistory>5</maxHistory>          <!-- conserva 5 días -->
        <totalSizeCap>500MB</totalSizeCap>  <!-- cap absoluto -->
    </rollingPolicy>
    <encoder>
        <pattern>${defaultPattern:-}</pattern>
    </encoder>
</appender>
```

Anti-config:
- `FileAppender` (sin "Rolling") → archivo único que crece infinito.
- `RollingFileAppender` **sin `<maxHistory>` ni `<totalSizeCap>`** → rota archivos pero los acumula para siempre.
- `<maxHistory>365</maxHistory>` sin `totalSizeCap` → en deploy compartido podés llenar el disco.

### 5.7 Separación por nivel (opcional pero útil)

```xml
<appender name="errors-appender" class="ch.qos.logback.core.rolling.RollingFileAppender">
    <filter class="ch.qos.logback.classic.filter.ThresholdFilter">
        <level>ERROR</level>
    </filter>
    <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
        <fileNamePattern>logs/paw-errors.%d{yyyy-MM-dd}.log</fileNamePattern>
        <maxHistory>30</maxHistory>
    </rollingPolicy>
    <encoder><pattern>${defaultPattern:-}</pattern></encoder>
</appender>
```

Uso típico: errores a un archivo, warnings + info a otro. Hace más fácil leer "qué se rompió" sin scroll infinito.

---

## 6. Tests

### 6.1 Qué se testea, qué no

| Capa | ¿Test obligatorio? | Foco |
|---|---|---|
| **DAO (persistencia)** | **Sí, prioridad #1** | Estado real de la BD post-operación |
| **Service con lógica real** | Sí | Distintas ramas / casos borde |
| **Service "pasamanos"** (solo delega al DAO) | No | — |
| **Controller** | Opcional | Validación de form, redirects |
| **JSPs / vistas** | No | — |

### 6.2 Test de DAO — patrón canónico

```java
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration(classes = TestConfig.class)
@Sql(scripts = "classpath:schema.sql", executionPhase = BEFORE_TEST_METHOD)
public class LikeDaoImplTest {

    private static final long USER_ID = 1L;
    private static final long PUBLICATION_ID = 100L;

    @Autowired private DataSource ds;
    @Autowired private LikeDaoImpl likeDao;

    private JdbcTemplate jdbcTemplate;

    @Before
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(ds);
        // estado base: limpiar la tabla
        JdbcTestUtils.deleteFromTables(jdbcTemplate, "likes");
    }

    @Test
    public void create_persistsLikeRow() {
        // ACT
        likeDao.create(USER_ID, PUBLICATION_ID);

        // ASSERT — validar que la fila existe Y tiene los valores correctos
        final int count = JdbcTestUtils.countRowsInTableWhere(
            jdbcTemplate,
            "likes",
            "user_id = " + USER_ID + " AND publication_id = " + PUBLICATION_ID
        );
        assertEquals(1, count);

        // total de filas (no se creó nada extra)
        assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "likes"));
    }

    @Test
    public void delete_removesOnlyTheTargetRow() {
        likeDao.create(USER_ID, PUBLICATION_ID);
        likeDao.create(USER_ID, 200L);

        likeDao.delete(USER_ID, PUBLICATION_ID);

        assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "likes"));
        assertEquals(0, JdbcTestUtils.countRowsInTableWhere(
            jdbcTemplate, "likes",
            "user_id = " + USER_ID + " AND publication_id = " + PUBLICATION_ID
        ));
    }
}
```

**Reglas estrictas:**
- Después de cada operación **leer de la BD** y validar:
  - Cantidad de filas afectadas.
  - Valores exactos de las columnas relevantes.
  - Que no se afectó nada que no debía.
- **No alcanza con "no tiró excepción"** — eso no prueba nada.
- Limpiar el estado entre tests (`JdbcTestUtils.deleteFromTables(...)` o `@DirtiesContext`).
- Usar HSQLDB en memoria para que cada test corra rápido y aislado (ver `TestConfig`).

### 6.3 Test de service — sin `verify`, sin `spy`

```java
@RunWith(MockitoJUnitRunner.class)
public class RentServiceImplTest {

    @Mock private RentDao rentDao;
    @Mock private EmailService emailService;
    @Mock private PublicationDao publicationDao;

    @InjectMocks private RentServiceImpl rentService;

    @Test
    public void approve_pendingRent_movesToApprovedAndReturnsIt() {
        // ARRANGE
        final Rent pending = aRent().withStatus(PENDING).build();
        when(rentDao.findById(pending.getId())).thenReturn(Optional.of(pending));
        when(rentDao.update(any(Rent.class))).thenAnswer(inv -> inv.getArgument(0));

        // ACT
        final Rent result = rentService.approve(pending.getId());

        // ASSERT — sobre el RESULTADO, no sobre interacciones
        assertEquals(APPROVED, result.getStatus());
    }

    @Test(expected = IllegalStateException.class)
    public void approve_alreadyApprovedRent_throws() {
        final Rent approved = aRent().withStatus(APPROVED).build();
        when(rentDao.findById(approved.getId())).thenReturn(Optional.of(approved));

        rentService.approve(approved.getId());   // debe tirar
    }
}
```

**Prohibido:**
- `verify(rentDao).update(any())` — testea que se haya llamado al DAO. Si refactorizás a un único `save()` que hace todo, el test rompe aunque el comportamiento esté bien.
- `verify(emailService, times(1)).sendRentApprovedEmail(any())` — idem. Testea que mandaste el mail desde acá; refactorizar a un event listener rompe el test.
- `spy(rentService)` — convertís el sujeto bajo test en un mock parcial. Estás testeando el código alrededor del método, no el método.

**Permitido y deseable:**
- `when(...).thenReturn(...)` — stubear el comportamiento de las dependencias.
- Asserts sobre el **valor retornado** y sobre **excepciones lanzadas**.
- En tests de DAO: asserts sobre el **estado de la BD** (ya cubierto en 6.2).

### 6.4 Métodos `void` — refactor antes de pelear el test

Antes de testear un método `void` en un service, preguntate:

1. **¿Tiene que ser `void`?** En general **no**. Un método de service que crea algo debería devolver lo creado. Uno que aprueba/rechaza debería devolver el objeto actualizado o un `boolean` de "se hizo / no se hizo".

2. **Refactors típicos:**

   ```java
   // ✗ ANTES — void difícil de testear
   public void approveRent(long rentId) {
       Rent r = rentDao.findById(rentId).orElseThrow(...);
       r.setStatus(APPROVED);
       rentDao.update(r);
       emailService.sendRentApprovedEmail(r);
   }
   ```

   ```java
   // ✓ DESPUÉS — devuelve el rent actualizado, testeable
   public Rent approveRent(long rentId) {
       Rent r = rentDao.findById(rentId).orElseThrow(...);
       r.setStatus(APPROVED);
       Rent updated = rentDao.update(r);
       emailService.sendRentApprovedEmail(updated);
       return updated;
   }
   ```

   ```java
   // ✓ ALTERNATIVA — boolean indicando si hubo cambio efectivo (útil en operaciones idempotentes)
   public boolean approveRent(long rentId) {
       Rent r = rentDao.findById(rentId).orElseThrow(...);
       if (r.getStatus() == APPROVED) return false;     // ya estaba aprobado
       r.setStatus(APPROVED);
       rentDao.update(r);
       emailService.sendRentApprovedEmail(r);
       return true;
   }
   ```

3. **Si el método genuinamente debe ser `void`** (ej. fire-and-forget puro), validá el **efecto observable**:
   - Estado de la BD (en tests de DAO).
   - Side effect medible (counter, archivo creado, etc.).
   - Nunca `verify(...)` sobre las dependencias.

### 6.5 Otras reglas

- **No dejar tests sin `assert`.** Un test sin asserts pasa siempre — es ruido + falsa confianza.
- **Un test = un comportamiento.** Si el método del nombre del test usa "and" o "and then", probablemente estés testeando dos cosas y necesitás partirlo.
- **AAA pattern:** `// ARRANGE`, `// ACT`, `// ASSERT` como comentarios para que el test sea legible en 5 segundos.
- **Test data builders** sobre constructores con 12 parámetros: `aRent().withStatus(PENDING).withPrice(100).build()`.

### 6.6 Cobertura mínima por tipo

| Componente | Casos a cubrir |
|---|---|
| DAO `findById` | (1) existe → devuelve `Optional.of(...)`. (2) no existe → `Optional.empty()`. |
| DAO `create` | Validar fila creada con los valores correctos. |
| DAO `update` | Validar fila actualizada Y que no se actualizaron otras filas. |
| DAO `delete` | Validar fila eliminada Y que no se eliminó nada más. |
| Service con lógica | Happy path + cada rama de `if/switch` + cada excepción que puede tirar. |
| Validación de ownership | Owner puede / no-owner no puede / anónimo no puede. |

---

## 7. Enunciado y proceso de entrega

### 7.1 Antes de empezar

- **Leer el enunciado completo,** sin saltearse párrafos "obvios".
- Hacer una lista de **cada requerimiento explícito** del enunciado en un checklist (markdown bullets).
- Marcar cada item como **DONE** solo cuando esté verificado en el deploy, no en local.

### 7.2 Pre-deploy

- Correr la suite completa de tests: `mvn clean install`.
- Build del WAR sin errors: `mvn -pl webapp package`.
- Smoke test local: levantar Tomcat, login + 1 flujo crítico end-to-end.

### 7.3 Deploy

- Subir el WAR al server del cuatri **temprano** (no a las 18:55).
- Probar inmediatamente sobre el deploy:
  - Login.
  - Cada flujo principal del enunciado.
  - i18n (matriz de 1.6).
  - Logs: confirmar que están escribiendo en el archivo correcto, con el nombre correcto, y que no hay `DEBUG` en el output.

### 7.4 Ventana de fix

- Si encontrás algo roto en deploy, hay tiempo de corregir **antes de las 19 hs** del día de entrega.
- Workflow: fix → tests locales → re-deploy → re-test sobre el deploy.
- **Nunca** pushear "a ciegas" sin re-testear sobre el server.

---

## 8. Checklist final consolidado

### i18n
- [ ] `messages.properties`, `messages_en.properties`, `messages_es.properties` (y `messages_fr.properties` si aplica) existen.
- [ ] `MessageSource` tiene `setFallbackToSystemLocale(false)`.
- [ ] `LocaleResolver` tiene `setDefaultLocale(...)` y `setSupportedLocales(...)` configurados.
- [ ] Probado en deploy con Chrome (es), Chrome (en), Safari, Firefox, Edge.
- [ ] Cero strings hardcodeadas en JSPs visibles al usuario — todo via `<spring:message>`.

### Dependencias
- [ ] `grep -rn 'org\.springframework\.boot' **/pom.xml` devuelve vacío.
- [ ] `mvn dependency:tree | grep -i spring-boot` devuelve vacío.
- [ ] No hay `spring-boot-starter-mail` ni `spring-boot-starter-thymeleaf` ni similares.

### Emails
- [ ] Ningún controller llama a `emailService.sendXxx(...)` directamente — todo via service de dominio.
- [ ] La interfaz `EmailService` tiene **un método por tipo** de mail con objetos de dominio en la firma.
- [ ] No hay un método público genérico tipo `sendEmail(to, subject, template, ctx)`.
- [ ] El service es el único que conoce templates y subjects (las keys i18n viven ahí).

### Estilo
- [ ] Todos los métodos y fields tienen modificador de acceso explícito.
- [ ] Ningún DAO impl es package-private "porque solo lo usa el service".
- [ ] Utility classes son `final`, con constructor `private`, todos los métodos `static`.
- [ ] Convención de `final` en parámetros y locales aplicada de manera consistente.

### Logs
- [ ] `logback.xml` de prod: nivel base es `INFO` o `WARN`, **nunca `DEBUG`**.
- [ ] `${ar.edu.itba.log.level:-WARN}` (o equivalente) — DEBUG solo via system property en dev.
- [ ] Archivos con nombre del proyecto/grupo (`paw-G10.log` o similar) — NO `application.log`, `app.log`, `catalina.out`.
- [ ] `RollingFileAppender` con `<maxHistory>` y/o `<totalSizeCap>` configurados.
- [ ] Cero `System.out.println`, `System.err.println`, `e.printStackTrace()` en código de `src/main/`.
- [ ] Cero imports de `java.util.logging`, `org.apache.log4j` o `ch.qos.logback.classic.Logger` en código (siempre SLF4J).
- [ ] Mensajes de log usan placeholders `{}`, no concatenación con `+`.
- [ ] Cero prefijos hardcodeados tipo `"[G10][UserService] mensaje"` — esa metadata vive en el pattern del appender.
- [ ] El path de los logs en deploy es accesible y conocido.

### Tests
- [ ] Tests de DAO para cada operación de cada DAO (`create`, `update`, `delete`, `findById`, `list*`).
- [ ] Cada test de DAO valida estado de BD post-operación con `JdbcTestUtils.countRowsInTable(...)` o queries directos.
- [ ] Tests de service solo para los que tienen lógica real (no pasamanos).
- [ ] Tests cubren cada rama (happy path + casos borde + excepciones esperadas).
- [ ] Cero `Mockito.verify(...)` en el codebase de tests.
- [ ] Cero `Mockito.spy(...)` en el codebase de tests.
- [ ] Cero tests sin asserts.
- [ ] Métodos `void` en services revisados — los que se pueden, se refactorizaron a `boolean` o devolviendo el objeto.

### Enunciado
- [ ] Enunciado releído entero.
- [ ] Cada requerimiento explícito tiene su check verificado en deploy (no solo local).

### Deploy
- [ ] WAR subido y verificado **antes** de las 18 hs del día de entrega.
- [ ] Smoke test sobre deploy: login + cada flujo crítico.
- [ ] Logs en deploy verificados (nombre, nivel, rotación).
- [ ] i18n verificado en deploy con al menos 2 browsers / locales distintos.
