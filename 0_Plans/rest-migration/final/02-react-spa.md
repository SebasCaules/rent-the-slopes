# 02 — Frontend: SPA React (Vite + TanStack Query) e integración en el WAR

> **Qué es esto.** El plan **escalonado y auto-chequeante** para reemplazar las 43 JSPs por una **SPA React** que consume la API de [`01-backend-rest-api.md`](01-backend-rest-api.md). Pensado para que un agente (Claude Code) lo ejecute **paso a paso, verificándose en cada checkpoint** antes de avanzar. Las **reglas** están en [`00-decisiones-y-convenciones.md`](00-decisiones-y-convenciones.md); acá está el **cómo**.
>
> **Regla de oro de este plan:** no se pasa de fase sin que su ✅ **checkpoint** pase. Si un checkpoint falla, se arregla **esa** fase — nunca se avanza "a ver si se arregla solo".

> ⚠️ **DEGRADADO A REFERENCIA CONCEPTUAL (2026-07-25, F0 · G-04 de [06](06-orquestacion-frontend-e2e.md)).** Este doc quedó stale respecto del set: (a) fija la `base` de Vite, mientras 04/05 la resuelven **condicional por entorno** (D-27); (b) ubica `/locations/request` en una ola distinta a la de 05; (c) deja semi-abierto el storage de tokens que 04 ya cierra; (d) su tabla de pantallas está incompleta y no cubre los pasos `FIN`. **Ante cualquier conflicto mandan [05](05-execution-runbook.md) (pasos) + [00](00-decisiones-y-convenciones.md) (contrato) + [04](04-frontend-transfer-spec.md) (pantallas y decisiones D-01..D-27).** Se conserva por su valor explicativo (la teoría de cada fase), no como fuente de pasos.

## Stack (resuelto en la consulta — `00 §12 P10`)

| Pieza | Elección | Por qué |
|---|---|---|
| Framework | **React 18 + Vite** | NextJS **descartado**: depende de Node en runtime y Pampero solo tiene Tomcat (`00`, `concepts/spa-frontend.md §5`). Vite da file-revving/minificación/tree-shaking de fábrica |
| Data fetching | **TanStack Query** | `queries`=GET, `mutations`=PATCH/POST/DELETE; `onSuccess` guarda la entidad devuelta o refetchea si vino 204 (`00`, consulta §14) |
| Routing | **React Router 6** (TanStack Router alternativa) | estado en la URL, deep-linking |
| HTTP | **Axios** con **un interceptor central** | inyecta `Authorization`/`Accept-Language`/`Accept`; maneja refresh-by-retry (`00 §6 R28`) |
| i18n | **react-i18next** | bundles es/en/fr migrados de `messages*.properties` |
| Tests | **Vitest + React Testing Library + MSW** | mockear la API; testear **lógica**, no la parte estática (`00 §11 R45`) |

**Prerequisito:** la API de `01` migrada al menos hasta la ola de la pantalla que se está construyendo. El SPA se construye **en olas espejo** de las del backend (§6). No arrancar el SPA de una vertical cuya API no esté lista.

---

## Fase A — Módulo Maven `frontend` + build integrado en el WAR

**Objetivo:** `mvn clean package` desde el root genera **un** WAR con el SPA buildeado adentro. Sin esto no hay entrega (`00 §11 R46`).

### A.1 Estructura

```
paw-2026a-10/
├── frontend/            ← NUEVO módulo Maven (pom.xml + package.json + src/ React)
├── webapp/
├── models/ … (resto)
└── pom.xml              ← padre: 'frontend' va ANTES de 'webapp' en <modules>
```

### A.2 `frontend/pom.xml` con `frontend-maven-plugin`

Versiones **centralizadas en el padre** (property, convención del proyecto): `<frontend-maven-plugin.version>1.15.0</frontend-maven-plugin.version>`, `<frontend.node.version>v20.11.0</frontend.node.version>`.

