-- Días comunes: días que la gestión del local reserva para todos (fiestas, reuniones...).
-- No se pueden reservar como día propio.
CREATE TABLE dias_comunes (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    fecha DATE NOT NULL,
    titulo VARCHAR(120) NOT NULL,
    creado_por INTEGER REFERENCES usuarios(id) ON DELETE SET NULL,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_dias_comunes_local_fecha UNIQUE (local_id, fecha)
);

COMMENT ON TABLE dias_comunes IS 'Días del local que no se pueden reservar (fiestas, reuniones...).';
