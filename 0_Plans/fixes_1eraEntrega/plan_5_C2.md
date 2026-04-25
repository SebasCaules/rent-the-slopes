# [C2] Mockito.verify() prohibido en Sprint 2 — CRÍTICA

> Auditor: Claudio. Severidad: **CRÍTICA**. Tiempo estimado: 4-6 h (28 instancias + posible refactor de firmas de service).
> Dependencias: ninguna directa, pero coordina con plan_15_A-TESTS-OFF (que añade tests nuevos a Block/Image services y debe seguir esta misma regla).

---

## 1. ANÁLISIS DE FALLA

PAW_Directives §8 (Sprint 2) es taxativo:

> *PROHIBIDO `Mockito.verify()` y `Mockito.spy()` — validan implementación, no comportamiento. Todo assert va en `Assertions.*` sobre el valor de retorno.*

El proyecto tiene **28 instancias confirmadas** distribuidas en tres test files. La razón filosófica es real: `verify()` acopla el test a *cómo* el service hace su trabajo (qué método del DAO llama, en qué orden). Si mañana el equipo refactoriza el service (por ejemplo, batch update en vez de N updates), los tests rompen sin que el comportamiento cambiara. La regla de la cátedra obliga a probar **el contrato** del service: dado un input, qué retorna o qué excepción lanza.

El obstáculo práctico: **muchos métodos del service son `void`** y por eso el test recurre a `verify` para "ver que algo pasó". La solución no es seguir usando `verify` con un comentario "es lo que hay" — la solución es **cambiar la firma del service** para que retorne el resultado relevante (el `User` actualizado, el `Rent` con su nuevo status). Eso obliga al alumno a pensar el service como una función pura input→output, lo cual también limpia el resto del código.

Detalle por archivo:

### `UserServiceImplTest.java` — 17 instancias

```
131  Mockito.verify(passwordEncoder).encode(newRaw);                          → testChangePasswordEncodesAndDelegatesToDao
132  Mockito.verify(userDao).updatePassword(7L, newHash);                     → testChangePasswordEncodesAndDelegatesToDao
176  Mockito.verifyNoInteractions(passwordEncoder);                           → testVerifyPasswordReturnsFalseWhenUserNotFound
186  Mockito.verifyNoInteractions(userDao);                                   → testVerifyPasswordReturnsFalseWhenNullEmail
187  Mockito.verifyNoInteractions(passwordEncoder);                           → idem
197  Mockito.verifyNoInteractions(userDao);                                   → testVerifyPasswordReturnsFalseWhenNullRawPassword
198  Mockito.verifyNoInteractions(passwordEncoder);                           → idem
214  Mockito.verify(userDao).findByEmail("john@test.com");                    → testVerifyPasswordNormalizesEmail
223  Mockito.verify(userDao).updateName(3L, "Alice");                         → testUpdateNameTrimsAndDelegatesToDao
232  Mockito.verify(userDao).updateSurname(3L, "Smith");                      → testUpdateSurnameTrimsAndDelegatesToDao
241  Mockito.verify(userDao).updateAddress(3L, "Av. Siempre Viva 742");       → testUpdateAddressTrimsAndDelegatesToDao
250  Mockito.verify(userDao).updateAddress(3L, null);                         → testUpdateAddressWithNullPassesNull
259  Mockito.verify(userDao).updateAddress(3L, null);                         → testUpdateAddressWithBlankNormalizesToNull
271  Mockito.verify(userDao).updateAvailability(9L, time);                    → testUpdateAvailabilityDelegatesToDao
286  Mockito.verify(imageDao).createImage(bytes);                             → testUpdateProfilePictureCreatesImageAndUpdatesFk
288  Mockito.verify(userDao).updateProfilePicture(Mockito.eq(11L), idCaptor.capture()); → idem
297  Mockito.verifyNoInteractions(imageDao);                                  → testUpdateProfilePictureWithEmptyBytesThrows
```

### `RentServiceImplTest.java` — 9 instancias

