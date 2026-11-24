-- La entidad Usuario mapea fecha_actualizacion, columna que V1 no creó
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS fecha_actualizacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
