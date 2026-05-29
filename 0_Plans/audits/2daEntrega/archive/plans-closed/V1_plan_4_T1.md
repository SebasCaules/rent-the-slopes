# [T1] Tests faltantes para Admin/Reports (services + DAOs) — ALTA

> Auditor: General Audit V1. Severidad: **ALTA**. Tiempo estimado: 4-6 h.
> Cobertura: `AdminActionServiceImpl`, `ReportServiceImpl`, `AdminActionJpaDao`, `ReportJpaDao`, métodos admin de `UserServiceImpl` (deactivate/reactivate/inviteAdmin).

---

## 1. ANÁLISIS DE FALLA

El plan original [`0_Plans/moderation/plan_admin-moderation-and-reports.md`](../../../../../moderation/plan_admin-moderation-and-reports.md) Fase 1.5 / 3 / 4 pedía tests explícitos para la feature `moderation`. Verificado con `find services/src/test persistence/src/test -name "*Admin*" -o -name "*Report*"`:
- **Cero archivos** matching `*Admin*` o `*Report*` en los directorios de tests.

Implicaciones:
- `docs/testing.md` §"Required test coverage": *"All flows that touch the database must have tests — happy paths AND unhappy paths."* — violado.
- `docs/anti-patterns.md` §"Severidad: error conceptual grave": *"No tener tests"*.
- El corrector castiga ausencia de cobertura como error grave.
- Hay lógica crítica sin test: hallazgo S6 (`deactivateUser` no impide otro-admin) habría sido detectado por un test unitario.

## 2. CONTEXTO

Clases bajo cobertura:
- `services/src/main/java/.../AdminActionServiceImpl.java` (audit log: `log(actorId, type, targetType, targetId, reason)`)
- `services/src/main/java/.../ReportServiceImpl.java` (`submitReport`, `resolveReport`, queries de listado, count by status, `safeName`)
- `services/src/main/java/.../UserServiceImpl.java` — métodos: `deactivateUser` (líneas 358-383), `reactivateUser`, `inviteAdmin`, `demoteAdmin`
- `persistence/src/main/java/.../AdminActionJpaDao.java`
- `persistence/src/main/java/.../ReportJpaDao.java`

## 3. OBJETIVOS

Crear 5 archivos de test cubriendo happy + unhappy paths.

## 4. PASOS

### Paso 4.1 — `AdminActionServiceImplTest.java`

Path: `services/src/test/java/ar/edu/itba/paw/services/AdminActionServiceImplTest.java`

Cobertura mínima:
- `testLogWhenInputsValidPersistsAction` (happy)
- `testLogWhenActorIdIsNullThrowsInvalidUserException` (unhappy)
- `testFindByActorPaginatedReturnsPage` (happy)
- `testFindByActorPaginatedWhenNoActionsReturnsEmptyPage` (unhappy)
- `testFindByTargetUserPaginated...` (idem)

Template (AAA + sin Mockito.verify):
```java
@ExtendWith(MockitoExtension.class)
public class AdminActionServiceImplTest {

    @Mock private AdminActionDao adminActionDao;
    @InjectMocks private AdminActionServiceImpl adminActionService;

    @Test
    public void testLogWhenInputsValidPersistsAction() {
        // 1. Arrange
        final Long actorId = 1L;
        final Long targetId = 2L;
        final AdminAction expected = new AdminAction(...);
        Mockito.when(adminActionDao.create(actorId, AdminActionType.USER_DEACTIVATED,
                AdminActionTargetType.USER, targetId, "[REASON]"))
            .thenReturn(expected);

        // 2. Exercise
        final AdminAction result = adminActionService.log(actorId,
                AdminActionType.USER_DEACTIVATED, AdminActionTargetType.USER, targetId, "[REASON]");

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(expected.getId(), result.getId());
    }
}
```

### Paso 4.2 — `ReportServiceImplTest.java`

Cobertura mínima:
- `testSubmitReportWhenValidPersistsReport` (happy)
- `testSubmitReportWhenSelfReportThrowsForbidden` (unhappy — provider reporta su propio producto)
- `testSubmitReportWhenAlreadyReportedReturnsExisting` (idempotente)
- `testResolveReportWhenValidUpdatesStatus` (happy)
- `testResolveReportWhenAlreadyResolvedThrowsConflict` (unhappy)
- `testResolveReportWhenReportNotFoundThrowsResourceNotFound` (unhappy)
- `testListReportsPaginated*` (con/sin filtros)
- `testCountByStatusReturnsCount`

### Paso 4.3 — `UserServiceImplTest.java` extender con métodos de admin

