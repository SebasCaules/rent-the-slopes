# Reglas de Migración: JDBC → JPA/Hibernate

> Este archivo contiene las reglas que Claude Code debe seguir para migrar la capa de persistencia de JDBC a JPA con Hibernate. Basado en las notas de clase de PAW (ITBA).

---

## 1. Anotación de Entidades (modelos)

### Reglas base:

- Toda clase que se persiste en BD debe tener `@Entity`.
- Si el nombre de la tabla difiere del nombre de la clase, usar `@Table(name = "nombre_tabla")`.
- Siempre agregar un **constructor sin argumentos** (puede ser `protected` o package-private). Hibernate lo necesita para instanciar por reflection.
- Los atributos ya **no deben ser `final`**.
- No es necesario agregar setters para que Hibernate funcione; setea los valores por reflection.

### ID y secuencias:

```java
@Id
@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "users_seq")
@SequenceGenerator(name = "users_seq", sequenceName = "users_id_seq")
private Long id;
```

> Los IDs siempre deben ser `Long` (no `long` primitivo, no `Integer`). Si una query nativa devuelve IDs como `Number` en lugar de `Long`, convertir con `.stream().map(Number::longValue)`.

### Mapeo de columnas:

```java
@Column(name = "nombre_columna", length = 255, nullable = false, unique = true)
private String email;
```

Equivalencias con el schema SQL:
- `VARCHAR(255)` → `length = 255`
- `NOT NULL` → `nullable = false`
- `UNIQUE` → `unique = true`
- `TEXT` → `@Column(columnDefinition = "TEXT")`
- Columna opcional → `nullable = true` (default)

> Si el nombre del atributo Java coincide exactamente con el nombre de la columna en BD, se puede omitir `@Column` y usar el default de Hibernate.

---

## 2. Relaciones entre entidades

### Regla general: reemplazar IDs por objetos

**JDBC (antes):**
```java
private Long authorId;
```

**JPA (después):**
```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "author_id")
private User author;
```

> En JPA el mundo es de objetos. Los IDs son un detalle de implementación de la BD.

### Tipos de relaciones:

**`@ManyToOne`** — lado "muchos" (la tabla que tiene la FK):
```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "author_id")
private User author;
```

El atributo `optional` indica si la relación puede ser nula:
- `optional = false` → la FK es requerida (NOT NULL); la entidad no puede existir sin esa relación.
- `optional = true` → la FK puede ser nula; la relación es débil o no siempre existe.

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)  // createdBy: siempre requerido
private User createdBy;

@ManyToOne(fetch = FetchType.LAZY, optional = true)   // assignedTo: puede no estar asignado
private User assignedTo;
```

**`@OneToMany`** — lado "uno" (la entidad que tiene la lista):
```java
@OneToMany(mappedBy = "author", fetch = FetchType.LAZY, orphanRemoval = false)
private List<Issue> reportedIssues = new ArrayList<>();
```

- `mappedBy` apunta al **nombre del atributo Java** en la entidad del otro lado (no el nombre de columna).
- `orphanRemoval = true` solo si la entidad es débil (no puede existir sin la relación).
- Inicializar listas como `new ArrayList<>()` para evitar `NullPointerException` y para coherencia con la BD (preferir lista vacía a `null`).

**`@ManyToMany`** — usar tabla intermedia con las FKs, no modelar la tabla join como entidad.

### Fetch: SIEMPRE LAZY por defecto

```java
fetch = FetchType.LAZY   // ← usar esto salvo excepción muy justificada
fetch = FetchType.EAGER  // ← PROHIBIDO como default; genera N+1 y trae todo el grafo
```

> EAGER en colecciones provoca joins que traen demasiada data. Si se necesita la colección, cargarla explícitamente en el DAO.

---

## 3. Implementación de los DAOs

### Reemplazar `JdbcTemplate` + `RowMapper` por `EntityManager`:

```java
@Repository
public class UserJpaDao implements UserDao {

    @PersistenceContext
    private EntityManager em;

    // ...
}
```

- **No declarar el DAO como singleton con estado compartido.** Spring gestiona el `EntityManager` automáticamente (proxy por thread). El `@PersistenceContext` inyecta el EM correcto para cada hilo.
- Eliminar todos los `RowMapper`. El mapeo lo hace JPA.

### Operaciones CRUD:

**Create:**
```java
// Instanciar SIN id (lo genera la secuencia)
User user = new User(username, email, password);
em.persist(user);
return user;  // después de persist, el objeto ya tiene id
```

**Find por id:**
```java
return Optional.ofNullable(em.find(User.class, id));
```

**Find con query (JQL):**
```java
return em.createQuery("FROM User u WHERE u.email = :email", User.class)
         .setParameter("email", email)
         .getResultList()
         .stream().findFirst();
