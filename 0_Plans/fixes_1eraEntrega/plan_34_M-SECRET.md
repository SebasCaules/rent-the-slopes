# [M-SECRET] `application.properties` con secretos plaintext (mitigado por `.gitignore`) — BAJA

> Auditor: Claudio. Severidad: **BAJA** (OPCIONAL). Tiempo estimado: 30-45 min.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

`application.properties` contiene credenciales en plaintext:

```properties
mail.password=qkwp rzln babs mrcm                # Gmail App Password
rememberme.key=rts-rememberme-2026a10-secret     # clave HMAC para remember-me cookie
db.password=pawdbsecret                          # password de PostgreSQL local
```

**Mitigación existente**: el archivo está en `.gitignore` línea 38 y NO existe en git history (`git log -- webapp/src/main/resources/application.properties` retorna vacío). El riesgo se acota al equipo local — un atacante necesita acceso al filesystem del developer/server para verlo.

**Por qué arreglar igual** (BAJA, opcional):

1. **Cualquier copia accidental al repo expone los secretos**. Si un dev mueve el archivo de `.gitignore` o force-adds, los secretos van al historia. Solo es backup, no defensa.
2. **Producción debería usar variables de entorno**. PAW_Directives sugiere `@Value("${MAIL_PASSWORD}")` con env vars + un `application.properties` con valores default vacíos.
3. **Convención de la industria**: 12-Factor App III: *"Store config in the environment"*. Acceptable para local-dev tener un `.local` con valores reales; el repo debe tener template.
4. **Compliance**. Si la cátedra/empleador audita, "credenciales en plaintext en filesystem" es flag automático.

PAW Wiki (`concepts/Configuration.md`):
> *Mover secretos a variables de entorno (`@Value("${ENV_VAR}")`) o usar Spring Cloud Config. Mantener `application.properties` con valores no-sensibles solamente. Para local: `application-local.properties` (en `.gitignore`).*

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/resources/application.properties` (archivo entero, 27 líneas)
```properties
# Production database configuration (comment out when running locally)

#db.url=jdbc:postgresql://10.16.1.110/paw-2026a-10
#db.username=paw-2026a-10
#db.password=zsM4nx0Gg

# Local database configuration (uncomment when running locally)

db.url=jdbc:postgresql://localhost/paw
db.username=pawdbuser
db.password=pawdbsecret

# Mail configuration (Gmail SMTP)

mail.host=smtp.gmail.com
mail.port=587
mail.username=smtppaw2026a10@gmail.com
mail.password=qkwp rzln babs mrcm
app.mail.from=Rent The Slopes Notifications <smtppaw2026a10@gmail.com>

# Base URL para links en los mails (sin trailing slash)
app.base-url=http://localhost:8080
#app.base-url=http://pawserver.it.itba.edu.ar/paw-2026a-10

# Remember-me key
rememberme.key=rts-rememberme-2026a10-secret
```

`.gitignore` línea 38 (verificar): `webapp/src/main/resources/application.properties` (o equivalente).

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/resources/application.properties` — reemplazar valores de secretos por placeholders `${ENV_VAR}` con default vacío.
- **Crear** `webapp/src/main/resources/application.properties.example` (committed) — template con todas las keys necesarias y comentarios.
- (Opcional) Documentar en `README.md` cómo setear las env vars en local (export en shell, IntelliJ run config).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Reemplazar valores con env var resolution

Archivo: `webapp/src/main/resources/application.properties`

REEMPLAZAR por:
```properties
# Database configuration — set DB_URL, DB_USERNAME, DB_PASSWORD via env vars.
db.url=${DB_URL:jdbc:postgresql://localhost/paw}
db.username=${DB_USERNAME:pawdbuser}
db.password=${DB_PASSWORD:}

# Mail configuration (Gmail SMTP) — set MAIL_USERNAME, MAIL_PASSWORD via env vars.
mail.host=${MAIL_HOST:smtp.gmail.com}
mail.port=${MAIL_PORT:587}
mail.username=${MAIL_USERNAME:}
mail.password=${MAIL_PASSWORD:}
app.mail.from=${APP_MAIL_FROM:Rent The Slopes Notifications <noreply@example.com>}

# Base URL para links en los mails (sin trailing slash)
app.base-url=${APP_BASE_URL:http://localhost:8080}

# Remember-me HMAC key — MUST be set in production via env var REMEMBERME_KEY.
# Default value below is for local development only — generate with: openssl rand -hex 32
rememberme.key=${REMEMBERME_KEY:dev-only-rememberme-key-do-not-use-in-prod}
```

(Sintaxis de Spring `${VAR:default}` — sin valor → null/vacío; con valor → usa env var; con valor pero env var no seteada → usa default después de los `:`.)

### Paso 4.2 — Crear template versionado

