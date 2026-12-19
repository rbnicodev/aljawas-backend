-- ========================================
-- ALJAWAS BACKEND - TESORERÍA
-- Version: 34.0
-- Description: Contabilidad de la asociación. Sustituye a facturas y cobros (pagos) por un libro de
--              movimientos con cuentas de dinero, categorías de ingreso/gasto y la cuenta de cada socio.
-- ========================================

-- ========== CUENTAS DE DINERO ==========
-- Caja, bancos... Su saldo es saldo_inicial más los movimientos que la tocan.
CREATE TABLE cuentas_tesoreria (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    nombre VARCHAR(100) NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    saldo_inicial NUMERIC(12, 2) NOT NULL DEFAULT 0,
    activa BOOLEAN NOT NULL DEFAULT true,
    orden INTEGER NOT NULL DEFAULT 0,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_cuenta_tipo CHECK (tipo IN ('CAJA', 'BANCO', 'OTRA'))
);
CREATE UNIQUE INDEX uk_cuentas_tesoreria_nombre ON cuentas_tesoreria(local_id, lower(nombre));

COMMENT ON TABLE cuentas_tesoreria IS 'Dónde está el dinero de la asociación (caja de efectivo, cuentas bancarias...).';

INSERT INTO cuentas_tesoreria (local_id, nombre, tipo) SELECT id, 'Caja', 'CAJA' FROM locales;

-- ========== CATEGORÍAS ==========
-- local_id NULL = categoría común a todos los locales; codigo identifica las que usa el sistema.
CREATE TABLE categorias_contables (
    id SERIAL PRIMARY KEY,
    local_id INTEGER REFERENCES locales(id) ON DELETE CASCADE,
    codigo VARCHAR(30) UNIQUE,
    nombre VARCHAR(100) NOT NULL,
    tipo VARCHAR(10) NOT NULL,
    activa BOOLEAN NOT NULL DEFAULT true,
    orden INTEGER NOT NULL DEFAULT 0,

    CONSTRAINT chk_categoria_tipo CHECK (tipo IN ('INGRESO', 'GASTO'))
);
CREATE INDEX idx_categorias_local ON categorias_contables(local_id);

COMMENT ON TABLE categorias_contables IS 'Categorías de ingresos y gastos para el resultado del ejercicio.';

INSERT INTO categorias_contables (codigo, nombre, tipo, orden) VALUES
    ('CUOTAS', 'Cuotas de socios', 'INGRESO', 10),
    ('APORTACIONES', 'Aportaciones extraordinarias', 'INGRESO', 20),
    ('COMIDAS', 'Comidas y cenas', 'INGRESO', 30),
    ('DONACIONES', 'Donaciones y subvenciones', 'INGRESO', 40),
    ('LOTERIA', 'Lotería y rifas', 'INGRESO', 50),
    ('OTROS_INGRESOS', 'Otros ingresos', 'INGRESO', 90),
    ('ALQUILER', 'Alquiler', 'GASTO', 10),
    ('SUMINISTROS', 'Luz, agua, gas e internet', 'GASTO', 20),
    ('COMIDA_BEBIDA', 'Comida y bebida', 'GASTO', 30),
    ('MANTENIMIENTO', 'Mantenimiento y reparaciones', 'GASTO', 40),
    ('MATERIAL', 'Material y equipamiento', 'GASTO', 50),
    ('FIESTAS', 'Fiestas y actividades', 'GASTO', 60),
    ('SEGUROS', 'Seguros', 'GASTO', 70),
    ('IMPUESTOS', 'Impuestos y tasas', 'GASTO', 80),
    ('BANCO', 'Comisiones bancarias', 'GASTO', 85),
    ('OTROS_GASTOS', 'Otros gastos', 'GASTO', 90);

