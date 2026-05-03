
## Logging

The app uses **SLF4J + Logback** (config in `webapp/src/main/resources/logback.xml`). Default level for `ar.edu.itba.*` is `INFO`; override in dev with `-Dar.edu.itba.log.level=DEBUG`.

### When to add a logger

Every new `*ServiceImpl` method that mutates state, transitions a state machine, sends an email, issues a token, or rejects a business rule **must** include a log line. Pure read methods (`findById`, `getX`, etc.) generally do not need logs unless they implement non-trivial logic worth tracing.

Declare the logger as:

```java
private static final Logger LOGGER = LoggerFactory.getLogger(MyServiceImpl.class);
```

### Log levels

Pick the level by **what the event means**, not by how interesting it feels:

| Level | Use for |
|---|---|
| `INFO` | Successful mutations, state transitions, scheduled jobs starting/finishing, emails sent, tokens issued. The default for "something happened that an admin would want to see in the file." |
| `WARN` | Business rules rejected (ownership violation, invalid state transition, validation failure, cooldown hit). The operation didn't crash but it didn't proceed either. |
| `ERROR` | Unexpected failures with stack trace (`LOGGER.error("...", e)`). Especially important inside `@Async` methods where exceptions otherwise vanish. |
| `DEBUG` | Verbose tracing only useful in dev. Keep these rare — most events should be `INFO` or above. |

### What NEVER to log (PII)

The following must **never** appear in any log message, even partially:

- User name, surname, address
- CBU
- Verification or password-reset tokens (or any fragment of them)
- Passwords (raw or hashed)

What **is** allowed:

- Identifiers: `userId`, `productId`, `rentId`, `blockId`, `imageId`
- User email (decided as acceptable for this project)
- Enum values (`RentStatus`, `Category`, `ProductStatus`, etc.)
- Booleans / counts / amounts / currency codes

### Message format

Use SLF4J parameterized logging — never string concatenation.

```java
// Good
LOGGER.info("Rent transitioned rentId={} {} -> {}", rentId, expected, next);

// Bad
LOGGER.info("Rent transitioned rentId=" + rentId + " " + expected + " -> " + next);
```

Conventional shape: a short verb-led summary, then `key=value` pairs for the relevant identifiers.

### Async methods

Methods annotated `@Async` swallow exceptions silently. Wrap the risky call in `try/catch (RuntimeException e)` and log at `ERROR` with the exception so SMTP/IO failures stay visible.