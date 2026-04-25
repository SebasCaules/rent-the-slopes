# [M6] Naming de tests sin `test<Method>When<Condition>` — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 30 min.
> Dependencias: coordina con plan_5_C2 (que renombra los tests al reescribir). Aplicar M6 + C2 juntos.

---

## 1. ANÁLISIS DE FALLA

PAW_Directives §8 establece la convención de naming para tests:

> *Naming: `test<Method>When<Condition>` — describe qué método se testea y bajo qué condición. La condición debe ser específica (no `HappyPath`).*

Razón: cuando un test falla en CI, el nombre debe explicar QUÉ rompió. `testApproveRentHappyPath` solo dice "el caso feliz se rompió" — el reviewer tiene que abrir el test para ver qué hace. `testApproveRentWhenStateIsPendingThenStatusIsApproved` lo dice todo en el nombre.

Tests afectados (identificados al leer `RentServiceImplTest.java`):

| Línea | Test actual | Problema | Sugerencia |
|------|------|----------|------------|
| 67 | `testCreateRent` | sin condición | `testCreateRentWhenValidThenReturnsRent` |
| 114 | `testApproveRentHappyPath` | "HappyPath" no es condición | `testApproveRentWhenPendingThenStatusIsApproved` |
| 146 | `testRejectRentHappyPath` | idem | `testRejectRentWhenPendingThenStatusIsRejected` |
| 169 | `testAcceptPaymentHappyPath` | idem | `testAcceptPaymentWhenPaymentPendingThenStatusIsAccepted` |
| 192 | `testInitiatePaymentHappyPath` | idem | `testInitiatePaymentWhenApprovedThenStatusIsPaymentPending` |
| 229 | `testCancelRentHappyPath` | idem | `testCancelRentWhenApprovedThenStatusIsCancelled` |
| 252 | `testCancelPaymentHappyPath` | idem | `testCancelPaymentWhenPaymentPendingThenStatusIsCancelled` |
| 275 | `testExpirePaymentHappyPath` | idem | `testExpirePaymentWhenPaymentPendingThenStatusIsExpired` |
| 307 | `testExpireRentHappyPath` | idem | `testExpireRentWhenPaymentAcceptedThenStatusIsExpired` |

Tests del mismo archivo que YA cumplen el patrón (referencia):
- `testFindByIdWhenRentExists` ✓
- `testFindByIdWhenRentDoesNotExist` ✓
- `testApproveRentWhenInvalidState` ✓
- `testApproveRentWhenNotFound` ✓
- `testInitiatePaymentWhenNotFound` ✓
- etc.

`UserServiceImplTest.java` tiene varios tests con naming acceptable (`testCreateUserReturnsCreatedUser` — incluye condición implícita). Algunos podrían mejorarse pero no son ofensivos.

`PublicationServiceImplTest.java` cumple el patrón correctamente.

`UserJdbcDaoTest.java` mezcla — algunos tests son `testCreateUser` (sin condición) cuando solo hay un caso a testear.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java` (líneas 113-124)
```java
@Test
public void testApproveRentHappyPath() {
    // 1. Arrange
    final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.PENDING);
    Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

    // 2. Exercise
    rentService.approveRent(1L);

    // 3. Assert
    Mockito.verify(rentDao).updateStatus(1L, RentStatus.APPROVED);
}
```

(Equivalente para `testRejectRentHappyPath`, `testAcceptPaymentHappyPath`, etc.)

## 3. OBJETIVOS DE INTERVENCIÓN

- `services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java` — renombrar 9 tests con sufijo `HappyPath` y `testCreateRent` para incluir el `When<Condition>`.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Renombrar los 9 tests

Aplicar los renames de la tabla de Sección 1:

```java
// ANTES → DESPUÉS

@Test
public void testCreateRent() { ... }
// →
@Test
public void testCreateRentWhenValidThenReturnsRent() { ... }

