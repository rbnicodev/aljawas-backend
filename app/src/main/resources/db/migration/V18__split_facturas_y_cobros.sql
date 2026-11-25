-- ========================================
-- ALJAWAS BACKEND - FACTURAS (OBLIGACIONES DE PAGO) Y COBROS
-- Version: 18.0
-- Description: Separa la obligación de pago (factura) del hecho de pagar (cobro, tabla pagos).
-- ========================================

-- ========== FACTURAS ==========
-- usuario_id NULL = factura común del local (p. ej. mensualidades); con usuario_id = factura de un usuario (p. ej. menús).
CREATE TABLE facturas (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    usuario_id INTEGER REFERENCES usuarios(id) ON DELETE RESTRICT,
    concepto VARCHAR(50) NOT NULL,
    descripcion TEXT,
    importe NUMERIC(10, 2) NOT NULL,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_factura_importe_no_negativo CHECK (importe >= 0)
);

CREATE UNIQUE INDEX uk_facturas_usuario_concepto ON facturas(local_id, usuario_id, concepto) WHERE usuario_id IS NOT NULL;
CREATE UNIQUE INDEX uk_facturas_comun_concepto ON facturas(local_id, concepto) WHERE usuario_id IS NULL;
CREATE INDEX idx_facturas_usuario ON facturas(usuario_id);

COMMENT ON TABLE facturas IS 'Obligaciones de pago. usuario_id NULL indica factura común del local.';
COMMENT ON COLUMN facturas.importe IS 'Importe total exigido en EUR. Se recalcula al cambiar las reservas que lo originan.';

-- Las facturas pendientes actuales (menús de mesa y similares) conservan su id para no romper referencias.
INSERT INTO facturas (id, local_id, usuario_id, concepto, descripcion, importe, fecha_creacion, fecha_actualizacion)
SELECT id, local_id, usuario_id, concepto, descripcion, monto, fecha_creacion, fecha_actualizacion
FROM pagos
WHERE estado = 'pendiente';

SELECT setval(pg_get_serial_sequence('facturas', 'id'), COALESCE((SELECT MAX(id) FROM facturas), 1), (SELECT COUNT(*) > 0 FROM facturas));

-- ========== RESERVAS DE MESA: FACTURA EN LUGAR DE PAGO ==========
ALTER TABLE reservas_mesa ADD COLUMN factura_id INTEGER REFERENCES facturas(id) ON DELETE SET NULL;

UPDATE reservas_mesa rm
SET factura_id = rm.pago_id
WHERE rm.pago_id IN (SELECT id FROM facturas);

CREATE INDEX idx_reservas_mesa_factura ON reservas_mesa(factura_id);
COMMENT ON COLUMN reservas_mesa.factura_id IS 'Factura de menús a la que contribuye la reserva.';

ALTER TABLE reservas_mesa DROP COLUMN pago_id;

-- ========== PAGOS: SOLO COBROS ==========
-- Un cobro puede imputarse a una factura concreta; NULL = cobro libre.
ALTER TABLE pagos ADD COLUMN factura_id INTEGER REFERENCES facturas(id) ON DELETE RESTRICT;
CREATE INDEX idx_pagos_factura ON pagos(factura_id);

-- Los cobros pendientes ya se han convertido en facturas; no deben quedar como cobros.
DELETE FROM pagos WHERE estado = 'pendiente';

DROP INDEX IF EXISTS uk_pagos_pendiente_concepto;
DROP INDEX IF EXISTS idx_pagos_estado;
ALTER TABLE pagos DROP COLUMN estado;
ALTER TABLE pagos DROP COLUMN concepto;

COMMENT ON TABLE pagos IS 'Cobros: hechos de pago realizados por los usuarios. Pueden imputarse a una factura.';
