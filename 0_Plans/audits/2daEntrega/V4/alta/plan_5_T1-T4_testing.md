# [T1 + T4] Testing: `Mockito.verify` encubierto + tests faltantes — ALTA

> Auditor: General Audit V4. Severidad: **ALTA**. Tiempo estimado: 4-5 h.
> T1 = reincidente nominal TP1 G10 (doble penalización). T4 = cobertura faltante.

---

## 1. ANÁLISIS DE FALLA

**T1 — `Mockito.verify` encubierto (reincidente):** `ReportServiceImplTest` usa un contador manual (`AtomicInteger` incrementado dentro de `thenAnswer`) para assertar "el método X se llamó N veces". Es reimplementar `Mockito.verify`, prohibido. El comentario `// ...no Mockito.verify` (línea 187) es autoincriminatorio. **Es el mismo patrón que la cátedra nos marcó nominalmente en TP1** (`ProductServiceImplTest` con `AtomicReference + doAnswer`) → reincidencia = penalización doble.

**T4 — tests faltantes:** `ReportJpaDao`, `AdminActionJpaDao`, `LocationJpaDao` no tienen test (writes + paginación 1+1 sin cobertura); `LocationServiceImplTest` cubre solo `approve` (faltan `requestLocation`, `reject`, `createByAdmin` que tienen lógica + emails); `ProductStatisticsServiceImplTest` tiene el test de ownership comentado (T6).

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`ReportServiceImplTest.java:188-191` (y 215-233, 443-456, 479-500, 518-533):
```java
final AtomicInteger endReviewCalls = new AtomicInteger(0);
Mockito.when(productService.adminEndReview(adminId, productId))
        .thenAnswer(inv -> { endReviewCalls.incrementAndGet(); return product; });
// ...
Assertions.assertEquals(1, endReviewCalls.get(), "rejectReport must end the preventive review...");
```

Faltan: `ReportJpaDaoTest`, `AdminActionJpaDaoTest`, `LocationJpaDaoTest` (persistencia); cobertura de `LocationServiceImpl.{requestLocation,reject,createByAdmin}`.

## 3. OBJETIVOS DE INTERVENCIÓN

1. Reescribir los 5 tests de `ReportServiceImplTest` para assertar estado observable (T1).
2. Crear `ReportJpaDaoTest`, `AdminActionJpaDaoTest`, `LocationJpaDaoTest` (T4).
3. Completar `LocationServiceImplTest` (T4) y descomentar el test de ownership de `ProductStatisticsServiceImplTest` (T6).
4. Mover fixtures de admin-invite-token a `populator.sql` y limpiar los read tests que mutan tabla (T5).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — T1: assertar estado observable, no invocaciones
`ReportServiceImplTest` — para cada uno de los 5 tests:
ANTES:
```java
final AtomicInteger endReviewCalls = new AtomicInteger(0);
Mockito.when(productService.adminEndReview(adminId, productId))
        .thenAnswer(inv -> { endReviewCalls.incrementAndGet(); return product; });
// 3. Assert
Assertions.assertEquals(1, endReviewCalls.get(), "...");
```
DESPUÉS:
```java
Mockito.when(productService.adminEndReview(adminId, productId)).thenReturn(product);
// 3. Assert — el comportamiento observable es el Report devuelto
final Report result = reportService.rejectReport(adminId, reportId, reason);
Assertions.assertEquals(ReportStatus.REJECTED, result.getStatus());
Assertions.assertEquals(ReportResolution.NO_ACTION, result.getResolution());
Assertions.assertNotNull(result.getResolvedAt());
```
(El contrato "se terminó la review" se verifica por el efecto observable sobre el agregado, no contando llamadas al mock.)

### Paso 4.2 — T4: crear los 3 DAO tests faltantes
Para `ReportJpaDaoTest` (modelo para los otros 3):
- Setup estándar: `@Rollback @Transactional @ExtendWith(SpringExtension.class) @ContextConfiguration(TestConfiguration.class)`.
- Write `create`: assertar con `JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, REPORTS_TABLE, "condición exacta")`.
- Paginación 1+1: los 8 escenarios de `docs/testing.md` con `PAGE_SIZE = 2` y content ordenado exacto.
- Reads: solo desde `populator.sql` (agregar fixtures de reports si faltan).

### Paso 4.3 — T4: completar `LocationServiceImplTest`
Tests para `requestLocation` (happy + duplicado), `reject` (transición + email), `createByAdmin` (happy + unhappy). Mockito puro, sin Spring context.

### Paso 4.4 — T6/T5: descomentar test + mover fixtures
- `ProductStatisticsServiceImplTest:126-136`: descomentar `testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden`, borrar el comentario `//TENGO QE PREGUNTAR`, hacerlo pasar.
- `populator.sql`: agregar fixtures de admin-invite-token (válido con expiración futura + expirado) e imagen, con constantes en las clases de test; limpiar los `jdbcTemplate.update` de los Arrange de `UserJpaDaoTest:773` y `ImageJpaDaoTest:60`.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos
```bash
grep -rn "AtomicInteger\|thenAnswer\|Mockito.verify\|Mockito.spy" services/src/test/java/ar/edu/itba/paw/services/ReportServiceImplTest.java   # debe dar 0
ls persistence/src/test/java/ar/edu/itba/paw/persistence/ | grep -E "ReportJpaDaoTest|AdminActionJpaDaoTest|LocationJpaDaoTest"   # deben existir
grep -c "admin_invite_token" persistence/src/test/resources/populator.sql   # > 0
mvn test
```

## 6. RIESGOS Y EDGE CASES
- Al mover fixtures a `populator.sql`, verificar invariantes (todo producto con default price, sizes consistentes con category) y que no rompa otros tests que cuentan filas.
- Los nuevos DAO tests de paginación deben usar `private static final int PAGE_SIZE = 2;` y constantes de tabla.

## 7. DEFINICIÓN DE HECHO
- [ ] Cero `AtomicInteger+thenAnswer`/`Mockito.verify`/`spy` en `ReportServiceImplTest`.
- [ ] Existen `ReportJpaDaoTest`, `AdminActionJpaDaoTest`, `LocationJpaDaoTest` con writes verificados y paginación de 8 escenarios.
- [ ] `LocationServiceImplTest` cubre requestLocation/reject/createByAdmin; test de ownership de stats descomentado.
- [ ] Read tests no mutan tabla en Arrange; fixtures en `populator.sql`.
- [ ] `mvn test` pasa.
