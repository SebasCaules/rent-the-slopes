# [A-TESTS-OFF] Tests completamente comentados — ALTA

> Auditor: Claudio. Severidad: **ALTA**. Tiempo estimado: 2-3 h.
> Dependencias: coordina con plan_5_C2 (la regla "no `Mockito.verify`" aplica a los nuevos tests). Si plan_1_C-IDOR está aplicado, los tests del `findAccessible` ya viven en el plan 1; este plan los integra.

---

## 1. ANÁLISIS DE FALLA

Dos archivos de test existen pero **están enteros dentro de comentarios**:

- `services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java` — líneas 1-71 todas con prefijo `//` (incluso el package). Cero cobertura para `BlockServiceImpl`.
- `services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java` — `package` y `@ExtendWith` activos, pero los 3 test methods están dentro de un bloque `/* ... */` (líneas 23-64). Cero cobertura para `ImageServiceImpl`.

Para `mvn test` la suite "pasa" — porque NO HAY tests que ejecutar. Es el peor escenario: green build con cobertura cero. Devolución TP1 fue clara: *"todos los flujos que impactan BD deben tener test (felices e infelices)"*. Estos services fueron deshabilitados, probablemente cuando alguien refactorizó IDs de `UUID` a `Long` y no quiso lidiar con la corrección. La opción correcta era arreglar los tests, no comentarlos.

Adicionalmente, el viejo `BlockServiceImplTest` usaba `UUID` como tipo de id y `BlockServiceImpl` actualmente usa `Long`. Cuando se descomenten y compilen, fallan a compilación. Hay que **reescribir** los archivos limpios.

PAW_Directives §8 (Sprint 2):
> *Tests deben usar JUnit 5 + Mockito para services. Sin `Mockito.verify`. Estructura AAA con comentarios `// 1. Arrange / 2. Exercise / 3. Assert`. Naming: `test<Method>When<Condition>`. Variables resultado `final`. Placeholders `[...]` para data sintética.*

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java` (archivo entero, 71 líneas, todo comentado)
```java
//package ar.edu.itba.paw.services;
//
//import ar.edu.itba.paw.models.Block;
//import ar.edu.itba.paw.persistence.BlockDao;
//... 65 líneas más todas comentadas, usando UUID (obsoleto)
```

Archivo: `services/src/test/java/ar/edu.itba/paw/services/ImageServiceImplTest.java` (líneas 1-65, tests adentro de `/* */`)
```java
package ar.edu.itba.paw.services;
import ...
@ExtendWith(MockitoExtension.class)
public class ImageServiceImplTest {

    @InjectMocks
    private ImageServiceImpl imageService;

    @Mock
    private ImageDao imageDao;

