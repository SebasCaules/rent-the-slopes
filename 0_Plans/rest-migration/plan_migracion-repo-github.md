# Plan de migración del repositorio a GitHub — Rent The Slopes

> Escrito 2026-07-25 (Fable 5) sobre inspección read-only del repo. Registrado en [CATALOG.md](../CATALOG.md).

## Estado de ejecución

**Fases F-A → F-D: ejecutadas el 2026-07-25.** El repo vive en `https://github.com/SebasCaules/rent-the-slopes`.

| Fase | Estado | Resultado real |
|---|---|---|
| F-A | ✅ | Working tree ya estaba limpio: el WIP de Ola 3 entró en `eea612c8` (F7) y `cef3c4a2` (demo mode MSW). `rest-migration` quedó 24 commits sobre `main`, brancheada en `32990cda` |
| F-B | ✅ | Repo `SebasCaules/rent-the-slopes` creado vacío, con descripción |
| F-C | ✅ | Remoto `github` por HTTPS (no hay claves SSH). `rest-migration` → `main` (`cef3c4a2`), `main` → `legacy-jsp` (`32990cda`). `rest-migration` trackea `github/main`. `origin` (Bitbucket) intacto |
| F-D | ✅ (parcial, por decisión) | Default branch `main` ✅ · descripción ✅. **Pendientes por decisión, no por bloqueo:** el repo quedó **público** (se verificó que la cátedra no tiene consigna de visibilidad — fue criterio propio del plan, no una directiva); colaboradores **no invitados**; protección de `legacy-jsp` **no aplicada** (requiere GitHub Pro en repos privados) |
| F-E | 🔄 en curso | Flujo permanente: Claude prepara → el usuario commitea/pushea a `github` |
| F-F / F-G | ⏳ futuras | Bloqueadas por la precondición de FIN.1 (backend B0–B3.3 + 4 olas SPA + gate S-I.2) |

## Contexto verificado

- **Remoto actual:** `origin` = Bitbucket de la cátedra (`https://scaules0@bitbucket.org/itba/paw-2026a-10.git`). No hay ningún remoto de GitHub, por lo que el **fork nativo de GitHub no aplica** — hay que crear un repo nuevo y pushear historia.
- **Ramas:** 72 ramas remotas en Bitbucket (61 ya mergeadas en `main`). Localmente: `main` (app JSP/Spring MVC que hoy sirve la demo, HEAD `32990cda`) y `rest-migration` (16 commits sobre `main`, brancheada exactamente en `32990cda`; contiene el módulo Maven [`frontend/`](../../frontend/pom.xml) con la SPA React de las Olas 0-2 completas y la Ola 3 en curso, ~838 tests verdes al último commit, integrada al WAR). Estado vivo del pipeline: [EXEC_STATE.md](final/EXEC_STATE.md).
- **Tamaño:** `.git` = 77 MB; archivo trackeado más grande ≈ 7.3 MB (imágenes de locations) — sin necesidad de Git LFS. [`.design-sync/`](../../.design-sync/NOTES.md) pesa 55 MB en disco pero solo 784 KB / 126 archivos están trackeados (node_modules y dist ignorados por [.gitignore](../../.gitignore)).
- **Working tree:** `rest-migration` tiene ~56 entradas sin commitear (trabajo S-F3 / Ola 3 en curso: queries y componentes admin de la SPA). Hay que dejarlo limpio antes de migrar (Fase F-A).

## Regla dura

