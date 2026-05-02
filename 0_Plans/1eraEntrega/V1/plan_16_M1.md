# [M1] Métodos read-only sin `@Transactional(readOnly = true)` — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 30-45 min.
> Dependencias: ninguna. Coordina con plan_10_A4 (mismo patrón en Block/Image services), plan_11_A4-EXT (mismo en `updateStatus`).

---

## 1. ANÁLISIS DE FALLA

`@Transactional(readOnly = true)` es más que cosmético:

1. **Hint al pool/optimizer**: el driver JDBC puede usar conexiones read-only del pool, optimizar el plan de query.
2. **Garantía de no-write**: el proxy de Spring rechaza INSERT/UPDATE/DELETE en métodos marcados read-only — útil para validar invariantes.
3. **Convención del proyecto**: `RentServiceImpl` ya tiene `@Transactional(readOnly = true)` en `findById` (línea 57) y `hasConflictingRent` (línea 51). La omisión en `getRentsAsRenter` (línea 165) y `getRentsAsProvider` (línea 170) es por descuido.
4. **PublicationServiceImpl** tiene 6 métodos read-only sin anotación: `getPublicationByProductId` (41), `getOwnedPublication` (47), `getPublicationsByProvider` (56), `findByLocation` (111), `existsById` (143), `searchCatalog` (151).

PAW_Directives §9: *"Read-only methods → `@Transactional(readOnly = true)`. Patrón recomendado: anotar la clase con `@Transactional(readOnly = true)` y los métodos write con `@Transactional` (sin readOnly)."*

Si plan_10_A4 ya aplicó el patrón class-level a Block/Image, este plan extiende la misma idea a Rent y Publication services.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`
```java
// línea 51 — ya anotado correctamente:
@Transactional(readOnly = true)
public boolean hasConflictingRent(...) { ... }

// línea 57 — ya anotado:
@Transactional(readOnly = true)
public Optional<Rent> findById(...) { ... }

// línea 164-167 — falta @Transactional(readOnly = true):
@Override
public List<Rent> getRentsAsRenter(final Long renterId) {
    return rentDao.getRentsAsRenter(renterId);
}

// línea 169-172 — falta @Transactional(readOnly = true):
@Override
public List<Rent> getRentsAsProvider(final Long providerId) {
    return rentDao.getRentsAsProvider(providerId);
}
```

Archivo: `services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java`
```java
// línea 41 — falta @Transactional(readOnly = true):
@Override
public Publication getPublicationByProductId(final long productId) { ... }

// línea 47 — falta:
@Override
public Publication getOwnedPublication(final long productId, final Long userId) { ... }

// línea 56 — falta:
@Override
public List<Publication> getPublicationsByProvider(final Long userId) { ... }

// línea 111 — falta:
@Override
public List<Publication> findByLocation(final Location location) { ... }

// línea 143 — falta:
@Override
public boolean existsById(final Long productId) { ... }

