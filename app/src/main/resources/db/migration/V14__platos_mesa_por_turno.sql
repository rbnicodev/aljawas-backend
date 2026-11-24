-- ========== REVERTIR PLATOS DE TURNO EN MENUS ==========
-- El menú de un turno no es un plato de catálogo: se modela en platos_mesa.
-- Los platos de turno creados en V12 solo existen en desarrollo y ninguna reserva los referencia.
DELETE FROM menus WHERE turno_id IS NOT NULL;

ALTER TABLE menus DROP COLUMN turno_id;
ALTER TABLE menus DROP CONSTRAINT chk_menus_tipo;
ALTER TABLE menus DROP COLUMN tipo;
ALTER TABLE menus ADD CONSTRAINT uk_menu_local_nombre UNIQUE (local_id, nombre);

ALTER TABLE menus DROP CONSTRAINT chk_precio_no_negativo;
ALTER TABLE menus ADD CONSTRAINT chk_precio_positivo CHECK (precio > 0);

-- ========== MENÚ DE CADA TURNO (1:1) ==========
-- Como Menu/Price en la app original: un menú por turno con su precio de adulto y de niño.
CREATE TABLE menus_mesa (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    turno_id INTEGER NOT NULL REFERENCES turnos_mesa(id) ON DELETE CASCADE,
    precio_adulto NUMERIC(10, 2) NOT NULL DEFAULT 0,
    precio_nino NUMERIC(10, 2) NOT NULL DEFAULT 0,

    CONSTRAINT uk_menu_mesa_turno UNIQUE (turno_id),
    CONSTRAINT chk_menu_mesa_precio_adulto CHECK (precio_adulto >= 0),
    CONSTRAINT chk_menu_mesa_precio_nino CHECK (precio_nino >= 0)
);

CREATE INDEX idx_menus_mesa_local ON menus_mesa(local_id);

COMMENT ON TABLE menus_mesa IS 'Menú de un turno con precio por menú de adulto y de niño.';

-- Los precios que estaban en turnos_mesa pasan a su menú
INSERT INTO menus_mesa (local_id, turno_id, precio_adulto, precio_nino)
SELECT local_id, id, precio_menu_adulto, precio_menu_nino FROM turnos_mesa;

ALTER TABLE turnos_mesa DROP COLUMN precio_menu_adulto;
ALTER TABLE turnos_mesa DROP COLUMN precio_menu_nino;

-- ========== PLATOS DE CADA MENÚ ==========
-- Entrantes, principales y postres ofertados. Entrante y postre son opcionales; el principal es obligatorio.
CREATE TABLE platos_mesa (
    id SERIAL PRIMARY KEY,
    menu_id INTEGER NOT NULL REFERENCES menus_mesa(id) ON DELETE CASCADE,
    tipo VARCHAR(20) NOT NULL,
    nombre VARCHAR(255) NOT NULL,
    descripcion TEXT,
    disponible BOOLEAN NOT NULL DEFAULT true,

    CONSTRAINT chk_plato_mesa_tipo CHECK (tipo IN ('entrante', 'principal', 'postre')),
    CONSTRAINT uk_plato_mesa_menu_nombre UNIQUE (menu_id, nombre)
);

CREATE INDEX idx_platos_mesa_menu ON platos_mesa(menu_id);

COMMENT ON TABLE platos_mesa IS 'Platos ofertados en el menú de un turno (entrante, principal o postre).';

-- ========== COMENSALES DE CADA RESERVA (PLATOS ELEGIDOS) ==========
-- Tabla creada en V12 apuntando a menus: se recrea apuntando a platos_mesa (está vacía en desarrollo).
DROP TABLE reservas_mesa_comensales;

CREATE TABLE reservas_mesa_comensales (
    id SERIAL PRIMARY KEY,
    reserva_id INTEGER NOT NULL REFERENCES reservas_mesa(id) ON DELETE CASCADE,
    orden INTEGER NOT NULL,
    entrante_plato_id INTEGER REFERENCES platos_mesa(id) ON DELETE RESTRICT,
    principal_plato_id INTEGER NOT NULL REFERENCES platos_mesa(id) ON DELETE RESTRICT,
    postre_plato_id INTEGER REFERENCES platos_mesa(id) ON DELETE RESTRICT,

    CONSTRAINT uk_reserva_mesa_comensal_orden UNIQUE(reserva_id, orden)
);

CREATE INDEX idx_reservas_mesa_comensales_reserva ON reservas_mesa_comensales(reserva_id);

COMMENT ON TABLE reservas_mesa_comensales IS 'Platos elegidos por cada comensal adulto de una reserva.';
