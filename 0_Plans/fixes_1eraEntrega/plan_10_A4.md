# [A4] `BlockServiceImpl` e `ImageServiceImpl` SIN `@Transactional` — ALTA

> Auditor: Claudio. Severidad: **ALTA**. Tiempo estimado: 30-45 min.
> Dependencias: ninguna. Coordina con plan_11_A4-EXT (mismo patrón en `PublicationServiceImpl.updateStatus`) y plan_16_M1 (read-only methods en `RentService` y `PublicationService`).

---

## 1. ANÁLISIS DE FALLA

Dos services entera sin **NINGUNA** anotación de transacción:

- `BlockServiceImpl` (35 líneas) — el método `createBlock` ejecuta un `INSERT` en la tabla `blocks` SIN transacción.
- `ImageServiceImpl` (29 líneas) — el método `createImage` ejecuta un `INSERT` en la tabla `images` SIN transacción.

PAW_Directives §9 (Persistencia y servicios) es taxativa:

> *Toda escritura debe ir en `@Transactional`. Lecturas múltiples relacionadas: `@Transactional(readOnly = true)`. Patrón recomendado: anotar la clase con `@Transactional(readOnly = true)` y los métodos que escriben con `@Transactional` (sin readOnly).*

¿Por qué importa si parece "un solo INSERT"?

1. **Auto-commit por default**: sin `@Transactional`, JdbcTemplate ejecuta cada query en una transacción implícita auto-commit. Si después el alumno agrega un segundo INSERT al mismo método (por ejemplo, blockear un calendario y guardar un audit log), no hay atomicidad — el primero queda commiteado aunque el segundo falle.
2. **Sin propagación**: cuando un controller invoca `rentService.createRent` (que SÍ es `@Transactional`), y dentro éste invoca `imageService.createImage`, sin la anotación en image, el INSERT del image escapa a la transacción del padre. Si la transacción del rent falla y rollback, el image queda huérfano en BD.
3. **Sin readOnly hint**: el `findById` y `getBlocksByProductId` no le dicen al pool/optimizer que es read-only — pequeña ineficiencia que escala mal.

Para el corrector de PAW, este es el clásico hallazgo "service sin `@Transactional`" que descontó en TP1 a múltiples grupos. No hay justificación.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java` (archivo entero, 35 líneas)
```java
package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.persistence.BlockDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service                                                      // ← falta @Transactional a nivel clase
public class BlockServiceImpl implements BlockService{
    private BlockDao blockDao;                                // ← debería ser final

    @Autowired
    public BlockServiceImpl(final BlockDao blockDao) {
        this.blockDao = blockDao;
    }

    @Override                                                 // ← falta @Transactional
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final long productId){
        return blockDao.createBlock(blockFrom, blockTo, productId);
    }

    @Override                                                 // ← falta @Transactional(readOnly = true)
    public Optional<Block> findById(final Long id) {
        return blockDao.findById(id);
    }

    @Override                                                 // ← falta @Transactional(readOnly = true)
    public List<Block> getBlocksByProductId(final Long productId) {
        return blockDao.getBlocksByProductId(productId);
    }
}
```

Archivo: `services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java` (archivo entero, 30 líneas)
```java
package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ImageDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service                                                      // ← falta @Transactional a nivel clase
public class ImageServiceImpl implements ImageService {

    private final ImageDao imageDao;

    @Autowired
    public ImageServiceImpl(final ImageDao imageDao) {
        this.imageDao = imageDao;
    }

    @Override                                                 // ← falta @Transactional
    public Image createImage(final byte[] bytes) {
        return imageDao.createImage(bytes);
    }

    @Override                                                 // ← falta @Transactional(readOnly = true)
    public Optional<Image> findById(final Long id) {
        return imageDao.findById(id);
    }
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java` — anotar clase con `@Transactional(readOnly = true)`, `createBlock` con `@Transactional`. Hacer `blockDao` final (cosmético).
- `services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java` — anotar clase con `@Transactional(readOnly = true)`, `createImage` con `@Transactional`. Si plan_1_C-IDOR ya agregó `findAccessible` y `isPrivate`, esos quedan cubiertos por el readOnly de la clase.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Anotar `BlockServiceImpl`

Archivo: `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java`

REEMPLAZAR el archivo entero por:
```java
package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.persistence.BlockDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class BlockServiceImpl implements BlockService {

    private final BlockDao blockDao;

    @Autowired
    public BlockServiceImpl(final BlockDao blockDao) {
        this.blockDao = blockDao;
    }

    @Override
    @Transactional
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final long productId) {
        return blockDao.createBlock(blockFrom, blockTo, productId);
    }