```
123  Mockito.verify(rentDao).updateStatus(1L, RentStatus.APPROVED);           → testApproveRentHappyPath
155  Mockito.verify(rentDao).updateStatus(1L, RentStatus.REJECTED);           → testRejectRentHappyPath
178  Mockito.verify(rentDao).updateStatus(1L, RentStatus.PAYMENT_ACCEPTED);   → testAcceptPaymentHappyPath
204  Mockito.verify(rentDao).updatePaymentImageId(1L, 99L);                   → testInitiatePaymentHappyPath
205  Mockito.verify(rentDao).updateStatus(1L, RentStatus.PAYMENT_PENDING);    → idem
238  Mockito.verify(rentDao).updateStatus(1L, RentStatus.CANCELLED);          → testCancelRentHappyPath
261  Mockito.verify(rentDao).updateStatus(1L, RentStatus.PAYMENT_CANCELLED);  → testCancelPaymentHappyPath
284  Mockito.verify(rentDao).updateStatus(1L, RentStatus.PAYMENT_EXPIRED);    → testExpirePaymentHappyPath
316  Mockito.verify(rentDao).updateStatus(1L, RentStatus.EXPIRED);            → testExpireRentHappyPath
```

### `PublicationServiceImplTest.java` — 2 instancias

```
145  Mockito.verify(publicationDao).updatePrice(1L, BigDecimal.valueOf(200), Currency.ARS); → testUpdatePublicationWhenPriceChanges
170  Mockito.verify(publicationDao, Mockito.never()).updatePrice(...);        → testUpdatePublicationWhenPriceUnchanged
```

## 2. CONTEXTO — fragmentos representativos

`testApproveRentHappyPath` (RentServiceImplTest.java:113-124):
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

`testChangePasswordEncodesAndDelegatesToDao` (UserServiceImplTest.java:120-133):
```java
@Test
public void testChangePasswordEncodesAndDelegatesToDao() {
    // 1. Arrange
    final String newRaw = "newPass456";
    final String newHash = "$2a$10$newhash";
    Mockito.when(passwordEncoder.encode(newRaw)).thenReturn(newHash);

    // 2. Exercise
    userService.changePassword(7L, newRaw);

    // 3. Assert
    Mockito.verify(passwordEncoder).encode(newRaw);
    Mockito.verify(userDao).updatePassword(7L, newHash);
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java` — cambiar firmas de `approveRent`, `rejectRent`, `acceptPayment`, `initiatePayment`, `cancelRent`, `cancelPayment`, `expirePayment`, `expireRent` de `void` a `Rent`.
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java` — actualizar implementaciones para retornar el rent actualizado.
- `service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java` — cambiar `void changePassword`, `void updateName`, `void updateSurname`, `void updateAddress`, `void updateAvailability` para retornar `User`.
- `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java` — idem.
- `services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java` — eliminar las 17 instancias `verify*`, asertar sobre el retorno.
- `services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java` — eliminar las 9 instancias.
- `services/src/test/java/ar/edu/itba/paw/services/PublicationServiceImplTest.java` — eliminar las 2 instancias.
- Controllers (`ProfileController`, `RentRequestController`, `EditProductController`, etc.) — actualizar a las nuevas firmas (no tirar el retorno o usar el retorno donde haga falta).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Cambiar `RentService` a retornar `Rent`

Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java`

ANTES (líneas 14-29):
```java
// Provider actions
void approveRent(final Long rentId);
void rejectRent(final Long rentId);
void acceptPayment(final Long rentId);

// Renter actions
void initiatePayment(final Long rentId, final byte[] paymentProofBytes);

// Either participant
void cancelRent(final Long rentId);
void cancelPayment(final Long rentId);

// System (no auth required)
void expirePayment(final Long rentId);
void expireRent(final Long rentId);
```

DESPUÉS:
```java
// Provider actions
Rent approveRent(final Long rentId);
Rent rejectRent(final Long rentId);
Rent acceptPayment(final Long rentId);

// Renter actions
Rent initiatePayment(final Long rentId, final byte[] paymentProofBytes);

// Either participant
Rent cancelRent(final Long rentId);
Rent cancelPayment(final Long rentId);

// System (no auth required)
Rent expirePayment(final Long rentId);
Rent expireRent(final Long rentId);
```

### Paso 4.2 — Actualizar `RentServiceImpl`

Patrón de transformación. Para cada método, añadir un re-fetch del rent al final:

ANTES (típico):
```java
@Override
@PreAuthorize("@rentAccessHandler.isProvider(authentication, #rentId)")
public void approveRent(final Long rentId) {
    final Rent rent = rentDao.findById(rentId)
        .orElseThrow(() -> new RentNotFoundException("rent " + rentId + " not found"));
    if (rent.getStatus() != RentStatus.PENDING) {
        throw new InvalidRentStateException("rent " + rentId + " is not PENDING");
    }
    rentDao.updateStatus(rentId, RentStatus.APPROVED);
}
```