```

**Update:**
> **Ver sección 7 sobre dirty checking.** En muchos casos el update es implícito. Si se necesita un `merge` explícito:
```java
em.merge(user);
```

### JQL — reglas de escritura:

- Escribir en términos del **modelo Java**, no de tablas/columnas SQL.
- `FROM User u WHERE u.email = :email` (no `FROM users WHERE email = ?`)
- Se puede navegar el árbol de objetos: `u.author.username = :name`
- Para columnas nullable: `WHERE u.assignee IS NULL`

### JPQL vs SQL nativo — cuándo usar cada uno

**Regla: JPQL por defecto. SQL nativo solo cuando JPQL no puede expresar la query.**

JPQL puede navegar relaciones `@ManyToOne` con punto — Hibernate genera el JOIN automáticamente. No hace falta SQL nativo para hacer JOINs entre entidades mapeadas:

```java
// MAL — SQL nativo innecesario para un JOIN que JPQL ya resuelve solo:
em.createNativeQuery(
    "SELECT COUNT(*) FROM rents r JOIN blocks b ON b.id = r.block_id " +
    "WHERE r.product_id = ? AND b.block_from <= ?");

// BIEN — JPQL navega r.block.blockFrom y genera el JOIN:
em.createQuery(
    "SELECT COUNT(r) FROM Rent r " +
    "WHERE r.product.id = :productId AND r.block.blockFrom <= :endDate",
    Long.class);
```

**SQL nativo es necesario solo cuando:**
- Se obtienen IDs paginados en el patrón 1+1 (necesita `LIMIT`/`OFFSET` a nivel SQL para no traer toda la tabla a memoria).
- Se usan funciones específicas de la BD que JPQL no expone (`ILIKE`, expresiones con `CURRENT_DATE`, etc.).
- La query opera sobre tablas sin `@Entity` mapeada.

**No usar SQL nativo para:**
- JOINs entre entidades que ya tienen `@ManyToOne` — JPQL los genera al navegar.
- Filtros con `WHERE`, `COUNT`, `IN`, `NOT IN`, `ORDER BY`.
- Cualquier query expresable en términos del modelo de objetos.

### Firmas del DAO — objetos, no IDs

Los métodos de escritura del DAO deben recibir objetos de dominio, no IDs, cuando la entidad tiene la relación mapeada como `@ManyToOne`:

```java
// MAL — firma de era JDBC:
Rent createRent(Long productId, Long blockId, Long renterId, BigDecimal total, Currency currency);

// BIEN — firma JPA:
Rent createRent(Product product, Block block, User renter, BigDecimal total, Currency currency);
```

Si el caller (service) solo dispone de IDs en ese punto, carga los objetos antes de llamar al DAO. Si el service ya recibió el objeto de una capa superior (ej. `User loggedUser` del `@ModelAttribute` del controller), lo pasa directamente — no extrae el ID para que el DAO lo vuelva a convertir en objeto.

---

## 4. Sesión y `@Transactional`

### El problema del lazy fuera de transacción:

Si se intenta acceder a una colección lazy **fuera de un contexto transaccional**, Hibernate lanza `LazyInitializationException` porque ya liberó la sesión de BD.

**Solución correcta:** un filtro que mantenga la sesión abierta durante todo el request. **Ya está configurado** en `web.xml`:

```xml
<filter>
    <filter-name>openEntityManagerInViewFilter</filter-name>
    <filter-class>org.springframework.orm.jpa.support.OpenEntityManagerInViewFilter</filter-class>
