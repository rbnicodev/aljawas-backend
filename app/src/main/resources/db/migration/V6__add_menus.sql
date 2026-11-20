-- ========================================
-- ALJAWAS BACKEND - MENUS
-- Version: 6.0
-- Description: Crear tabla para menús de cada local
-- Date: 2026-11-20
-- ========================================

-- ========== MENUS ==========
CREATE TABLE menus (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE RESTRICT,
    nombre VARCHAR(255) NOT NULL,
    descripcion TEXT,
    precio NUMERIC(10, 2) NOT NULL,
    disponible BOOLEAN NOT NULL DEFAULT true,
    imagen_url VARCHAR(500),
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_menu_local_nombre UNIQUE(local_id, nombre),
    CONSTRAINT chk_precio_positivo CHECK (precio > 0)
);

CREATE INDEX idx_menus_local ON menus(local_id);
CREATE INDEX idx_menus_disponible ON menus(disponible);
CREATE INDEX idx_menus_nombre ON menus(nombre);

COMMENT ON TABLE menus IS 'Menús disponibles en cada local.';
COMMENT ON COLUMN menus.disponible IS 'Si el menú está disponible para compra.';
COMMENT ON COLUMN menus.precio IS 'Precio del menú en la moneda del local (EUR).';
