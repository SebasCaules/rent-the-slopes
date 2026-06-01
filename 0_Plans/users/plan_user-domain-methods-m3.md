# Plan: reducir superficie de mutación de `User` (hallazgo M3)

> **Auditoría:** V4 hallazgo M3 — `User` tiene 23 setters públicos, incluyendo `setRole`, `setEnabled`, `setPassword`, `setVerificationToken`, etc. Cualquier capa puede llamarlos directamente.
> **Objetivo:** reemplazar 13 setters cohesivos de operaciones sensibles por métodos de dominio; conservar ~10 setters de actualización de perfil individual que el DAO usa legítimamente uno a uno.
> **Archivos afectados:** `models/User.java`, `persistence/UserJpaDao.java`, `services/UserServiceImpl.java:276`, tests de servicio.
> **Regla de fases:** cada fase es vertical (toca todos los archivos necesarios para una operación completa), compila independientemente y es committeable sola.

---

## Contexto

`UserJpaDao` usa el patrón `em.find(User.class, id)` → `user.setX(...)` → `em.flush()` para todas las mutaciones. Eso obliga a que los setters sean `public`. El problema no es el DAO (que es el único escritor legítimo) sino que esa apertura permite que controllers, validators o cualquier otra capa llamen `user.setRole(ADMIN)` o `user.setEnabled(false)` sin restricción.

La solución es agrupar las mutaciones de múltiples campos en **métodos de dominio** en `User`, actualizar el DAO para llamarlos, y eliminar los setters individuales que quedan huérfanos. Los setters de campos de perfil (nombre, dirección, etc.) que se actualizan de a uno se conservan.

---

## Setters a mantener (10 — actualización de perfil campo a campo)

| Setter | Motivo |
|---|---|
| `setName` | `UserJpaDao.updateName` |
| `setSurname` | `UserJpaDao.updateSurname` |
| `setPassword` | `UserJpaDao.updatePassword`, `updateProfile` |
| `setAddress` | `UserJpaDao.updateAddress` |
| `setAvailabilityFrom` / `setAvailabilityTo` | `UserJpaDao.updateAvailability` |
| `setProfilePicture` | `UserJpaDao.updateProfilePicture` |
| `setPreferredLanguage` | `UserJpaDao.updatePreferredLanguage` |
| `setCbu` | `UserJpaDao.updateCbu` |
| `setRole` | `UserJpaDao.updateRole` — acción puntual en una sola línea, queda |

---

## Fase 0 — Completar el `Builder` con los campos de desactivación faltantes

**Por qué va primero:** el Builder omite 4 campos que se agregaron al entity cuando se implementó la desactivación y nunca se completó. Es una deuda independiente del refactor de dominio; corregirla primero evita tener que tocar el Builder en la mitad del refactor.

**Cambios solo en `models/User.java`:**

En `Builder`, agregar 4 campos y sus métodos fluent:
```java
private boolean enabled = true;
private LocalDateTime deactivatedAt;
private Long deactivatedByUserId;
private String deactivationReason;

public Builder enabled(final boolean v)              { this.enabled = v; return this; }
public Builder deactivatedAt(final LocalDateTime v)  { this.deactivatedAt = v; return this; }
public Builder deactivatedByUserId(final Long v)     { this.deactivatedByUserId = v; return this; }
public Builder deactivationReason(final String v)    { this.deactivationReason = v; return this; }
```

En `User(Builder b)`, agregar las 4 asignaciones:
```java
this.enabled = b.enabled;
this.deactivatedAt = b.deactivatedAt;
this.deactivatedByUserId = b.deactivatedByUserId;
this.deactivationReason = b.deactivationReason;
```

**Setters eliminados:** ninguno — solo se añade al Builder.  
**Compilación:** `mvn clean package -pl models` verde.

---

## Fase 1 — Flujo admin invite: `consumeAdminInvite()`

**Operación cubierta:** consumir un invite de admin (marcar `invitedAsAdmin=false` y limpiar token + expiración).