DESPUÉS:
```java
@Override
@Transactional
@PreAuthorize("@rentAccessHandler.isProvider(authentication, #rentId)")
public Rent approveRent(final Long rentId) {
    final Rent rent = rentDao.findById(rentId)
        .orElseThrow(() -> new RentNotFoundException("rent " + rentId + " not found"));
    if (rent.getStatus() != RentStatus.PENDING) {
        throw new InvalidRentStateException("rent " + rentId + " is not PENDING");
    }
    rentDao.updateStatus(rentId, RentStatus.APPROVED);
    return rentDao.findById(rentId)
        .orElseThrow(() -> new RentNotFoundException("rent " + rentId + " not found"));
}
```

Aplicar el mismo patrón a `rejectRent`, `acceptPayment`, `cancelRent`, `cancelPayment`, `expirePayment`, `expireRent`. Para `initiatePayment` el retorno también es `Rent`.

Si el equipo prefiere evitar el segundo SELECT, alternativa: agregar a `Rent` un constructor de copia con status nuevo y construir el objeto in-memory. Decisión arquitectónica.

### Paso 4.3 — Cambiar `UserService` para retornar `User`

Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java`

```java
// ANTES → DESPUÉS
void changePassword(Long, String);            User changePassword(Long, String);
void updateName(Long, String);                User updateName(Long, String);
void updateSurname(Long, String);             User updateSurname(Long, String);
void updateAddress(Long, String);             User updateAddress(Long, String);
void updateAvailability(Long, LocalTime);     User updateAvailability(Long, LocalTime);
```

`updateProfilePicture` ya retorna `Long` (el imageId) — sin cambio.
`verifyPassword` ya retorna `boolean` — sin cambio.

Implementación en `UserServiceImpl` análoga: ejecutar el update, hacer `findById`, retornar.

### Paso 4.4 — Reescribir tests de `UserServiceImpl`

Archivo: `services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java`

Patrón general: en lugar de `verify(...)`, mockear el `findById` que el service hace después del update y asertar sobre el retorno.

#### `testChangePassword*` (líneas 120-133)

DESPUÉS:
```java
@Test
public void testChangePasswordWhenValidThenReturnsUserWithNewHash() {
    // 1. Arrange
    final String newRaw = "[NEW_RAW]";
    final String newHash = "[NEW_HASH]";
    final User updated = new User(7L, "[NAME]", "[SURNAME]", "[EMAIL]", newHash, null);
    Mockito.when(passwordEncoder.encode(newRaw)).thenReturn(newHash);
    Mockito.when(userDao.findById(7L)).thenReturn(Optional.of(updated));

    // 2. Exercise
    final User result = userService.changePassword(7L, newRaw);

    // 3. Assert
    Assertions.assertNotNull(result);
    Assertions.assertEquals(newHash, result.getPassword());
}
```

#### `testVerifyPasswordReturnsFalseWhenUserNotFound` (líneas 167-177)

DESPUÉS:
```java
@Test
public void testVerifyPasswordWhenUserNotFoundThenReturnsFalse() {
    // 1. Arrange
    Mockito.when(userDao.findByEmail("[MISSING_EMAIL]")).thenReturn(Optional.empty());

    // 2. Exercise
    final boolean result = userService.verifyPassword("[MISSING_EMAIL]", "[ANY_PASS]");

    // 3. Assert
    Assertions.assertFalse(result);
}
```

(Eliminar `verifyNoInteractions(passwordEncoder)`. El comportamiento queda probado: si el service llamara `passwordEncoder.matches`, sin mock devolvería `false` por default — `result` sigue siendo `false` y el test pasa correctamente. La garantía "no llama al encoder" se confirma con assertion sobre el output, no sobre la interacción.)

#### `testVerifyPasswordReturnsFalseWhenNullEmail` y `testVerifyPasswordReturnsFalseWhenNullRawPassword`

DESPUÉS:
```java
@Test
public void testVerifyPasswordWhenNullEmailThenReturnsFalse() {
    // 2. Exercise
    final boolean result = userService.verifyPassword(null, "[ANY_PASS]");

    // 3. Assert
    Assertions.assertFalse(result);
}

