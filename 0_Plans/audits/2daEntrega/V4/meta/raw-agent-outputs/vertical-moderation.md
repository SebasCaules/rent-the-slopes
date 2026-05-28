# Vertical Slice Audit — MODERATION & ADMIN

Commit: `0eb88155` · Branch: `main`
(Raw output persisted by orchestrator — agent's own Write was denied.)

### Tabla resumen
| Sev | # |
|-----|---|
| CRÍTICO | 0 (V2/S1 admin-invite bug verified FIXED) |
| ALTO | 7 |
| MEDIO | 9 |
| OBSERVACIÓN | 6 |
| TEST | 4 |

## HALLAZGOS ALTOS

**A1 — Reports duplicados sin UNIQUE constraint ni dedup (ALTA)**
`persistence/.../db/migration/V26__create_reports_table.sql:1-25`; `services/.../ReportServiceImpl.java:69-117`
Sin UNIQUE en (product_id, reporter_user_id) WHERE PENDING; service no chequea. Cada click → report + emails masivos.
Refs: correcciones-cohorte §4.1 #9, anti-patterns.

**A2 — 4-setter chain en resolveReport/rejectReport/bulkResolveProductReports (ALTA)**
`services/.../ReportServiceImpl.java:271-276, 304-309, 574-578`; `models/.../Report.java:105-108`
Triple duplicación setStatus+setResolution+setResolvedAt+setResolvedBy. Fix: Report.markResolved() atómico.
Refs: anti-patterns (modelos mutables), correcciones-cohorte §2.1.

**A3 — Contratos LocationService mienten sobre @PreAuthorize (ALTA)**
`service-contracts/.../LocationService.java:14-23` documenta @PreAuthorize que NO existe en impl. grep cero matches.
Refs: docs/security.md (no @PreAuthorize en services), correcciones-cohorte §4.1 #11. Fix: quitar comentarios engañosos.

**A4 — Magic 0L bootstrap actor + rama silenciosa skipea audit-log (ALTA)**
`services/.../AdminBootstrap.java:38-42` → promoteToAdmin(0L,...); `UserServiceImpl.java:363-368` if(actorUserId!=null && >0L) log. Bootstrap promueve sin audit trail.
Refs: guidelines.md magic numbers, anti-patterns. Fix: constante SYSTEM_ACTOR_ID.

**A5 — N+1 en MyListingsProductReportsController.productReports (ALTA)**
`webapp/.../MyListingsProductReportsController.java:62-66` loop 20 reports × adminActionService.findByTarget = 21+ queries/página.
Refs: correcciones-cohorte §3.1 #5 (N+1 reincidente), guidelines.md. Fix: findByTargets(type, Collection<Long>).

**A6 — Cobertura insuficiente LocationServiceImplTest (ALTA)**
`services/src/test/.../LocationServiceImplTest.java` 3 tests solo approve(). Falta requestLocation, reject, createByAdmin, findFeatured.
Refs: docs/testing.md.

**A7 — inviteAdmin con stub pre-existente promueve sin token (ALTA)**
`services/.../UserServiceImpl.java:469-499`. Re-invite del mismo email → rama existing.isPresent() && role!=ADMIN llama promoteToAdmin bypaseando token.
Refs: V2 S1 + docs/security.md. Fix: si isInvitedAsAdmin re-emitir token.

## HALLAZGOS MEDIOS
- **M1** ResolveReportForm.reason / BulkResolveReportsForm.reason sin @NotBlank — `ResolveReportForm.java:8-20`, `BulkResolveReportsForm.java:9-27`.
- **M2** DeactivateUserForm.reason sin @NotBlank — `DeactivateUserForm.java:5-12`.
- **M3** RequestLocationForm sin @Pattern — `RequestLocationForm.java:6-21`.
- **M4** Orquestación en controller `MyListingsProductReportsController.java:48-74`.
- **M5** LocationServiceImpl.requestLocation:40-49 no normaliza (sin trim).
- **M6** AdminController.reportDetail:289-325 orquesta 6 fuentes. Reincidente TP1.
- **M7** parseEnumOrNull en AdminController.java:430-437 — parsing en controller.
- **M8** LocationServiceImpl.findFeatured:107-122 magic IDs {1L,2L,3L,4L} en memoria.
- **M9** Filtros fecha fromDate>toDate ignorados silenciosamente `ReportServiceImpl.java:131-136`.

## HALLAZGOS DE TEST
- **T2** Sin tests para acceptAdminInvite / token validation. Fix crítico S1 sin guardia.
- **T3 — REINCIDENCIA TP1 GRAVE** `ReportServiceImplTest.java:443-456, 479-500, 518-534` usa AtomicInteger+thenAnswer = Mockito.verify encubierto. Mismo patrón nominado en TP1 G10. Doble penalización.
- **T4** testBulkResolve* mockea findAdminsExcept con emptyList — nunca ejercita broadcast a peers.

## OBSERVACIONES
- O1 admin/users.jsp:411-429 JS inline construye URLs con c:out en string JS.
- O2 V29__dynamic_locations.sql:3-4 usa TEXT vs RequestLocationForm @Size(max=100). Schema divergence.
- O4 report-detail.jsp no muestra otros reports del mismo producto.
- O5 AdminController.startReview/endReview:345-363 acepta productId por @RequestParam derivable de reportId.
- O6 V32 falta partial index WHERE provider_response IS NULL.

## CONCLUSIONES CLAVE
1. V2/S1 admin-invite bug = FIXED. Verificado UserServiceImpl.acceptAdminInvite:260-279 + LoginController.register:88-90. Pero sin tests (T2).
2. REINCIDENCIA TP1 GRAVE (T3): AtomicInteger+thenAnswer en ReportServiceImplTest = mismo patrón marcado al G10 en TP1.
3. A7 admin re-invite bypassa token — variante de S1.
4. A3 doc-engaño: contracts documentan @PreAuthorize inexistente.
5. A1/A5/A6 próximos targets de fix.