**Cambios en `models/User.java`:** agregar método de dominio y eliminar 3 setters.
```java
// AGREGAR
public void consumeAdminInvite() {
    this.invitedAsAdmin = false;
    this.adminInviteToken = null;
    this.adminInviteExpiresAt = null;
}

// ELIMINAR
public void setInvitedAsAdmin(final boolean invitedAsAdmin) { ... }
public void setAdminInviteToken(final String adminInviteToken) { ... }
public void setAdminInviteExpiresAt(final LocalDateTime adminInviteExpiresAt) { ... }
```

**Cambios en `persistence/UserJpaDao.java`** — método `consumeAdminInvite` (línea 78–80):
```java
// ANTES
user.setAdminInviteToken(null);
user.setAdminInviteExpiresAt(null);
user.setInvitedAsAdmin(false);

// DESPUÉS
user.consumeAdminInvite();
```

**Cambios en `services/UserServiceImpl.java`** — línea 276:
```java
// ANTES
promoted.setInvitedAsAdmin(false);

// DESPUÉS
promoted.consumeAdminInvite();
```

**Compilación:** `mvn clean package` verde.

---

## Fase 2 — Flujo verificación de email: `markAsVerified()`, `issueVerificationToken()`, `clearVerificationToken()`

**Por qué los tres juntos:** los 4 setters de verificación (`setVerified`, `setVerificationToken`, `setVerificationTokenExpiration`, `setVerificationTokenIssuedAt`) son compartidos entre los tres métodos DAO de este flujo. Si se migra solo uno, los otros dos todavía referencian los setters y no se pueden eliminar. Migrar los tres en una sola fase permite eliminar los 4 setters al final.

**Cambios en `models/User.java`:** agregar 3 métodos de dominio y eliminar 4 setters.
```java
// AGREGAR
public void markAsVerified() {
    this.verified = true;
    this.verificationToken = null;
    this.verificationTokenExpiration = null;
    this.verificationTokenIssuedAt = null;
}

public void issueVerificationToken(final String token,
                                   final LocalDateTime exp,
                                   final LocalDateTime issuedAt) {
    this.verificationToken = token;
    this.verificationTokenExpiration = exp;
    this.verificationTokenIssuedAt = issuedAt;
}

public void clearVerificationToken() {
    this.verificationToken = null;
    this.verificationTokenExpiration = null;
    this.verificationTokenIssuedAt = null;
}

// ELIMINAR
public void setVerified(final boolean verified) { ... }
public void setVerificationToken(final String verificationToken) { ... }
public void setVerificationTokenExpiration(final LocalDateTime verificationTokenExpiration) { ... }
public void setVerificationTokenIssuedAt(final LocalDateTime verificationTokenIssuedAt) { ... }
```

**Cambios en `persistence/UserJpaDao.java`** — 3 métodos:

`markVerified` (línea 276–279):
```java
// ANTES
user.setVerified(true);
user.setVerificationToken(null);
user.setVerificationTokenExpiration(null);
user.setVerificationTokenIssuedAt(null);
// DESPUÉS
user.markAsVerified();
```

`setVerificationToken` (línea 290–292):
```java
// ANTES
user.setVerificationToken(token);
user.setVerificationTokenExpiration(expiresAt);
user.setVerificationTokenIssuedAt(issuedAt);
// DESPUÉS
user.issueVerificationToken(token, expiresAt, issuedAt);
```

`clearVerificationToken` (línea 321–323):
```java
// ANTES
user.setVerificationToken(null);
user.setVerificationTokenExpiration(null);
user.setVerificationTokenIssuedAt(null);
// DESPUÉS
user.clearVerificationToken();
```

**Compilación:** `mvn clean package` verde.

---

## Fase 3 — Flujo reset de contraseña: `issueResetToken()`, `clearPasswordResetToken()`

**Por qué los dos juntos:** mismo razonamiento que Fase 2 — `setResetToken` y `setResetTokenExpiration` son compartidos por los dos métodos DAO de este flujo.

