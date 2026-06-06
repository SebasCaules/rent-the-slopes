# Plan — Auto-concluir reportes al eliminar el producto

> Tipo: **Bug Fix / Feature** · Tópico: `moderation/` · Estado: en implementación (jun 2026)

## Contexto

Un `Report` siempre apunta a un `Product` (`Report.product`, no-null). Cuando ese producto se
**elimina**, los reportes pendientes quedan colgados: el admin todavía puede intentar
resolver/rechazar/preguntar sobre un producto que ya no existe, y el reporter nunca se entera de
que su reporte quedó sin efecto.

**Objetivo:** al eliminar un producto, todo reporte **PENDING** sobre él se concluye
automáticamente (status `RESOLVED`) con un motivo que explica por qué, y a partir de ahí **no se
puede realizar ninguna acción** sobre los reportes de ese producto.

Decisiones (confirmadas con el usuario):
- **Notificar reporters:** sí — un mail "tu reporte fue revisado" por reporter (deduplicado),
  consistente con toda otra resolución.
- **Alcance del trigger:** tanto el **provider** que borra su propio producto como el **admin**
  que lo borra desde el panel admin. Motivos distintos:
  - borrado del provider → motivo nuevo **`PROVIDER_DELETED_PRODUCT`** ("el provider eliminó el producto").
  - borrado del admin (panel) → motivo existente **`PRODUCT_DELETED`** ("Producto removido").

"No se puede accionar más" ya está garantizado server-side y en la UI: toda operación de
moderación valida `status == PENDING` (`ReportServiceImpl.resolveReport`/`rejectReport`/
`askProviderForInfo`/`respondToAdmin`/`bulkResolveProductReports`) y `admin/report-detail.jsp`
solo muestra los forms de acción cuando el reporte está PENDING. Al auto-concluir, los reportes
dejan de estar PENDING y esos guards hacen el resto.

## Diseño

La lógica de auto-conclusión vive en un método nuevo de **`ReportService`** (los reportes los
posee `ReportDao`/`ReportService`). Los puntos de borrado la invocan vía el service — nunca el
DAO — respetando layering. `ProductServiceImpl` ya inyecta `@Lazy ReviewService` para romper un
ciclo de beans; usamos el **mismo patrón `@Lazy`** para `ReportService` y romper el nuevo ciclo
`ProductService ↔ ReportService` (`ReportServiceImpl` ya depende de `ProductService`).

**Separación clave para evitar doble conclusión:** `productService.adminForceDelete(...)` también
lo llama la cascada de resolución de reportes (`ReportServiceImpl.resolveReport` y
`bulkResolveProductReports`). Esos flujos manejan el estado de los reportes ellos mismos, así que
`adminForceDelete` queda como **borrado puro** (sin auto-conclusión). El panel admin usa un
**nuevo `ProductService.adminDeleteProduct(...)`** que borra *y* concluye. Solo
`AdminController.deleteProduct` pasa a usar el wrapper nuevo.

## Cambios por módulo

1. **`models`** — `ReportResolution`: agregar `PROVIDER_DELETED_PRODUCT`; agregar
   `adminSelectable()` (lista curada sin el valor auto-only para que no se filtre al dropdown).
2. **`persistence`** — `V51__add_provider_deleted_product_resolution.sql` (DROP+ADD de
   `chk_reports_resolution` con el valor nuevo) + paridad en `src/test/resources/schema.sql`.
3. **`service-contracts`** — `ProductService.adminDeleteProduct(Long, Long)` +
   `ReportService.concludeReportsOnProductDeletion(Long actorUserId, Long productId, ReportResolution)`.
4. **`services`** — `ReportServiceImpl.concludeReportsOnProductDeletion` (markTerminal RESOLVED +
   dedup notify, reusa patrón de `bulkResolveProductReports`); guard en `resolveReport` que rechaza
   `PROVIDER_DELETED_PRODUCT` (auto-only); guard en `submitReport` que rechaza reportar un producto
   eliminado. `ProductServiceImpl`: `@Lazy ReportService`, branch en `updateStatus(DELETED)`, nuevo
   `adminDeleteProduct`.
5. **`webapp`** — `AdminController.deleteProduct` → `adminDeleteProduct`; `resolutionOptions` usa
   `ReportResolution.adminSelectable()`.
6. **i18n** — `report.resolution.PROVIDER_DELETED_PRODUCT` en `messages` (es), `_en`, `_fr`. Sin
   key `.action.` (no es acción manual de admin).

## Tests

- `ReportServiceImplTest`: `concludeReportsOnProductDeletion` (N pending → N + cada reporte
  RESOLVED/PROVIDER_DELETED_PRODUCT; 0 pending → 0); `resolveReport` rechaza el valor auto-only;
  `submitReport` sobre producto eliminado lanza `ResourceNotFoundException`. Sin `Mockito.verify`.
- `ProductServiceImplTest`: agregar `@Mock ReportService` para que `@InjectMocks` complete el nuevo
  arg del constructor. Tests existentes de `adminForceDelete` siguen válidos.

## Verificación

`mvn clean test`; prueba manual provider/admin según el plan de sesión.

## Fuera de alcance

- Resolver un reporte individual con `PRODUCT_DELETED` desde el report-detail sigue dejando los
  otros reportes pendientes del mismo producto en PENDING (ese flujo es report-aware; existe
  bulk-resolve para "todos a la vez").
- Revertir el borrado (provider pasando un producto DELETED a ACTIVE) — comportamiento existente,
  no se toca.