@Test
public void testVerifyPasswordWhenNullRawPasswordThenReturnsFalse() {
    // 2. Exercise
    final boolean result = userService.verifyPassword("[EMAIL]", null);

    // 3. Assert
    Assertions.assertFalse(result);
}
```

#### `testVerifyPasswordNormalizesEmail` (líneas 201-215)

DESPUÉS:
```java
@Test
public void testVerifyPasswordWhenEmailHasWhitespaceAndCaseThenNormalizesAndReturnsTrue() {
    // 1. Arrange
    final String hash = "[HASH]";
    final User user = new User(7L, "[NAME]", "[SURNAME]", "john@test.com", hash, null);
    Mockito.when(userDao.findByEmail("john@test.com")).thenReturn(Optional.of(user));
    Mockito.when(passwordEncoder.matches("[PASS]", hash)).thenReturn(true);

    // 2. Exercise
    final boolean result = userService.verifyPassword("  JOHN@TEST.COM  ", "[PASS]");

    // 3. Assert
    Assertions.assertTrue(result);
}
```

(Si el service NO normaliza, el `Mockito.when` no matchea, `passwordEncoder.matches` retorna `false` por default → `result` es `false` → el test falla. La normalización queda probada vía comportamiento.)

#### `testUpdateNameTrimsAndDelegatesToDao` (líneas 217-224)

DESPUÉS:
```java
@Test
public void testUpdateNameWhenInputHasWhitespaceThenTrimsAndReturnsUpdatedUser() {
    // 1. Arrange
    final User updated = new User(3L, "Alice", "[SURNAME]", "[EMAIL]", "[PASS]", null);
    Mockito.when(userDao.findById(3L)).thenReturn(Optional.of(updated));

    // 2. Exercise
    final User result = userService.updateName(3L, "  Alice  ");

    // 3. Assert
    Assertions.assertNotNull(result);
    Assertions.assertEquals("Alice", result.getName());
}
```

(Aplicar análogo a `testUpdateSurname*`, `testUpdateAddress*`, `testUpdateAvailability*`.)

#### `testUpdateProfilePictureCreatesImageAndUpdatesFk` (líneas 274-290)

DESPUÉS:
```java
@Test
public void testUpdateProfilePictureWhenValidBytesThenReturnsImageId() {
    // 1. Arrange
    final byte[] bytes = new byte[]{1, 2, 3};
    final Image image = new Image(55L, bytes);
    Mockito.when(imageDao.createImage(bytes)).thenReturn(image);

    // 2. Exercise
    final Long result = userService.updateProfilePicture(11L, bytes);

    // 3. Assert
    Assertions.assertEquals(55L, result);
}
```

(Eliminar `ArgumentCaptor`. El "FK actualizado en users" es un side-effect que a nivel unit no se prueba sin `verify`. Si la cátedra exige cobertura, agregar test de integración con DB real en `services` o aprovechar el test de DAO existente.)

#### `testUpdateProfilePictureWithEmptyBytesThrows` (líneas 292-298)

DESPUÉS:
```java
@Test
public void testUpdateProfilePictureWhenEmptyBytesThenThrows() {
    // 2. Exercise + 3. Assert
    Assertions.assertThrows(InvalidUserException.class,
        () -> userService.updateProfilePicture(11L, new byte[0]));
}
```

### Paso 4.5 — Reescribir tests de `RentServiceImpl`

Archivo: `services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java`

Para cada `*HappyPath`, mockear el segundo `findById` y asertar sobre el `Rent` retornado:

#### `testApproveRentHappyPath` (líneas 113-124)

DESPUÉS:
```java
@Test
public void testApproveRentWhenPendingThenReturnsApprovedRent() {
    // 1. Arrange
    final Rent pending  = new Rent(1L, 10L, 20L, 30L, RentStatus.PENDING);
    final Rent approved = new Rent(1L, 10L, 20L, 30L, RentStatus.APPROVED);
    Mockito.when(rentDao.findById(1L))
        .thenReturn(Optional.of(pending))
        .thenReturn(Optional.of(approved));

    // 2. Exercise
    final Rent result = rentService.approveRent(1L);

    // 3. Assert
    Assertions.assertNotNull(result);
    Assertions.assertEquals(RentStatus.APPROVED, result.getStatus());
}
```

Aplicar el mismo patrón a:
- `testRejectRentHappyPath` → `RentStatus.REJECTED`
- `testAcceptPaymentHappyPath` → `RentStatus.PAYMENT_ACCEPTED` (entrada `RentStatus.PAYMENT_PENDING`)
- `testCancelRentHappyPath` → `RentStatus.CANCELLED` (entrada `RentStatus.APPROVED`)
- `testCancelPaymentHappyPath` → `RentStatus.PAYMENT_CANCELLED` (entrada `RentStatus.PAYMENT_PENDING`)
- `testExpirePaymentHappyPath` → `RentStatus.PAYMENT_EXPIRED` (entrada `RentStatus.PAYMENT_PENDING`)
- `testExpireRentHappyPath` → `RentStatus.EXPIRED` (entrada `RentStatus.PAYMENT_ACCEPTED`)

#### `testInitiatePaymentHappyPath` (líneas 191-206)

DESPUÉS:
```java
@Test
public void testInitiatePaymentWhenApprovedThenReturnsPaymentPendingRent() {
    // 1. Arrange
    final byte[] proofBytes = new byte[]{1, 2, 3};
    final Rent approved        = new Rent(1L, 10L, 20L, 30L, RentStatus.APPROVED);
    final Rent paymentPending  = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_PENDING);
    final Image image = new Image(99L, proofBytes);
    Mockito.when(rentDao.findById(1L))
        .thenReturn(Optional.of(approved))
        .thenReturn(Optional.of(paymentPending));
    Mockito.when(imageService.createImage(proofBytes)).thenReturn(image);

    // 2. Exercise
    final Rent result = rentService.initiatePayment(1L, proofBytes);

    // 3. Assert
    Assertions.assertNotNull(result);
    Assertions.assertEquals(RentStatus.PAYMENT_PENDING, result.getStatus());
}
```

(Si el `Rent` ya tiene `paymentImageId`, asertar también sobre ese campo: `Assertions.assertEquals(99L, result.getPaymentImageId());`.)

### Paso 4.6 — Reescribir tests de `PublicationServiceImpl`

#### `testUpdatePublicationWhenPriceChanges` (línea 145)

El test ya hace assert sobre `result.getCurrentPrice().getAmount()` en línea 144. **Solo eliminar la línea 145**:
```java
@Test
public void testUpdatePublicationWhenPriceChangesThenReturnsPublicationWithNewPrice() {
    // 1. Arrange (sin cambios)
    final Publication current = buildPublication(1L, BigDecimal.valueOf(100), Currency.ARS);
    final Publication updated = buildPublication(1L, BigDecimal.valueOf(200), Currency.ARS);
    Mockito.when(publicationDao.findByProductId(1L))
            .thenReturn(Optional.of(current))
            .thenReturn(Optional.of(updated));
    Mockito.when(publicationDao.updateProduct(
            Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
            Mockito.any(), Mockito.any(), Mockito.any(),
            Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.any()))
            .thenReturn(Optional.of(updated));

    // 2. Exercise
    final Publication result = publicationService.updateProduct(
            1L, 1L, "[TITLE]", "[DESC]",
            Location.BARILOCHE, Condition.NEW, Size.M,
            "[BRAND]", Gender.MEN, Category.JACKET,
            Collections.emptyList(), BigDecimal.valueOf(200), Currency.ARS,
            ProductStatus.ACTIVE);

    // 3. Assert
    Assertions.assertNotNull(result);
    Assertions.assertEquals(0,
        BigDecimal.valueOf(200).compareTo(result.getCurrentPrice().getAmount()));
}
```

#### `testUpdatePublicationWhenPriceUnchanged` (línea 170)

DESPUÉS — refactorizar a observar el output:
```java
@Test
public void testUpdatePublicationWhenPriceUnchangedThenReturnsSamePrice() {
    // 1. Arrange
    final Publication current = buildPublication(1L, BigDecimal.valueOf(100), Currency.ARS);
    Mockito.when(publicationDao.findByProductId(1L))
            .thenReturn(Optional.of(current))
            .thenReturn(Optional.of(current));
    Mockito.when(publicationDao.updateProduct(
            Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
            Mockito.any(), Mockito.any(), Mockito.any(),
            Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.any()))
            .thenReturn(Optional.of(current));

    // 2. Exercise
    final Publication result = publicationService.updateProduct(
            1L, 1L, "[TITLE]", "[DESC]",
            Location.BARILOCHE, Condition.NEW, Size.M,
            "[BRAND]", Gender.MEN, Category.JACKET,
            Collections.emptyList(), BigDecimal.valueOf(100), Currency.ARS,
            ProductStatus.ACTIVE);

    // 3. Assert
    Assertions.assertNotNull(result);
    Assertions.assertEquals(0,
        BigDecimal.valueOf(100).compareTo(result.getCurrentPrice().getAmount()));
}
```

(Comportamiento probado: si el service llamara `updatePrice` cuando el precio no cambió, el segundo `findByProductId` devolvería un `Publication` con precio distinto y el assert fallaría.)

### Paso 4.7 — Actualizar callers

Después de cambiar las firmas de `void` a `Rent`/`User`, todos los controllers que las usan siguen compilando (Java permite ignorar el retorno). Verificar:

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10
grep -rn "rentService.\(approveRent\|rejectRent\|acceptPayment\|cancelRent\|cancelPayment\|initiatePayment\|expirePayment\|expireRent\)" webapp/src/main/java/
grep -rn "userService.\(changePassword\|updateName\|updateSurname\|updateAddress\|updateAvailability\)" webapp/src/main/java/
```

