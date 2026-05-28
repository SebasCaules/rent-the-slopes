# Vertical Slice Audit — PROFILE & FAVORITES

Commit: `0eb88155` · Branch: `main`
(Raw output persisted by orchestrator — agent's own Write was denied.)

## RESUMEN — 2 S · 5 L · 5 A · 6 M · 3 V · 2 T · 1 B · 1 I = 25 hallazgos

| Sev | ID | Título | Archivo:Línea |
|-----|-----|--------|---------------|
| S | S1 | product_views sin UNIQUE(user_id,product_id) — find/save racy → duplicados | V27__add_product_views.sql:1-7 |
| S | S2 | addFavorite DAO no informa éxito/no-op + SQL no-idiomática (VALUES(0) dual) | FavoriteJpaDao.java:21-30 |
| L | L1 | @PathVariable sin nombre explícito | FavoritesController.java:45,56 |
| L | L2 | SecurityContextHolder en validator (placement rule) | CurrentPasswordMatchesValidator.java:24-28 |
| L | L3 | Validator acoplado a ChangePasswordForm (NewPasswordMatchValidator) — reincidente TP1 G14 | NewPasswordMatchValidator.java:9 |
| L | L4 | FavoriteJdbcDao.java zombi: archivo entero comentado | FavoriteJdbcDao.java:1-74 |
| L | L5 | User.deactivatedByUserId como Long en lugar de @ManyToOne User — trampa TP2 | User.java:96-97 |
| A | A1 | Test con solo assertDoesNotThrow — reincidente TP1 nuestro | FavoriteServiceImplTest.java:213-217 |
| A | A2 | testGetFavorites asserta .size()+totalCount, no contenido | FavoriteServiceImplTest.java:114-129 |
| A | A3 | Boundary roto: findByUserAndProduct en Arrange de testTouch | ProductViewJpaDaoTest.java:133-149 |
| A | A4 | findByUserAndProduct sin ORDER BY + setMaxResults(1) — con S1 = bug | ProductViewJpaDao.java:26-38 |
| A | A5 | User.enabled=true en field declaration — V2 M1 | User.java:91 |
| M | M1 | 20+ setters públicos en User.java — V2 reportó | User.java:200-222 |
| M | M2 | ProfilePictureValidator valida contentType del browser, no magic bytes | ProfilePictureValidator.java:34-42 |
| M | M3 | safeRedirect permite paths normalizables a host externo | FavoritesController.java:66-92 |
| M | M4 | Forms sin @Pattern defensivo name/surname/address (cbu sí) | UpdateNameForm.java:8-10 + Surname/Address |
| M | M5 | Mensajes hardcodeados en ForbiddenException/InvalidUserException | FavoriteServiceImpl.java:38; UserServiceImpl.java:191 |
| M | M6 | getMissingPublishPrerequisites sin @Transactional(readOnly) | UserServiceImpl.java:216-232 |
| V | V1 | Magic strings "AM"/"PM" 8+ veces | UpdateAvailabilityForm.java:37,50,80,93,100 |
| V | V2 | Paginación favoritos por product_id ASC, no por fecha favoritado | FavoriteJpaDao.java:75-81 |
| V | V3 | recordView @Async + REQUIRES_NEW redundante | ProductViewServiceImpl.java:34-35 |
| T | T1 | FavoriteJpaDaoTest concatena SQL sin sqlString() | FavoriteJpaDaoTest.java:60,73,87,101 |
| T | T2 | findProductIdsByUser test asserta Set (ignora orden) vs LinkedHashSet | FavoriteJpaDaoTest.java:131-141 |
| B | B1 | ProfileController sin logger (7 endpoints mutación sin huella) | ProfileController.java:28-36 |
| I | I1 | Dos validators password match en paralelo (PasswordsMatch + NewPasswordMatch) | validation/validators |

## DETALLE S/A clave

### S1 — product_views sin UNIQUE → find/save racy
V27__add_product_views.sql:1-7 solo índices. ProductViewServiceImpl.recordView:54-62 find-then-save no atómico → duplicados. findByUserAndProduct sin ORDER BY toma arbitrario.
Refs: anti-patterns §Trampas TP2; correcciones-cohorte §4.1. Fix: UNIQUE(user_id,product_id) + ON CONFLICT/MERGE + schema.sql:243-251.

### S2 — addFavorite no idiomática + no informa no-op
FavoriteJpaDao.java:21-30 INSERT ... FROM (VALUES(0)) AS dual(x) WHERE NOT EXISTS. Postgres soporta ON CONFLICT DO NOTHING, HSQLDB MERGE.
Refs: architecture.md §Persistence; anti-patterns. Fix: boolean addFavorite + ON CONFLICT.

### L2 — SecurityContextHolder en CurrentPasswordMatchesValidator (placement rule)
CurrentPasswordMatchesValidator.java:24-28. Solo permitido en webapp.auth y CurrentUserAdvice.
Refs: security.md §strict placement rule; forms-and-validation.md. Fix: class-level + campo oculto userEmail.

### L3 — NewPasswordMatchValidator acoplado a ChangePasswordForm (reincidente TP1 G14)
NewPasswordMatchValidator.java:9 implements ConstraintValidator<NewPasswordMatch,ChangePasswordForm>. Ya existe PasswordsMatchValidator genérico.
Refs: forms-and-validation.md §Decoupling; correcciones-cohorte §3.2 (G14). Fix: borrar, usar @PasswordsMatch.

### L5 — User.deactivatedByUserId Long pelado (trampa TP2)
User.java:96-97. Debería ser @ManyToOne(LAZY) User deactivatedBy. Grupos 3 corrector A, 6 corrector B.
Refs: anti-patterns §Trampas TP2 FK Long xId; correcciones-cohorte §4.1.4.

### A1 — Test solo assertDoesNotThrow (reincidente TP1 nuestro)
FavoriteServiceImplTest.java:213-217 testRemoveFavoriteReturnsNormally. removeFavorite passthrough → no se testea.
Refs: correcciones-cohorte §2.1; testing.md.

### A4 — findByUserAndProduct sin ORDER BY (con S1 = bug)
ProductViewJpaDao.java:26-38 setMaxResults(1) sin ORDER BY. Fix: ORDER BY pv.id DESC.

## OBSERVACIONES (no findings)
- Boolean return de recordView: justificado (JDK proxy @Async). Pasa.
- User.favorites @ManyToMany lazy: justificado. Pasa.
- FavoriteJpaDao.findProductIdsByUser paginado: patrón 1+1 correcto.
- FavoriteServiceImpl.addFavorite ownership via getProductById: correcto.

## REFS POR DOC
anti-patterns: S1,L5,V3 · correcciones §2.1: A1,A2,L3,M2 · §3.2: L1,L4 · §4.1: L5,M5 · security: L2,M3 · testing: A1,A2,A3,T1,T2 · architecture: M6,V3,A5,M1 · forms-and-validation: L2,L3,M2,M4 · views-and-jsp: M5 · logging: B1 · guidelines: L1,L4,M1,V1
