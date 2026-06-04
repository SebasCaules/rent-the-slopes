# fix-a03-em-flush-in-tests-not-daos

**Tipo:** Bug Fix / Refactor  
**Severidad:** Media — falsos positivos potenciales en tests de dirty-checking sin flush.

---

## Problema

Cuatro DAOs llaman `em.flush()` internamente en sus métodos de escritura:

| DAO | Ocurrencias |
|---|---|
| `UserJpaDao` | 16 |
| `BlockJpaDao` | 1 (`deleteBlock`) |
| `ReviewJpaDao` | 2 (`save`, `addReply`) |
| `ProductViewJpaDao` | 2 (`save`, `touch`) |

El `em.flush()` en el DAO es **redundante en producción**: el `@Transactional` del service hace
auto-flush al commit. El único caso donde importa es en tests con `@Rollback`, donde la
transacción nunca commitea y `JdbcTestUtils` (que usa JDBC puro) lee la BD subyacente sin ver
la mutación que sigue en el first-level cache.

La solución correcta (cátedra §4.1 punto 8) es `em.flush()` **en el test**, antes del assert:
> "Llamar `em.flush()` antes del assert."

El patrón ya correcto (sin flush en DAO, con flush en test) está en:
- `ProductDeliverySpotJpaDao` + `ProductDeliverySpotJpaDaoTest`
- `RentJpaDao` + `RentJpaDaoTest.testMarkReturnReminderSentSetsReturnReminderFlag`

---

## Alcance

### Paso 1 — Eliminar `em.flush()` de los DAOs

**`BlockJpaDao.java`** — 1 línea, método `deleteBlock`

**`ReviewJpaDao.java`** — 2 líneas:
- `save` (después de `em.persist(review)`)
- `addReply` (después de `review.setReply(...)`)

**`ProductViewJpaDao.java`** — 2 líneas:
- `save` (después de `em.persist(view)`)
- `touch` (después de `view.touch(now)`)

**`UserJpaDao.java`** — 16 líneas en los siguientes métodos:
`updatePassword`, `updateProfile`, `updateName`, `updateSurname`, `updateAddress`,
`updateAvailability`, `updateProfilePicture`, `updatePreferredLanguage`, `updateCbu`,
`markVerified`, `setVerificationToken`, `clearVerificationToken`, `setResetToken`,
`clearResetToken`, `updateRole`, `updateDeactivation`

---

### Paso 2 — Agregar `em.flush()` en los tests antes del primer `JdbcTestUtils`

Sólo en tests de métodos de escritura. Los tests de lectura (`find*`, `search*`, `count*`,
paginación) **no** necesitan `em.flush()` porque no mutan estado.

#### `BlockJpaDaoTest`

| Test | Acción |
|---|---|
| `testCreateBlockReturnsBlock` | agregar `em.flush()` antes de `JdbcTestUtils` (línea ~79) |

#### `ReviewJpaDaoTest`

| Test | Acción |
|---|---|
| `testSaveReturnsReview` | agregar `em.flush()` antes de `JdbcTestUtils` (línea ~263) |
| `testAddReplyWhenReviewExistsPersistsReply` | agregar `em.flush()` antes de `JdbcTestUtils` (línea ~419) |
| `testAddImagesPersistsReviewImagesWithPositions` | ya tiene `em.flush()` ✓ |

#### `ProductViewJpaDaoTest`

| Test | Acción |
|---|---|
| `testSaveInsertsRow` | agregar `em.flush()` antes de `JdbcTestUtils` (línea ~106) |
| `testSaveWithNullUserInsertsAnonymousRow` | agregar `em.flush()` antes de `JdbcTestUtils` (línea ~125) |
| `testTouchUpdatesLastViewedAtAndIncrementsViewCount` | agregar `em.flush()` antes de `JdbcTestUtils` (línea ~145) |

#### `UserJpaDaoTest` — 23 tests