    /*
    @Test
    public void testCreateImage() { ... }
    @Test
    public void testFindByIdWhenExists() { ... }
    @Test
    public void testFindByIdWhenDoesNotExist() { ... }
    */
}
```

`BlockServiceImpl` (post-plan_10_A4):
```java
public Block createBlock(LocalDate, LocalDate, long);
public Optional<Block> findById(Long);
public List<Block> getBlocksByProductId(Long);
```

`ImageServiceImpl` (post-plan_1_C-IDOR + plan_10_A4):
```java
public Image createImage(byte[]);
public Optional<Image> findById(Long);
public Optional<Image> findAccessible(Long imageId, Long viewerUserId);
public boolean isPrivate(Long imageId);
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java` — **REEMPLAZAR el archivo entero** con tests JUnit 5 / Mockito que usan `Long`, AAA, sin `verify`.
- `services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java` — **REEMPLAZAR el archivo entero** con tests para `createImage`, `findById`, y (si plan_1 aplicado) `findAccessible`/`isPrivate`.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Reescribir `BlockServiceImplTest.java`

Archivo: `services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java`

REEMPLAZAR el archivo entero por:
```java
package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.persistence.BlockDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class BlockServiceImplTest {

    @InjectMocks
    private BlockServiceImpl blockService;

    @Mock
    private BlockDao blockDao;

    @Test
    public void testCreateBlockWhenValidThenReturnsCreatedBlock() {
        // 1. Arrange
        final LocalDate from = LocalDate.of(2026, 6, 1);
        final LocalDate to   = LocalDate.of(2026, 6, 7);
        final long productId = 42L;
        final Block expected = new Block(100L, from, to, productId);
        Mockito.when(blockDao.createBlock(from, to, productId)).thenReturn(expected);

        // 2. Exercise
        final Block result = blockService.createBlock(from, to, productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(100L, result.getId());
        Assertions.assertEquals(from, result.getBlockFrom());
        Assertions.assertEquals(to, result.getBlockTo());
        Assertions.assertEquals(productId, result.getProductId());
    }

    @Test
    public void testFindByIdWhenBlockExistsThenReturnsBlock() {
        // 1. Arrange
        final Long id = 1L;
        final LocalDate from = LocalDate.of(2026, 6, 1);
        final LocalDate to   = LocalDate.of(2026, 6, 7);
        final Block block = new Block(id, from, to, 42L);
        Mockito.when(blockDao.findById(id)).thenReturn(Optional.of(block));

        // 2. Exercise
        final Optional<Block> result = blockService.findById(id);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(id, result.get().getId());
        Assertions.assertEquals(from, result.get().getBlockFrom());
    }

    @Test
    public void testFindByIdWhenBlockDoesNotExistThenReturnsEmpty() {
        // 1. Arrange
        Mockito.when(blockDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Block> result = blockService.findById(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testGetBlocksByProductIdWhenSomeBlocksExistThenReturnsList() {
        // 1. Arrange
        final Long productId = 42L;
        final Block b1 = new Block(1L, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5), productId);
        final Block b2 = new Block(2L, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 7), productId);
        Mockito.when(blockDao.getBlocksByProductId(productId)).thenReturn(List.of(b1, b2));

        // 2. Exercise
        final List<Block> result = blockService.getBlocksByProductId(productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(2, result.size());
        Assertions.assertEquals(1L, result.get(0).getId());
        Assertions.assertEquals(2L, result.get(1).getId());
    }

    @Test
    public void testGetBlocksByProductIdWhenNoBlocksThenReturnsEmptyList() {
        // 1. Arrange
        Mockito.when(blockDao.getBlocksByProductId(Mockito.anyLong())).thenReturn(Collections.emptyList());

        // 2. Exercise
        final List<Block> result = blockService.getBlocksByProductId(99L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }
}
```

### Paso 4.2 — Reescribir `ImageServiceImplTest.java`

Archivo: `services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java`

REEMPLAZAR el archivo entero por (versión que asume plan_1_C-IDOR aplicado — incluye tests de `findAccessible` e `isPrivate`):

```java
package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ImageDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class ImageServiceImplTest {

    @InjectMocks
    private ImageServiceImpl imageService;

    @Mock
    private ImageDao imageDao;

    @Test
    public void testCreateImageWhenValidBytesThenReturnsCreatedImage() {
        // 1. Arrange
        final byte[] bytes = new byte[]{1, 2, 3};
        final Image expected = new Image(55L, bytes);
        Mockito.when(imageDao.createImage(bytes)).thenReturn(expected);

        // 2. Exercise
        final Image result = imageService.createImage(bytes);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(55L, result.getId());
        Assertions.assertArrayEquals(bytes, result.getBytes());
    }

    @Test
    public void testFindByIdWhenImageExistsThenReturnsImage() {
        // 1. Arrange
        final Long id = 1L;
        final Image image = new Image(id, new byte[]{1, 2, 3});
        Mockito.when(imageDao.findById(id)).thenReturn(Optional.of(image));

        // 2. Exercise
        final Optional<Image> result = imageService.findById(id);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(id, result.get().getId());
    }

    @Test
    public void testFindByIdWhenImageDoesNotExistThenReturnsEmpty() {
        // 1. Arrange
        Mockito.when(imageDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Image> result = imageService.findById(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    // ===== Tests para findAccessible (plan_1_C-IDOR) =====

    @Test
    public void testFindAccessibleWhenImageOfActivePublicationThenReturnedForAnonymous() {
        // 1. Arrange
        final Long imageId = 1L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfActivePublication(imageId)).thenReturn(true);

        // 2. Exercise
        final Optional<Image> result = imageService.findAccessible(imageId, null);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(imageId, result.get().getId());
    }

    @Test
    public void testFindAccessibleWhenImageNotFoundThenEmpty() {
        // 1. Arrange
        Mockito.when(imageDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Image> result = imageService.findAccessible(999L, 42L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindAccessibleWhenAnonymousAndPaymentProofThenEmpty() {
        // 1. Arrange
        final Long imageId = 2L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfActivePublication(imageId)).thenReturn(false);
        Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(false);
        Mockito.when(imageDao.findRentParticipantsByPaymentImageId(imageId))
            .thenReturn(Optional.of(new long[]{42L, 43L}));

        // 2. Exercise
        final Optional<Image> result = imageService.findAccessible(imageId, null);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindAccessibleWhenViewerIsRenterThenReturned() {
        // 1. Arrange
        final Long imageId = 2L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfActivePublication(imageId)).thenReturn(false);
        Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(false);
        Mockito.when(imageDao.findRentParticipantsByPaymentImageId(imageId))
            .thenReturn(Optional.of(new long[]{42L, 43L}));

        // 2. Exercise
        final Optional<Image> result = imageService.findAccessible(imageId, 42L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
    }

    @Test
    public void testFindAccessibleWhenViewerIsProviderThenReturned() {
        // 1. Arrange
        final Long imageId = 2L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfActivePublication(imageId)).thenReturn(false);
        Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(false);
        Mockito.when(imageDao.findRentParticipantsByPaymentImageId(imageId))
            .thenReturn(Optional.of(new long[]{42L, 43L}));

        // 2. Exercise
        final Optional<Image> result = imageService.findAccessible(imageId, 43L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
    }

    @Test
    public void testFindAccessibleWhenViewerIsThirdPartyThenEmpty() {
        // 1. Arrange
        final Long imageId = 2L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfActivePublication(imageId)).thenReturn(false);
        Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(false);
        Mockito.when(imageDao.findRentParticipantsByPaymentImageId(imageId))
            .thenReturn(Optional.of(new long[]{42L, 43L}));

        // 2. Exercise
        final Optional<Image> result = imageService.findAccessible(imageId, 999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindAccessibleWhenProfilePictureThenReturnedForAnyone() {
        // 1. Arrange
        final Long imageId = 3L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfActivePublication(imageId)).thenReturn(false);
        Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(true);

        // 2. Exercise
        final Optional<Image> result = imageService.findAccessible(imageId, null);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
    }

    @Test
    public void testFindAccessibleWhenOrphanImageThenEmpty() {
        // 1. Arrange
        final Long imageId = 4L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfActivePublication(imageId)).thenReturn(false);
        Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(false);
        Mockito.when(imageDao.findRentParticipantsByPaymentImageId(imageId))
            .thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Image> result = imageService.findAccessible(imageId, 42L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    // ===== Tests para isPrivate =====

    @Test
    public void testIsPrivateWhenPaymentProofThenTrue() {
        // 1. Arrange
        Mockito.when(imageDao.findRentParticipantsByPaymentImageId(2L))
            .thenReturn(Optional.of(new long[]{42L, 43L}));

        // 2. Exercise
        final boolean result = imageService.isPrivate(2L);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsPrivateWhenNotPaymentProofThenFalse() {
        // 1. Arrange
        Mockito.when(imageDao.findRentParticipantsByPaymentImageId(Mockito.anyLong()))
            .thenReturn(Optional.empty());

        // 2. Exercise
        final boolean result = imageService.isPrivate(1L);

        // 3. Assert
        Assertions.assertFalse(result);
    }
}
```

**Si plan_1_C-IDOR NO está aplicado todavía**, omitir las dos secciones "Tests para findAccessible" y "Tests para isPrivate" — dejar solo `createImage` y `findById`. Agregar las otras cuando C-IDOR se aplique.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero comentarios al inicio del package en BlockServiceImplTest
head -5 services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java
# Esperado: ver `package ar.edu.itba.paw.services;` SIN //

# B. Cero `/*` que envuelva métodos test en ImageServiceImplTest
grep -n "^[[:space:]]*/\*" services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java
# Esperado: 0 matches

# C. Tests se ejecutan
mvn -q test -pl services -Dtest=BlockServiceImplTest 2>&1 | tail -5
mvn -q test -pl services -Dtest=ImageServiceImplTest 2>&1 | tail -5
# Esperado: "Tests run: 5+, Failures: 0" para Block; "Tests run: 11, Failures: 0" para Image (con C-IDOR aplicado)

# D. Cero verify en los nuevos archivos
grep -rn "Mockito\.verify\|verifyNoInteractions\|ArgumentCaptor" services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java
# Esperado: 0 matches

# E. Compila + tests entera
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales

No aplica directamente — son tests unitarios. La verificación es ver que la suite produce más tests que antes.

```bash
# Antes
mvn test -pl services 2>&1 | grep "Tests run"
# Después: el total debería aumentar en ~16 tests (5 Block + 11 Image)
```

### 5.3 Tests a agregar

Ya cubierto por este plan.

## 6. RIESGOS Y EDGE CASES

- **`Mockito.lenient()`.** Mockito 5+ es estricto: si un mock se setea con `when()` y nunca se invoca, el test falla con `UnnecessaryStubbingException`. Los tests propuestos llaman a cada `when` que setean. Si por alguna razón aparece la excepción, eliminar el `when` no usado.
- **`MockitoExtension` strictness.** Por default es STRICT_STUBS. Si dos tests usan el mismo mock en `@BeforeEach`, mover a por-test setup.
- **Plan 1 NO aplicado**: si todavía no está, los métodos `findAccessible` e `isPrivate` no existen y los tests que los referencian no compilan. Eliminar esas dos secciones del archivo y agregar después.
- **Plan 10_A4 aplicado.** Los tests no requieren transacción real (mocks de DAO), pero el `@Service` ahora tiene `@Transactional(readOnly = true)` — Mockito ignora la anotación, sigue funcionando.
- **Coordinación con plan_5_C2.** Los tests propuestos NO usan `Mockito.verify` — cumplen la regla. Si plan_5 cambia las firmas (por ejemplo `void findById` no aplica acá; `findById` ya retorna `Optional`), los tests siguen siendo correctos.
- **`Block` constructor.** Verificado: `Block(Long id, LocalDate from, LocalDate to, Long productId)`. `productId` es `Long`, no `long` — los tests usan `Long` consistentemente.
- **`Image` constructor.** Verificado: `Image(Long id, byte[] bytes)` y `Image(Long id, byte[] bytes, Integer position)`. Los tests usan el constructor de 2 args.

## 7. DEFINICIÓN DE HECHO

- [ ] `BlockServiceImplTest.java` no tiene `//` al inicio del `package`.
- [ ] `BlockServiceImplTest.java` tiene ≥ 5 `@Test` methods activos.
- [ ] `ImageServiceImplTest.java` no tiene `/* ... */` envolviendo tests.
- [ ] `ImageServiceImplTest.java` tiene ≥ 3 `@Test` methods activos (≥ 11 si C-IDOR aplicado).
- [ ] Todos los tests respetan AAA (`// 1. Arrange / 2. Exercise / 3. Assert`).
- [ ] Naming `test<Method>When<Condition>` aplicado.
- [ ] Variables resultado son `final`.
- [ ] Cero `Mockito.verify` / `verifyNoInteractions` / `ArgumentCaptor`.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] El total de tests ejecutados aumenta en ≥ 16 vs. pre-fix.
