# [A4-EXT] `PublicationServiceImpl.updateStatus` sin `@Transactional` — ALTA

> Auditor: Claudio. Severidad: **ALTA**. Tiempo estimado: 10 min.
> Dependencias: ninguna. Coordina con plan_10_A4 (mismo patrón) y plan_16_M1 (anotar todos los read-only).

---

## 1. ANÁLISIS DE FALLA

`PublicationServiceImpl.updateStatus(Long, Long, ProductStatus)` (líneas 116-119) ejecuta dos operaciones contra la BD: un `findByProductId` (vía `getOwnedPublication`) y un `UPDATE` (`publicationDao.updateStatus`). El método **no tiene `@Transactional`**.

```java
@Override
public void updateStatus(final Long productId, final Long userId, final ProductStatus status) {
    getOwnedPublication(productId, userId);     // SELECT + check ownership
    publicationDao.updateStatus(productId, status);  // UPDATE
}
```

Pasa lo siguiente sin transacción:
1. `findByProductId(productId)` — SELECT
2. (Validación in-memory: `providerId.equals(userId)`)
3. `publicationDao.updateStatus(productId, status)` — UPDATE

Si entre el paso 1 y el paso 3 OTRO request **borra** la publicación (status DELETED), el UPDATE de paso 3 corre sobre una fila inconsistente. **Race condition** de manual. Una transacción serializable o REPEATABLE READ lo evita; sin transacción, autocommit por query y la inconsistencia es real.

Adicionalmente, otros métodos del mismo `PublicationServiceImpl` SÍ están anotados (`createPublication` línea 60, `updateProduct` línea 79). La omisión es selectiva y por descuido — el alumno olvidó anotar este método cuando lo agregó.

PAW_Directives §9: *"Toda escritura en `@Transactional`."* Sin excepciones.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java` (líneas 115-119)
```java
    @Override
    public void updateStatus(final Long productId, final Long userId, final ProductStatus status) {
        getOwnedPublication(productId, userId);
        publicationDao.updateStatus(productId, status);
    }
```

Métodos del mismo archivo que ya están anotados correctamente para referencia:

```java
    @Transactional
    @Override
    public Publication createPublication(...) { ... }       // línea 60-77

    @Transactional
    @Override
    public Publication updateProduct(...) { ... }            // línea 79-108
```

Métodos que faltan anotaciones de read-only (cubiertos en plan_16_M1):
- `getPublicationByProductId` (línea 41)
- `getOwnedPublication` (línea 47)
- `getPublicationsByProvider` (línea 56)
- `findByLocation` (línea 111)
- `existsById` (línea 143)
- `searchCatalog` (línea 151)

## 3. OBJETIVOS DE INTERVENCIÓN

- `services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java` — anotar `updateStatus` con `@Transactional`. (M1 cubre los read-only en otro plan, pero idealmente se aplican juntos.)

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Anotar `updateStatus`

Archivo: `services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java`

ANTES (líneas 115-119):
```java
    @Override
    public void updateStatus(final Long productId, final Long userId, final ProductStatus status) {
        getOwnedPublication(productId, userId);
        publicationDao.updateStatus(productId, status);
    }
```

DESPUÉS:
```java
    @Override
    @Transactional
    public void updateStatus(final Long productId, final Long userId, final ProductStatus status) {
        getOwnedPublication(productId, userId);
        publicationDao.updateStatus(productId, status);
    }
```

(El import `org.springframework.transaction.annotation.Transactional` ya está en el archivo, línea 22.)

### Paso 4.2 (recomendado, si se aplica junto con M1) — Patrón canónico

Considerar anotar la clase entera con `@Transactional(readOnly = true)` y dejar `@Transactional` solo sobre los métodos write. Si se aplica este patrón:

```java
@Service
@Transactional(readOnly = true)
public class PublicationServiceImpl implements PublicationService {
    // ...
    @Transactional
    @Override
    public Publication createPublication(...) { ... }

    @Transactional
    @Override
    public Publication updateProduct(...) { ... }

    @Transactional
    @Override
    public void updateStatus(...) { ... }

    // El resto (getPublicationByProductId, getOwnedPublication, getPublicationsByProvider,
    // findByLocation, existsById, searchCatalog, validateSizeForCategory) heredan readOnly=true
    // automáticamente.
}
```

`validateSizeForCategory` no toca BD, no necesita transacción — pero el `@Transactional(readOnly=true)` no le hace daño (Spring optimiza el caso "sin queries").

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. updateStatus está anotado
grep -B1 "public void updateStatus" services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java
# Esperado: ver @Transactional inmediatamente arriba

# B. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Eliminar publicación propia desde "Mis listings" | OK | OK |
| 2 | Pausar publicación propia | OK | OK |
| 3 | Intentar pausar publicación ajena | 403 (vía ForbiddenException) | 403 |

### 5.3 Tests a agregar

No aplica directamente — es una anotación. Si se quiere validar que la transacción está activa durante la ejecución, agregar test de integración con `@DirtiesContext` y `TransactionSynchronizationManager`. Overkill para este sprint.

## 6. RIESGOS Y EDGE CASES

- **Re-entrada con `getOwnedPublication`.** `getOwnedPublication` invoca `getPublicationByProductId` que hace un SELECT. Después del fix, ambos SELECTs y el UPDATE corren en una sola transacción. PERFECTO.
- **`@Transactional` sobre método `void`.** No hay problema. Spring envuelve la ejecución y commitea cuando retorna.
- **Coordinación con plan_10_A4.** Mismo patrón aplicado a otros services. Aplicar ambos planes en el mismo PR.
- **Coordinación con plan_16_M1.** M1 cubre los métodos read-only. Si se aplica el patrón "class-level readOnly + method-level write", ambos planes se fusionan en un solo cambio. Recomendado.
- **Coordinación con plan_5_C2.** Si C2 cambia métodos `void` a retornar el `Publication` actualizado, `updateStatus` también podría retornar el `Publication`. No bloqueante para A4-EXT — la anotación se aplica igual.

## 7. DEFINICIÓN DE HECHO

- [ ] `PublicationServiceImpl.updateStatus` está anotado `@Transactional`.
- [ ] (Recomendado) Patrón class-level `@Transactional(readOnly = true)` aplicado, con `@Transactional` puntual en los 3 writes (`createPublication`, `updateProduct`, `updateStatus`).
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: cambio de status (eliminar/pausar) sigue funcionando.
