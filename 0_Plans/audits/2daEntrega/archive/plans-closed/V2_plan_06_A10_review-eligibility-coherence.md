# [A10] Eligibility de review incoherente — 3 definiciones — ALTA

> Severidad: **ALTA**. Tiempo: 1-2 h.

## Problema

`ReviewServiceImpl` tiene 3 definiciones de "renter puede dejar review" que no coinciden:
- `createReview` valida `status.isCompleted + block_to < today`
- `isEligibleForReview` valida `PAYMENT_ACCEPTED + block_to OR RETURN_PENDING OR RETURNED`
- `findEligibleRentForReview` valida solo `PAYMENT_ACCEPTED sin block_to`
- `RentData.isFinished` es una cuarta variante

Reproducible: renter en `RETURN_PENDING` ve el CTA "Leave review" (`isEligibleForReview` lo permite), postea, recibe 400 (`createReview` rechaza porque `status.isCompleted` = false).

## Fix

Extraer la regla a un solo lugar:

`models/Rent.java`:
```java
public boolean isReviewable(final LocalDate today) {
    if (getStatus() != RentStatus.PAYMENT_ACCEPTED &&
        getStatus() != RentStatus.RETURNED) return false;
    if (getBlock() == null) return false;
    return today.isAfter(getBlock().getBlockTo());
}
```

(Definir con el equipo cuál es la regla correcta. Si `RETURN_PENDING` debe poder, agregarlo. Si no debe, sacarlo del `isEligibleForReview`.)

Después:
- `createReview` valida `if (!rent.isReviewable(LocalDate.now())) throw new InvalidStateException(...);`
- `isEligibleForReview` retorna `rent.isReviewable(LocalDate.now())`
- Borrar `findEligibleRentForReview` (dead code — ningún caller).
- `RentData.isFinished` o usa `rent.isReviewable` o se renombra a algo distinto y NO se usa para review CTA.

## Archivos afectados

- `models/src/main/java/ar/edu/itba/paw/models/Rent.java` — método nuevo
- `services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java` — 3 métodos refactor
- `services/src/main/java/ar/edu/itba/paw/services/dto/RentData.java` — usa `rent.isReviewable`
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java` — borrar `findEligibleRentForReview` (también borrar de interface)

## Verificación

- Test: renter en `RETURN_PENDING` → CTA visible vs invisible (definir).
- Test: createReview tira `InvalidStateException` para todos los estados no-reviewable.

## Justificación

- `docs/domain-and-layering.md` §"Single Source of Truth"
- `docs/anti-patterns.md` §"Reglas duplicadas en múltiples capas"
- V1 ya marcó este issue como M3; sigue abierto
