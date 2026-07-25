# Anexo — Inventario de endpoints HTTP reales

> Reconstruido **2026-07-25** en F0 (gap G-07 de [`06-orquestacion-frontend-e2e.md`](06-orquestacion-frontend-e2e.md) — el archivo original se había perdido). Fuente de los 96 endpoints MVC: grep exhaustivo sobre `webapp/src/main/java/.../controller/` (`@RequestMapping|@GetMapping|@PostMapping|@PutMapping|@DeleteMapping|@PatchMapping`), 28 controllers + 2 endpoints de Spring Security (`POST /login`, `POST /logout`, ver `WebAuthConfig`). Fuente de la columna REST: [`01-backend-rest-api.md` §5](01-backend-rest-api.md) (tabla de rollout, Olas 0–3, 76 endpoints atómicos). Verificación puntual de semántica contra el código fuente para las 3 filas marcadas ⚠ (`AccountReactivateController`, `RentRequestController.reviewForm`, `VerifyEmailController.verify`).

Cruce fila-por-fila: cada endpoint MVC real apunta al endpoint REST que lo reemplaza según `01 §5`, o a su destino real cuando el rollout no define una fila REST propia (formulario que muere con la SPA, página de error, endpoint que maneja Spring Security, etc.). Cuando varios endpoints MVC colapsan en un único endpoint REST (p. ej. las 8 acciones `POST /rents/{id}/*` → `PATCH /rents/{id}`), el REST se repite en cada fila con la anotación del body. Las filas marcadas ⚠ son casos donde la cobertura REST propuesta es genuinamente dudosa o inexistente — no están inventadas, están señaladas como huecos a resolver antes de implementar esa fila.

## Tabla

