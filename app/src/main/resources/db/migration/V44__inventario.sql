-- ========================================
-- ALJAWAS BACKEND - INVENTARIO DE EXISTENCIAS
-- Version: 44.0
-- Description: Catálogo de productos del local con existencias. Los socios apuntan lo que gastan y lo que reponen;
--              si el producto tiene precio, lo gastado se les carga y al reponerlo se les anula el cargo. Lo repuesto
--              de más solo suma existencias. Tesorería y administración gestionan el catálogo, compras y recuentos.
-- ========================================

-- ========== PERMISOS ==========
INSERT INTO permisos (codigo, nombre, descripcion, modulo, es_sistema)
VALUES
    ('inventario.usar', 'Gastar y reponer existencias', 'Ver el inventario y apuntar lo que se gasta o se repone', 'inventario', true),
    ('inventario.gestionar', 'Gestionar el inventario', 'Productos, precios, compras, recuentos y movimientos de cualquier socio', 'inventario', true);

INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r JOIN permisos p ON p.codigo = 'inventario.usar'
WHERE r.nombre IN ('usuario', 'tesorero', 'noticias', 'cuartelero', 'administrador')
ON CONFLICT (rol_id, permiso_id) DO NOTHING;

INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r JOIN permisos p ON p.codigo = 'inventario.gestionar'
WHERE r.nombre IN ('tesorero', 'administrador')
ON CONFLICT (rol_id, permiso_id) DO NOTHING;

-- ========== CATEGORÍA CONTABLE DEL CONSUMO ==========
INSERT INTO categorias_contables (codigo, nombre, tipo, orden)
VALUES ('CONSUMICIONES', 'Consumo de existencias', 'INGRESO', 35);

-- ========== PRODUCTOS ==========
CREATE TABLE productos_inventario (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    nombre VARCHAR(100) NOT NULL,
    unidad VARCHAR(30) NOT NULL DEFAULT 'unidad',
    grupo VARCHAR(50),
    precio NUMERIC(10,2),
    stock INTEGER NOT NULL DEFAULT 0,
    stock_minimo INTEGER,
    activo BOOLEAN NOT NULL DEFAULT true,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_producto_precio CHECK (precio IS NULL OR precio > 0),
    CONSTRAINT chk_producto_minimo CHECK (stock_minimo IS NULL OR stock_minimo >= 0)
);
CREATE UNIQUE INDEX uk_producto_local_nombre ON productos_inventario(local_id, lower(nombre));

COMMENT ON TABLE productos_inventario IS 'Existencias del local. Sin precio solo se controla la cantidad; con precio, gastar genera deuda.';
COMMENT ON COLUMN productos_inventario.stock IS 'Existencias según lo apuntado. Puede quedar negativo hasta el siguiente recuento.';

-- ========== MOVIMIENTOS DE EXISTENCIAS ==========
CREATE TABLE movimientos_inventario (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    producto_id INTEGER NOT NULL REFERENCES productos_inventario(id) ON DELETE CASCADE,
    tipo VARCHAR(15) NOT NULL,
    cantidad INTEGER NOT NULL,
    variacion INTEGER NOT NULL,
    stock_resultante INTEGER NOT NULL,
    usuario_id INTEGER REFERENCES usuarios(id) ON DELETE SET NULL,
    registrado_por INTEGER REFERENCES usuarios(id) ON DELETE SET NULL,
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    precio_unitario NUMERIC(10,2),
    pendiente INTEGER NOT NULL DEFAULT 0,
    movimiento_tesoreria_id INTEGER REFERENCES movimientos(id) ON DELETE SET NULL,
    nota VARCHAR(255),
    anulado BOOLEAN NOT NULL DEFAULT false,
    anulado_por INTEGER REFERENCES usuarios(id) ON DELETE SET NULL,
    fecha_anulacion TIMESTAMP,

    CONSTRAINT chk_mov_inventario_tipo CHECK (tipo IN ('CONSUMO', 'REPOSICION', 'COMPRA', 'RECUENTO')),
    CONSTRAINT chk_mov_inventario_cantidad CHECK (cantidad >= 0),
    CONSTRAINT chk_mov_inventario_pendiente CHECK (pendiente >= 0 AND pendiente <= cantidad)
);
CREATE INDEX idx_mov_inventario_producto ON movimientos_inventario(producto_id, fecha DESC);
CREATE INDEX idx_mov_inventario_pendientes ON movimientos_inventario(usuario_id, producto_id) WHERE pendiente > 0;

COMMENT ON TABLE movimientos_inventario IS 'Historial de existencias. CONSUMO y REPOSICION los apunta un socio; COMPRA y RECUENTO, quien gestiona.';
COMMENT ON COLUMN movimientos_inventario.cantidad IS 'Unidades gastadas, repuestas o compradas; en RECUENTO, las contadas.';
COMMENT ON COLUMN movimientos_inventario.variacion IS 'Efecto en las existencias (negativo al gastar).';
COMMENT ON COLUMN movimientos_inventario.pendiente IS 'CONSUMO con precio: unidades aún sin reponer, que son las que se le cargan.';
COMMENT ON COLUMN movimientos_inventario.movimiento_tesoreria_id IS 'COMPRA: el gasto apuntado en tesorería, si lo hay.';

-- Qué consumos cubrió cada reposición, para poder deshacerla
CREATE TABLE reposiciones_inventario (
    reposicion_id INTEGER NOT NULL REFERENCES movimientos_inventario(id) ON DELETE CASCADE,
    consumo_id INTEGER NOT NULL REFERENCES movimientos_inventario(id) ON DELETE CASCADE,
    unidades INTEGER NOT NULL CHECK (unidades > 0),
    PRIMARY KEY (reposicion_id, consumo_id)
);

COMMENT ON COLUMN movimientos.origen IS 'Quién lo generó automáticamente: CUOTA (origen_ref = AAAA-MM), MENU_MESA (origen_ref = id de la reserva), GASTO_FIJO (origen_ref = <id del gasto fijo>:AAAA-MM) o INVENTARIO (origen_ref = id del consumo).';
