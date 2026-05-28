# Horizontal Layer Audit — INFRASTRUCTURE / CONFIG

Commit: `0eb88155` · Branch: `main`
(Raw output persisted by orchestrator from agent's final message.)

## Tabla resumen
| ID | Sev | Archivo:línea | Hallazgo |
|----|-----|---------------|----------|
| B1 | ALTO | WebConfig.java:196 | hibernate.show_sql=true en PROD — loguea SQL a stdout |
| B2 | ALTO | logback.xml | show_sql escribe a System.out salteando logback → SQL crudo a catalina.out |
| B3 | MEDIO | WebConfig.java:197 | format_sql mal nombrado (debe ser hibernate.format_sql) — ignorado silenciosamente |
| B4 | MEDIO | .gitignore:27 | no cubre *.iml, .vscode/, bin/, out/ (sí .idea/ y target/) |
| B5 | MEDIO | service-contracts/pom.xml:24-27 | declara spring-web — debería ser technology-agnostic |
| B6 | MEDIO | web.xml:94-102 | DispatcherServlet con contextClass AnnotationConfigWebApplicationContext sin contextConfigLocation → contexto hijo vacío |
| B7 | BAJO | WebConfig.java:161-163 | ObjectMapper (Jackson) usado pero Jackson no declarado en ningún pom (transitivo) |
| B8 | BAJO | services/pom.xml:45-48 | services depende de persistence (impl) en compile además de persistence-contracts |
| B9 | BAJO | logback.xml:16,26 | fileNamePattern ruta relativa logs/ depende del CWD del server |

## NOTA POSITIVA (verificado correcto)
- Versiones: CERO <version> en deps de hijos, todas en dependencyManagement padre. ✓
- Cero spring-boot-*. ✓
- hsqldb scope test en padre; webapp/pom.xml NO declara hsqldb (no cae trampa TP2 §4.1 #10). ✓
- javax.servlet-api scope provided en padre pom.xml:81 (corrige finding nominal TP1 G10). ✓
- commons-fileupload SIN <version> en webapp/pom.xml:88-90 (corrige finding nominal TP1 G10). ✓
- CharacterEncodingFilter solo en web.xml:47-62, no duplicado como bean. ✓
- logback.xml PROD: root WARN, ar.edu.itba INFO additivity=false, RollingFileAppender maxHistory=7, archivos paw-2026a-10*.log. ✓
- No hay archivos basura tracked. ✓
- rememberMeKey externalizada @Value("${rememberme.key}") con validación longitud mínima WebAuthConfig.java:56-65. ✓
- packagingExcludes **/logback-test.xml en webapp/pom.xml — excluido del WAR. ✓

## DETALLE
### B1 — hibernate.show_sql=true en PROD (ALTO)
WebConfig.java:196 props.setProperty("hibernate.show_sql","true"). WebConfig es config de prod (WAR/Tomcat). Imprime cada SQL a System.out. = loguear DEBUG en prod = error conceptual grave cátedra. (= V2 S2 PERSISTE)
Refs: logging.md anti-patterns; correcciones-cohorte §4; anti-patterns.md System.out. Fix: quitar show_sql o externalizar default false; usar loggers org.hibernate.SQL en logback-test.xml dev.

### B2 — SQL evade logback, cae en catalina.out (ALTO)
show_sql escribe a System.out, no SLF4J. logback.xml prod no captura. SQL termina en catalina.out/localhost.log mezclado con otras apps.
Refs: logging.md (error conceptual grave archivos genéricos); anti-patterns.md.

### B3 — format_sql mal nombrado (MEDIO)
WebConfig.java:197 "format_sql" sin prefijo hibernate. → ignorado silenciosamente. Config muerta.

### B4 — .gitignore no cubre *.iml/.vscode/bin/out (MEDIO)
git check-ignore: webapp/webapp.iml, .vscode/, out/, bin/ → NOT IGNORED. Hoy limpio pero no protege a futuro. Refs: guidelines.md Repository hygiene; anti-patterns.md.

### B5 — service-contracts declara spring-web (MEDIO)
service-contracts/pom.xml:24-27. Contracts deben ser technology-agnostic. (= V2 B4, reincidente B6 TP2). Refs: guidelines.md Layer Boundaries; anti-patterns.md; correcciones-cohorte §4.2.

### B6 — DispatcherServlet sin contextConfigLocation (MEDIO)
web.xml:94-102 contextClass AnnotationConfigWebApplicationContext sin contextConfigLocation. Contexto hijo vacío; funciona porque beans viven en root. Diverge del patrón documentado. Refs: architecture.md Configuration.

### B7 — Jackson no declarado (BAJO)
WebConfig.java:49,161-163 ObjectMapper bean; grep jackson en poms → nada. Transitivo de spring-webmvc. (= V2 B7). Refs: setup.md Dependency Management.

### B8 — services depende de persistence en compile (BAJO/escalable)
services/pom.xml:45-48 scope compile. Permite referenciar clases concretas DAO. (= V2 S4). Refs: guidelines.md Layer Boundaries; setup.md. [Orquestador a verificar import concreto].

### B9 — fileNamePattern ruta relativa (BAJO)
logback.xml:16,26 logs/... relativo al CWD. Refs: logging.md (ubicación accesible).

## Observaciones
- B10 @EnableScheduling activo (cron) — idempotencia en otra hoja.
- pluginManagement duplicado idéntico en 6 hijos (oportunidad DRY al padre).
- slf4j-api 1.7.5 + logback 1.1.2 antiguas pero compatibles.
