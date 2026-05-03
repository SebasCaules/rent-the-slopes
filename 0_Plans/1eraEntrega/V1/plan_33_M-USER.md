# [M-USER] `User` con 5 constructores — code smell — BAJA

> Auditor: Claudio. Severidad: **BAJA** (OPCIONAL). Tiempo estimado: 1-2 h. **NO bloquea entrega**.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

`User.java` tiene **5 constructores telescoping** (líneas 25-71). Cada uno acepta un subset de los 16 campos y delega al de arriba con defaults. El patrón es funcional pero genera:

1. **Ambigüedad para el caller**. ¿Cuál constructor uso para crear un `User` con email + password + verified pero sin tokens? Hay que mirar las firmas y deducir.
2. **Dificultad para extender**. Agregar un campo nuevo requiere actualizar TODOS los constructores en cascada.
3. **Sin defaults explícitos**. El constructor "corto" que pasa `null, null, null, null, null` para tokens no documenta el porqué.
4. **Tests confusos**. `new User(7L, "John", "Doe", "john@test.com", hash, null)` requiere recordar el orden de 6 parámetros sin nombres.

PAW Wiki (`concepts/Modelo de Dominio.md`):
> *Modelos inmutables con > 4 campos: considerar Builder. Telescoping constructors son aceptables para 2-3 variantes pero no más.*

5 constructores ya está fuera de la zona de confort. Builder es la salida canónica.

**MARCADO COMO OPCIONAL**: El TODO lo categoriza BAJA. Si la entrega está cerca, dejar para Sprint 3. Si hay tiempo, aplicar.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `models/src/main/java/ar/edu/itba/paw/models/User.java` (líneas 25-71)
```java
public User(Long id, String name, String surname, String email, String password,
            Long profilePictureId, String address, LocalTime availabilityTime,
            boolean verified, String verificationToken, LocalDateTime verificationTokenExpiration,
            LocalDateTime verificationTokenIssuedAt, String resetToken,
            LocalDateTime resetTokenExpiration, String preferredLanguage, String cbu) {
    this.id = id;
    // ... 16 asignaciones
}

public User(Long id, String name, String surname, String email, String password,
            Long profilePictureId, String address, LocalTime availabilityTime,
            boolean verified, String verificationToken, LocalDateTime verificationTokenExpiration,
            LocalDateTime verificationTokenIssuedAt, String resetToken,
            LocalDateTime resetTokenExpiration, String preferredLanguage) {
    this(id, name, surname, email, password, profilePictureId, address, availabilityTime,
            verified, verificationToken, verificationTokenExpiration, verificationTokenIssuedAt,
            resetToken, resetTokenExpiration, preferredLanguage, null);
}

public User(Long id, String name, String surname, String email, String password,
            Long profilePictureId, String address, LocalTime availabilityTime, boolean verified) {
    this(id, name, surname, email, password, profilePictureId, address, availabilityTime,
            verified, null, null, null, null, null, null);
}

public User(Long id, String name, String surname, String email, String password,
            Long profilePictureId, String address, LocalTime availabilityTime) {
    this(id, name, surname, email, password, profilePictureId, address, availabilityTime, false);
}

public User(Long id, String name, String surname, String email, String password, Long profilePictureId) {
    this(id, name, surname, email, password, profilePictureId, null, null, false);
}
```

Campos (16):
```java
private final Long id;
private final String name;
private final String surname;
private final String email;
private final String password;
private final Long profilePictureId;
private final String address;
private final LocalTime availabilityTime;
private final boolean verified;
private final String verificationToken;
private final LocalDateTime verificationTokenExpiration;
private final LocalDateTime verificationTokenIssuedAt;
private final String resetToken;
private final LocalDateTime resetTokenExpiration;
private final String preferredLanguage;
private final String cbu;
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `models/src/main/java/ar/edu/itba/paw/models/User.java` — agregar `User.Builder` + reducir constructores a 1 (o 2: full + builder-target).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Agregar `User.Builder`

Archivo: `models/src/main/java/ar/edu/itba/paw/models/User.java`

REEMPLAZAR el archivo entero por:
```java
package ar.edu.itba.paw.models;

import java.time.LocalDateTime;
import java.time.LocalTime;