    @Override
    public Optional<Block> findById(final Long id) {
        return blockDao.findById(id);
    }

    @Override
    public List<Block> getBlocksByProductId(final Long productId) {
        return blockDao.getBlocksByProductId(productId);
    }
}
```

Cambios:
- `@Transactional(readOnly = true)` a nivel clase (cubre `findById`, `getBlocksByProductId` automáticamente).
- `@Transactional` (sin readOnly, default propagation `REQUIRED`) sobre `createBlock` — sobrescribe el class-level y permite escritura.
- `private BlockDao blockDao` → `private final BlockDao blockDao` (cosmético, alinea con el patrón del resto del proyecto).
- Espacio entre `BlockService` y `{` (cosmético).

### Paso 4.2 — Anotar `ImageServiceImpl`

Archivo: `services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java`

REEMPLAZAR el archivo entero por:
```java
package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ImageDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class ImageServiceImpl implements ImageService {

    private final ImageDao imageDao;

    @Autowired
    public ImageServiceImpl(final ImageDao imageDao) {
        this.imageDao = imageDao;
    }

    @Override
    @Transactional
    public Image createImage(final byte[] bytes) {
        return imageDao.createImage(bytes);
    }

    @Override
    public Optional<Image> findById(final Long id) {
        return imageDao.findById(id);
    }
}
```

Si plan_1_C-IDOR ya agregó `findAccessible(Long, Long)` e `isPrivate(Long)`, quedan cubiertos automáticamente por el `@Transactional(readOnly = true)` de la clase. Si fueron anotados explícitamente con `@Transactional(readOnly = true)`, dejarlo igual — no rompe nada.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Ambos services tienen @Transactional a nivel clase
grep -n "@Transactional" services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java
grep -n "@Transactional" services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java
# Esperado: ver @Transactional(readOnly = true) sobre la clase + @Transactional sobre createBlock/createImage

# B. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Crear publicación nueva (que internamente crea images via ImageService) | OK | OK |
| 2 | Crear rent (que internamente crea block via BlockService y guarda priceId) | OK | OK |
| 3 | Subir comprobante de pago (initiatePayment crea Image vía ImageService) | OK | OK |

(El comportamiento observable no cambia — el fix es interno. El test es que **nada** se rompe y los mocks de spring-test detectan la transacción correctamente.)

### 5.3 Tests a agregar

No aplica directamente. Los tests existentes (post plan_15_A-TESTS-OFF) deben pasar sin tocarlos. Si se quiere validar que la transacción está activa, usar `TransactionSynchronizationManager.isActualTransactionActive()` dentro de un test de integración con `@DirtiesContext`. Overkill para Sprint 1.

## 6. RIESGOS Y EDGE CASES

- **Métodos llamados sin transacción activa.** Spring crea una nueva transacción si no hay ninguna (propagation REQUIRED). Si `BlockServiceImpl.createBlock` se invoca desde un context sin transacción (test directo, scheduler, etc.), funciona igual.
- **Re-entrada desde otros services.** Cuando `RentServiceImpl.createRent` (que es `@Transactional`) llama a `blockDao.createBlock`, el INSERT participa en la transacción del rent. Sin embargo, hoy `RentServiceImpl.createRent` invoca **directamente** `blockDao.createBlock` (línea 40), no el service. Después de este plan, si se cambia para invocar `blockService.createBlock`, sigue funcionando: `propagation=REQUIRED` re-usa la transacción existente.
- **`readOnly = true` con HSQLDB.** El proxy de Spring respeta el flag y rechaza INSERT/UPDATE/DELETE en métodos read-only. El `@Transactional` puntual sobre `createBlock` sobreescribe el class-level. Patrón canónico, sin sorpresas.
- **Coordinación con plan_1_C-IDOR.** Si C-IDOR agregó `findAccessible` e `isPrivate` con sus propios `@Transactional(readOnly = true)`, redundante pero correcto. Si los agregó SIN anotación, este plan los cubre vía class-level.
- **Coordinación con plan_15_A-TESTS-OFF.** Los tests nuevos para Block/Image services usan mocks; no necesitan transacción real.

## 7. DEFINICIÓN DE HECHO

- [ ] `BlockServiceImpl` está anotado `@Transactional(readOnly = true)` a nivel clase.
- [ ] `BlockServiceImpl.createBlock` está anotado `@Transactional` (sin readOnly).
- [ ] `ImageServiceImpl` está anotado `@Transactional(readOnly = true)` a nivel clase.
- [ ] `ImageServiceImpl.createImage` está anotado `@Transactional` (sin readOnly).
- [ ] Imports de `org.springframework.transaction.annotation.Transactional` presentes.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: crear publicación, rent, subir comprobante — todos los flujos funcionan.