| # | Verbo | Path MVC | Controller | Endpoint REST que lo reemplaza | Ola |
|---|---|---|---|---|---|
| 1 | GET | `/account/reactivate` | AccountReactivateController.reactivateForm | muere con la SPA (form client-side) | — |
| 2 | POST | `/account/reactivate` | AccountReactivateController.reactivate | **Resuelto (N0-6, 2026-07-25): reemplazado por el mecanismo token-temporal unificado (D-05, `00 §7.7`).** El flujo MVC actual (reactivar con email+password directos) muere con la SPA por decisión de contrato: la pantalla `/account/reactivate` de la SPA (`04 V2 §5`) dispara `POST /users` MIME token-request `{email}` → mail de reactivación → redención `POST /auth` Basic(email:token) re-habilita la cuenta. El backend puede retirar `selfReactivate(email, password)` al purgar MVC | Ola 0 |
| 3 | GET | `/admin` | AdminController.index | lo cubre el routing SPA (menú estático, sin llamada a servicio) | — |
| 4 | GET | `/admin/users` | AdminController.listUsers | `GET /api/users` — query `search=&page=` | Ola 0 |
| 5 | POST | `/admin/users/invite-admin` | AdminController.inviteAdmin | `PATCH /api/users/{id}` — Rama A, body `{role:ADMIN}` (email ya existe) **+** `POST /api/users` — Rama B, body `{email, role:ADMIN}` (email no existe) | Ola 0 |
| 6 | POST | `/admin/users/{userId}/promote` | AdminController.promote | `PATCH /api/users/{id}` — body `{role}` | Ola 0 |
| 7 | POST | `/admin/users/{userId}/demote` | AdminController.demote | `PATCH /api/users/{id}` — body `{role}` | Ola 0 |
| 8 | POST | `/admin/users/{userId}/reset-password` | AdminController.resetUserPassword | `POST /api/users` — MIME `reset` + `{email}` | Ola 0 |
| 9 | POST | `/admin/users/{userId}/deactivate` | AdminController.deactivateUser | `PATCH /api/users/{id}` — body `{enabled:false, reason?}` | Ola 0 |
| 10 | POST | `/admin/users/{userId}/reactivate` | AdminController.reactivateUser | `PATCH /api/users/{id}` — body `{enabled:true, reason?}` | Ola 0 |
| 11 | GET | `/admin/products` | AdminController.listProducts | `GET /api/products` — query ADMIN-only `status=&category=&titleQuery=&providerQuery=&page=` | Ola 1 |
| 12 | POST | `/admin/products/{productId}/pause` | AdminController.pauseProduct | `PATCH /api/products/{id}` — body `{status}` | Ola 1 |
| 13 | POST | `/admin/products/{productId}/resume` | AdminController.resumeProduct | `PATCH /api/products/{id}` — body `{status}` | Ola 1 |
| 14 | POST | `/admin/products/{productId}/delete` | AdminController.deleteProduct | `DELETE /api/products/{id}` (soft delete vía `status=DELETED`) | Ola 1 |
| 15 | GET | `/admin/reports` | AdminController.listReports | `GET /api/reports` — query `status=&reason=&product=&reporter=&from=&to=&page=` | Ola 3 |
| 16 | GET | `/admin/reports/repeated` | AdminController.listRepeatedReports | `GET /api/reports` — query `groupBy=product\|provider` | Ola 3 |
| 17 | GET | `/admin/reports/{reportId}` | AdminController.reportDetail | `GET /api/reports/{id}` | Ola 3 |
| 18 | POST | `/admin/reports/{reportId}/resolve` | AdminController.resolveReport | `PATCH /api/reports/{id}` — body `{resolution}` | Ola 3 |
| 19 | POST | `/admin/reports/{reportId}/start-review` | AdminController.startReview | `PATCH /api/products/{id}` — body `{status:UNDER_REVIEW, reportId}` (estado del producto, no del report) | Ola 3 |
| 20 | POST | `/admin/reports/{reportId}/ask` | AdminController.askProvider | `POST /api/reports/{id}/conversation` — body `{text}` | Ola 3 |
| 21 | GET | `/admin/reports/by-product/{productId}` | AdminController.reportsByProduct | `GET /api/reports` — query `product={id}` (misma URN admin/provider, payload por rol) | Ola 3 |
| 22 | POST | `/admin/reports/by-product/{productId}/bulk-resolve` | AdminController.bulkResolve | `PATCH /api/reports/{id}` — body `{resolution}`, invocado N veces desde el cliente (una por reporte); explícitamente NO hay `PATCH /reports?product=` (PATCH sobre set filtrado, rechazado) | Ola 3 |
| 23 | GET | `/admin/actions` | AdminController.listActions | `GET /api/admin-actions` — query `actionType=&actor=&from=&to=&report=&page=` | Ola 3 |
| 24 | GET | `/admin/locations` | AdminLocationController.listPending | `GET /api/locations` — query `status=PENDING` | Ola 3 |
| 25 | POST | `/admin/locations/{id}/approve` | AdminLocationController.approve | `PATCH /api/locations/{id}` — body `{status, slug}` | Ola 3 |
| 26 | POST | `/admin/locations/{id}/reject` | AdminLocationController.reject | `PATCH /api/locations/{id}` — body `{status, slug}` | Ola 3 |
| 27 | POST | `/admin/locations/create` | AdminLocationController.create | `POST /api/locations` — ADMIN, alta directa `status=ACTIVE` (mismo path que el POST de usuario, campos/rol distintos) | Ola 3 |
| 28 | GET | `/catalog` | CatalogController.catalog | `GET /api/products` — query pública `location=&category=&gender=&condition=&currency=&search=&minRating=&orderBy=&direction=&dateFrom=&dateTo=&minPrice.*=&maxPrice.*=&size.*=&page=` | Ola 1 |
| 29 | GET | `/dashboard/my-rents` | DashboardController.myRents | `GET /api/rents` — query `role=renter&filter=&page=` | Ola 2 |
| 30 | GET | `/dashboard/my-products-rents` | DashboardController.myProductRents | `GET /api/rents` — query `role=provider&filter=&page=` | Ola 2 |
| 31 | GET | `/products/{id}/edit` | EditProductController.editForm | muere con la SPA (form client-side; datos vía `GET /api/products/{id}`) | — |
| 32 | POST | `/products/{id}/edit` | EditProductController.saveEdit | `PATCH /api/products/{id}` | Ola 1 |
| 33 | POST | `/products/{id}/status` | EditProductController.updateStatus | `PATCH /api/products/{id}` — body `{status}` | Ola 1 |
| 34 | GET | `/error/403` | ErrorController.forbidden | muere con la SPA (error boundary de routing) | — |
| 35 | GET | `/error/404` | ErrorController.notFound | muere con la SPA (error boundary de routing) | — |
| 36 | GET | `/error/500` | ErrorController.internalError | muere con la SPA (error boundary de routing) | — |
| 37 | GET | `/favorites` | FavoritesController.favorites | `GET /api/users/{id}/favorites` | Ola 1 |
| 38 | POST | `/favorites/{productId}/add` | FavoritesController.addFavorite | `POST /api/users/{id}/favorites` — body `{productId}` | Ola 1 |
| 39 | POST | `/favorites/{productId}/remove` | FavoritesController.removeFavorite | `DELETE /api/users/{id}/favorites/{productId}` | Ola 1 |
| 40 | GET | `/my-history` | HistoryController.myHistory | `GET /api/users/{id}/history` | Ola 1 |
| 41 | GET | `/images/{id}` | ImageController.getImage | `GET /api/images/{id}` | Ola 0 |
| 42 | GET | `/` | LandingController.landing | lo cubre el routing SPA (compone `GET /api/locations?featured=true` y otros endpoints ya existentes) | — |
| 43 | GET | `/login` | LoginController.login | muere con la SPA (form client-side; auth vía `POST /api/auth`) | — |
| 44 | GET | `/register` | LoginController.registerForm | muere con la SPA (form client-side; alta vía `POST /api/users`) | — |
| 45 | POST | `/register` | LoginController.register | `POST /api/users` | Ola 0 |
| 46 | GET | `/my-listings` | MyListingsController.myListings | `GET /api/products` — query `owner={id}&page=` | Ola 1 |
| 47 | GET | `/my-listings/products/{productId}/reports` | MyListingsProductReportsController.productReports | `GET /api/reports` — query `product={id}` (misma URN que fila 21, payload de provider) | Ola 3 |
| 48 | GET | `/my-listings/reports` | MyListingsReportsController.listAwaiting | `GET /api/reports` — query `awaitingProviderResponse=true&page=` | Ola 3 |
| 49 | GET | `/my-listings/reports/{reportId}` | MyListingsReportsController.respondView | `GET /api/reports/{id}` (auth "ADMIN/provider-scoped" — misma URN que fila 17) **+** `GET /api/reports/{id}/conversation` para el historial de idas y vueltas | Ola 3 |
| 50 | POST | `/my-listings/reports/{reportId}/respond` | MyListingsReportsController.respond | `POST /api/reports/{id}/conversation` — body `{text}` | Ola 3 |
| 51 | POST | `/forgot-password` | PasswordResetController.forgot | `POST /api/users` — MIME `token-request` + `{email}` | Ola 0 |
| 52 | GET | `/reset-password` | PasswordResetController.resetForm | muere con la SPA (form client-side; token leído de la URL) | — |
| 53 | POST | `/reset-password` | PasswordResetController.reset | `POST /api/auth` — redención, `Basic base64(email:token)` **+** `PATCH /api/users/{id}` — body `{password}` (post-redención) | Ola 0 |
| 54 | GET | `/products/{productId}/pauses` | PausesController.managePauses | `GET /api/products/{id}/pauses` | Ola 1 |
| 55 | POST | `/products/{productId}/pauses` | PausesController.createPause | `POST /api/products/{id}/pauses` | Ola 1 |
| 56 | POST | `/products/{productId}/pauses/{blockId}/delete` | PausesController.deletePause | `DELETE /api/products/{id}/pauses/{blockId}` | Ola 1 |
| 57 | GET | `/profile/pickup-spots/setup` | PickupSpotSetupController.setup | muere con la SPA (muro de onboarding client-side; datos vía `GET /api/users/{id}/pickup-spots`) | — |
| 58 | POST | `/profile/pickup-spots/setup` | PickupSpotSetupController.submit | `POST /api/users/{id}/pickup-spots` (misma URN que fila 69, variante de onboarding) | Ola 1 |
| 59 | GET | `/products/{id}/availability` | ProductAvailabilityController.availability | `GET /api/products/{id}/availability` (payload por rol: público vs owner) | Ola 1 |
| 60 | GET | `/products/{id}` | ProductController.productDetail | `GET /api/products/{id}` | Ola 1 |
| 61 | POST | `/products/{id}/rent` | ProductController.rentProduct | `POST /api/rents` — body `{productId, from, to, pickupSpotId}` | Ola 2 |
| 62 | GET | `/products/{id}/quote` | ProductController.quote | `GET /api/products/{id}/quote` — query `from=&to=` | Ola 1 |
| 63 | GET | `/products/{id}/stats` | ProductStatisticsController.productStats | `GET /api/products/{id}/statistics` | Ola 1 |
| 64 | GET | `/profile` | ProfileController.profile | `GET /api/users/{id}` | Ola 0 |
| 65 | POST | `/profile/photo` | ProfileController.updatePhoto | `POST /api/images` (upload → id) **+** `PATCH /api/users/{id}` — body `{profilePictureImageId}` | Ola 0 |
| 66 | POST | `/profile/password` | ProfileController.changePassword | `PATCH /api/users/{id}` — body `{password}` | Ola 0 |
| 67 | POST | `/profile/name` | ProfileController.updateName | `PATCH /api/users/{id}` — body `{name,surname,cbu}` (unificado, misma fila que 68/72) | Ola 0 |
| 68 | POST | `/profile/surname` | ProfileController.updateSurname | `PATCH /api/users/{id}` — body `{name,surname,cbu}` (unificado, misma fila que 67/72) | Ola 0 |
| 69 | POST | `/profile/pickup-spots` | ProfileController.addPickupSpot | `POST /api/users/{id}/pickup-spots` | Ola 1 |
| 70 | POST | `/profile/pickup-spots/{id}/edit` | ProfileController.editPickupSpot | `PATCH /api/users/{id}/pickup-spots/{spotId}` | Ola 1 |
| 71 | POST | `/profile/pickup-spots/{id}/delete` | ProfileController.deletePickupSpot | `DELETE /api/users/{id}/pickup-spots/{spotId}` | Ola 1 |
| 72 | POST | `/profile/cbu` | ProfileController.updateCbu | `PATCH /api/users/{id}` — body `{name,surname,cbu}` (unificado, misma fila que 67/68) | Ola 0 |
| 73 | POST | `/profile/deactivate` | ProfileController.deactivateAccount | `PATCH /api/users/{id}` — body `{enabled:false, reason?}` (misma fila que 9/10, self) | Ola 0 |
| 74 | GET | `/publish` | PublishProductController.publishProduct | muere con la SPA (form client-side) | — |
| 75 | POST | `/publish` | PublishProductController.createProduct | `POST /api/products` — multipart | Ola 1 |
| 76 | GET | `/rents/{rentId}` | RentRequestController.manage | `GET /api/rents/{id}` | Ola 2 |
| 77 | GET | `/rents/{rentId}/review` | RentRequestController.reviewForm | **Resuelto (N0-6): el form en blanco muere con la SPA** (ruta client-side `/rents/:rentId/review`, `04 V4 §4`). La elegibilidad se deriva client-side del `RentDto` de `GET /rents/{id}` (status devuelto/finalizado + **ausencia** de `_links.review`), como recomienda la open question (2) de `04 §Notas V4`; la reseña ya creada se descubre por `_links.review` → `GET /reviews/{id}` | Ola 2 |
| 78 | POST | `/rents/{rentId}/review` | RentRequestController.submitReview | `POST /api/rents/{id}/reviews` — multipart → `201 + Location: /reviews/{id}` | Ola 2 |
| 79 | POST | `/rents/{rentId}/review/reply` | RentRequestController.replyToReview | `PATCH /api/reviews/{id}` — body `{reply}` | Ola 2 |
| 80 | POST | `/rents/{rentId}/respond` | RentRequestController.respond | `PATCH /api/rents/{id}` — body `{status:ACCEPTED\|REJECTED}` | Ola 2 |
| 81 | POST | `/rents/{rentId}/initiate-payment` | RentRequestController.initiatePayment | `POST /api/images` (upload de comprobante → id) **+** `PATCH /api/rents/{id}` — body `{paymentMethod, paymentImageId, status}` | Ola 2 |
| 82 | POST | `/rents/{rentId}/accept-payment` | RentRequestController.acceptPayment | `PATCH /api/rents/{id}` — body `{status:ACTIVE}` | Ola 2 |
| 83 | POST | `/rents/{rentId}/cancel` | RentRequestController.cancel | `PATCH /api/rents/{id}` — body `{status:...}` (máquina de estados en el service) | Ola 2 |
| 84 | POST | `/rents/{rentId}/cancel-payment` | RentRequestController.cancelPayment | `PATCH /api/rents/{id}` — body `{status:...}` | Ola 2 |
| 85 | POST | `/rents/{rentId}/initiate-return` | RentRequestController.initiateReturn | `PATCH /api/rents/{id}` — body `{status:...}` | Ola 2 |
| 86 | POST | `/rents/{rentId}/confirm-return` | RentRequestController.confirmReturn | `PATCH /api/rents/{id}` — body `{status:...}` | Ola 2 |
| 87 | GET | `/products/{id}/replicate` | ReplicateProductController.replicateForm | muere con la SPA (form client-side, prepoblado vía `GET /api/products/{id}`) | — |
| 88 | POST | `/products/{id}/replicate` | ReplicateProductController.submitReplicate | `POST /api/products` — body `{source:id}` | Ola 1 |
| 89 | POST | `/products/{productId}/report` | ReportController.submit | `POST /api/reports` — body `{productId, reason, comments}` (productId en el body, no en el path) | Ola 3 |
| 90 | GET | `/locations/request` | RequestLocationController.requestLocationForm | muere con la SPA (form client-side) | — |
| 91 | POST | `/locations/request` | RequestLocationController.submitLocationRequest | `POST /api/locations` — body `{city, region}`, backend fuerza `status=PENDING` | Ola 3 |
| 92 | GET | `/verify-email/sent` | VerifyEmailController.sentLanding | lo cubre el routing SPA (página estática informativa, sin llamada a servicio) | — |
| 93 | GET | `/verify-email` | VerifyEmailController.verify | **Resuelto (N0-6): cubierto por D-04 / `00 §7.3`** — los builders de URL de los mails pasan a emitir `?token=&email=` (cambio backend de la Ola 0); la ruta SPA `/verify-email?token=&email=` redime con `POST /auth` Basic(email:token). El verify-ejecutado-en-GET del MVC muere con la SPA | Ola 0 |
| 94 | POST | `/verify-email/resend` | VerifyEmailController.resend | `POST /api/users` — MIME `token-request` + `{email}` | Ola 0 |
| 95 | POST | `/login` | WebAuthConfig (Spring Security formLogin) | `POST /api/auth` — `Basic base64(email:password)` → `200` + headers `X-Access-Token`/`X-Refresh-Token` | Ola 0 |
| 96 | POST | `/logout` | WebAuthConfig (Spring Security logout) | `DELETE /api/auth` | Ola 0 |

## Totales

| Categoría | Cantidad |
|---|---|
| Endpoints MVC reales (total) | 96 |
| Mapeados a ≥1 endpoint REST de `01 §5` | 80 (de los cuales 2 están marcados ⚠ por cobertura dudosa: filas 77, 93) |
| Mueren con la SPA / los cubre el routing (formularios GET, páginas de error, landings estáticas, sin llamada REST dedicada) | 15 (filas 1, 3, 31, 34, 35, 36, 42, 43, 44, 52, 57, 74, 87, 90, 92) |
| Sin endpoint REST identificado en absoluto | 0 — la fila 2 se resolvió al mecanismo token-temporal (D-05) |
| Marcados ⚠ en la reconstrucción | 3 (filas 2, 77, 93) — **los 3 adjudicados como resueltos por decisiones de contrato existentes** (N0-6: D-05, derivación client-side de elegibilidad, D-04) |

Verificación: 80 + 15 + 1 = 96 (la fila 2 pasa de "gap" a cubierta por la fila token-request de Ola 0).
