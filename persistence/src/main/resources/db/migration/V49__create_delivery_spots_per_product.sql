-- Tabla puente: qué pickup spots del catálogo ofrece cada publicación.
-- PK compuesta (product_id, delivery_spot_id): una fila por par, sin id subrogado.
-- Soft delete vía 'active' (nunca se borra físicamente): deseleccionar un spot de un producto = active=false;
-- volver a seleccionarlo = active=true en la MISMA fila (la PK impide duplicar). Borrar un spot del catálogo
-- cascadea active=false a todas sus filas acá (lo hace el servicio, no la BD).
CREATE TABLE delivery_spots_per_product (
    product_id       BIGINT  NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    delivery_spot_id BIGINT  NOT NULL REFERENCES user_delivery_spots(id) ON DELETE CASCADE,
    active           BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (product_id, delivery_spot_id)
);

-- La PK ya indexa (product_id, ...). Index extra para el lookup inverso / cascade por spot.
CREATE INDEX idx_dspp_spot ON delivery_spots_per_product (delivery_spot_id);

-- Backfill: cada publicación existente ofrece el spot seed de su provider (active=true por default).
-- Solo aplica a productos cuyo provider recibió un spot seed en V48 (perfil completo).
INSERT INTO delivery_spots_per_product (product_id, delivery_spot_id)
SELECT p.id, s.id
FROM   products p
JOIN   user_delivery_spots s ON s.user_id = p.provider_id;
