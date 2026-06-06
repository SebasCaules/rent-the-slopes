-- El horario de disponibilidad ya no vive en products: ahora es propiedad de cada pickup spot
-- (user_delivery_spots.availability_from/to). Datos de prueba, se descartan.
ALTER TABLE products DROP COLUMN IF EXISTS availability_from;
ALTER TABLE products DROP COLUMN IF EXISTS availability_to;
