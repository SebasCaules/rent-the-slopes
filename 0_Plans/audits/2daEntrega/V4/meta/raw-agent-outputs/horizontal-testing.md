# Horizontal Layer Audit — TESTING

Commit: `0eb88155` · Branch: `main`
(Raw output persisted by orchestrator from agent's final message.)

## Tabla resumen
| ID | Sev | Archivo:línea | Hallazgo |
|---|---|---|---|
| T-01 | CRÍTICO | ReportServiceImplTest.java:188-191, 215-233, 443-456, 479-500, 518-533 | AtomicInteger+thenAnswer como Mockito.verify encubierto — reincidente nominal TP1 G10 |
| T-02 | ALTO | ImageServiceImplTest.java:51-52,77-78,193-194; ProductImageServiceImplTest.java:70-71,131-132,149-150 | lenient().doThrow/thenThrow("should not be used") como verify encubierto |
| T-03 | ALTO | ImageJpaDaoTest.java:60-61 | Read test muta tabla en Arrange (jdbcTemplate.update + queryForObject) |
| T-04 | ALTO | UserJpaDaoTest.java:773-776, 793-796 | Read tests insertan via jdbcTemplate.update; fixtures admin-invite-token faltan en populator.sql |
| T-05 | ALTO | ReportJpaDao sin test | Falta ReportJpaDaoTest — DAO con writes + paginación 1+1 sin cobertura |
| T-06 | MEDIO | ImageServiceImplTest.java:174-178,190-198; FavoriteServiceImplTest.java:213-217 | Tests passthrough con solo assertDoesNotThrow — reincidente nominal TP1 |
| T-07 | MEDIO | ProductStatisticsServiceImplTest.java:126-136 | Test comentado + comentario //TENGO QE PREGUNTAR |
| T-08 | MEDIO | LocationServiceImplTest.java (solo 3 tests) | requestLocation, reject, createByAdmin sin test (lógica + emails) |
| T-09 | MEDIO | AdminActionJpaDao, LocationJpaDao sin test | Faltan AdminActionJpaDaoTest, LocationJpaDaoTest |
| T-10 | BAJO | ProductJpaDaoTest.java:600-602 | Assert laxo assertTrue(ids.contains(...)) en vez de colección exacta |
| T-11 | BAJO | RentJdbcDaoTest.java (5 líneas) | Test stub vacío + impl RentJdbcDao.java muerta commiteada |
| V-01 | OBS | RentJpaDaoTest:108, BlockJpaDaoTest:73, ImageJpaDaoTest:46 | Creates con em.persist sin em.flush() explícito (salvado por IDENTITY) |

## DETALLE
### T-01 — AtomicInteger+thenAnswer = Mockito.verify encubierto (CRÍTICO, reincidente nominal TP1 G10)
ReportServiceImplTest.java 5 ocurrencias: :188-191, :215-233, :443-456, :479-500, :518-533. Patrón: AtomicInteger endReviewCalls + thenAnswer incrementAndGet + assertEquals(1, calls.get()). Comentario línea 187 "//...no Mockito.verify" autoincriminatorio. = correcciones-cohorte §2.1 (AtomicReference+doAnswer nominal G10). Reincidencia = doble penalización. Fix: assertar estado del Report devuelto (getStatus/getResolution/getResolvedAt). Refs: testing.md; anti-patterns.md; correcciones-cohorte §2.1+§5.

### T-02 — lenient().doThrow("should not be used") = verify encubierto (ALTO)
ImageServiceImplTest.java:51-52,77-78,193-194; ProductImageServiceImplTest.java:70-71,131-132,149-150. Mock lanza si se invoca método "equivocado" (single vs batch) = verify(dao,never()). Testea cómo llama, no qué devuelve. Fix: borrar stubs, el assert de colección ya valida. Refs: testing.md; anti-patterns.md.

### T-03 — Read test muta tabla en Arrange (ALTO)
ImageJpaDaoTest.java:60-61 testFindByIdWhenExists hace jdbcTemplate.update INSERT + queryForObject SELECT MAX(id). testing.md prohíbe inserts en Arrange de read tests + queryForObject para verificar. Fix: fixture en populator.sql. Refs: testing.md Read Operations; anti-patterns.md.

### T-04 — Read tests con inserts manuales; fixtures admin-invite-token ausentes (ALTO)
UserJpaDaoTest.java:773-776, 793-796 (testFindByAdminInviteToken*) insertan via jdbcTemplate.update. grep admin_invite_token en populator.sql → 0. Feature V35 quedó fuera de migración de fixtures. Fix: agregar a populator.sql. Refs: testing.md; anti-patterns.md.

### T-05 — ReportJpaDaoTest faltante (ALTO)
ReportJpaDao tiene create (persist), findAll/findByProductId paginados 1+1, countByProductId/countByStatus, findProductReportCounts. Sin test. Feature V26/V32/V33 sin cobertura persistencia. Fix: crear con countRowsInTableWhere + 8 escenarios paginación. Refs: testing.md; anti-patterns.md (No tener tests).

### T-06 — Tests passthrough solo assertDoesNotThrow (MEDIO, reincidente TP1)
ImageServiceImplTest.java:174-178,190-198 (deleteById/deleteByIds passthrough verificado ImageServiceImpl:88-92); FavoriteServiceImplTest.java:213-217 (comentario admite passthrough). testing.md: passthrough no se testea. = correcciones-cohorte §2.1. Nota: assertDoesNotThrow en ProductServiceImplTest.validateSizeForCategory:591,624,635,657 y EmailServiceImplTest:93 son VÁLIDOS (lógica real detrás).

### T-07 — Test comentado + comentario informal (MEDIO)
ProductStatisticsServiceImplTest.java:126-136 testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden comentado + "//TENGO QE PREGUNTAR SOBRE ESTE TEST". Path ownership sin cobertura. Fix: descomentar o borrar. Refs: guidelines.md hygiene; testing.md.

### T-08 — LocationServiceImpl sub-testeado (MEDIO)
LocationServiceImplTest.java 3 tests solo approve:57,73,83. Faltan requestLocation:42 (write+email), createByAdmin:53 (write), reject:87 (transición+email). Refs: testing.md.

### T-09 — DAO tests faltantes (MEDIO)
AdminActionJpaDao (write log + reads paginados), LocationJpaDao (writes request/approve/reject + reads) sin *Test. Refs: testing.md (tests en services Y DAOs).

### T-10 — Assert laxo contains (BAJO)
ProductJpaDaoTest.java:600-602 assertTrue(ids.contains(POPULATOR_PAUSED/DELETED)). testing.md exige content exacto ordenado para Page. Refs: testing.md; anti-patterns.md.

### T-11 — Stub vacío + impl muerta (BAJO)
RentJdbcDaoTest.java 5 líneas solo comentarios; RentJdbcDao.java 43 líneas comentadas. Borrar ambos.

### V-01 — Creates sin em.flush() explícito (OBS, mitigado por IDENTITY)
RentJpaDaoTest:108, BlockJpaDaoTest:73, ImageJpaDaoTest:46, ProductViewJpaDaoTest:95 — createX + countRowsInTableWhere sin em.flush(). NO es bug (IDENTITY fuerza INSERT inmediato en persist). Trampa TP2 §4.1 #8 latente: si migra a SEQUENCE pasaría con BD vacía. Recomendación defensiva: em.flush() explícito. Refs: correcciones-cohorte §4.1 #8.

## LIMPIO (verificado)
- JUnit 5 puro: cero extends TestCase, cero @RunWith.
- Service tests sin Spring context (cero @ContextConfiguration en services/src/test).
- AAA + naming consistentes.
- countRowsInTableWhere en writes: 65 ocurrencias; único sin él es RentJdbcDaoTest (stub T-11).
- PAGE_SIZE=2 en FavoriteJpaDaoTest:42, ProductJpaDaoTest:107.
- Constantes tabla + sqlString/sqlDate presentes.
- Schema parity: 15 tablas, reports 1 sola CREATE (doble de V2 CERRADO). No tabla duplicada.
- assertThrows para unhappy paths extensivo.

## Tests faltantes confirmados
ReportJpaDaoTest, AdminActionJpaDaoTest, LocationJpaDaoTest (persistence); LocationServiceImplTest requestLocation/reject/createByAdmin, ProductStatisticsServiceImplTest ownership path (services). AdminActionServiceImplTest NO necesario (passthrough). RentJdbcDaoTest BORRAR.

## Prioridad: T-01 → T-02 → T-03/T-04 → T-05/T-09 → T-06/T-07/T-08 → T-10/T-11/V-01.