@Test
public void testApproveRentHappyPath() { ... }
// →
@Test
public void testApproveRentWhenPendingThenStatusIsApproved() { ... }

@Test
public void testRejectRentHappyPath() { ... }
// →
@Test
public void testRejectRentWhenPendingThenStatusIsRejected() { ... }

@Test
public void testAcceptPaymentHappyPath() { ... }
// →
@Test
public void testAcceptPaymentWhenPaymentPendingThenStatusIsAccepted() { ... }

@Test
public void testInitiatePaymentHappyPath() { ... }
// →
@Test
public void testInitiatePaymentWhenApprovedThenStatusIsPaymentPending() { ... }

@Test
public void testCancelRentHappyPath() { ... }
// →
@Test
public void testCancelRentWhenApprovedThenStatusIsCancelled() { ... }

@Test
public void testCancelPaymentHappyPath() { ... }
// →
@Test
public void testCancelPaymentWhenPaymentPendingThenStatusIsCancelled() { ... }

@Test
public void testExpirePaymentHappyPath() { ... }
// →
@Test
public void testExpirePaymentWhenPaymentPendingThenStatusIsExpired() { ... }

@Test
public void testExpireRentHappyPath() { ... }
// →
@Test
public void testExpireRentWhenPaymentAcceptedThenStatusIsExpired() { ... }
```

### Paso 4.2 — Auditoría amplia

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# Buscar tests con sufijo "HappyPath", "Test", "Default" — naming débil
grep -rn "public void test.*HappyPath\|public void test.*Default\|public void test[A-Z][a-z]*$" services/src/test/java/ persistence/src/test/java/ webapp/src/test/java/
```

Cualquier test que aparezca: renombrar a `test<Method>When<Condition>Then<Outcome>` (o `test<Method>When<Condition>` si el outcome es obvio).

### Paso 4.3 (si plan_5_C2 está aplicado) — verificación

C2 reescribe los tests con verify. Los nuevos nombres propuestos en C2 ya cumplen el patrón:
- `testApproveRentWhenPendingThenReturnsApprovedRent`
- `testRejectRentWhenPendingThenReturnsRejectedRent`
- etc.

Si C2 ya está, M6 puede saltarse para esos tests (ya están renombrados con condición). Verificar.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero "HappyPath" en test names
grep -rn "public void test.*HappyPath" services/src/test/java/ persistence/src/test/java/
# Esperado: 0 matches

# B. Tests siguen pasando con nuevos nombres
mvn -q clean compile
mvn -q test -pl services
mvn -q test
```

### 5.2 Pruebas manuales

No aplica.

### 5.3 Tests a agregar

No aplica — solo renames.

## 6. RIESGOS Y EDGE CASES

- **CI/IDE references**. Si algún test runner externo (Jenkins, GH Actions) referencia un test por nombre con `-Dtest=testApproveRentHappyPath`, el rename rompe el job. Buscar referencias antes:
  ```bash
  grep -rn "testApproveRentHappyPath\|testRejectRentHappyPath" --include="*.yml" --include="*.xml" .
  ```
- **Suite reports**. JUnit reports con los nombres viejos pierden continuidad histórica. Aceptable para un sprint académico.
- **Coordinación con plan_5_C2.** Si C2 ya reescribió los tests con verify (y de paso renombró), M6 está cubierto. Verificar antes de reaplicar.
- **Coordinación con plan_29_M4 y plan_30_M5.** Mismo archivo. Aplicar todos en el mismo PR.

## 7. DEFINICIÓN DE HECHO

- [ ] Cero `testXxxHappyPath` en `RentServiceImplTest.java`.
- [ ] Cada test sigue `test<Method>When<Condition>` o `test<Method>When<Condition>Then<Outcome>`.
- [ ] (Opcional) Auditoría amplia confirma que ningún test en `services/src/test/`, `persistence/src/test/`, `webapp/src/test/` viola la convención.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