Crear `webapp/src/main/resources/application.properties.example`:
```properties
# ============================================================================
# Rent The Slopes — Configuration template
# ============================================================================
# Copy this file to `application.properties` (which is .gitignored).
# Fill in your local values, OR export the corresponding env vars.
#
# Required env vars for development:
#   export DB_URL='jdbc:postgresql://localhost/paw'
#   export DB_USERNAME='pawdbuser'
#   export DB_PASSWORD='your-db-password-here'
#   export MAIL_USERNAME='smtppaw2026a10@gmail.com'
#   export MAIL_PASSWORD='your-gmail-app-password'
#   export REMEMBERME_KEY="$(openssl rand -hex 32)"
# ============================================================================

# Database
db.url=${DB_URL:jdbc:postgresql://localhost/paw}
db.username=${DB_USERNAME:pawdbuser}
db.password=${DB_PASSWORD:}

# Mail (Gmail SMTP App Password — see https://support.google.com/mail/answer/185833)
mail.host=${MAIL_HOST:smtp.gmail.com}
mail.port=${MAIL_PORT:587}
mail.username=${MAIL_USERNAME:}
mail.password=${MAIL_PASSWORD:}
app.mail.from=${APP_MAIL_FROM:Rent The Slopes Notifications <noreply@example.com>}

# App
app.base-url=${APP_BASE_URL:http://localhost:8080}

# Spring Security — generate with `openssl rand -hex 32` and KEEP it stable.
# Changing this invalidates all remember-me cookies.
rememberme.key=${REMEMBERME_KEY:dev-only-rememberme-key-do-not-use-in-prod}
```

(Este SÍ se commitea — es solo el template.)

### Paso 4.3 — Verificar `.gitignore`

```bash
cat /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/.gitignore | grep -n "application.properties"
# Esperado: línea 38 o similar con `webapp/src/main/resources/application.properties`
```

Si no está, agregarlo:
```
# Local config (real secrets — use application.properties.example as template)
webapp/src/main/resources/application.properties
```

### Paso 4.4 — Documentar en README

Agregar a `README.md` (o crear si no existe):
```markdown
## Setup local

1. Copia el template:
   ```bash
   cp webapp/src/main/resources/application.properties.example webapp/src/main/resources/application.properties
   ```
2. Edita `application.properties` con tus credenciales locales (DB password, Gmail App Password).
3. Alternativa: setear como env vars (recomendado):
   ```bash
   export DB_PASSWORD='your-db-password'
   export MAIL_PASSWORD='your-gmail-app-password'
   export REMEMBERME_KEY="$(openssl rand -hex 32)"
   ```
4. Arrancar la app:
   ```bash
   cd webapp && mvn jetty:run
   ```
```

### Paso 4.5 — IntelliJ run configuration

Para developers que usan IntelliJ, documentar también la opción de setear env vars en la run config (`Run > Edit Configurations > Environment variables`). Sin esto, los devs nuevos pueden tener una experiencia rota — la app arranca pero el mail no funciona porque `mail.password` está vacío.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. application.properties no contiene la password literal
grep -n "qkwp\|pawdbsecret\|rts-rememberme-2026a10-secret" webapp/src/main/resources/application.properties
# Esperado: 0 matches

# B. application.properties.example existe
ls webapp/src/main/resources/application.properties.example

# C. .gitignore ignora application.properties (no el .example)
grep "application.properties" .gitignore
# Esperado: matchea `application.properties` pero NO `application.properties.example`

# D. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | `mvn jetty:run` con env vars seteadas | OK | OK |
| 2 | `mvn jetty:run` sin env vars (uso defaults) | OK (con secretos del repo) | OK pero mail no funciona (default vacío) — comportamiento esperado |
| 3 | Login + check remember-me cookie | persistencia OK | persistencia OK (con env var seteada) |
| 4 | Cambiar `MAIL_PASSWORD`, restart app | (no aplica, hardcoded) | mail funciona con la nueva pass |

### 5.3 Tests a agregar

No aplica — config.

## 6. RIESGOS Y EDGE CASES

- **Tests con `@PropertySource`**. Los tests cargan `application.properties` también. Si el archivo no tiene un valor default para `db.url` etc., los tests rompen. Solución: `application-test.properties` (cargado en `TestConfiguration`) con valores de HSQLDB explícitos. Verificar.
- **`rememberme.key` con default**. Si en producción se olvida setear `REMEMBERME_KEY`, todos los users se loguean con el mismo HMAC key — los cookies de remember-me se vuelven invalidables. Por eso el default dice `dev-only-...`. Idealmente: en producción, fallar startup si no está seteada (en lugar de usar default).
- **Compatibilidad con CI/CD**. Si el pipeline existe, agregar las env vars en GitHub Actions secrets / Jenkins credentials.
- **Coordinación**: ningún plan depende. Atómico y BAJO riesgo.
- **OPCIONAL**: si la entrega es inminente y no hay tiempo, dejar como está. El `.gitignore` mitiga el riesgo.

## 7. DEFINICIÓN DE HECHO

- [ ] `application.properties` no contiene credenciales plaintext.
- [ ] `application.properties.example` existe y está committed con el template.
- [ ] `.gitignore` ignora `application.properties` pero NO `.example`.
- [ ] README documenta cómo setear env vars o copiar el template.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: app arranca con env vars seteadas; mail funciona.
