# Horizontal Layer Audit — SERVICES

Commit: `0eb88155` · Branch: `main`
(Raw output persisted by orchestrator from agent's final message.)

## Tabla resumen
| ID | Sev | Archivo:línea | Hallazgo |
|----|-----|---------------|----------|
| C1 | CRÍTICO | ResourceNotFoundException.java:6 · ForbiddenException.java:6 | @ResponseStatus en exception types → importa spring-web en service-contracts + short-circuitea GlobalExceptionHandler. PATRÓN (2 archivos). (= V2 S3) |
| A1 | ALTO | EmailServiceImpl.java (≈16 de 30 @Async) | Solo 14/30 métodos @Async envuelven cuerpo en try/catch(RuntimeException). Resto solo protege send() interno; requireText/validateDateFormat/findUserById fuera del try. (= V2 S7) |
| A2 | ALTO | ProductStatisticsServiceImpl.java:167-170 | Strings UI español ("Activas"/"Finalizadas"/"Expiradas"/"Rechazadas") en DoughnutSlice → vista sin MessageSource. (= V2 L1, reincidente) |
| M1 | MEDIO | LocationService.java:15-16,19,22 | Javadoc afirma @PreAuthorize en impl que NO existe (grep=0). |
| M2 | MEDIO | LocationServiceImpl.java:107-108,118-122 | FEATURED_IDS={1L,2L,3L,4L} magic + findFeatured filtra en memoria. |
| M3 | MEDIO | 7 servicios | parseLocale con fallback Locale.forLanguageTag("es") copy-pasteado (Location:148, Report:699, EmailVerification:107, Rent:686, User:509, PasswordReset:99, Product:457). PATRÓN. (= V2 L5) |
| V1 | BAJO | AdminBootstrap.java:40 | promoteToAdmin(0L,...) sentinel mágico. |

## DETALLE
### C1 — @ResponseStatus en exceptions service-contracts (CRÍTICO, PATRÓN 2 archivos)
ResourceNotFoundException.java:1-11 + ForbiddenException.java:1-11 con @ResponseStatus + import spring-web. GlobalExceptionHandler.java:32-35 y :82-86 YA mapean a error/404/error/403. Cuando ambos existen @ExceptionHandler gana, pero si la excepción se lanza fuera del DispatcherServlet path (filtro seguridad, CurrentUserAdvice), @ResponseStatus short-circuitea a página de error genérica del contenedor. + Layer leak spring-web en contracts.
Refs: architecture.md §ControllerAdvice pair; security.md §Exception convention (literal "no @ResponseStatus on the exception class"); guidelines.md Layer Boundaries; correcciones-cohorte §3.2/§4.2 (spring-web en interfaces, reincidente B6). Fix: borrar 4 líneas import+anotación en ambos.

### A1 — @Async sin try/catch cuerpo completo en EmailServiceImpl (ALTO, PATRÓN)
30 @Async, solo 14 catch(RuntimeException). send():1248 protege SMTP pero cuerpo previo no: sendRentRequest:137-207 (requireText:142, validateDateFormat:150), sendAdminPromoted:756, sendProductRemovedByAdmin:802, sendProductPausedByAdmin:823 (findUserById+requireText fuera del try). sendAdminInvite:783-797 lo hace bien (envuelve todo).
Refs: logging.md §Async; architecture.md §@Async. Fix: uniformar try/catch cuerpo completo.

### A2 — UI strings hardcoded español en service (ALTO)
ProductStatisticsServiceImpl.java:167-170 pasa "Activas"/etc a DoughnutSlice.label. FR/EN ven español.
Refs: views-and-jsp.md §i18n; domain-and-layering.md §DTOs; correcciones-cohorte §4.3 #13.

### M1 — LocationService javadoc promete @PreAuthorize inexistente (MEDIO)
LocationService.java:15-16,19,22 documenta "enforced as ADMIN via @PreAuthorize in the impl"; LocationServiceImpl sin @PreAuthorize. Control real OK (matcher /admin/** + adminId param). Refs: security.md; correcciones-cohorte §4.1 #11. Fix: corregir javadoc.

### M2 — FEATURED_IDS magic + filtrado memoria (MEDIO)
LocationServiceImpl.java:107-108 {1L,2L,3L,4L}; findFeatured():118-122 trae todas ACTIVE filtra en Java. Refs: guidelines.md Magic Strings + Data Access.

### M3 — parseLocale duplicado en 7 servicios (MEDIO, PATRÓN)
Mismo bloque en Location:148, Report:699, EmailVerification:107, Rent:686, User:509, PasswordReset:99, Product:457. Refs: domain-and-layering.md Single Source of Truth. Fix: util compartido LocaleResolver.fromTag.

### V1 — sentinel 0L actor sistema (BAJO)
AdminBootstrap.java:40. Contenido por guard actorUserId>0L en UserServiceImpl:364. Refs: guidelines.md.

## PATRONES cross-feature (sweep) — CORRECTO
- @Transactional: 190 anotaciones, 112 readOnly. Sweep manual 17 impls: LIMPIO. Lecturas readOnly=true, writes @Transactional plano. Métodos sin @Transactional son computación pura.
- Cross-DAO injection: LIMPIO. Cada Impl inyecta solo su DAO; datos ajenos via service dueño.
- SecurityContextHolder/@PreAuthorize en services: 0 ocurrencias. CORRECTO.
- Cron idempotente: RentServiceImpl.sendUpcomingRentReminders:318-353 con markReminderSent filtro reminderSent=false. RESUELVE trampa TP2 §4.1 #9.
- Locale mails: CORRECTO todos (recipient.getPreferredLanguage(), cero LocaleContextHolder).
- Logging: parameterized {} todo, cero PII en services (solo ids/email, tokens nunca), cero System.out/printStackTrace, cero catch(Exception).
- @Async + lazy: no disparada (solo lee scalars @Column, locale pre-resuelto en tx sincrónica).

## Veredicto: capa SÓLIDA. 1 CRÍTICO (C1), 2 ALTOS (A1,A2), deuda media (M1-M3). Prioridad C1→A1→A2.