```xml
<!-- frontend/pom.xml : packaging jar (vacío; solo corre el build de npm) -->
<build><plugins>
  <plugin>
    <groupId>com.github.eirslett</groupId><artifactId>frontend-maven-plugin</artifactId>
    <version>${frontend-maven-plugin.version}</version>
    <configuration><installDirectory>target</installDirectory></configuration>
    <executions>
      <execution><id>install-node-and-npm</id><goals><goal>install-node-and-npm</goal></goals>
        <configuration><nodeVersion>${frontend.node.version}</nodeVersion></configuration></execution>
      <execution><id>npm-install</id><goals><goal>npm</goal></goals>
        <configuration><arguments>ci</arguments></configuration></execution>
      <execution><id>npm-build</id><goals><goal>npm</goal></goals><phase>prepare-package</phase>
        <configuration><arguments>run build</arguments></configuration></execution>
    </executions>
  </plugin>
</plugins></build>
```

### A.3 `webapp` empaqueta el `dist/` del SPA

En `webapp/pom.xml`:
1. **Dependencia sobre `frontend`** con `<scope>provided</scope>` `<type>pom</type>` — **solo** para forzar el orden del reactor (frontend buildea antes que webapp); no aporta classpath.
2. `maven-war-plugin` con `<webResources>` apuntando al output de Vite (**verificar dónde queda `index.html`** tras el build — Vite → `frontend/dist/`):

```xml
<plugin><artifactId>maven-war-plugin</artifactId>
  <configuration><webResources><resource>
    <directory>../frontend/dist</directory>
  </resource></webResources></configuration>
</plugin>
```

### A.4 ✅ Checkpoint A

```bash
mvn clean package                    # frontend buildea (baja node v20.11.0), webapp empaqueta el dist
unzip -l webapp/target/*.war | grep -E 'index.html|assets/'   # el SPA está DENTRO del WAR (con nombres hasheados)
```
**No avanzar** si el WAR no contiene `index.html` + `assets/*.js` hasheados.

---

## Fase B — Scaffold Vite + base path

### B.1 Crear el proyecto

```bash
cd frontend && npm create vite@latest . -- --template react-ts
npm i @tanstack/react-query axios react-router-dom react-i18next i18next
npm i -D vitest @testing-library/react @testing-library/jest-dom msw jsdom
```

### B.2 `base` = context-path del WAR (o los assets dan 404 — `00 §8 R34`)

```js
// vite.config.js  — el WAR se despliega bajo /paw-2026a-10 en Pampero
export default defineConfig({
  base: '/paw-2026a-10/',
  build: { outDir: 'dist' },
  server: { proxy: { '/api': 'http://localhost:8080' } },   // dev: proxy al backend Jetty
});
```

### B.3 Estructura de `frontend/src/`

```
src/
├── api/            client.ts (axios+interceptor), queries/ (por recurso), links.ts (parser de Link header)
├── auth/           AuthContext.tsx, ProtectedRoute.tsx, tokenStore.ts
├── i18n/           index.ts, es.json, en.json, fr.json
├── routes/         App.tsx (router), páginas por vertical
├── components/     UI reusable (product-card, calendar, pagination…)
└── test/           setup.ts (MSW), *.test.tsx
```

### B.4 ✅ Checkpoint B

```bash
# dev (dos procesos): backend en :8080 (mvn jetty:run) + Vite
cd frontend && npm run dev            # Vite en :5173, /api proxeado a :8080
# abrir http://localhost:5173 → carga el shell React; la llamada a /api/ping (o /api/products) responde vía proxy
npm run build                         # genera dist/ con assets hasheados (main.<hash>.js)
```

---

## Fase C — Cliente de API central + TanStack Query (`00 §6, §4`)

**Un solo lugar** toca la API (`00 §11` separación de concerns; corr §3). Los componentes usan hooks de TanStack, nunca `axios` directo.

### C.1 `api/client.ts`

```ts
const client = axios.create({ baseURL: '/api' });

client.interceptors.request.use((cfg) => {
  const at = tokenStore.getAccess();
  if (at) cfg.headers.Authorization = `Bearer ${at}`;
  cfg.headers['Accept-Language'] = i18n.language;          // el backend localiza errores por este header (00 §11 R41)
  return cfg;
});

// refresh-by-retry: en 401, refresca con el refresh token y REINTENTA el request original (00 §6 R27/R28)
client.interceptors.response.use(r => r, async (error) => {
  if (error.response?.status === 401 && !error.config._retried && tokenStore.getRefresh()) {
    error.config._retried = true;
    const ok = await refreshTokens();                       // manda el refresh; el server ROTA ambos → los guarda
    if (ok) return client(error.config);                    // reintenta el MISMO request
    tokenStore.clear(); redirectToLogin();
  }
  return Promise.reject(error);                              // 403 NO se refresca (00 §6): burbujea
});
```

