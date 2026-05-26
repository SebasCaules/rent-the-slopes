# [T2] Beans activos sin tests: Admin, Location, Report — ALTA

> Severidad: **ALTA**. Tiempo: 4-6 h.

## Problema

Código nuevo del branch `moderation` sin un solo test:
- **DAOs:** `AdminActionJpaDao`, `LocationJpaDao`, `ReportJpaDao`
- **Services:** `AdminActionServiceImpl`, `LocationServiceImpl.approve/reject/createByAdmin/requestLocation`, `ReportServiceImpl`
- **Test comentado:** `ProductStatisticsServiceImplTest:126-136` (TODO `testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden`)

`docs/testing.md` exige: cada service con lógica de negocio testeado (happy + unhappy); cada DAO con writes testeado con `JdbcTestUtils.countRowsInTableWhere`. La feature de moderación es lo más nuevo y lo más crítico; cero cobertura es inaceptable.

## Fix

### DAO tests (`persistence/src/test/`)

`AdminActionJpaDaoTest.java`:
- `testLogWhenActionIsValidPersistsRow`
- `testLogWhenActorIsNullThrowsException`
- `testFindByTargetWhenExistsReturnsActions` (con populator)
- `testFindByActorWhenExistsReturnsActions` (paginado, PAGE_SIZE=2)

`LocationJpaDaoTest.java`:
- `testCreatePendingLocationPersistsRow`
- `testApproveSetsStatusActive`
- `testRejectSetsStatusRejected`
- `testFindBySlugWhenExistsReturnsLocation` / `WhenNotExistsReturnsEmpty`
- `testFindBySlugsWhenSomeExistReturnsMatching`
- `testFindFeaturedReturnsActiveOnly`

`ReportJpaDaoTest.java`:
- `testCreateReportPersistsRow`
- `testFindByIdWhenExistsReturnsReport` / `WhenNotExistsReturnsEmpty`
- `testResolveSetsStatus`
- `testFindRepeatedByProductReturnsCount`
- `testFindByStatusPaginated` (8 escenarios)

Updates a `populator.sql`: agregar fixtures de admin_actions, locations en distintos estados, reports en distintos estados.

### Service tests (`services/src/test/`)

`AdminActionServiceImplTest.java`:
- `testLogWhenValidPersistsAction` (mock DAO)
- `testLogWhenActorIsNullThrowsException`

`LocationServiceImplTest.java`:
- `testApproveWhenLocationIsPendingTransitionsToActive`
- `testApproveWhenLocationIsAlreadyActiveThrowsException`
- `testApproveWhenLocationDoesNotExistThrowsResourceNotFound`
- `testRejectWhenLocationIsPendingTransitionsToRejected`
- `testRequestLocationWhenValidPersistsPending`
- `testFindFeaturedReturnsHardcodedIds` (verifica el comportamiento actual; FYI hay un hallazgo C4 sobre los IDs hardcoded)

`ReportServiceImplTest.java`:
- `testCreateReportWhenValidPersistsReport`
- `testCreateReportWhenReporterIsProductOwnerThrowsForbidden`
- `testCreateReportWhenReportTypeIsInvalidThrowsException`
- `testResolveReportWhenActionIsRemoveProductCallsAdminForceDelete`
- `testResolveReportWhenActionIsNoActionRedirectsToReject` (this is actually the V6 bug; el test debería FALLAR mostrando el bug)

### `ProductStatisticsServiceImplTest` — descomentar T10

`services/src/test/java/.../ProductStatisticsServiceImplTest.java:126-136`:
- `testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden`

Implementar con Mockito: mock `productService.getOwnedProduct` para tirar `ForbiddenException`, asertar `assertThrows`.

## Verificación

```bash
# Cobertura por bean
mvn test -pl persistence -Dtest=AdminActionJpaDaoTest,LocationJpaDaoTest,ReportJpaDaoTest
mvn test -pl services -Dtest=AdminActionServiceImplTest,LocationServiceImplTest,ReportServiceImplTest,ProductStatisticsServiceImplTest

# Todos verdes
mvn test
```

## Justificación

- `docs/testing.md` §"Required test coverage" — *"All flows that touch the database must have tests — happy paths AND unhappy paths."*
- `docs/anti-patterns.md` §"No tener tests" — error grave
- `wiki/entities/tests.md` — la convención exige cobertura para DAOs nuevos y services con lógica
