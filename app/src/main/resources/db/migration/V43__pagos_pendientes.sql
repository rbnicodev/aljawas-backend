-- Gastos fijos del local: cada mes generan una obligación (lo que se debe al casero, a la compañía...), no un gasto.
-- El gasto real se apunta al pagarla, con la cuenta, fecha e importe reales; así las cuentas reflejan el dinero
-- que hay de verdad y lo que se debe se ve aparte (en contabilidad, acreedores pendientes de pago).
-- Los domiciliados (pago_automatico) siguen apuntándose directamente como gasto.
ALTER TABLE gastos_fijos ADD COLUMN pago_automatico BOOLEAN NOT NULL DEFAULT false;
COMMENT ON COLUMN gastos_fijos.pago_automatico IS 'Domiciliado: se apunta el gasto directamente, sin pasar por pago pendiente';

CREATE TABLE pagos_pendientes (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    gasto_fijo_id INTEGER REFERENCES gastos_fijos(id) ON DELETE SET NULL,
    periodo VARCHAR(7) NOT NULL,
    fecha DATE NOT NULL,
    concepto VARCHAR(255) NOT NULL,
    importe NUMERIC(12, 2) NOT NULL,
    categoria_id INTEGER NOT NULL REFERENCES categorias_contables(id) ON DELETE RESTRICT,
    cuenta_id INTEGER REFERENCES cuentas_tesoreria(id) ON DELETE SET NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    movimiento_id INTEGER REFERENCES movimientos(id) ON DELETE SET NULL,
    resuelto_por INTEGER REFERENCES usuarios(id) ON DELETE SET NULL,
    fecha_resolucion TIMESTAMP,
    motivo VARCHAR(255),
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_pago_pendiente_importe CHECK (importe > 0),
    CONSTRAINT chk_pago_pendiente_estado CHECK (estado IN ('PENDIENTE', 'PAGADO', 'DESCARTADO'))
);

CREATE INDEX idx_pagos_pendientes_local ON pagos_pendientes(local_id, estado);
CREATE UNIQUE INDEX uk_pagos_pendientes_mes ON pagos_pendientes(gasto_fijo_id, periodo) WHERE gasto_fijo_id IS NOT NULL;

COMMENT ON COLUMN pagos_pendientes.fecha IS 'Cuándo tocaba pagarlo';
COMMENT ON COLUMN pagos_pendientes.cuenta_id IS 'Cuenta sugerida para pagarlo (la del gasto fijo)';
COMMENT ON COLUMN pagos_pendientes.movimiento_id IS 'Gasto apuntado al pagarlo';