### C.2 `api/links.ts` — parser del header `Link` (RFC 8288)

```ts
// "</api/products?page=3>; rel=\"next\", ..." → { first, prev, next, last }  (00 §4)
export function parseLinkHeader(h: string | undefined): Record<string, string> { /* ... */ }
```

### C.3 Query keys + mutations (patrón consulta §14)

```ts
export const useProduct = (id: number) =>
  useQuery({ queryKey: ['products', id], queryFn: () => client.get(`/products/${id}`).then(r => r.data) });

export const usePatchProduct = (id: number) => {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body) => client.patch(`/products/${id}`, body),
    onSuccess: (res) => {
      if (res.status === 204) qc.invalidateQueries({ queryKey: ['products', id] });   // 204 → refetch
      else qc.setQueryData(['products', id], res.data);                                // 200 → guardar directo
    },
  });
};
```

### C.4 ✅ Checkpoint C
- Un componente de prueba lista `/api/products` con `useQuery` y renderiza el array.
- Forzar un 401 (token vencido a mano) → el interceptor refresca y reintenta (ver en Network 1 request 401 → refresh → reintento 200).
- `parseLinkHeader` tiene su test unitario (Vitest) verde.

---

## Fase D — Auth en el cliente (`00 §6, §7`)

### D.1 Login y almacenamiento de token

```ts
// POST /auth con Basic → tokens en headers de respuesta X-Access-Token / X-Refresh-Token (00 §6 R25)
async function login(email: string, password: string) {
  const res = await axios.post('/api/auth', null, { headers: { Authorization: 'Basic ' + btoa(`${email}:${password}`) } });
  tokenStore.setAccess(res.headers['x-access-token']);
  tokenStore.setRefresh(res.headers['x-refresh-token']);
}
```
- **`btoa` = base64** obligatorio (`00 §6 R24`). Nunca mandar `email:password` crudo.
- **Storage:** LocalStorage (control explícito de cuándo se manda el header; riesgo XSS mitigado sanitizando). Cookie = alternativa (riesgo MITM + se manda en todos los requests incl. assets). Decisión no bloquea el plan.

### D.2 `ProtectedRoute` + roles (solo UX — la authz real está en el server)

```tsx
// gatea por presencia de token + rol del claim; NO reemplaza el @PreAuthorize del backend
<Route element={<ProtectedRoute role="ADMIN" />}> <Route path="/admin/*" .../> </Route>
```

### D.3 Reset / verify (token = contraseña temporal, `00 §7`)

- El mail lleva `?token=...`; el front lo lee del **query param**, hace `POST /api/auth` con `Authorization: Basic base64(email:token)` → recibe access+refresh → redirige a "nueva contraseña" → `PATCH /users/{id}` con la password nueva. **El token viaja al backend en el header, no como query param.**

### D.4 ✅ Checkpoint D
- Login real contra el backend → tokens guardados; navegar a una ruta protegida funciona; logout limpia y redirige.
- Deep-link de reset (`/reset-password?token=xxx`) → Basic → PATCH → password cambiada.
- Un usuario sin rol ADMIN no ve `/admin` (y aunque fuerce la URL, la API responde 403).

---

## Fase E — Routing + deep-linking (el reclamo #1 de la defensa — `00 §8 R31/R33`)

### E.1 `web.xml` final (completa el de `01 §2.4`; saca `DispatcherServlet`)

