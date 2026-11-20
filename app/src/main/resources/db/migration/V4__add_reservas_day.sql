-- ========================================
-- ALJAWAS BACKEND - DAY RESERVATIONS
-- Version: 4.0
-- Description: Crear tabla para reservas de día
-- Date: 2026-11-20
-- ========================================

-- ========== RESERVAS_DAY (DAY RESERVATIONS) ==========
CREATE TABLE reservas_day (
    id SERIAL PRIMARY KEY,
    usuario_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE RESTRICT,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE RESTRICT,
    fecha_reserva DATE NOT NULL,
    descripcion TEXT,
    confirmada BOOLEAN NOT NULL DEFAULT false,
    cancelada BOOLEAN NOT NULL DEFAULT false,
    motivo_cancelacion VARCHAR(500),
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_reserva_day_usuario_fecha UNIQUE(usuario_id, fecha_reserva),
    CONSTRAINT chk_reserva_day_no_doble_cancel CHECK (NOT (confirmada AND cancelada))
);

CREATE INDEX idx_reservas_day_usuario ON reservas_day(usuario_id);
CREATE INDEX idx_reservas_day_local ON reservas_day(local_id);
CREATE INDEX idx_reservas_day_fecha ON reservas_day(fecha_reserva);
CREATE INDEX idx_reservas_day_cancelada ON reservas_day(cancelada);
CREATE INDEX idx_reservas_day_confirmada ON reservas_day(confirmada);

COMMENT ON TABLE reservas_day IS 'Reservas de día completo para los locales.';
COMMENT ON COLUMN reservas_day.usuario_id IS 'Usuario que hace la reserva.';
COMMENT ON COLUMN reservas_day.local_id IS 'Local donde se hace la reserva.';
COMMENT ON COLUMN reservas_day.fecha_reserva IS 'Fecha para la cual se reserva.';
COMMENT ON COLUMN reservas_day.confirmada IS 'Si la reserva ha sido confirmada por el local.';
COMMENT ON COLUMN reservas_day.cancelada IS 'Si la reserva ha sido cancelada.';
