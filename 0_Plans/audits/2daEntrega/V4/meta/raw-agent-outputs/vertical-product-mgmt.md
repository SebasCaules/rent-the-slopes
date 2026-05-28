# Vertical Slice Audit — PRODUCT MANAGEMENT

Commit: `0eb88155` · Branch: `main`
(Raw output persisted by orchestrator — agent's own Write was denied.)

## RESUMEN
**Total:** 16 hallazgos · 1 CRÍTICA · 4 ALTA · 4 MEDIA · 7 BAJA
**Reincidencias TP1→TP2 (penalización doble):** S1 (detectContentType), S6 (assertDoesNotThrow tests).

| ID | Severidad | Capa | Hallazgo |
|---|---|---|---|
| S1 | CRÍTICA | Controller | ImageController.detectContentType magic bytes — reincidente nominal TP1 |
| S2 | ALTA | Persistence | ImageJdbcDao zombi paralelo a ImageJpaDao @Primary |
| S3 | ALTA | Persistence | ProductJdbcDao.java 350 líneas comentadas |
| S5 | ALTA | Persistence/Models | Doble persistencia product_images (JDBC + @ManyToMany) |
| S6 | ALTA | Tests | assertDoesNotThrow único assert — reincidente nominal TP1 |
| S4 | MEDIA | Binding | CommaDecimalEditor dead code + mensajes hardcoded |
| S7 | MEDIA | Service/DAO | existsById no excluye DELETED |
| S9 | MEDIA | Persistence/Models | Image con bytes=null viola invariante @NotNull |
| S16 | MEDIA | Service/API | ProductServiceImpl god-class; createProduct 13 params |
| S8 | BAJA | Auth/Controller | ProductAccessHandler.isOwner subutilizado |
| S10 | BAJA | Controller/Form | EditProductForm.currency no excluido del EditGroup |
| S11 | BAJA | Views | data-rent-* sin c:out (LocalDate ISO, safe pero inconsistente) |
| S12 | BAJA | Tests | Naming ProductImagesJpaDaoTest para JdbcDao |
| S13 | BAJA | Models | InvalidSizeForCategoryException en models |
| S14 | BAJA | Service | updateProduct doble round-trip |
| S15 | BAJA | Service | updateProduct no rechaza DELETED/PENDING_LOCATION |

## DETALLE

### S1 — ImageController.detectContentType magic-byte sniffing en controller (CRÍTICA — reincidente TP1)
`webapp/.../controller/ImageController.java:35,55-82` — magic bytes PNG/JPEG/GIF/WebP/PDF en controller. Es la corrección nominal del TP1 G10 (correcciones-cohorte §2.1). Reincidencia = doble penalización.
Refs: correcciones-cohorte §2.1+§4.2; domain-and-layering.md. Fix: mover a ImageService.detectContentType o util.

### S2 — ImageJdbcDao zombi paralelo a ImageJpaDao @Primary (ALTA)
`ImageJdbcDao.java:23-24` (@Repository) y `ImageJpaDao.java:15-17` (@Primary @Repository). Dos beans implementan ImageDao.
Refs: anti-patterns (una tabla un DAO); correcciones-cohorte §3. Fix: borrar ImageJdbcDao.

### S3 — ProductJdbcDao.java 350 líneas comentadas (ALTA)
`ProductJdbcDao.java:1-350` todo comentado. Refs: anti-patterns. Fix: borrar.

### S5 — Doble persistencia product_images: JDBC write + @ManyToMany declarativo (ALTA)
`Product.java:79-86` (@ManyToMany @JoinTable product_images @OrderColumn position); `ProductImagesJdbcDao.java:33-104` escribe por JDBC raw; `ProductServiceImpl.java:240` write JDBC post em.persist. L1 cache no ve inserts; @OrderColumn puede pelear en flush.
Refs: correcciones-cohorte §3; wiki hibernate-jpa.md. Fix: migrar a JPA.

### S6 — Tests con solo assertDoesNotThrow (ALTA — reincidente TP1)
`ImageServiceImplTest.java:173-178, 189-198`. assertDoesNotThrow sin stub + passthrough. Corrección nominal TP1 G10.
Otros passthrough que sobran: ImageServiceImplTest.testHasAccessWhen* (116-142), testFindByIdWhen* (89-114); ProductImageServiceImplTest.testFindByProductId* (187-214).
Refs: correcciones-cohorte §2.1; testing.md.

### S4 — CommaDecimalEditor dead code + mensajes hardcoded (MEDIA)
`binding/CommaDecimalEditor.java:1-40`. Nunca registrado (sin @InitBinder); mensajes líneas 21,28 hardcoded español.
Refs: guidelines.md hygiene; views-and-jsp.md i18n.

### S7 — existsById no excluye DELETED (MEDIA)
`ProductJpaDao.java:241-246` sin filtro status; consumido por ExistingProductIdValidator.java:22 en RentForm.java:19. POST /products/{deletedId}/rent pasa validación.
Refs: pagination-and-search.md; domain-and-layering.md.

### S9 — Image bytes=null viola @NotNull (MEDIA)
`ProductImagesJdbcDao.java:101` new Image(id, null); `Image.java:20-22` @NotNull bytes. NPE silencioso futuro.
Refs: domain-and-layering.md; architecture.md.

### S16 — ProductServiceImpl god-class; createProduct 13 params (MEDIA)
`ProductServiceImpl.java:67-82` (8 colaboradores), :222-244 (13 args). Primitive obsession. Fix: ProductCreationCommand DTO.

### S8 — ProductAccessHandler.isOwner subutilizado (BAJA/observación)
`auth/ProductAccessHandler.java:25-35` vs EditProductController/ReplicateProductController usan getOwnedProduct. Tensión doctrinaria documentada.

### S10 — EditProductForm.currency no excluido del EditGroup (BAJA)
`EditProductForm.java:14` extends PublishProductForm; currency @NotNull heredado. Fix: @NotNull(groups=PublishGroup.class).

### S11 — data-rent-from/to sin c:out (BAJA)
`products/availability.jsp:82-83`. LocalDate ISO, safe pero inconsistente.

### S12 — ProductImagesJpaDaoTest testa ProductImagesJdbcDao (BAJA)
`ProductImagesJpaDaoTest.java:26`. Renombrar.

### S13 — InvalidSizeForCategoryException en models en lugar de service-contracts (BAJA)
`models/.../exception/InvalidSizeForCategoryException.java:1-8`. Refs: architecture.md.

### S14 — updateProduct doble round-trip (BAJA/eficiencia)
`ProductServiceImpl.java:253, :310`. 4 round-trips DB.

### S15 — updateProduct no rechaza DELETED/PENDING_LOCATION (BAJA)
`ProductServiceImpl.java:254-258` solo chequea UNDER_REVIEW.

## ASPECTOS POSITIVOS
- BindingResult siempre tras @Valid/@Validated.
- @PathVariable("id") nombrado siempre.
- @RequestMapping con method= siempre (ImageController:28).
- Validators inyectan services, nunca DAOs.
- Ownership defensiva getOwnedProduct(id,userId) con ForbiddenException.
- Cero Mockito.verify/spy/AtomicReference+doAnswer en este slice.
- JSPs sin scriptlets ni style inline.
- Cero SecurityContextHolder fuera de auth/CurrentUserAdvice.
- Cero @Transactional en DAOs.
- validateSizeForCategory en service + addPropertyNode("size") cross-field correcto.
