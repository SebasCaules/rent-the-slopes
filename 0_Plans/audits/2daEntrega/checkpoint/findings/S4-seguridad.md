ESTADO: COMPLETA — 2026-06-07

# S4 — Seguridad profunda

> **Sección:** S4 del `PLAN_CHEQUEO_PRE-ENTREGA.md`. 2 agentes `overseer` (C4a auth/acceso, C4b datos/inyección/secrets) corridos en paralelo, MODO READ-ONLY + CIEGO (sin leer LEDGER ni otros findings).
> **Escritor único de este archivo:** orquestador de S4. NO se tocó `LEDGER.md` ni otros `findings/*`.
> **Formato de fila:** `Sev | archivo:línea | hallazgo | fuente (doc/wiki §) | fix concreto | confianza`.
> **Sev:** `conceptual-grave` · `grave` · `medio` · `bajo` · `falso-positivo`. Reincidencia TP1→TP2 sube un nivel.

---

## Resumen de la sección

| Agente | Scope | conceptual-grave | grave | medio | bajo | falso-pos |
|--------|-------|:---:|:---:|:---:|:---:|:---:|
| C4a | auth/acceso (Spring Security, tokens, sesión, handlers) | 0 | 0 | 0 | 2 | 0 |
| C4b | datos/inyección/secrets/PII (queries, upload, repo, logs) | 0 | 0 | 0 | 3 | 5 (+CSRF) |

**Hallazgos NUEVOS (no en ESTADO.md), deduplicados:** 0 conceptual-grave · 0 grave · 0 medio · **4 bajos** · 6 falsos-positivos.
**Veredicto general:** la superficie de seguridad está **sólida**. Cero inyección SQL/HQL (todo bindeado), cero secrets commiteados, cero PII en logs, tokens single-use con expiración y guards de cuenta disabled, matchers en orden correcto, remember-me key externa y fuerte, sesión con `changeSessionId`. Lo único accionable son 4 bajos, y el más relevante (falta `application.example.properties`) lo **detectaron los dos agentes a ciegas** → alta confianza.

---

## C4a — Seguridad auth/acceso

**SIN HALLAZGOS GRAVES.** Verificó limpio:
- **Orden de matchers** (`WebAuthConfig:80-100`): públicos → `/admin/**` `hasRole("ADMIN")` → `anyRequest().hasAnyRole("USER","ADMIN")`. First-match-wins correcto, sin rutas sensibles coladas a `permitAll`.
- **Remember-me key** (`WebAuthConfig:50,54-60`): `@Value("${rememberme.key}")`, hard-fail en constructor si <32 chars; `application.properties` gitignored.
- **Tokens** (verification/reset/admin-invite): expiración chequeada (`EmailVerificationServiceImpl:78`, `PasswordResetServiceImpl:75/83`, `UserJpaDao:68`); single-use (clear token tras consumir); R3 guard disabled en reset/resend/invite; anti-enumeración con `Optional.empty()` silente.
- **Role naming** `ROLE_` prefix (`UserRole:7-8`); **stereotypes `@Component`** en todos los beans de auth.
- **Sesión**: `changeSessionId()` con guard (`AuthSupport:58-60`), `tracking-mode COOKIE`, `enableSessionUrlRewriting(false)`.
- **`SecurityContextHolder`** solo en `webapp.auth` + `CurrentUserAdvice:38`; cero en `services/`.
- **`POST /logout`** por Spring Security (sin controller manual); success handler `sanitizeInternalUrl` (solo paths internos, escape JS).

| Sev | archivo:línea | hallazgo | fuente | fix concreto | conf |
|-----|---------------|----------|--------|--------------|------|
| bajo | `webapp/.../controller/AccountReactivateController.java:54-72` | `selfReactivate` puede tirar `ResourceNotFoundException` (404) si el usuario se borra entre el validator (`ReactivatableAccountValidator:39`) y el service → rompe el contrato anti-enumeración del controller en el caso race (TOCTOU minúscula; el validator ya filtra unknown-email con error genérico) | docs/security.md §"404 vs 403 disclosure"; correcciones-cohorte.md §1 (anti-enum consistente) | Catchear también `ResourceNotFoundException` y bindear el mismo error `validation.account.reactivate.credentials` (mirror de los catches Conflict/Forbidden existentes) | media |
| bajo | `webapp/src/main/resources/` (ausente) | **(COINCIDE con C4b)** No existe `application.example.properties` que documente las keys requeridas (`db.*`, `mail.*`, `rememberme.key`, `app.base-url`, `admin.bootstrap.email`, ...) → riesgo de que un dev commitee `application.properties` con secretos por no tener template | docs/guidelines.md §"Externalize all configuration" | Crear `webapp/src/main/resources/application.example.properties` con keys placeholder; whitelistear en `.gitignore` (`!application.example.properties`) | alta |

---

## C4b — Seguridad datos/inyección/secrets/PII

