# Mapa del repositorio — qué es LEGACY y qué es FINAL

> Documento de orientación del repo. Responde una sola pregunta: **para cualquier archivo,
> ¿pertenece a la app vieja (Spring MVC + JSP) o a la entrega final (API REST + SPA React)?**
>
> Última actualización: **2026-07-26**. Fuente de verdad del estado del pipeline y de lo que falta hacer:
> [`0_Plans/rest-migration/PLAN_MAESTRO.md`](0_Plans/rest-migration/PLAN_MAESTRO.md).

## 1. Las dos superficies

El repo contiene **dos front-ends sobre el mismo dominio**. Conviven a propósito durante la
migración: el JSP todavía sirve la demo mientras la SPA se construye al lado.

| | LEGACY | FINAL |
|---|---|---|
| Stack | Spring MVC + JSP/JSTL, render server-side | Jersey/JAX-RS (API REST) + React/Vite (SPA) |
| Sesión | Cookie de sesión (stateful) | JWT stateless (`X-Access-Token` / `X-Refresh-Token`) |
| Vive en | Módulo `webapp` (paquetes MVC + `src/main/webapp/`) | Módulo `frontend` + futuro paquete `webapp.api` |
| Rama congelada | `legacy-jsp` (tip `32990cda`) | `main` — acá va todo el trabajo nuevo |
| Destino | **Muere en el paso FIN.1** del runbook | Es la entrega |

**Regla de oro:** todo código nuevo va en `frontend/` o en `webapp/src/main/java/ar/edu/itba/paw/webapp/api/`.
Nada nuevo entra a `controller/`, `form/`, `views/` o `tags/`.

## 2. Estado del pipeline

| Tramo | Estado |
|---|---|
| Backend REST (B0 infra → B1 JWT → B2 mappers → B3 rollout en 4 olas) | **0 %** — todos los pasos en TODO |
| SPA React (andamiaje S-A..S-E + 36 pantallas + i18n + cache + tests) | **completa** — 1058 tests verdes en 122 archivos |
| FIN.1 (purga del MVC/JSP) | **BLOCKED** — precondición: backend completo |

Lo que sigue, en orden: el checklist del [`PLAN_MAESTRO.md`](0_Plans/rest-migration/PLAN_MAESTRO.md) — arranca en
`B0.1`, cuyo texto literal está en el [runbook](0_Plans/rest-migration/final/05-execution-runbook.md).
Contrato de la API: [`00-decisiones-y-convenciones.md`](0_Plans/rest-migration/final/00-decisiones-y-convenciones.md).

## 3. Mapa del repo por path

Cuatro categorías:

- **FINAL** — es la entrega. Se trabaja acá.
- **LEGACY** — muere en FIN.1. No se toca salvo hotfix explícito de la demo.
- **COMPARTIDO** — sobrevive a FIN.1, pero la migración lo **edita**.
- **DOMINIO** — capas de negocio; la migración **no las toca** (van igual a ambas superficies).

### Raíz

| Path | Categoría | Nota |
|---|---|---|
| [`run.sh`](run.sh) | FINAL | Runner único de la entrega final (`./run.sh help`) |
| [`MIGRATION.md`](MIGRATION.md) | FINAL | Este documento |
| [`README.md`](README.md) | COMPARTIDO | Descripción del producto + estado de la migración |
| [`pom.xml`](pom.xml) | COMPARTIDO | Reactor de 7 módulos; `frontend` va primero |
| [`0_Plans/`](0_Plans/CATALOG.md) | DOCS | Planes; entrar por [`PLAN_MAESTRO.md`](0_Plans/rest-migration/PLAN_MAESTRO.md) (entrega final) o [`CATALOG.md`](0_Plans/CATALOG.md) (índice) |
| [`docs/`](docs/setup.md) | DOCS | Convenciones de la cátedra y del equipo |
| [`.design-sync/`](.design-sync/NOTES.md) | FINAL (referencia) | Port React de referencia de los 54 tags; insumo, no se despliega |
| `CLAUDE.md` · `PAW_Directives.md` | TOOLING | Contexto para sesiones de Claude Code |

