# [A3] Emails `@Async` disparados antes del commit — ALTA

> Severidad: **ALTA**. Tiempo: 2-3 h.

## Problema

`emailService.sendXxx(...)` es `@Async` y se dispara desde dentro de métodos `@Transactional` (10+ sitios en `RentServiceImpl`, `ReportServiceImpl`, `LocationServiceImpl`). El thread async puede empezar antes del commit y:
- Leer estado de la BD que aún no está commiteado (LazyInitializationException si la entidad estaba en la sesión del thread original).
- Si el commit falla luego, el mail ya salió: el usuario recibe "approved" cuando el estado quedó en `PENDING`.

`docs/architecture.md` §"Transaction management":
> *"Service methods invoked by `@Async` need to be aware that `@Transactional` does not propagate the active transaction to the async thread."*

## Fix

Reemplazar `emailService.sendXxx(payload)` por publicación de evento + listener `@TransactionalEventListener(phase = AFTER_COMMIT)`:

```java
// 1. Definir event en services.event
public class RentApprovedEvent {
    private final Long rentId;
    private final RentEmailPayload payload;   // payload completo, resuelto antes del commit
    // ...
}

// 2. En RentServiceImpl.approveRent (dentro del @Transactional):
@Transactional
public Rent approveRent(Long rentId, Long providerId) {
    final Rent rent = ...;
    // ... cambios
    final RentEmailPayload payload = buildPayload(rent);     // ← resolver lazy fields acá
    eventPublisher.publishEvent(new RentApprovedEvent(rent.getId(), payload));
    return rent;
}

// 3. Listener en EmailEventListener (o el EmailService directamente):
@Component
public class EmailEventListener {
    @Autowired private EmailService emailService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void onRentApproved(RentApprovedEvent ev) {
        emailService.sendRentApproved(ev.getPayload());
    }
}
```

El listener corre `@Async` después del commit. Si el commit falla, el event no se publica y el mail no se envía.

## Archivos afectados (~10 sitios)

`RentServiceImpl.java:88,151,160,185,196,205,225,234`, `ReportServiceImpl.java:89,103`, `LocationServiceImpl.java:75-79`.

## Verificación

- Forzar rollback en un test de servicio (`@Transactional` que tira excepción al final) y confirmar que el mail no salió.
- `mvn test`.

## Justificación

- `docs/architecture.md` §"Transaction management" + §"Async methods"
- `wiki/concepts/aop-transactions.md`
- `wiki/sources/correcciones-segunda-entrega.md` — **trampa explícita del TP2**: "@Async + @Transactional accediendo a relaciones lazy sin materializar"