> **Claude Code NUNCA commitea ni pushea en el repo nuevo.** Todo `git add` / `git commit` / `git push` / `git remote` / configuración del repo lo ejecuta el usuario. Claude prepara los archivos, edita, y entrega el bloque de comandos exacto (fenced ```bash, un comando por bloque, sin prompt `$`) listo para copiar y pegar. Los pasos destructivos (purga FIN.1) llevan SIEMPRE un comando de PREVIEW antes del borrado.

Convención de actores en cada paso: **[VOS]** = el usuario ejecuta · **[CLAUDE]** = Claude Code prepara/edita y entrega comandos.

## Resumen de fases

| Fase | Nombre | Actor principal | Cuándo |
|---|---|---|---|
| F-A | Preparación local (estado limpio de `rest-migration`) | [CLAUDE] prepara, [VOS] commitea | Ahora |
| F-B | Creación del repo nuevo en GitHub | [VOS] | Ahora |
| F-C | Conexión del remoto y push inicial | [VOS] | Ahora |
| F-D | Configuración del repo (default branch, visibilidad, equipo) | [VOS] | Tras F-C |
| F-E | Trabajo continuo (flujo Claude prepara → vos commiteás) | Ambos | Permanente |
| F-F | Purga final FIN.1 (MVC/JSP muere) | [CLAUDE] prepara lista, [VOS] ejecuta | Solo al cierre del pipeline |
| F-G | Verificación post-purga | [VOS] + [CLAUDE] | Inmediatamente tras F-F |

---

## Decisión: cómo migrar la historia

| Opción | Qué hace | Veredicto |
|---|---|---|
| (a) Fork nativo de GitHub | Fork con botón "Fork" | **No aplica** — el origen es Bitbucket, no GitHub |
| (b) Repo nuevo + `git push --mirror` | Replica TODAS las refs (72 ramas remotas + HEADs) | Descartada: arrastra ~70 ramas muertas de sprints viejos (61 ya mergeadas en `main`); ensucia el repo nuevo sin ganar nada |
| (c) Repo nuevo + push de `main` + `rest-migration` | Historia **completa** de ambas ramas (todos los commits, blame, merges de las ramas viejas ya integradas) | **Recomendada** |
| (d) Repo nuevo con historia squasheada | Un commit inicial sin historia | Descartada: se pierde blame/bisect y el relato de la migración (útil para la defensa); el repo pesa solo 77 MB, no hay razón de tamaño |

**Justificación de (c):** las 61 ramas mergeadas ya viven dentro de la historia de `main` (sus merge commits se preservan), así que pushear solo `main` + `rest-migration` conserva prácticamente toda la historia útil con higiene total de ramas. Las ~11 ramas viejas no mergeadas quedan archivadas en Bitbucket, que **no se borra** (sigue siendo el remoto de entregas de la cátedra).

## Estrategia de branches en el repo nuevo

| Rama en el repo nuevo | Origen | Rol |
|---|---|---|
| `main` (**default**) | `rest-migration` actual | Donde sigue el pipeline REST + SPA ([EXEC_STATE.md](final/EXEC_STATE.md), runbook [05](final/05-execution-runbook.md)). Todo el trabajo nuevo va acá |
| `legacy-jsp` | `main` actual (`32990cda`) | **Congelada**: la app JSP/Spring MVC que hoy sirve la demo. Solo hotfixes de demo si hacen falta (p. ej. el cherry-pick de CSS N0-8 de [EXEC_STATE.md](final/EXEC_STATE.md)); nunca features |

- Como `rest-migration` fue brancheada exactamente en el HEAD de `main`, pushear `rest-migration` como `main` preserva también el 100 % de la historia del `main` viejo — `legacy-jsp` es solo un puntero congelado a su tip.
- Alternativa (si preferís conservar los nombres actuales): pushear `main`→`main` y `rest-migration`→`rest-migration`, con `rest-migration` como default hasta el merge post-FIN.1. Es válida, pero deja dos ramas "vivas" y difiere el renombre; la recomendada arranca limpio de entrada.
- **Flujo de acá en adelante:** Claude prepara los cambios en el working tree → entrega el bloque de comandos → vos commiteás y pusheás a `github`. El `origin` (Bitbucket) queda intacto para las entregas de la cátedra.

---

## F-A — Preparación local

1. **[CLAUDE]** Verificar y listar el trabajo sin commitear en `rest-migration` (hoy: ~56 entradas del tramo S-F3/Ola 3 — queries admin, componentes, namespaces i18n, handlers MSW). Lo ideal es que la sesión orquestadora de la Ola 3 cierre su paso y commitee según el protocolo de [06 §5](final/06-orquestacion-frontend-e2e.md); si se migra ya, se hace un commit WIP explícito.
2. **[VOS]** Preview del estado:

```bash
git status --short
```

3. **[VOS]** Stagear todo (node_modules/dist/target ya están ignorados por [.gitignore](../../.gitignore)):

```bash
git add -A
```

4. **[VOS]** Verificar qué quedó stageado antes de commitear:

```bash
git status --short
```

5. **[VOS]** Commit (una línea + trailer, convención del repo):

```bash
git commit -m "S-F3 WIP: Ola 3 admin queries/components + i18n namespaces (pre-migracion GitHub)

Co-Authored-By: Claude Fable 5 <noreply@anthropic.com>"
```

6. **[VOS]** Confirmar que `main` y `rest-migration` quedaron limpias:

```bash
git status
```

## F-B — Creación del repo en GitHub [VOS]

Opción A — por web: en `https://github.com/new` crear el repo `<REPO>` (sugerido: `rent-the-slopes`), **Private**, **sin** README/gitignore/licencia iniciales (el repo debe nacer vacío para recibir el push de historia).

Opción B — por CLI:

```bash
gh repo create <TU-USUARIO-GITHUB>/rent-the-slopes --private --description "Rent The Slopes - PAW 2026A grupo 10: marketplace de alquiler de equipos de nieve (SPA React + API Jersey, migrado de Spring MVC/JSP)"
```

## F-C — Conexión del remoto y push inicial [VOS]

1. Agregar el remoto nuevo (se llama `github`; `origin` sigue siendo Bitbucket):

```bash
git remote add github git@github.com:<TU-USUARIO-GITHUB>/rent-the-slopes.git
```

(Si usás HTTPS en lugar de SSH: `git remote add github https://github.com/<TU-USUARIO-GITHUB>/rent-the-slopes.git`.)

2. Verificar los remotos:

```bash
git remote -v
```

3. Pushear el pipeline como `main` del repo nuevo (primera rama pusheada a un repo vacío con nombre `main` → queda default automáticamente):

```bash
git push github rest-migration:main
```

4. Pushear la app JSP congelada como `legacy-jsp`:

```bash
git push github main:legacy-jsp
```

5. Verificar que ambas refs llegaron:

```bash
git ls-remote github
```

6. (Opcional, recomendado) Hacer que el `rest-migration` local trackee el `main` nuevo para que `git push github` alcance:

```bash
git branch --set-upstream-to=github/main rest-migration
```

## F-D — Configuración del repo [VOS]

| Ítem | Cómo |
|---|---|
| Default branch = `main` | Automático si F-C.3 se corrió antes que F-C.4; verificar en Settings → General → Default branch, o con el comando de abajo |
| Visibilidad privada | Ya creada en F-B; verificar en Settings → General → Danger Zone |
| Descripción | Puesta en F-B (o Settings → About) |
| Colaboradores del equipo | Settings → Collaborators → Add people (los 4 integrantes), o el comando `gh api` de abajo por cada uno |
| Protección de `legacy-jsp` (opcional) | Settings → Branches → Add ruleset sobre `legacy-jsp` (bloquear force-push) para que la demo congelada no se pise |

Verificar default branch:

```bash
gh repo view <TU-USUARIO-GITHUB>/rent-the-slopes --json defaultBranchRef
```

Invitar a un colaborador (repetir por integrante):

```bash
gh api repos/<TU-USUARIO-GITHUB>/rent-the-slopes/collaborators/<USUARIO-COLABORADOR> -X PUT -f permission=push
```

## F-E — Trabajo continuo

- Rige la **regla dura** de arriba: Claude edita archivos y entrega el bloque exacto; vos ejecutás `git add` / `git commit` / `git push github`.
- Commits: una línea breve + trailer, sin body (convención de [CLAUDE.md](../../CLAUDE.md)).
- `origin` (Bitbucket) no se toca ni se borra: sigue siendo el remoto de entregas de la cátedra. Cuándo y qué sincronizar hacia Bitbucket es decisión tuya por entrega (`git push origin <rama>`); este plan no lo automatiza.
- El pipeline sigue exactamente igual que hasta ahora ([EXEC_STATE.md](final/EXEC_STATE.md) + runbook [05](final/05-execution-runbook.md) + orquestación [06](final/06-orquestacion-frontend-e2e.md)), solo que la rama de trabajo pasa a llamarse `main` en `github`.

## F-F — Purga final (FIN.1) — [CLAUDE] prepara, [VOS] ejecuta

**Precondición dura** (paso [FIN.1 del runbook 05](final/05-execution-runbook.md)): backend B0–B3.3 completo, las 4 olas SPA completas, y el gate S-I.2 verde (`mvn test` + `npm run test` + `npm run build` sin rojos). **Hoy NO se cumple** (backend 0 %, SPA por Ola 3): esta fase es futura. Si el corte de entrega queda parcial, se purga solo lo reemplazado y se documenta — no se borra cobertura funcional viva.

### Manifiesto de purga — LO VIEJO (muere en FIN.1)

| Path | Qué es | Nota |
|---|---|---|
| [webapp/src/main/webapp/WEB-INF/views/](../../webapp/src/main/webapp/WEB-INF/views/) | 19 carpetas de vistas JSP | Reemplazadas 1:1 por las 36 pantallas React ([04](final/04-frontend-transfer-spec.md)) |
| [webapp/src/main/webapp/WEB-INF/tags/](../../webapp/src/main/webapp/WEB-INF/tags/) | 54 custom tags JSP | Portados a componentes React (anexo de reconciliación G-01) |
| [webapp/src/main/webapp/WEB-INF/paw-functions.tld](../../webapp/src/main/webapp/WEB-INF/paw-functions.tld) | Funciones EL (`pawfn:fmtDate*`) | Solo las consumen JSPs |
| [webapp/src/main/webapp/assets/js/](../../webapp/src/main/webapp/assets/js/) | 14 archivos JS legacy (calendar-shared, rent-manage, publish-form, clipboard-copy, …) | Su lógica vive en hooks/componentes de la SPA |
| [webapp/src/main/webapp/css/](../../webapp/src/main/webapp/css/) | 29 CSS del design system servidos al JSP | **El CSS no muere — muere solo esta ubicación**: la SPA bundlea una copia byte-idéntica en [frontend/src/styles/rts/](../../frontend/src/styles/rts/) (decisión N0-10 de [EXEC_STATE.md](final/EXEC_STATE.md)); verificado: mismos 29 archivos |
| [webapp/src/main/webapp/assets/images/](../../webapp/src/main/webapp/assets/images/) | Imágenes estáticas (hero, locations) | Copia ya existente en [frontend/public/assets/images/](../../frontend/public/) (verificado) |
| [webapp/src/main/java/ar/edu/itba/paw/webapp/controller/](../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/) | ~35 clases: `@Controller` MVC + `CurrentUserAdvice` + `GlobalExceptionHandler` | Reemplazados por recursos JAX-RS + `ExceptionMapper`s; si el corte es parcial, se conservan solo los no migrados |
| [webapp/src/main/java/ar/edu/itba/paw/webapp/form/](../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/) | Form objects de Spring MVC | Reemplazados por DTOs de la API con Bean Validation |
| [webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/](../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/) | `HandlerInterceptor`s MVC | FIN.1 quita `addInterceptors()` de `WebConfig` |
| [webapp/src/main/java/ar/edu/itba/paw/webapp/onboarding/](../../webapp/src/main/java/ar/edu/itba/paw/webapp/onboarding/) | Muro de onboarding server-side | El enforcement pasó al cliente (S-F1.6) + guards de la API; verificar referencias antes de borrar |
| [webapp/src/main/java/ar/edu/itba/paw/webapp/dto/](../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/) | View-DTOs del MVC | Los DTOs de la API viven en el futuro paquete `api/`; verificar que ninguno se reuse antes de borrar |
| [webapp/src/main/java/ar/edu/itba/paw/webapp/validation/](../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/) | Anotaciones + validators JSR-303 de los forms | **Purga parcial**: parte se reutiliza en los DTOs de la API (arco Bean-Validation, paso B2.8 de [05](final/05-execution-runbook.md)); revisar clase por clase |
| [webapp/src/main/java/ar/edu/itba/paw/webapp/util/](../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/) | `DisplayFormat` (formateo de fechas para EL) | Muere si solo lo referencian JSPs/TLD; verificar |
| [webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java](../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java) | Config MVC | **Se edita, no se borra**: muere la "muere-lista" de 01 §2.5 (`@EnableWebMvc`, `WebMvcConfigurer`, `viewResolver()`, `multipartResolver()`, `extendMessageConverters()`, `addInterceptors()`, override `getValidator()`) |
| [webapp/src/main/webapp/WEB-INF/web.xml](../../webapp/src/main/webapp/WEB-INF/web.xml) | Bootstrap del contenedor | **Se edita**: `DispatcherServlet` fuera (`grep -c DispatcherServlet` → 0); queda filtro Jersey `/api/*` + estáticos + catch-all `index.html` |

### LO NUEVO (sobrevive a FIN.1)

| Path | Qué es |
|---|---|
| [frontend/](../../frontend/pom.xml) | Módulo Maven de la SPA React (Vite + TanStack + MSW + Vitest), empaquetada en el WAR |
| [models/](../../models/pom.xml) · [persistence-contracts/](../../persistence-contracts/pom.xml) · [persistence/](../../persistence/pom.xml) · [service-contracts/](../../service-contracts/pom.xml) · [services/](../../services/pom.xml) | Capas de dominio/persistencia/servicios — intactas (regla R47: la migración no las toca) |
| `webapp/src/main/java/ar/edu/itba/paw/webapp/api/` (futuro) | Recursos JAX-RS, DTOs de la API, `ExceptionMapper`s (Partes I-II del runbook) |
| [webapp/src/main/java/ar/edu/itba/paw/webapp/auth/](../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/) | Access handlers + `UserDetailsService`; se suman `JwtTokenService`/`JwtAuthenticationFilter` (B1) |
| [webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java](../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java) | Spring Security (editado a STATELESS en B1.5) |
| [webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java](../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java) (recortado) | Sobreviven: `dataSource`, `entityManagerFactory`, `transactionManager`, `messageSource`, `validator()`, `flyway`, `passwordEncoder`, `objectMapper()`, `mailSender`, `taskExecutor`, placeholder configurer + `@EnableTransactionManagement`/`@EnableAsync`/`@EnableScheduling` |
| [webapp/src/main/resources/i18n/](../../webapp/src/main/resources/i18n/) | `messages*.properties`: fuente de los mails + `ConstraintViolationMapper` (B2.8) + insumo de S-G.1 (bundles de la SPA) |
| [0_Plans/](../CATALOG.md) · [docs/](../../docs/setup.md) | Planes y documentación — migran completos |
| [.design-sync/](../../.design-sync/NOTES.md) | Port de referencia de los 54 tags (126 archivos trackeados) |

### Pasos de ejecución de la purga

1. **[CLAUDE]** Regenerar la lista exacta contra el estado real del código en ese momento (el manifiesto de arriba es la foto de hoy; los paths "verificar" se resuelven con grep de referencias) y entregar los bloques.
2. **[VOS]** PREVIEW de cada borrado (dry-run, no toca nada) — repetir por cada path del manifiesto:

```bash
git rm -r -n webapp/src/main/webapp/WEB-INF/views
```

```bash
git rm -r -n webapp/src/main/webapp/WEB-INF/tags
```

```bash
git rm -r -n webapp/src/main/webapp/assets/js
```

```bash
git rm -r -n webapp/src/main/webapp/css
```

```bash
git rm -r -n webapp/src/main/java/ar/edu/itba/paw/webapp/controller
```

3. **[VOS]** Solo si el preview coincide con el manifiesto: repetir cada comando **sin** `-n`.
4. **[CLAUDE]** Editar `WebConfig.java` y `web.xml` según la muere-lista (edición de archivos, no borrado) y entregar el diff para revisión.
5. **[VOS]** Commit de la purga:

```bash
git commit -m "FIN.1: purga MVC/JSP (views, tags, js legacy, css servido, controllers) - la SPA + API quedan como unica superficie

Co-Authored-By: Claude Fable 5 <noreply@anthropic.com>"
```

## F-G — Verificación post-purga

Los done-tests de [FIN.1](final/05-execution-runbook.md) tal cual:

```bash
mvn clean package
```

```bash
find webapp/src/main/webapp/WEB-INF/views -type f | wc -l
```

(esperado: `0`, o el directorio ya no existe)

```bash
grep -c "DispatcherServlet" webapp/src/main/webapp/WEB-INF/web.xml
```

(esperado: `0`)

```bash
cd frontend && npm run test
```

- **[VOS]** `cd webapp && mvn jetty:run` y navegar toda la app por la UI (login, catálogo, publicar, reservar, aceptar, pagar, devolver, reseñar, admin): cero JSPs, cero 500 inesperados. (Regla del repo: el server lo corre el usuario, no Claude.)
- **[CLAUDE]** Recorrer el checklist de defensa de [00 §13](final/00-decisiones-y-convenciones.md) línea por línea contra el estado real del código.
- **[VOS]** Push final:

```bash
git push github main
```

## Qué NO migra

| Ítem | Por qué |
|---|---|
| `frontend/node_modules/` (185 MB), `frontend/dist/`, `frontend/target/`, `**/target/` | Ignorados por [.gitignore](../../.gitignore); se regeneran con `npm install` / `mvn package` |
| `.claude/` (hooks, launch.json, settings locales) | Ignorado; config local de cada máquina |
| `webapp/src/main/resources/application.properties` | Ignorado (credenciales DB/SMTP). Cada colaborador lo crea a mano según [docs/setup.md](../../docs/setup.md); **nunca** commitearlo al repo nuevo |
| `.design-sync/.cache/`, `.design-sync/rts-react/node_modules|dist/`, backups `*.sql` | Ignorados (estado de máquina / dumps) |
| Las ~11 ramas viejas de Bitbucket no mergeadas | Quedan archivadas en `origin` (Bitbucket), que no se borra |

**Sí migran** (están trackeados): [0_Plans/](../CATALOG.md) completo, [docs/](../../docs/setup.md), los fuentes trackeados de [.design-sync/](../../.design-sync/NOTES.md) y toda la historia de `main` + `rest-migration`.

## Checklist final de verificación de la migración

- [x] F-A: `git status` limpio en `rest-migration` (el WIP de Ola 3 commiteado).
- [x] F-B: repo `SebasCaules/rent-the-slopes` creado y vacío. **Público**, no privado (decisión tomada: no hay consigna de la cátedra al respecto).
- [x] F-C: `git remote -v` muestra `origin` (Bitbucket) + `github`; `git ls-remote github` lista `main` y `legacy-jsp`.
- [x] `github/main` = `cef3c4a2` (= `rest-migration` local); `github/legacy-jsp` = `32990cda`.
- [x] F-D: default branch = `main`; descripción cargada. **Colaboradores del equipo NO invitados** (pendiente, decisión del usuario).
- [ ] Clon de humo en un directorio aparte: `git clone` del repo nuevo + `mvn clean package` verde (sin `application.properties` commiteado — falla esperada solo si un paso lo necesita en runtime, no en build).
- [x] `origin` (Bitbucket) intacto y funcional para entregas.
- [x] F-E: el flujo "Claude prepara → vos commiteás/pusheás" quedó como única vía de escritura al repo nuevo.
- [ ] (Futuro, tras FIN.1) F-F/F-G: previews ejecutados antes de cada `git rm`, `mvn clean package` verde, `views` = 0, `DispatcherServlet` = 0, app navegable entera sin JSPs, checklist de [00 §13](final/00-decisiones-y-convenciones.md) tildado.