public class User {

    private final Long id;
    private final String name;
    private final String surname;
    private final String email;
    private final String password;
    private final Long profilePictureId;
    private final String address;
    private final LocalTime availabilityTime;
    private final boolean verified;
    private final String verificationToken;
    private final LocalDateTime verificationTokenExpiration;
    private final LocalDateTime verificationTokenIssuedAt;
    private final String resetToken;
    private final LocalDateTime resetTokenExpiration;
    private final String preferredLanguage;
    private final String cbu;

    private User(final Builder b) {
        this.id = b.id;
        this.name = b.name;
        this.surname = b.surname;
        this.email = b.email;
        this.password = b.password;
        this.profilePictureId = b.profilePictureId;
        this.address = b.address;
        this.availabilityTime = b.availabilityTime;
        this.verified = b.verified;
        this.verificationToken = b.verificationToken;
        this.verificationTokenExpiration = b.verificationTokenExpiration;
        this.verificationTokenIssuedAt = b.verificationTokenIssuedAt;
        this.resetToken = b.resetToken;
        this.resetTokenExpiration = b.resetTokenExpiration;
        this.preferredLanguage = b.preferredLanguage;
        this.cbu = b.cbu;
    }

    /**
     * Convenience constructor preserved for legacy callers (DAO row mappers, tests).
     * New code should prefer {@link Builder}.
     */
    public User(final Long id, final String name, final String surname, final String email,
                final String password, final Long profilePictureId) {
        this(builder().id(id).name(name).surname(surname).email(email).password(password)
                .profilePictureId(profilePictureId));
    }

    public static Builder builder() {
        return new Builder();
    }

    // ===== Getters (idénticos a antes) =====

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getSurname() { return surname; }
    public String getEmail() { return email; }
    public String getPassword() { return password; }
    public Long getProfilePictureId() { return profilePictureId; }
    public String getAddress() { return address; }
    public LocalTime getAvailabilityTime() { return availabilityTime; }
    public boolean isVerified() { return verified; }
    public String getVerificationToken() { return verificationToken; }
    public LocalDateTime getVerificationTokenExpiration() { return verificationTokenExpiration; }
    public LocalDateTime getVerificationTokenIssuedAt() { return verificationTokenIssuedAt; }
    public String getResetToken() { return resetToken; }
    public LocalDateTime getResetTokenExpiration() { return resetTokenExpiration; }
    public String getPreferredLanguage() { return preferredLanguage; }
    public String getCbu() { return cbu; }

    public boolean hasValidVerificationToken() {
        return verificationToken != null
                && verificationTokenExpiration != null
                && LocalDateTime.now().isBefore(verificationTokenExpiration);
    }

    public boolean hasValidResetToken() {
        return resetToken != null
                && resetTokenExpiration != null
                && LocalDateTime.now().isBefore(resetTokenExpiration);
    }

    // ===== Builder =====

    public static class Builder {
        private Long id;
        private String name;
        private String surname;
        private String email;
        private String password;
        private Long profilePictureId;
        private String address;
        private LocalTime availabilityTime;
        private boolean verified;
        private String verificationToken;
        private LocalDateTime verificationTokenExpiration;
        private LocalDateTime verificationTokenIssuedAt;
        private String resetToken;
        private LocalDateTime resetTokenExpiration;
        private String preferredLanguage;
        private String cbu;

        public Builder id(final Long v) { this.id = v; return this; }
        public Builder name(final String v) { this.name = v; return this; }
        public Builder surname(final String v) { this.surname = v; return this; }
        public Builder email(final String v) { this.email = v; return this; }
        public Builder password(final String v) { this.password = v; return this; }
        public Builder profilePictureId(final Long v) { this.profilePictureId = v; return this; }
        public Builder address(final String v) { this.address = v; return this; }
        public Builder availabilityTime(final LocalTime v) { this.availabilityTime = v; return this; }
        public Builder verified(final boolean v) { this.verified = v; return this; }
        public Builder verificationToken(final String v) { this.verificationToken = v; return this; }
        public Builder verificationTokenExpiration(final LocalDateTime v) { this.verificationTokenExpiration = v; return this; }
        public Builder verificationTokenIssuedAt(final LocalDateTime v) { this.verificationTokenIssuedAt = v; return this; }
        public Builder resetToken(final String v) { this.resetToken = v; return this; }
        public Builder resetTokenExpiration(final LocalDateTime v) { this.resetTokenExpiration = v; return this; }
        public Builder preferredLanguage(final String v) { this.preferredLanguage = v; return this; }
        public Builder cbu(final String v) { this.cbu = v; return this; }