</filter>
<filter-mapping>
    <filter-name>openEntityManagerInViewFilter</filter-name>
    <url-pattern>/*</url-pattern>
</filter-mapping>
```

No agregar ni modificar este filtro.

> ⚠️ **No resolver esto haciendo logs o accediendo a las colecciones dentro de `@Transactional` como workaround** — eso equivale a hacer fetch EAGER y anula la ventaja del lazy.

### Regla: los métodos de Service deben tener `@Transactional`:

```java
@Transactional
public User getUserById(long id) { ... }

@Transactional(readOnly = true)  // para operaciones de solo lectura
public List<Issue> findAll() { ... }
```

---

## 5. Dirty Checking — PELIGRO

Hibernate rastrea los objetos obtenidos de la BD dentro de un contexto transaccional. Si un objeto se modifica, **al finalizar la transacción Hibernate emite un UPDATE automático**, sin que el DAO haya llamado a ningún método de persistencia.

### Regla crítica:

> **⚠️ NO MODIFICAR ENTIDADES JPA EN FORMA DIRECTA dentro de contextos de escritura (`@Transactional` sin `readOnly=true`)**

**MAL — genera UPDATE no deseado:**
```java
@Transactional
public void doSomething(long userId) {
    User user = userDao.findById(userId);
    user.setUsername("nuevoNombre");  // ← dirty checking → UPDATE automático al salir
}
```

**BIEN — usar el DAO explícitamente o trabajar en readOnly:**
```java
@Transactional(readOnly = true)
public User getUser(long userId) {
    return userDao.findById(userId);
}
```

### Comportamiento de dirty checking sobre colecciones:

Cuando Hibernate persiste cambios en el **orden** de una colección `@OneToMany`, **borra todas las filas de la tabla de relación y las reinserta en el nuevo orden**. Esto se debe a que usa el `ROWID` de inserción para preservar el orden.

Consecuencias:
- Ordenar una lista en memoria dentro de un `@Transactional` dispara un DELETE masivo + N INSERTs al salir.
- Es correcto funcionalmente, pero puede ser costoso en performance con listas grandes.
- Es otro motivo para ser muy consciente de qué se hace con entidades dentro de contextos de escritura.

### `em.getReference()` para poblar FK sin buscar el objeto:

Cuando se necesita una FK pero no el objeto completo:
```java
User author = em.getReference(User.class, authorId);
// No ejecuta SELECT; crea un proxy con el id
issue.setAuthor(author);
```

---

## 6. Paginación — Patrón 1+1 Queries (OBLIGATORIO)

### El problema con `setFirstResult` / `setMaxResults` en JQL con joins:

Cuando una entidad tiene relaciones OneToMany y el fetch no es estrictamente LAZY en runtime, JPA no puede hacer `LIMIT/OFFSET` a nivel SQL porque `1 row ≠ 1 entidad`. Hibernate termina trayendo **toda la tabla a memoria** y paginando en Java → catastrófico en performance.

### Solución obligatoria: modelo 1+1 queries

**Query 1 — SQL nativo para obtener los IDs paginados:**
```java
List<Number> ids = em.createNativeQuery(
    "SELECT id FROM issues WHERE ... ORDER BY created_at DESC"
)
.setFirstResult(page * pageSize)
.setMaxResults(pageSize)
.getResultList();

if (ids.isEmpty()) return Collections.emptyList();
```

**Query 2 — JQL para traer las entidades por esos IDs (repetir el ORDER BY):**
```java
return em.createQuery(
    "FROM Issue i WHERE i.id IN :ids ORDER BY i.createdAt DESC", Issue.class
)
.setParameter("ids", ids.stream().map(Number::longValue).collect(toList()))
.getResultList();
```

> - Siempre chequear si `ids` está vacío antes de ejecutar la segunda query para evitar queries vacías.
> - Repetir el `ORDER BY` en ambas queries con el mismo criterio.
> - Si la query nativa devuelve `Long` directamente falla; mapear con `List<Number>` y convertir con `.longValue()`.

---

## 7. Enums

```java
@Enumerated(EnumType.STRING)  // guardar el nombre del enum, no el ordinal
private Priority priority;
```

- Usar `EnumType.STRING` (legible en BD, tolerante a reordenar el enum).
- **Nunca cambiar los nombres de los valores del enum** una vez que hay datos en producción.
- No usar `EnumType.ORDINAL` (frágil: agregar un valor en el medio rompe todo).

---

## 8. Checklist de migración por archivo

Para cada `XxxJdbcDao` existente:

- [ ] Crear `XxxJpaDao` que implementa la misma interfaz `XxxDao`
- [ ] **Quitar `@Repository` del `XxxJdbcDao` anterior** para que Spring no encuentre dos candidatos para el mismo bean
- [ ] Inyectar `EntityManager` con `@PersistenceContext`
- [ ] Eliminar `JdbcTemplate` y `RowMapper`
- [ ] Reescribir cada método usando `em.find`, `em.persist`, `em.createQuery` (JQL)
- [ ] Verificar que los nombres de columnas en `@Column` coincidan con el schema actual
- [ ] Reemplazar todos los atributos `Long xyzId` por referencias al objeto (`@ManyToOne`)
- [ ] Agregar constructor sin argumentos en todos los modelos
- [ ] Quitar `final` de los atributos de los modelos
- [ ] Revisar que toda paginación use el patrón 1+1 queries con SQL nativo
- [ ] Revisar que todos los fetch sean LAZY excepto excepciones
- [ ] Reemplazar todo SQL nativo que pueda expresarse en JPQL (JOINs, WHERE, COUNT, IN) — ver sección "JPQL vs SQL nativo"
- [ ] Verificar que los métodos de escritura del DAO reciben objetos de dominio, no IDs primitivos