```xml
<!-- 1. Jersey SOLO la API → un 404 de API es 404 JSON, no HTML (01 §2.4) -->
<filter-mapping><filter-name>jersey</filter-name><url-pattern>/api/*</url-pattern></filter-mapping>
<!-- 2. assets hasheados del SPA → default servlet -->
<servlet-mapping><servlet-name>default</servlet-name><url-pattern>/assets/*</url-pattern></servlet-mapping>
<!-- 3. catch-all → index.html del SPA (deep-links client-side) -->
<servlet><servlet-name>spa</servlet-name><jsp-file>/index.html</jsp-file></servlet>
<servlet-mapping><servlet-name>spa</servlet-name><url-pattern>/*</url-pattern></servlet-mapping>
```
El pattern más específico gana: `/api/*` → Jersey; `/assets/*` → estáticos; **el resto** → `index.html`, que el router de React resuelve. ⚠ **Prohibido** el atajo "mapear todo 404 a index.html" (rompe los errores JSON — `00 §8 R33`).

### E.2 Estado en la URL (bookmark / refresh / back-forward)

- **Filtros, tabs y paginación viven en la query string**, no en estado JS (`00 §8`, corr §3). Ej.: `/products?location=BARILOCHE&search=skis&page=2&orderBy=RATING`. Refrescar o compartir el link cae en la misma vista.
- `404`/`403` se manejan **en el cliente** (páginas propias), salvo los errores de datos que la API devuelve como JSON.
- **`<title>` por página** cambia con la navegación (`document.title` por ruta).

### E.3 ✅ Checkpoint E (el más importante para la nota)
```bash
mvn clean package && deploy   # o mvn jetty:run con el WAR integrado
# 1. Navegar a /products, poner filtros → la URL cambia; copiar la URL, abrir en otra pestaña → misma vista
# 2. Refrescar (F5) en /products/5 y en /admin/users → NO da 404 ni la página de Tomcat
# 3. Back/forward del browser respeta filtros y páginas
# 4. GET /api/products/999999 (a mano) → 404 JSON, NO index.html
```

---

## Fase F — Migración pantalla por pantalla (olas espejo del backend)

Cada pantalla: construir la ruta React, conectar los hooks de TanStack a los endpoints de `01`, y correr su checkpoint. Migrar en el mismo orden de olas que el backend.

| Ola | JSP actual | Ruta React | Endpoints (de `01`) |
|---|---|---|---|
| 0 | `login.jsp`, `register.jsp` | `/login`, `/register` | `POST /auth`, `POST /users` |
| 0 | `forgot`/`reset`/`verify-email` | forgot = **modal dentro de `/login`** (ver `04 V2 §1`); `/reset-password`, `/verify-email` | disparo `POST /users` (MIME reset + `{email}`) → redención `POST /auth` `Basic email:token` → `PATCH /users/{id}` (patrón token-temporal `00 §7`; **no** `/password-resets`) |
| 0 | `profile/*` | `/profile` | `GET/PATCH /users/{id}`, `POST /images`, `/users/{id}/pickup-spots` |
| 0 | `admin/users.jsp` | `/admin/users` | `GET /users?search&page`, `PATCH /users/{id}` |
| 1 | `catalog/catalog.jsp` | `/products` (filtros+search+sort+page en la URL) | `GET /products?...` (Link) |
| 1 | `products/detail.jsp` | `/products/:id` | `GET /products/{id}` (+decorated rating), `/quote`, `/availability`, `POST /rents` |
| 1 | `publish`/`edit`/`replicate` | `/publish`, `/products/:id/edit`, `/products/:id/replicate` | `POST /products`, `PATCH /products/{id}`, `POST /images` |
| 1 | `my-listings.jsp`, `favorites.jsp`, `my-history.jsp` | `/my-listings`, `/favorites`, `/history` | `GET /products?owner`, `/users/{id}/favorites`, `/users/{id}/history` |
| 1 | `products/statistics.jsp`, `pauses/manage.jsp` | `/products/:id/statistics`, `/products/:id/pauses` | `GET /products/{id}/statistics`, `/pauses` |
| 2 | `dashboard/*` | `/dashboard/rents` (renter) · `/dashboard/received` (provider) — dos rutas (ver `04 §0`) | `GET /rents?role=&filter=&page=` (Link) |
| 2 | `rents/manage.jsp` | `/rents/:id` | `GET /rents/{id}`, `PATCH /rents/{id}` (transiciones), `POST /rents/{id}/reviews` |
| 3 | `admin/reports*`, `report-detail.jsp` | `/admin/reports`, `/admin/reports/:id` | `GET /reports?...`, `PATCH /reports/{id}`, `/reports/{id}/conversation` |
| 3 | `my-listings/reports*` | `/my-listings/reports` | `GET /reports?product=`, `POST /reports/{id}/conversation` |
| 3 | `admin/locations.jsp`, `locations/request.jsp` | `/admin/locations`, `/locations/request` | `GET/POST /locations`, `PATCH /locations/{id}` |
| 3 | `admin/actions.jsp` | `/admin/actions` | `GET /admin-actions?...` (Link) |