        public User build() {
            return new User(this);
        }
    }
}
```

### Paso 4.2 — Migrar callers existentes

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10
grep -rn "new User(" --include="*.java"
```

Para cada caller, decidir:
- **Sigue compilando con el constructor `User(id, name, surname, email, password, profilePictureId)`** → no cambiar (compatible).
- **Usa uno de los 4 constructores eliminados** → migrar a `User.builder().id(...).name(...).build()`.

Sitios típicos:
- `UserJdbcDao` (mapper) — el row mapper construye `User` con todos los campos. Migrar a:
  ```java
  return User.builder()
      .id(rs.getLong("id"))
      .name(rs.getString("name"))
      .surname(rs.getString("surname"))
      .email(rs.getString("email"))
      .password(rs.getString("password"))
      .profilePictureId(rs.getObject("profile_picture_id", Long.class))
      .address(rs.getString("address"))
      .availabilityTime(rs.getTime("availability_time") != null ? rs.getTime("availability_time").toLocalTime() : null)
      .verified(rs.getBoolean("verified"))
      .verificationToken(rs.getString("verification_token"))
      // ... resto
      .build();
  ```
- Tests (`UserServiceImplTest`, etc.) — la mayoría usa el constructor de 6 args (`User(id, name, surname, email, password, profilePictureId)`) que se mantiene. NO necesitan cambio.

### Paso 4.3 — Mantener compatibilidad

El constructor de 6 args se mantiene como conveniencia para tests existentes. Los otros 4 constructores telescoping se eliminan — los callers que los usaban deben migrar al builder.

Si la migración es invasiva, fase intermedia: dejar TODOS los constructores actuales como `@Deprecated` y agregar el builder. Pre-Sprint 3 eliminar los `@Deprecated`.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Solo 1-2 constructores en User.java
grep -c "public User(" models/src/main/java/ar/edu/itba/paw/models/User.java
# Esperado: 1 o 2

# B. Builder existe
grep -n "static class Builder\|User.builder()" models/src/main/java/ar/edu/itba/paw/models/User.java
# Esperado: 2+ matches

# C. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales

No aplica — refactor de modelo. La app sigue funcionando idéntico.

### 5.3 Tests a agregar

Test del builder (opcional):
```java
@Test
public void testUserBuilderProducesUserWithAllFields() {
    // 1. Arrange
    final User u = User.builder()
        .id(7L)
        .name("[NAME]")
        .surname("[SURNAME]")
        .email("[EMAIL]@example.com")
        .password("[PW]")
        .verified(true)
        .build();

    // 2. Exercise (no exercise — el build es la operación)

    // 3. Assert
    Assertions.assertEquals(7L, u.getId());
    Assertions.assertEquals("[NAME]", u.getName());
    Assertions.assertTrue(u.isVerified());
}
```

## 6. RIESGOS Y EDGE CASES

- **Compatibilidad de tests**. Si los tests existentes usan los 4 constructores eliminados (no solo el de 6 args), van a romper. Migrar caso por caso.
- **DAO row mapper**. `UserJdbcDao` probablemente usa el constructor de 16 args. Migrar a builder limpia el código.
- **`@JsonCreator` para REST**. Si en sprints futuros se serializa `User` con Jackson, agregar `@JsonCreator` al builder o al constructor primario.
- **Coordinación**: ningún plan depende. Atómico.
- **Decisión OPCIONAL**: si tiempo escaso pre-entrega, dejar como BAJA y postponer a Sprint 3.

## 7. DEFINICIÓN DE HECHO

- [ ] `User.java` tiene `Builder` interno con setters fluentes.
- [ ] El número de constructores de `User` se redujo a 1 (privado, builder-target) o 2 (privado + 1 conveniencia).
- [ ] Callers principales migrados al builder.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] (Opcional) Test del builder existe.
