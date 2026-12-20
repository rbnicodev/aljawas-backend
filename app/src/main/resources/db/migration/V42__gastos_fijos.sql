-- Gastos que se repiten cada mes (internet, alquiler, luz con cuota fija...). Los paga un socio de su bolsillo
-- (se le abona como gasto de socio ya aprobado) o el local desde una de sus cuentas (gasto normal).
-- Cada mes, a partir del día indicado, el servidor apunta el movimiento con origen GASTO_FIJO y
-- origen_ref = '<id>:<AAAA-MM>'; si ya existe (aunque se anulase) no lo repite.
CREATE TABLE gastos_fijos (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    concepto VARCHAR(200) NOT NULL,
    importe NUMERIC(12, 2) NOT NULL,
    categoria_id INTEGER NOT NULL REFERENCES categorias_contables(id) ON DELETE RESTRICT,
    usuario_id INTEGER REFERENCES usuarios(id) ON DELETE CASCADE,
    cuenta_id INTEGER REFERENCES cuentas_tesoreria(id) ON DELETE RESTRICT,
    dia SMALLINT NOT NULL,
    desde DATE NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT true,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_gasto_fijo_importe CHECK (importe > 0),
    CONSTRAINT chk_gasto_fijo_dia CHECK (dia BETWEEN 1 AND 31),
    CONSTRAINT chk_gasto_fijo_pagador CHECK ((usuario_id IS NULL) <> (cuenta_id IS NULL))
);

CREATE INDEX idx_gastos_fijos_local ON gastos_fijos(local_id);

COMMENT ON COLUMN gastos_fijos.usuario_id IS 'Socio que lo paga de su bolsillo (o cuenta_id si lo paga el local)';
COMMENT ON COLUMN gastos_fijos.dia IS 'Día del mes en que se apunta; si el mes es más corto, el último día';
COMMENT ON COLUMN gastos_fijos.desde IS 'Primer mes que se apunta (día 1 de ese mes)';

COMMENT ON COLUMN movimientos.origen IS 'Quién lo generó automáticamente: CUOTA (origen_ref = AAAA-MM), MENU_MESA (origen_ref = id de la reserva) o GASTO_FIJO (origen_ref = <id del gasto fijo>:AAAA-MM).';
