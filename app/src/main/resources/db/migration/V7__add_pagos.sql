-- ========================================
-- ALJAWAS BACKEND - PAYMENTS/PAGOS
-- Version: 7.0
-- Description: Crear tabla para pagos/transacciones de usuarios
-- Date: 2026-11-20
-- ========================================

-- ========== PAGOS (PAYMENTS) ==========
CREATE TABLE pagos (
    id SERIAL PRIMARY KEY,
    usuario_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE RESTRICT,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE RESTRICT,
    monto NUMERIC(10, 2) NOT NULL,
    descripcion TEXT,
    metodo_pago VARCHAR(100),
    referencia VARCHAR(255),
    estado VARCHAR(50) NOT NULL DEFAULT 'completado',
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT chk_monto_positivo CHECK (monto > 0),
    CONSTRAINT chk_estado_valido CHECK (estado IN ('completado', 'pendiente', 'rechazado'))
);

CREATE INDEX idx_pagos_usuario ON pagos(usuario_id);
CREATE INDEX idx_pagos_local ON pagos(local_id);
CREATE INDEX idx_pagos_estado ON pagos(estado);
CREATE INDEX idx_pagos_fecha ON pagos(fecha_creacion);

COMMENT ON TABLE pagos IS 'Registro de todos los pagos realizados por los usuarios.';
COMMENT ON COLUMN pagos.monto IS 'Cantidad pagada en EUR.';
COMMENT ON COLUMN pagos.metodo_pago IS 'Método utilizado (efectivo, tarjeta, transferencia, etc).';
COMMENT ON COLUMN pagos.estado IS 'Estado actual del pago.';
