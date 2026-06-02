-- Soft delete de delivery spots: flag de actividad por fila.
-- Estrategia "insertar-siempre": agregar una location = INSERT active=true; quitarla =
-- UPDATE active=false. Una descripción que vuelve es una fila nueva (la vieja queda inactiva),
-- así que (product_id, description) NO es único y NO se agrega ninguna constraint UNIQUE.
-- La unicidad de las locations ACTIVAS se garantiza en el validador del form (la lista
-- enviada es el conjunto completo de activas, deduplicada antes de llegar al servicio).
ALTER TABLE product_delivery_spots
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