### Módulos Maven

| Módulo | Categoría | Nota |
|---|---|---|
| [`models/`](models/pom.xml) | DOMINIO | Entidades JPA y enums |
| [`persistence-contracts/`](persistence-contracts/pom.xml) | DOMINIO | Interfaces DAO |
| [`persistence/`](persistence/pom.xml) | DOMINIO | DAOs (JPA/Hibernate + JDBC legacy), 60 migraciones Flyway |
| [`service-contracts/`](service-contracts/pom.xml) | DOMINIO | Interfaces de servicio + 26 excepciones de dominio |
| [`services/`](services/pom.xml) | DOMINIO | Lógica de negocio |
| [`frontend/`](frontend/pom.xml) | **FINAL** | SPA React (Vite + TanStack Query + MSW + Vitest), empaquetada en el WAR |
| [`webapp/`](webapp/pom.xml) | **MIXTO** | Contiene las dos superficies — ver el detalle abajo |

Los 5 módulos de DOMINIO son comunes a ambas superficies y la migración no los modifica: 35 clases de test
(`persistence` sobre HSQLDB, `services` con Mockito) siguen siendo el gate del backend.

### Dentro de `webapp/` — el único módulo mixto

| Path | Categoría | Contenido |
|---|---|---|
| `src/main/java/.../webapp/controller/` | **LEGACY** | 35 clases: `@Controller` MVC + `CurrentUserAdvice` + `GlobalExceptionHandler` |
| `src/main/java/.../webapp/form/` | **LEGACY** | 45 form objects de Spring MVC |
| `src/main/java/.../webapp/dto/` | **LEGACY** | 3 view-DTOs del MVC (`QuoteResponse`, `RentFilterTab`, `SpecialPriceRangeJson`) |
| `src/main/java/.../webapp/interceptor/` | **LEGACY** | 2 `HandlerInterceptor` (locale, muro de onboarding) |
| `src/main/java/.../webapp/onboarding/` | **LEGACY** | `PickupSpotOnboardingPolicy` — el enforcement pasó al cliente |
| `src/main/webapp/WEB-INF/views/` | **LEGACY** | 44 JSPs en 19 carpetas → 36 pantallas React |
| `src/main/webapp/WEB-INF/tags/` | **LEGACY** | 54 custom tags → 94 componentes React |
| `src/main/webapp/WEB-INF/paw-functions.tld` | **LEGACY** | Funciones EL (`pawfn:fmtDate*`), solo las consumen JSPs |
| `src/main/webapp/assets/js/` | **LEGACY** | 14 JS server-rendered → hooks/componentes de la SPA |
| `src/main/webapp/css/` | **LEGACY (la ubicación)** | 29 CSS del design system. **El CSS no muere**: la SPA bundlea una copia en `frontend/src/styles/rts/` |
| `src/main/webapp/assets/images/` | **LEGACY (la ubicación)** | Copia ya existente en `frontend/public/assets/images/` |
| `src/main/java/.../webapp/validation/` | **PURGA PARCIAL** | 71 clases; parte se reusa en los DTOs de la API (paso B2.8) — revisar clase por clase |
| `src/main/java/.../webapp/util/` | **PURGA PARCIAL** | `DisplayFormat` muere con el TLD; `JsonUtils`/`UrlUtils`/`RefererResolver`/`ProductFormOptionsHelper` se evalúan por referencias |
| `src/main/java/.../webapp/config/WebConfig.java` | **COMPARTIDO** | Se **edita**, no se borra: cae `@EnableWebMvc`, `viewResolver()`, `multipartResolver()`, `addInterceptors()` |
| `src/main/webapp/WEB-INF/web.xml` | **COMPARTIDO** | Se **edita**: sale `DispatcherServlet`, entra el filtro Jersey en `/api/*` + catch-all a `index.html` |
| `src/main/java/.../webapp/config/WebAuthConfig.java` | **FINAL** | Spring Security; pasa a STATELESS en B1.5 |
| `src/main/java/.../webapp/auth/` | **FINAL** | 10 clases: 5 access handlers + `UserDetailsService`; se suman `JwtTokenService` y `JwtAuthenticationFilter` |
| `src/main/java/.../webapp/exception/` | **FINAL** | `ImageProcessingException` |
| `src/main/java/.../webapp/api/` | **FINAL (a crear)** | Recursos JAX-RS, DTOs de la API, `ExceptionMapper`s |
| `src/main/resources/i18n/` | **FINAL** | 4 bundles; fuente de los mails, del `ConstraintViolationMapper` y de los bundles de la SPA |
| `src/main/resources/logback*.xml` | **COMPARTIDO** | Logging (prod + dev) |