**Uploads (foto, imágenes de producto, comprobante):** 2 pasos — `POST /images` (multipart binario) → usar el id devuelto en el `PATCH`/`POST` del recurso dueño (`00 §9`). Nunca base64 en JSON.

**✅ Checkpoint por pantalla:** la vista carga datos reales, las mutaciones actualizan el estado (200→`setQueryData`, 204→refetch), los errores de validación (400 `ErrorDto`) se muestran al lado del campo (`field`→input), y el estado navegable vive en la URL.

---

## Fase G — i18n (`00 §11`, `concepts/spa-frontend.md §6`)

- `react-i18next` con bundles `es.json`/`en.json`/`fr.json` migrados de `messages*.properties` (el proyecto soporta **3 locales**; `_fr` en el backend está completo — mantener paridad).
- Cubrir pluralización, interpolación y formatos de fecha/hora/moneda por locale. El `i18n.language` activo se manda en `Accept-Language` (Fase C.1) para que el backend localice los errores.
- Nada de textos hardcodeados (incluye `aria-label`, `alt`, `title`).

## Fase H — Cache + file-revving (`00 §10`)

- Vite hashea los nombres de assets automáticamente (`main.<hash>.js`) → **file-revving** listo.
- Servir `/assets/*` con **cache no condicional**: `Cache-Control: public, max-age=<mucho>, immutable` (vía `UnconditionalCacheFilter` en `web.xml`, o resource handler con `setCachePeriod`). **`index.html` NO** se cachea agresivo (`no-cache`) porque referencia los nombres hasheados.
- Imágenes de BD editables (`/api/images/{id}`) → **ETag** o URL que cambia con el contenido, nunca cache inmutable plano (`00 §10 R37`). El cliente **no** pisa el cache del server (`00 §10 R38`).

## Fase I — Tests de frontend (OBLIGATORIOS — `00 §11 R45`)

"No hay un solo test de frontend" aparece en casi todas las defensas = error grave. Con **Vitest + RTL + MSW**, testear **lógica** (mockeando la API):
- El parser de `Link` header (`api/links.ts`).
- El interceptor de auth (401 → refresh-by-retry; 403 no refresca).
- El mapeo `ErrorDto` (400) → errores por campo en el form.
- Manejo/persistencia de estado (TanStack: `onSuccess` guarda 200 / refetchea 204).
- **No** testear la parte estática (botones, layout).

---

## Definition of Done (SPA)

- [ ] `mvn clean package` genera **un** WAR con el SPA hasheado adentro; deploya y anda.
- [ ] Checkpoints A–E pasan; cada pantalla migrada pasa su checkpoint.
- [ ] Refrescar/compartir/back-forward funciona en toda ruta; deep-link no da 404; `<title>` por página.
- [ ] Un solo cliente de API con interceptor central (token + Accept-Language + refresh-by-retry).
- [ ] i18n es/en/fr; sin textos hardcodeados.
- [ ] Cache no condicional + file-revving juntos; ETag para imágenes editables.
- [ ] Tests de lógica de frontend verdes (Vitest).
- [ ] Checklist de defensa de `00 §13` tildada (parte SPA).

---

## Ver también
- [`00-decisiones-y-convenciones.md`](00-decisiones-y-convenciones.md) — el contrato (reglas citadas acá).
- [`01-backend-rest-api.md`](01-backend-rest-api.md) — la API que este SPA consume.
- Fuentes: `concepts/spa-frontend.md` · `sources/presentacion-spring-frontend.md` (integración WAR) · `sources/clase-8-spa-frontend.md` · `sources/correcciones-finales-defensa.md §3` (errores de SPA).
