# Horizontal Layer Audit — MODELS

Commit: `0eb88155` · Branch: `main`
(Raw output persisted by orchestrator from agent's final message.)

## PATRONES (≥3 archivos)

### PATRÓN [L][1] — FK mapeada como Long xId pelado en vez de @ManyToOne (ALTA)
Archivos: AdminAction.java:41-42 (target_id, FK polimórfica con targetType discriminador); User.java:96-97 (deactivated_by_user_id apunta a User).
Trampa TP2 §4.1 #4. User.deactivatedByUserId no tiene excusa polimórfica → debe ser @ManyToOne(LAZY) User deactivatedBy. AdminAction polimórfico es defendible SI está comentado.
Refs: correcciones-cohorte §4.1 #4; anti-patterns.md; guidelines.md Data Access.

### PATRÓN [T][2] — LocalDateTime.now() en constructor del modelo (MEDIA)
Archivos: Report.java:91; AdminAction.java:62; Location.java:54,62. Rompe testabilidad (no se puede assertar createdAt exacto → test debilita a IS NOT NULL, penalizado). Review.java:42 lo hace bien (inyecta createdAt).
Refs: domain-and-layering.md Rule of Thumb; testing.md (assert valores exactos); anti-patterns.md (inconsistencia).

### PATRÓN [V][3] — DTOs/views formatean fechas/montos a String dentro del modelo (MEDIA)
Archivos: BlockedDateRange.java:9-13; SpecialPriceView.java:9-13; ReviewView.java:8 (createdAtFormatted String). Atenuante: BlockedDateRange/SpecialPriceView declaran contrato ISO con calendar JS (defendible). Priorizar fix en ReviewView (texto humano).
Refs: anti-patterns.md (fechas String en modelo); domain-and-layering.md Views.

### PATRÓN [M][4] — equals/hashCode solo por id (falsos positivos transient) (MEDIA/obs)
10 entities: User:225, Product:154, Rent:93, Block:50, Price:72, Image:43, Review:81, Report:128, AdminAction:73, Location:77, ProductView:82. id==null → dos transient equals. Fix: return id!=null && id.equals(other.id).
Refs: testing.md (equals para assertEquals); wiki hibernate-jpa.md.

## HALLAZGOS INDIVIDUALES
- **[A][4] ALTA** — 4 excepciones de dominio en models/exception (EmailAlreadyUsedException, InvalidEmailException, InvalidSizeForCategoryException, InvalidUserException) en lugar de service-contracts/exceptions. EmailAlreadyUsedException.MESSAGE_KEY embebe clave i18n web dentro de models (acoplamiento invertido). Refs: security.md Exception convention; guidelines.md Layer Boundaries (models=JDK only); correcciones-cohorte §4.1 #12.
- **[B][1] MEDIA** — Image.getBytes():22,40 expone array interno mutable sin clone(). Refs: anti-patterns.md; architecture.md. Atenuante: blobs grandes, clonar tiene costo.
- **[M][2] MEDIA** — User.java:200-222 23 setters públicos sobre datos sensibles (setPassword, setRole, setEnabled, setCbu, tokens). Refs: architecture.md Models; anti-patterns.md.
- **[M][3] MEDIA** — Report.java:105-120 9 setters formando cadena de transición de estado de moderación. Fix: métodos resolve()/askProvider()/respondAsProvider(). Refs: domain-and-layering.md Single Source of Truth.
- **[M][5] MEDIA/obs** — Enums embeben displayName español hardcodeado (Category, RentStatus, Currency). Atenuante fuerte: JSPs usan spring:message con getDisplayName() solo como fallback text=. Refs: views-and-jsp.md; architecture.md Enum conventions.
- **[C][10] MEDIA/obs** — Product.java:88-95 3 @Transient (effectivePrice/defaultPrice/effectiveSpecialPrices) hidratados out-of-band. Patrón bendecido por architecture.md pero riesgo estado parcial/NPE. Fix: documentar contrato o DTO ProductDetailView.
- **[I][6] BAJA** — Page.java:24 getTotalPages() retorna 1 cuando totalCount==0. Refs: pagination-and-search.md.
- **[V][7] BAJA** — InvalidUserException.java:4 ctor sin final en param (inconsistencia).
- **[V][8] BAJA** — Block.java:38 ctor sin final en params (inconsistencia).
- **[V][9] BAJA** — Block.toString():65 desreferencia product.getId() sin null-check (Price lo hace bien, Review:96 también falla).

## RESUMEN
0 CRÍTICA · 2 ALTA (A4, L1) · 7 MEDIA · 4 BAJA. 10 individuales + 4 patrones.
Top prioridad corrector: L1 (User.deactivatedByUserId Long pelado, trampa TP2), A4 (excepciones mal ubicadas), T2 (now() en ctor daña testabilidad).

## NEGATIVO (verificado limpio)
- EAGER en cascada: CERO (todas LAZY explícito, User.favorites:111 comentado).
- @Enumerated(ORDINAL): CERO (todas STRING).
- java.sql.* en models: CERO (todo java.time.*).
- Optional como campo/param: CERO (solo return de tryFromSlug).
- Boxed primitives sin sentido: ninguno (deactivatedByUserId Long correcto = null significa).
Limpios: Currency, Size, Category, RentStatus, HasSlug, UserRoleAttributeConverter, CatalogCriteria, Page (salvo I6), ProductReportCount, ProviderReportCount.