## 4. Dónde va cada cosa nueva

| Si estás escribiendo… | Va en |
|---|---|
| Un endpoint REST | `webapp/src/main/java/ar/edu/itba/paw/webapp/api/` |
| Un DTO de request/response | `webapp/.../api/dto/` (con Bean Validation) |
| Un mapeo excepción → HTTP | `webapp/.../api/mapper/` (`ExceptionMapper`) |
| Una pantalla | `frontend/src/routes/<vertical>/` |
| Un componente reusable | `frontend/src/components/` |
| Un hook / helper de dominio | `frontend/src/hooks/` · `frontend/src/lib/` |
| Un texto visible | Los 3 namespaces de `frontend/src/i18n/locales/{es,en,fr}/` |
| Lógica de negocio nueva | `services/` (y su interfaz en `service-contracts/`) |
| Una migración de BD | `persistence/src/main/resources/db/migration/` **y** `persistence/src/test/resources/schema.sql` |
| Un plan / dictamen | `0_Plans/<tópico>/`, registrado en [`CATALOG.md`](0_Plans/CATALOG.md) |

## 5. Cómo correr cada superficie

```
./run.sh doctor    # verifica java 21+, node 22.12+, maven, application.properties
./run.sh install   # mvn install -DskipTests + npm ci
./run.sh demo      # FINAL: SPA con la API mockeada (MSW) — sin backend ni PostgreSQL
./run.sh dev       # FINAL: SPA contra la API real (necesita ./run.sh api en otra terminal)
./run.sh api       # FINAL: WAR completo (API + SPA) en Jetty :8080
./run.sh check     # gate: typecheck + lint + paridad i18n + tests front y back
```

La app **legacy** no se corre desde `run.sh`: vive en la rama `legacy-jsp` y se levanta ahí con
`cd webapp && mvn jetty:run`. Durante la migración el JSP sigue funcionando en `main` (el
`DispatcherServlet` no se removió todavía), pero no es la superficie a la que se le agregan features.

## 6. La purga FIN.1

El borrado del MVC/JSP es un paso **único y planificado**, no un goteo:

- Manifiesto exacto + comandos con preview: [`PLAN_MAESTRO.md` §9](0_Plans/rest-migration/PLAN_MAESTRO.md).
- Precondición: backend `B0`–`B3.3` completo, 4 olas SPA completas, gate `S-I.2` verde.
- Verificación post-purga (§F-G): `mvn clean package` verde, `views/` en 0 archivos,
  `grep -c DispatcherServlet web.xml` en 0, app navegable entera sin JSPs.

Hasta entonces **no se borra nada del legacy**: la demo depende de él y borrarlo antes de tiempo
rompe el build y deja la app sin superficie.

## 7. Qué no está versionado

| Path | Por qué |
|---|---|
| `webapp/src/main/resources/application.properties` | Credenciales de BD y SMTP. Cada uno lo crea a mano — ver [`docs/setup.md`](docs/setup.md) |
| `**/target/`, `frontend/dist/`, `frontend/node_modules/` | Artefactos de build; se regeneran con `./run.sh install` / `./run.sh build` |
| `.idea/`, `*.iml`, `.claude/`, `.DS_Store` | Configuración local de máquina |
| `.ds-sync/`, `ds-bundle/`, `.design-sync/.cache/` | Estado de máquina de design-sync (lo trackeado de `.design-sync/` sí migra) |
| `backup_remoto/`, `*.sql` de backup, `logs/` | Dumps y logs locales |