Agregar al test existente:
- `testDeactivateUserWhenValidActorAndTargetMarksDisabled` (happy)
- `testDeactivateUserWhenActorEqualsTargetThrowsForbidden` (cubre self-deactivate)
- `testDeactivateUserWhenTargetIsAdminThrowsForbidden` (cubre S6 — currently fails)
- `testDeactivateUserWhenAlreadyDeactivatedThrowsConflict`
- `testDeactivateUserWhenTargetNotFoundThrowsResourceNotFound`
- `testReactivateUser*` análogos
- `testInviteAdminWhenValidEmailCreatesAdmin` (happy)
- `testInviteAdminWhenEmailAlreadyAdminThrowsConflict`
- `testInviteAdminWhenUserNotFoundCreatesGuestAdmin`

### Paso 4.4 — `AdminActionJpaDaoTest.java`

Path: `persistence/src/test/java/ar/edu/itba/paw/persistence/AdminActionJpaDaoTest.java`

Template DAO test:
```java
@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class AdminActionJpaDaoTest {

    private static final String ADMIN_ACTIONS_TABLE = "admin_actions";
    private static final int PAGE_SIZE = 2;

    @Autowired private AdminActionJpaDao adminActionDao;
    @Autowired private DataSource dataSource;
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    public void testCreateWhenValidPersistsRow() {
        // 1. Arrange
        final Long actorId = 1L; // del populator
        final Long targetId = 2L;
        final String reason = "[REASON]";

        // 2. Exercise
        final AdminAction result = adminActionDao.create(actorId,
                AdminActionType.USER_DEACTIVATED, AdminActionTargetType.USER, targetId, reason);

        // 3. Assert
        Assertions.assertNotNull(result.getId());
        Assertions.assertEquals(1,
            JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, ADMIN_ACTIONS_TABLE,
                "actor_user_id = " + actorId
                + " AND action_type = " + sqlString(AdminActionType.USER_DEACTIVATED.name())
                + " AND target_user_id = " + targetId));
    }

    private String sqlString(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }
}
```

Tests adicionales:
- `testFindByActorPaginatedFirstPageNoMatches` (los 8 escenarios de paginación de `docs/testing.md`)
- `testFindByActorPaginatedFirstPageWithMatches`
- ... (4 más para no-filter + 4 con filter)

### Paso 4.5 — `ReportJpaDaoTest.java`

Mismo patrón. Cubrir:
- `testCreatePersistsRow`
- `testFindByIdWhenExists` + `WhenNotExists`
- `testFindByProductIdPaginated*`
- `testUpdateStatusPersistsTransition`
- `testCountByStatus`

### Paso 4.6 — `populator.sql` updates

Agregar a `persistence/src/test/resources/populator.sql`:
- 2 admin users (`id=1` y `id=2` con `role=ADMIN`)
- 2 regular users (uno con `is_enabled=false` para tests de "ya desactivado")
- 1-2 admin_actions rows
- 1-2 reports rows

Mantener invariantes:
- Todo `product` con default `price` (NO romper).
- Sizes consistentes con `Category`.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos
```bash
mvn test -pl services -Dtest=AdminActionServiceImplTest
mvn test -pl services -Dtest=ReportServiceImplTest
mvn test -pl services -Dtest=UserServiceImplTest
mvn test -pl persistence -Dtest=AdminActionJpaDaoTest
mvn test -pl persistence -Dtest=ReportJpaDaoTest
```

Todos deben pasar.

### 5.2 Cobertura esperada
- AdminActionServiceImpl: 100% de happy paths + cada validación tira excepción.
- ReportServiceImpl: idem + paginación + count.
- UserServiceImpl (sección admin): cubre S6 (será un test rojo hasta que se aplique el fix de S6).

## 6. RIESGOS

- **populator.sql crece** — verificar que tests existentes siguen pasando (los IDs de admin pueden colisionar con `PROVIDER_ID_WITH_MANY_PRODUCTS` u otros).
- **schema.sql HSQLDB** debe estar al día con las migraciones V25/V26/V27/V28 (después del rename del plan_2_B1_B2_B3).
- **Test que valida S6 (target = otro admin)** fallará rojo hasta que se implemente el fix. Marcar como `@Disabled` con TODO si T1 se entrega ANTES que el fix de S6, o coordinar entregas.

## 7. DEFINICIÓN DE HECHO

- [ ] `find services/src/test persistence/src/test -name "*Admin*Test*" -o -name "*Report*Test*"` muestra los 4 archivos nuevos
- [ ] `mvn test` pasa con N tests más que antes (target: +30 tests)
- [ ] Cobertura para `deactivateUser`, `reactivateUser`, `inviteAdmin`, `demoteAdmin` (happy + unhappy)
- [ ] Cobertura para `submitReport`, `resolveReport`, listing, counting
- [ ] populator.sql actualizado con fixtures de admins y reports
- [ ] schema.sql HSQLDB sincronizado con migrations V25-V28