// línea 151 — falta:
@Override
public Page<Publication> searchCatalog(final CatalogCriteria raw) { ... }
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java` — anotar `getRentsAsRenter` y `getRentsAsProvider` con `@Transactional(readOnly = true)`.
- `services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java` — anotar 6 métodos read-only.
- (Recomendado) Migrar al patrón class-level: `@Transactional(readOnly = true)` sobre la clase, `@Transactional` puntual en los writes.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Patrón class-level recomendado (Rent)

Archivo: `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`

ANTES (línea 21-22):
```java
@Service
public class RentServiceImpl implements RentService{
```

DESPUÉS:
```java
@Service
@Transactional(readOnly = true)
public class RentServiceImpl implements RentService {
```

Después, eliminar las anotaciones puntuales `@Transactional(readOnly = true)` de:
- línea 51 (`hasConflictingRent`)
- línea 57 (`findById`)

(Heredan del class-level.)

Y mantener las anotaciones puntuales `@Transactional` (sin readOnly) en los writes:
- línea 37 (`createRent`)
- línea 65 (`approveRent`)
- línea 76 (`rejectRent`)
- línea 87 (`acceptPayment`)
- línea 100 (`initiatePayment`)
- línea 115 (`cancelRent`)
- línea 126 (`cancelPayment`)
- línea 139 (`expirePayment`)
- línea 149 (`expireRent`)

(Estas sobreescriben el class-level y permiten escritura.)

`getRentsAsRenter` (línea 165) y `getRentsAsProvider` (línea 170) heredan automáticamente el `readOnly=true`.

### Paso 4.2 — Patrón class-level (Publication)

Archivo: `services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java`

ANTES (línea 28-29):
```java
@Service
public class PublicationServiceImpl implements PublicationService {
```

DESPUÉS:
```java
@Service
@Transactional(readOnly = true)
public class PublicationServiceImpl implements PublicationService {
```

Mantener `@Transactional` puntual en los 3 writes:
- línea 60 (`createPublication`)
- línea 79 (`updateProduct`)
- línea 116 (`updateStatus` — agregada por plan_11_A4-EXT)

`getPublicationByProductId`, `getOwnedPublication`, `getPublicationsByProvider`, `findByLocation`, `existsById`, `searchCatalog`, `validateSizeForCategory` quedan cubiertos por el class-level.

### Paso 4.3 — Variante mínima (sin patrón class-level)

Si por alguna razón no se quiere el patrón class-level, anotar puntualmente cada método read-only:

`RentServiceImpl`:
```java
@Override
@Transactional(readOnly = true)
public List<Rent> getRentsAsRenter(final Long renterId) {
    return rentDao.getRentsAsRenter(renterId);
}

@Override
@Transactional(readOnly = true)
public List<Rent> getRentsAsProvider(final Long providerId) {
    return rentDao.getRentsAsProvider(providerId);
}
```

`PublicationServiceImpl`:
```java
@Override
@Transactional(readOnly = true)
public Publication getPublicationByProductId(final long productId) { ... }

@Override
@Transactional(readOnly = true)
public Publication getOwnedPublication(final long productId, final Long userId) { ... }

@Override
@Transactional(readOnly = true)
public List<Publication> getPublicationsByProvider(final Long userId) { ... }

@Override
@Transactional(readOnly = true)
public List<Publication> findByLocation(final Location location) { ... }

@Override
@Transactional(readOnly = true)
public boolean existsById(final Long productId) { ... }

@Override
@Transactional(readOnly = true)
public Page<Publication> searchCatalog(final CatalogCriteria raw) { ... }
```

(Más verboso pero idéntico efecto.)

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. RentServiceImpl con class-level @Transactional(readOnly = true)
grep -B1 "public class RentServiceImpl" services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java
# Esperado: ver @Transactional(readOnly = true) inmediatamente arriba

# B. PublicationServiceImpl idem
grep -B1 "public class PublicationServiceImpl" services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java
# Esperado: ver @Transactional(readOnly = true)

# C. Métodos write siguen con @Transactional puntual
grep -B1 "public.*createRent\|public.*createPublication\|public.*updateProduct\|public.*updateStatus\|public.*approveRent" services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java
# Esperado: ver @Transactional sobre cada uno

# D. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | `GET /dashboard/my-rents` con N rents | OK | OK (sin diferencia visible) |
| 2 | `GET /catalog` | OK | OK |
| 3 | Crear rent (que invoca getRentsAsRenter? No, no en este flujo) | OK | OK |

(El cambio es semántico — no observable. La verificación es que no se rompe nada.)

### 5.3 Tests a agregar

No aplica.

## 6. RIESGOS Y EDGE CASES

- **`@Transactional` sobre método estático.** Si por error se anota un método estático, Spring no lo procesa (proxy CGLIB no intercepta static). No aplica acá: todos los métodos del service son de instancia.
- **Re-entrada read-only → write.** Si un método read-only del service invoca otro método write, el inner `@Transactional` (sin readOnly) intenta promoverse — pero si la transacción exterior está marcada readOnly, el promotion falla. NO PASA en este código (los read-only no llaman writes), pero si en el futuro `getOwnedPublication` empezara a llamar `updateStatus`, hay que repensar.
- **`validateSizeForCategory` no toca BD.** Está bien que herede readOnly (no hay overhead).
- **Coordinación con plan_10_A4.** Si A4 ya migró Block/Image services al patrón class-level, este plan extiende la consistencia a Rent y Publication.
- **Coordinación con plan_11_A4-EXT.** A4-EXT agrega `@Transactional` a `updateStatus`. Si el patrón class-level se aplica, esa anotación es necesaria igual (para sobreescribir el readOnly del class-level).
- **Coordinación con plan_5_C2.** C2 cambia las firmas de `void approveRent(...)` a `Rent approveRent(...)`. Las anotaciones `@Transactional` no se ven afectadas.

## 7. DEFINICIÓN DE HECHO

- [ ] `RentServiceImpl` está anotado `@Transactional(readOnly = true)` a nivel clase.
- [ ] `PublicationServiceImpl` está anotado `@Transactional(readOnly = true)` a nivel clase.
- [ ] Todos los métodos write (`createRent`, `approveRent`, `createPublication`, `updateProduct`, `updateStatus`, etc.) están anotados `@Transactional` (sin readOnly).
- [ ] (Si patrón class-level) Las anotaciones `@Transactional(readOnly = true)` puntuales redundantes pueden eliminarse — opcional.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: todos los flujos siguen funcionando.
