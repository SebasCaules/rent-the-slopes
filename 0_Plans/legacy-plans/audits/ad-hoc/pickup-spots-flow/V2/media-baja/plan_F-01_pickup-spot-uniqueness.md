# F-01 — Reintroducir la unicidad de pickup spots (catálogo + inline)

**Severidad:** MEDIA · **Área:** validación / integridad de datos · **Confirmado por 2 agentes**

## 1. Análisis de la falla
La migración al modelo `PickupSpot` **eliminó** la garantía de unicidad: no existe `@UniqueDeliverySpots`/`@UniquePickupSpot` en el repo (grep = 0), la BD no tiene UNIQUE (insert-always soft-delete por diseño), y ni `addSpot` ni `assignPickupSpots` deduplican. Se pueden crear N spots activos idénticos en el catálogo (desde el perfil **y** inline al publicar/editar/replicar). `docs/forms-and-validation.md` todavía documenta `@UniqueDeliverySpots` como *"sole guarantee against two equal active spots"* — apuntando a código inexistente.

## 2. Código actual
`webapp/.../form/PublishProductForm.java` (sin constraint de unicidad), `NewPickupSpotFormEntry.java`.
`webapp/.../controller/ProfileController.java:177` (`addPickupSpot`), `:185` (`editPickupSpot`).
`services/.../ProductServiceImpl.java:442-448` (`assignPickupSpots` crea cada inline sin dedup), `PickupSpotServiceImpl.java:43-48` (`addSpot` directo).

## 3. Objetivo
Rechazar (o deduplicar) spots con descripción duplicada (trim + lowercase) — tanto entre las filas inline como contra el catálogo activo del owner.

## 4. Pasos
1. **Inline entre sí** — `@UniquePickupSpotEntries` (class-level sobre `HasPickupSpotSelection`): rechaza dos `newSpots` completos con misma `description.trim().toLowerCase()`. Error atado a `newSpots` (via `addPropertyNode`).
2. **Inline / alta contra el catálogo** — validador con acceso a DB que inyecta `PickupSpotService` (nunca el DAO): rechaza una descripción que ya exista **activa** en el catálogo del owner. Necesita el `userId` (vía contrato `HasPickupSpotSelection` + `loggedUser`, o resolviéndolo en el validador). Para `editPickupSpot`, **excluir** el propio `spotId`.
3. **Defensa en profundidad** — `PickupSpotServiceImpl.addSpot` puede chequear y lanzar una excepción de dominio (`DuplicatePickupSpotException` → 409) por si el validador se saltea.
4. **Normalización** — trimear la descripción en un solo lugar (resuelve C-01): `getNewSpotDtos()` o `addSpot`.
5. **i18n** — clave del mensaje en los **3 bundles**.
6. **Doc** — actualizar `docs/forms-and-validation.md` §"Current validators inventory" (reemplazar la fila `@UniqueDeliverySpots` por la nueva).

## 5. Verificación
- Tests del validador (es un POJO `ConstraintValidator`): dos inline iguales → inválido; inline = catálogo existente → inválido; distinto case/espacios → inválido (normaliza); edit a su propia descripción → válido.
- Test de service de la defensa en profundidad (si se agrega).
- `mvn clean test` verde.

## 6. Riesgos / edge cases
- No romper la **reactivación**: un spot soft-deleted con la misma descripción que uno nuevo — decidir si se reactiva el viejo o se permite el alta (recomendado: la unicidad valida solo contra **activos**, así re-crear lo borrado es válido).
- Concurrencia (dos `addSpot` simultáneos): el validador no es atómico y no hay UNIQUE → ventana de carrera residual (riesgo conocido, aceptado por el diseño insert-always; documentar).

## 7. Definición de hecho
No se pueden crear dos spots activos con misma descripción (normalizada) ni inline ni desde el perfil; `docs/forms-and-validation.md` actualizado; tests verdes.