**Cambios en `models/User.java`:** agregar 2 métodos de dominio y eliminar 2 setters.
```java
// AGREGAR
public void issueResetToken(final String token, final LocalDateTime exp) {
    this.resetToken = token;
    this.resetTokenExpiration = exp;
}

public void clearPasswordResetToken() {
    this.resetToken = null;
    this.resetTokenExpiration = null;
}

// ELIMINAR
public void setResetToken(final String resetToken) { ... }
public void setResetTokenExpiration(final LocalDateTime resetTokenExpiration) { ... }
```

**Cambios en `persistence/UserJpaDao.java`** — 2 métodos:

`setResetToken` (línea 332–333):
```java
// ANTES
user.setResetToken(token);
user.setResetTokenExpiration(expiresAt);
// DESPUÉS
user.issueResetToken(token, expiresAt);
```

`clearResetToken` (línea 350–351):
```java
// ANTES
user.setResetToken(null);
user.setResetTokenExpiration(null);
// DESPUÉS
user.clearPasswordResetToken();
```

**Compilación:** `mvn clean package` verde.

---

## Fase 4 — Flujo desactivación: `deactivate()`, `reactivate()`

**Por qué los dos juntos:** `setEnabled`, `setDeactivatedAt`, `setDeactivatedByUserId` y `setDeactivationReason` son usados en ambas ramas (activar/desactivar) del mismo método DAO `updateDeactivation`.

**Cambios en `models/User.java`:** agregar 2 métodos de dominio y eliminar 4 setters.
```java
// AGREGAR
public void deactivate(final Long byUserId, final LocalDateTime at, final String reason) {
    this.enabled = false;
    this.deactivatedAt = at;
    this.deactivatedByUserId = byUserId;
    this.deactivationReason = reason;
}

public void reactivate() {
    this.enabled = true;
    this.deactivatedAt = null;
    this.deactivatedByUserId = null;
    this.deactivationReason = null;
}

// ELIMINAR
public void setEnabled(final boolean enabled) { ... }
public void setDeactivatedAt(final LocalDateTime deactivatedAt) { ... }
public void setDeactivatedByUserId(final Long deactivatedByUserId) { ... }
public void setDeactivationReason(final String deactivationReason) { ... }
```

**Cambios en `persistence/UserJpaDao.java`** — método `updateDeactivation` (línea 399–402):
```java
// ANTES
user.setEnabled(enabled);
user.setDeactivatedAt(deactivatedAt);
user.setDeactivatedByUserId(deactivatedByUserId);
user.setDeactivationReason(deactivationReason);

// DESPUÉS
if (enabled) {
    user.reactivate();
} else {
    user.deactivate(deactivatedByUserId, deactivatedAt, deactivationReason);
}
```

**Cambios en tests** — migrar los 8 usos de `setEnabled`:

| Archivo | Línea | Cambio |
|---|---|---|
| `UserServiceImplTest.java` | 1014 | `target.setEnabled(false)` → `target.deactivate(0L, LocalDateTime.now(), "test")` |
| `UserServiceImplTest.java` | 1042, 1045, 1067 | ídem |
| `UserServiceImplTest.java` | 1173, 1176 | `updated.setEnabled(true)` → `updated.reactivate()` |
| `RentServiceImplTest.java` | 170 | `disabledProvider.setEnabled(false)` → `disabledProvider.deactivate(0L, LocalDateTime.now(), "test")` |
| `ProductServiceImplTest.java` | 200 | `disabledProvider.setEnabled(false)` → `disabledProvider.deactivate(0L, LocalDateTime.now(), "test")` |

**Compilación:** `mvn clean package` verde. `mvn test -pl services,persistence` verde.

---

## Checklist

- [ ] Fase 0: Builder completo — `mvn clean package -pl models` verde
- [ ] Fase 1: `consumeAdminInvite()` — `mvn clean package` verde
- [ ] Fase 2: verificación de email — `mvn clean package` verde
- [ ] Fase 3: reset de contraseña — `mvn clean package` verde
- [ ] Fase 4: desactivación + tests — `mvn clean package` + `mvn test -pl services,persistence` verdes