| Test |
|---|
| `testCreateUserReturnsUser` |
| `testUpdatePasswordReturnsUpdatedPassword` |
| `testUpdateDeactivationWhenSelfDeactivatingPersistsSourceAndMetadata` |
| `testUpdateDeactivationWhenReactivatingClearsMetadata` |
| `testUpdateProfileReturnsUpdatedProfile` |
| `testUpdateNameReturnsUpdatedName` |
| `testUpdateSurnameReturnsUpdatedSurname` |
| `testUpdateAddressReturnsUpdatedAddress` |
| `testUpdateAddressWhenNullReturnsNullAddress` |
| `testUpdateAvailabilityReturnsUpdatedAvailability` |
| `testUpdateProfilePictureReturnsUpdatedProfilePicture` |
| `testUpdateProfilePictureWhenNullReturnsNullProfilePicture` |
| `testUpdatePreferredLanguageReturnsUpdatedPreferredLanguage` |
| `testUpdateCbuReturnsUpdatedCbu` |
| `testMarkVerifiedWhenUserIsAlreadyVerifiedReturnsVerifiedUser` |
| `testMarkVerifiedWhenUserIsNotVerifiedReturnsVerifiedUser` |
| `testSetVerificationTokenReturnsPersistedToken` |
| `testClearVerificationTokenSetsColumnsToNullReturnsClearedToken` |
| `testSetResetTokenReturnsPersistedToken` |
| `testUpdateRoleToAdmin` |
| `testUpdateRoleToUser` |
| `testClearResetToken` |
| `testCreateInvitedAdminPersistsStubWithUserRoleAndToken` |

En cada uno: agregar `em.flush();` entre el cierre del `// 2. Exercise` y el primer
`JdbcTestUtils.countRowsInTableWhere`.

#### `RentJpaDaoTest` — 7 tests faltantes

(`RentJpaDao` no tiene `em.flush()` en el DAO, pero algunos tests sí lo tienen — 
completar los que faltan.)

| Test |
|---|
| `testCreateRentReturnsRent` |
| `testMarkReminderSentReturnsUpdatedReminderFlag` |
| `testUpdateStatusWhenStatusChangesReturnsUpdatedStatus` |
| `testUpdateStatusWhenStatusDoesNotChangeReturnsSameStatus` |
| `testUpdatePaymentImageUpdatesPaymentImage` |
| `testCreateRentDefaultsPaymentMethodToUpload` |
| `testUpdatePaymentMethodPersistsPaymentMethod` |

#### `FavoriteJpaDaoTest` — 4 tests

| Test |
|---|
| `testAddFavoriteWhenNotFavoritedReturnsPersistedFavorite` |
| `testAddFavoriteWhenAlreadyFavoritedReturnsSingleFavorite` |
| `testRemoveFavoriteWhenFavoritedReturnsRemovedFavorite` |
| `testRemoveFavoriteWhenNotFavoritedReturnsNoFavorite` |

#### `PriceJpaDaoTest` — 2 tests

| Test |
|---|
| `testCreatePriceWhenDefaultRangeReturnsDefaultPrice` |
| `testCreatePriceWhenSpecialRangeReturnsSpecialPrice` |

#### `ImageJpaDaoTest` — 2 tests

| Test |
|---|
| `testCreateImage` |
| `testCopyImages` |

#### `ProductImagesJpaDaoTest` — 6 tests

| Test |
|---|
| `testAddImagesWhenProductHasNoPreviousImagesReturnsPersistedImages` |
| `testAddImagesWhenProductHasPreviousImagesReturnsAppendedImages` |
| `testAddImagesWhenEmptyListAndProductHasNoPreviousImagesReturnsNoChanges` |
| `testAddImagesWhenEmptyListAndHasPreviousImagesReturnsNoChanges` |
| `testRemoveFromProductWhenSomeImagesExistReturnsRemainingImages` |
| `testRemoveFromProductWhenEmptyListReturnsNoChanges` |
| `testSetOrderReturnsReorderedImages` |

---

## Pasos de implementación

1. **Editar los 4 DAOs** (Paso 1): quitar cada `em.flush()` con su `;` — las líneas siguientes
   no cambian. En `UserJpaDao` muchos métodos tienen el patrón
   `if (user != null) { user.changeXxx(val); em.flush(); }` — simplemente eliminar `em.flush();`
   dentro de cada bloque.

2. **Editar los 9 test files** (Paso 2): en cada test listado, agregar `em.flush();` una línea
   antes del primer `JdbcTestUtils.countRowsInTableWhere`. Conservar el comentario
   `// 3. Assert` donde ya exista.

3. **Correr tests de persistencia**: `mvn test -pl persistence`

4. **Confirmar verde**: ningún test nuevo en rojo; los tests de escritura ahora son robustos.

---

## No requiere cambios en

- Contratos (`persistence-contracts`): firmas sin cambio.
- Migraciones Flyway, `schema.sql`, `populator.sql`.
- Capa de servicios, controllers, JSP.

---

## Criterio de done

- `grep -rn "em\.flush()" persistence/src/main/java/` → 0 resultados.
- Todos los tests de escritura listados tienen `em.flush()` antes del primer `JdbcTestUtils`.
- `mvn test -pl persistence` pasa sin regresiones.
