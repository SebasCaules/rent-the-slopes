# Plan 01 — Model & Contracts

> **Feature:** Provider reply to review
> **Fase:** 1 de 4 — cambios en el modelo y las interfaces. Sin lógica, sin SQL, sin tests.
> **Pre-requisito:** ninguno.
> **Output:** compila `mvn test-compile -pl models,persistence-contracts,service-contracts -am`.

---

## Archivos a modificar / crear

| Archivo | Acción |
|---------|--------|
| `models/.../Review.java` | Agregar 2 campos, 3 getters, 1 método de dominio |
| `persistence-contracts/.../ReviewDao.java` | Agregar 1 método |
| `service-contracts/.../ReviewService.java` | Agregar 1 método |
| `service-contracts/.../exceptions/ReviewAlreadyRepliedException.java` | **Crear** |

---

## 1. `models/src/main/java/ar/edu/itba/paw/models/Review.java`

### Qué agregar

Dos campos JPA mapeados a las columnas que agrega la migración V38 (ver Plan 02). Nacen `null` al crear una reseña — el constructor existente no cambia.

```java
@Column(name = "reply")
private String reply;

@Column(name = "reply_created_at")
private LocalDateTime replyCreatedAt;
```

Tres getters:

```java
public String getReply() { return reply; }
public LocalDateTime getReplyCreatedAt() { return replyCreatedAt; }
public boolean hasReply() { return reply != null; }
```

Método de dominio que invoca el DAO sobre la entidad managed:

```java
public void addReply(final String reply, final LocalDateTime repliedAt) {
    this.reply = reply;
    this.replyCreatedAt = repliedAt;
}
```

> El constructor público `Review(rent, rating, comment, createdAt)` **no cambia** — `reply` y `replyCreatedAt` nacen `null`.
> La anotación `@Column` hace que Hibernate mapee las columnas automáticamente. Como son nullable en BD, no hay `nullable = false`.

### Import a agregar (si no está)

```java
import java.time.LocalDateTime; // ya debería existir
```

---

## 2. `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ReviewDao.java`

### Qué agregar

```java
import java.time.LocalDateTime;

/** Persists the provider's reply on an existing review. Returns the updated review. */
Review addReply(Long reviewId, String reply, LocalDateTime repliedAt);
```

Agregar al final de la interfaz, antes del `}`.

---

## 3. `service-contracts/src/main/java/ar/edu/itba/paw/services/ReviewService.java`

### Qué agregar

```java
import ar.edu.itba.paw.models.Review;

/**
 * Adds the product owner's reply to the review of the given rent.
 * Authorization (caller == provider) is enforced by @PreAuthorize on the controller, not here.
 *
 * @throws ar.edu.itba.paw.services.exceptions.ResourceNotFoundException     if the rent has no review
 * @throws ar.edu.itba.paw.services.exceptions.ReviewAlreadyRepliedException if the review already has a reply
 */
Review replyToReview(Long rentId, String reply);
```

Agregar al final de la interfaz, antes del `}`.

---

## 4. `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ReviewAlreadyRepliedException.java`

### Crear

```java
package ar.edu.itba.paw.services.exceptions;

public class ReviewAlreadyRepliedException extends RuntimeException {

    public ReviewAlreadyRepliedException() {
        super("Review already has a provider reply");
    }
}
```

> Plain `RuntimeException`. El mapeo a HTTP 409 va en `GlobalExceptionHandler` (Plan 04) — **no** `@ResponseStatus` en la excepción. Convención `docs/architecture.md`.
> Ubicación: mismo paquete que `AlreadyReviewedException`, `RentNotFoundException`, etc. ya existentes.

---

## Verificación

```bash
mvn test-compile -pl models,persistence-contracts,service-contracts -am -q
```

Debe terminar sin errores. No hay tests en esta fase.

> **Siguiente paso:** Plan 02 (persistencia) y Plan 03 (servicio) pueden hacerse en cualquier orden una vez que este plan compile.