**SIN HALLAZGOS GRAVES.** Verificó limpio:
- **Inyección SQL/JPQL**: 15 `*JpaDao` leídos; todo input bindeado con `setParameter` (named/positional). LIKE escapa `%`/`_`/`\` con `ESCAPE '\\'`. Las concatenaciones son enums (ya pasaron por `tryFromSlug`/`valueOf`), loop counters, o placeholders `:p{n}`. Paréntesis OR/AND explícitos (`RentJpaDao:234-238,459-465`).
- **File upload**: 2 layers de tamaño (Spring 30 MB request + 10 MB/file en `WebConfig.multipartResolver`; business 10 MB en validator). `ImageController` sirve con magic-bytes `detectContentType` + `X-Content-Type-Options: nosniff`. `multipart-config` solo por bean (no duplicado en web.xml).
- **Secrets**: `application.properties` NO commiteado (`git ls-files` negativo; `.gitignore` correcto). URL base/mail/DB/`rememberme.key` todos por `@Value`. Sin `pawserver` hardcodeado en el código.
- **PII en logs**: 0 hallazgos. `LOGGER.*` parametrizado `{}`, solo ids/emails/booleans/counts. CBU/address/password logueados como `cleared=true/false`, nunca el valor. Tokens nunca interpolados. **0** `System.out.println`/`printStackTrace`/`System.err` en `main`.

| Sev | archivo:línea | hallazgo | fuente | fix concreto | conf |
|-----|---------------|----------|--------|--------------|------|
| bajo | `webapp/.../validation/validators/ProductImagesValidator.java:42-50` | Validación de tipo confía solo en `file.getContentType()` (header client, spoofeable); no inspecciona magic bytes en upload → payload arbitrario (≤10 MB) queda persistido en `images.bytes` (mitigado al servir por `detectContentType`+`nosniff`) | docs/forms-and-validation.md §"File upload"; correcciones-cohorte.md §2.1 (detectContentType en service) | Reusar `imageService.detectContentType(bytes)` en el validator para rechazar magic bytes ≠ PNG/JPEG/WEBP antes de persistir | media |
| bajo | `webapp/.../validation/validators/ReviewImagesValidator.java:42-50` | Idéntico: tipo por `getContentType()` client-side, no magic bytes (≤10 MB × 5 por review) | docs/forms-and-validation.md §"File upload" | Misma fix: validar magic bytes con `imageService.detectContentType` | media |
| bajo | (repo top-level) | **(COINCIDE con C4a)** Falta `application.properties.example`; `setup.md` lista DB pero no `rememberme.key`/`mail.*`/`app.base-url`/`app.mail.from`/`admin.bootstrap.email` | docs/guidelines.md §"Externalize all configuration" | Crear el template con todas las keys (sin valores reales) y commitearlo | alta |
| falso-positivo | `webapp/src/main/resources/application.properties:14-15` | Credenciales en plano — NO commiteado (verificado `git ls-files` + `.gitignore`). Local del dev | correcciones-cohorte.md §3 (creds en repo TP1) | N/A | alta |
| falso-positivo | `persistence/.../ProductJpaDao.java:469-471,534-549` | `direction.name()` / `buildOrderClause` concatenan SQL — NO es user input crudo (enum `OrderDirection`/literales; el controller parsea antes) | pagination-and-search.md §"Query parameter validation" | N/A | alta |
| falso-positivo | `persistence/.../ProductImagesJpaDao.java:23-25,40,105` | `placeholders(count)`/`setOrder` concatenan `?` y `i+1` (loop int) — seguros, todo bound vía `setParameter` | anti-patterns.md §N+1 | N/A | alta |
| falso-positivo | `webapp/.../config/WebAuthConfig.java:142` | `.csrf(...disable())` — C4b lo mencionó como "known" (A-SEC1 del admin-panel audit). **Ya cerrado como falso-positivo** en docs/security.md §"CSRF — disabled on purpose" (decisión del equipo 2026-06-07) | docs/security.md §"CSRF — disabled on purpose"; wiki/concepts/spring-security.md:102 | N/A — no reabrir | alta |

---

## Cruces entre ángulos (señales para S-FINAL)

1. **🟢 COINCIDE (alta confianza) — falta `application.example.properties`.** C4a y C4b lo flaggearon **independientemente a ciegas**. Bajo, pero barato y recomendado (previene commit accidental de secrets, alinea con docs/guidelines.md §"Externalize all configuration"). Cluster de fix: crear el template + ajustar `.gitignore`.

2. **PATRÓN — file upload confía en content-type client (C4b).** Los 2 validators de imágenes (`ProductImagesValidator`, `ReviewImagesValidator`) no validan magic bytes al subir. Mitigado al servir (`detectContentType`+`nosniff`), por eso es **bajo**. El fix es compartido (reusar `imageService.detectContentType`) → mismo agente.

3. **CSRF — confirmado cerrado.** C4b lo mencionó como "known/A-SEC1" pero NO lo escaló (respetó charter regla 7). Con la política ya en docs/security.md, S-FINAL debe tratarlo como **falso-positivo definitivo** y NO reabrir. (C4a, que sí fue avisado, ni lo mencionó.)

4. **selfReactivate TOCTOU (C4a)** — edge de anti-enumeración muy menor; fix trivial (un catch más). Aislado, sin cruce.

---

## Re-confirmaciones / notas

- **CSRF disabled**: falso-positivo definitivo (docs/security.md §"CSRF — disabled on purpose"). El A-SEC1 del `admin-panel-and-deactivation-audit.md` queda descartado (cita inexacta a correcciones-cohorte.md §3.1).
- **Anti-enumeración, tokens single-use, R3 guards**: todos verificados intactos (no regresión).

---

ESTADO: COMPLETA — 2026-06-07