-- ========== MOVIMIENTOS ==========
-- Libro único. Según el tipo, el movimiento afecta a una cuenta de dinero, al resultado (categoría) y/o a la
-- cuenta de un socio (positivo = lo que el socio debe):
--   INGRESO      cuenta +, resultado ingreso
--   GASTO        cuenta -, resultado gasto
--   TRASPASO     cuenta -, cuenta_destino +
--   CARGO        socio +, resultado ingreso       (cuotas, aportaciones, menús)
--   COBRO        cuenta +, socio -                (el socio paga)
--   GASTO_SOCIO  socio -, resultado gasto         (gasto adelantado por un socio; requiere aprobación)
--   PAGO_SOCIO   cuenta -, socio +                (se devuelve dinero al socio)
-- Los movimientos no se borran ni se editan: se anulan.
CREATE TABLE movimientos (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    tipo VARCHAR(20) NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'CONFIRMADO',
    fecha DATE NOT NULL,
    concepto VARCHAR(255) NOT NULL,
    notas TEXT,
    importe NUMERIC(12, 2) NOT NULL,
    categoria_id INTEGER REFERENCES categorias_contables(id) ON DELETE RESTRICT,
    cuenta_id INTEGER REFERENCES cuentas_tesoreria(id) ON DELETE RESTRICT,
    cuenta_destino_id INTEGER REFERENCES cuentas_tesoreria(id) ON DELETE RESTRICT,
    usuario_id INTEGER REFERENCES usuarios(id) ON DELETE RESTRICT,
    origen VARCHAR(20),
    origen_ref VARCHAR(50),
    lote VARCHAR(36),
    adjunto_id INTEGER,
    registrado_por INTEGER REFERENCES usuarios(id) ON DELETE SET NULL,
    fecha_registro TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revisado_por INTEGER REFERENCES usuarios(id) ON DELETE SET NULL,
    fecha_revision TIMESTAMP,
    motivo_rechazo VARCHAR(255),
    anulado BOOLEAN NOT NULL DEFAULT false,
    anulado_por INTEGER REFERENCES usuarios(id) ON DELETE SET NULL,
    fecha_anulacion TIMESTAMP,
    motivo_anulacion VARCHAR(255),

    CONSTRAINT chk_movimiento_tipo CHECK (tipo IN
        ('INGRESO', 'GASTO', 'TRASPASO', 'CARGO', 'COBRO', 'GASTO_SOCIO', 'PAGO_SOCIO')),
    CONSTRAINT chk_movimiento_estado CHECK (estado IN ('PENDIENTE', 'CONFIRMADO', 'RECHAZADO')),
    CONSTRAINT chk_movimiento_importe CHECK (importe > 0),
    CONSTRAINT chk_movimiento_pendiente CHECK (estado = 'CONFIRMADO' OR tipo = 'GASTO_SOCIO'),
    CONSTRAINT chk_movimiento_forma CHECK (
        (tipo IN ('INGRESO', 'GASTO') AND cuenta_id IS NOT NULL AND categoria_id IS NOT NULL
            AND cuenta_destino_id IS NULL AND usuario_id IS NULL)
        OR (tipo = 'TRASPASO' AND cuenta_id IS NOT NULL AND cuenta_destino_id IS NOT NULL
            AND cuenta_id <> cuenta_destino_id AND categoria_id IS NULL AND usuario_id IS NULL)
        OR (tipo = 'CARGO' AND usuario_id IS NOT NULL AND categoria_id IS NOT NULL
            AND cuenta_id IS NULL AND cuenta_destino_id IS NULL)
        OR (tipo IN ('COBRO', 'PAGO_SOCIO') AND usuario_id IS NOT NULL AND cuenta_id IS NOT NULL
            AND categoria_id IS NULL AND cuenta_destino_id IS NULL)
        OR (tipo = 'GASTO_SOCIO' AND usuario_id IS NOT NULL AND cuenta_id IS NULL AND cuenta_destino_id IS NULL
            AND (categoria_id IS NOT NULL OR estado <> 'CONFIRMADO'))
    )
);

CREATE INDEX idx_movimientos_local_fecha ON movimientos(local_id, fecha DESC, id DESC);
CREATE INDEX idx_movimientos_usuario ON movimientos(usuario_id, fecha DESC);
CREATE INDEX idx_movimientos_cuenta ON movimientos(cuenta_id);
CREATE INDEX idx_movimientos_cuenta_destino ON movimientos(cuenta_destino_id);
CREATE INDEX idx_movimientos_origen ON movimientos(origen, origen_ref);
CREATE INDEX idx_movimientos_lote ON movimientos(lote);
-- Una cuota por socio y mes
CREATE UNIQUE INDEX uk_movimientos_cuota ON movimientos(local_id, usuario_id, origen_ref)
    WHERE origen = 'CUOTA' AND NOT anulado;

COMMENT ON TABLE movimientos IS 'Libro de movimientos de la tesorería. No se borran: se anulan.';
COMMENT ON COLUMN movimientos.origen IS 'Quién lo generó automáticamente: CUOTA (origen_ref = AAAA-MM) o MENU_MESA (origen_ref = id de la reserva).';
COMMENT ON COLUMN movimientos.lote IS 'Agrupa los cargos creados a la vez para varios socios.';

-- ========== SOCIOS EXENTOS DE CUOTA ==========
ALTER TABLE usuarios ADD COLUMN exento_cuota BOOLEAN NOT NULL DEFAULT false;
COMMENT ON COLUMN usuarios.exento_cuota IS 'No se le genera la cuota mensual (socio de honor, menor...).';

-- ========== MIGRACIÓN DE FACTURAS Y COBROS ==========
-- Cada reserva de mesa con importe pasa a ser un cargo de menú, y cada cobro un COBRO en la caja.
INSERT INTO movimientos (local_id, tipo, fecha, concepto, importe, categoria_id, usuario_id, origen, origen_ref)
SELECT r.local_id, 'CARGO', t.fecha, 'Menú · ' || t.nombre, r.precio_total,
       (SELECT id FROM categorias_contables WHERE codigo = 'COMIDAS'), r.usuario_id, 'MENU_MESA', r.id::text
FROM reservas_mesa r JOIN turnos_mesa t ON t.id = r.turno_id
WHERE r.precio_total > 0;

INSERT INTO movimientos (local_id, tipo, fecha, concepto, importe, cuenta_id, usuario_id, fecha_registro)
SELECT p.local_id, 'COBRO', p.fecha_creacion::date, COALESCE(NULLIF(p.descripcion, ''), 'Pago'), p.monto,
       (SELECT c.id FROM cuentas_tesoreria c WHERE c.local_id = p.local_id ORDER BY c.id LIMIT 1),
       p.usuario_id, p.fecha_creacion
FROM pagos p;

ALTER TABLE reservas_mesa DROP COLUMN factura_id;
DROP TABLE pagos;
DROP TABLE facturas;

-- ========== PARÁMETRO DE CUOTA ==========
-- Lo siembra ParametrosInicializador (tesoreria.cuota_mensual, 0 = sin cuotas).