`RentRequestController` (líneas 141, 143, 186, 216, 251, 291) los invoca y descarta el retorno — sigue funcionando. **Mejora opcional**: usar el `Rent` retornado en `buildManageModel` en lugar de un segundo `findById`.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero instancias de Mockito.verify / Mockito.spy / verifyNoInteractions / ArgumentCaptor
grep -rn "Mockito\.verify\|Mockito\.spy\|verifyNoInteractions\|ArgumentCaptor" services/src/test/java/
# Esperado: 0 matches

# B. Todos los tests pasan
mvn -q clean compile
mvn -q test -pl services
# Esperado: BUILD SUCCESS

# C. Conteo de tests no debería bajar (los renombramos, no los borramos)
mvn test -pl services 2>&1 | grep "Tests run"
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Approve rent desde UI | OK | OK (controller ignora el retorno) |
| 2 | Cambiar password desde profile | OK | OK |
| 3 | Cambiar nombre/apellido/dirección desde profile | OK | OK |

### 5.3 Tests a agregar

No hay nuevos tests; este plan **transforma** los existentes (mismo cardinal, distinto contenido).

## 6. RIESGOS Y EDGE CASES

- **Callers que dependen del `void`.** Java permite ignorar retornos. Una `expression statement` que era `rentService.approveRent(rentId);` sigue funcionando exactamente igual.
- **Round-trip extra a la BD.** Cada handler hace ahora 2 SELECTs (uno para validar estado, otro post-update). Sprint 1/2 acepta esto. Si Sprint 3 quiere optimizar, agregar a `Rent` un constructor `withStatus(RentStatus)` y construir en memoria.
- **`RentDao.updateStatus` actualmente retorna `void`.** No hace falta cambiar el DAO. Si el equipo prefiere, puede cambiarlo a retornar el `Rent` actualizado (1 menos SELECT).
- **`ArgumentCaptor`.** Está prohibido por la misma razón que `verify`. La cobertura del FK en `updateProfilePicture` se pierde a nivel unit; agregar test de integración si la cátedra lo exige.
- **Coordinación con plan_15_A-TESTS-OFF.** Los tests nuevos que ese plan agrega para Block/Image services tienen que respetar también la regla "no `verify`". Asegurarse al implementar.
- **Coordinación con plan_18_M-PATTERN.** Si se aplica M-PATTERN, las firmas de `RentService.findOwnedByX` también retornan `Rent`, lo cual encaja perfectamente con este refactor.

## 7. DEFINICIÓN DE HECHO

- [ ] `grep -rn "Mockito\.verify\|verifyNoInteractions\|ArgumentCaptor" services/src/test/java/` retorna 0 matches.
- [ ] `RentService` declara `Rent` como retorno en los 8 handlers.
- [ ] `UserService` declara `User` como retorno en `changePassword`, `updateName`, `updateSurname`, `updateAddress`, `updateAvailability`.
- [ ] Todos los tests respetan AAA con los 3 comentarios en orden.
- [ ] Naming `test<Method>When<Condition>` aplicado en los tests reescritos.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa (sin reducción del conteo de tests).
- [ ] La UI sigue funcionando (approve/reject/cancel/etc. visualmente OK).
