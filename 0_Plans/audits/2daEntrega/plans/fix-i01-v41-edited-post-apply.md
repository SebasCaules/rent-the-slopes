# fix-i01-v41-edited-post-apply

## Finding
**I-01 (CRÍTICO)** — V41 fue editada post-apply. El comentario en V45 (`V41 quedó aplicada sin los ALTER TABLE de products`) es evidencia forense de esa edición.

## Estado
**Cerrado / controlado.** No requiere cambios en el código.

## Qué pasó
V41 (`V41__product_availability_and_delivery_spots.sql`) fue aplicada en al menos un entorno sin las cláusulas `ALTER TABLE products ADD COLUMN availability_from/to`. Posteriormente el archivo fue editado para incluirlas, lo cual viola la regla de inmutabilidad de Flyway.

V45 (`V45__add_review_images.sql`) fue creada como migración correctiva con `IF NOT EXISTS` para rescatar los entornos afectados. V45 ya fue aplicada en todos los entornos (incluyendo producción). Los `ALTER TABLE` de V45 corrieron como no-ops porque las columnas ya existían.

## Por qué no se toca nada
- Modificar V41 o V45 cambiaría su checksum → Flyway aborta el deploy con `FlywayException: Validate failed`.
- V45 con `IF NOT EXISTS` es idempotente: en entornos frescos V41 agrega las columnas y V45 es no-op; en entornos donde V41 corrió sin ellas V45 las agrega.

## Garantía para entornos nuevos
Flyway aplica las migraciones en orden numérico. Cualquier entorno nuevo ejecutará V41 → … → V45 en secuencia, por lo que las columnas siempre quedan presentes al finalizar V45 independientemente del contenido de V41.

No existe ningún escenario en el que un entorno quede sin las columnas después de `mvn flyway:migrate` completo.

## Lección
Nunca editar una migración Flyway después de aplicarla. Si falta contenido, crear una migración correctiva numerada con guards `IF NOT EXISTS` / `IF EXISTS`.
