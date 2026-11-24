-- ========================================
-- ALJAWAS BACKEND - RESERVAS DE MESA (COMIDA/CENA)
-- Version: 12
-- Description: Plantillas de turnos por local, programas anuales (fiestas),
--              turnos generados, platos por turno, reservas de mesa con
--              un registro por comensal y parámetros de aforo/precio/plazos.
-- ========================================

-- ========== PERMISOS ==========
INSERT INTO permisos (codigo, nombre, descripcion, modulo, es_sistema)
VALUES
    ('mesas.listar', 'Ver turnos de mesa', 'Permiso para consultar turnos y platos de mesa', 'mesas', true),
    ('mesas.reservar', 'Reservar mesa', 'Permiso para reservar mesa en un turno', 'mesas', true),
    ('mesas.gestionar', 'Gestionar turnos de mesa', 'Permiso para gestionar plantillas, programas, platos y reservas de cualquier usuario', 'mesas', true);

INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r, permisos p
WHERE r.nombre IN ('usuario', 'tesorero', 'noticias', 'menus', 'administrador')
AND p.codigo IN ('mesas.listar', 'mesas.reservar');

INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r, permisos p
WHERE r.nombre = 'administrador' AND p.codigo = 'mesas.gestionar';

-- ========== PLANTILLA DE TURNOS (por local) ==========
-- dias_desde_inicio es relativo al primer día del programa (p. ej. jueves = 0)
CREATE TABLE plantillas_turno_mesa (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    nombre VARCHAR(100) NOT NULL,
    orden INTEGER NOT NULL,
    dias_desde_inicio INTEGER NOT NULL,
    hora_inicio TIME NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT true,

    CONSTRAINT uk_plantilla_turno_local_orden UNIQUE(local_id, orden),
    CONSTRAINT uk_plantilla_turno_local_nombre UNIQUE(local_id, nombre),
    CONSTRAINT chk_plantilla_turno_dias CHECK (dias_desde_inicio >= 0)
);

COMMENT ON TABLE plantillas_turno_mesa IS 'Distribución base de turnos de comida/cena de cada local. Se copia a cada programa.';

-- ========== PROGRAMAS (edición anual, p. ej. fiestas locales) ==========
CREATE TABLE programas_mesa (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    nombre VARCHAR(150) NOT NULL,
    fecha_inicio DATE NOT NULL,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_programa_mesa_local_nombre UNIQUE(local_id, nombre)
);

COMMENT ON TABLE programas_mesa IS 'Edición de turnos (una semana al año). Genera los turnos concretos a partir de la plantilla.';

-- ========== TURNOS (generados desde un programa) ==========
CREATE TABLE turnos_mesa (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    programa_id INTEGER NOT NULL REFERENCES programas_mesa(id) ON DELETE CASCADE,
    plantilla_id INTEGER REFERENCES plantillas_turno_mesa(id) ON DELETE SET NULL,
    nombre VARCHAR(100) NOT NULL,
    orden INTEGER NOT NULL,
    fecha DATE NOT NULL,
    hora_inicio TIME NOT NULL,
    precio_menu_adulto NUMERIC(10, 2) NOT NULL DEFAULT 0,
    precio_menu_nino NUMERIC(10, 2) NOT NULL DEFAULT 0,

    CONSTRAINT uk_turno_mesa_programa_nombre UNIQUE(programa_id, nombre),
    CONSTRAINT chk_turno_mesa_precio_adulto CHECK (precio_menu_adulto >= 0),
    CONSTRAINT chk_turno_mesa_precio_nino CHECK (precio_menu_nino >= 0)
);

CREATE INDEX idx_turnos_mesa_local ON turnos_mesa(local_id);
CREATE INDEX idx_turnos_mesa_programa ON turnos_mesa(programa_id);

COMMENT ON TABLE turnos_mesa IS 'Turnos concretos de comida/cena con fecha y hora.';

-- ========== PLATOS (menus) POR TIPO Y TURNO ==========
-- Relación 1:1 menu-turno: cada plato pertenece a un único turno. turno_id NULL = plato de catálogo general.
ALTER TABLE menus ADD COLUMN tipo VARCHAR(20) NOT NULL DEFAULT 'principal';
ALTER TABLE menus ADD CONSTRAINT chk_menus_tipo CHECK (tipo IN ('entrante', 'principal', 'postre'));
ALTER TABLE menus ADD COLUMN turno_id INTEGER REFERENCES turnos_mesa(id) ON DELETE SET NULL;

-- El mismo plato puede existir en varios turnos, por eso la unicidad de nombre se acota a su turno.
ALTER TABLE menus DROP CONSTRAINT uk_menu_local_nombre;
CREATE UNIQUE INDEX uk_menus_local_nombre_general ON menus(local_id, nombre) WHERE turno_id IS NULL;
CREATE UNIQUE INDEX uk_menus_turno_nombre ON menus(turno_id, nombre) WHERE turno_id IS NOT NULL;
CREATE INDEX idx_menus_turno ON menus(turno_id);

COMMENT ON COLUMN menus.tipo IS 'Tipo de plato: entrante, principal o postre.';
COMMENT ON COLUMN menus.turno_id IS 'Turno al que pertenece el plato (1:1). NULL para platos sin turno.';

-- ========== PAGOS: COBRO PENDIENTE DE MESAS ==========
-- Un único pago pendiente por usuario/local y concepto; las reservas van sumando su importe.
ALTER TABLE pagos ADD COLUMN concepto VARCHAR(50) NOT NULL DEFAULT 'general';
CREATE UNIQUE INDEX uk_pagos_pendiente_concepto ON pagos(usuario_id, local_id, concepto) WHERE estado = 'pendiente';

COMMENT ON COLUMN pagos.concepto IS 'Origen del cobro (general, menus_mesa, ...).';

-- ========== RESERVAS DE MESA ==========
-- Una reserva por usuario y turno. Puede incluir uno o más comensales adultos (cada uno con su plato principal).
CREATE TABLE reservas_mesa (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    turno_id INTEGER NOT NULL REFERENCES turnos_mesa(id) ON DELETE RESTRICT,
    usuario_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE RESTRICT,
    pago_id INTEGER REFERENCES pagos(id) ON DELETE SET NULL,
    comensales INTEGER NOT NULL,
    ninos INTEGER NOT NULL DEFAULT 0,
    precio_total NUMERIC(10, 2) NOT NULL,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_reserva_mesa_turno_usuario UNIQUE(turno_id, usuario_id),
    CONSTRAINT chk_reserva_mesa_comensales CHECK (comensales >= 1),
    CONSTRAINT chk_reserva_mesa_ninos CHECK (ninos >= 0),
    CONSTRAINT chk_reserva_mesa_precio CHECK (precio_total >= 0)
);

CREATE INDEX idx_reservas_mesa_local ON reservas_mesa(local_id);
CREATE INDEX idx_reservas_mesa_turno ON reservas_mesa(turno_id);
CREATE INDEX idx_reservas_mesa_usuario ON reservas_mesa(usuario_id);
CREATE INDEX idx_reservas_mesa_pago ON reservas_mesa(pago_id);

COMMENT ON TABLE reservas_mesa IS 'Reservas de mesa por usuario y turno. comensales (adultos) cuentan para el aforo de adultos; ninos tienen aforo propio.';

-- ========== COMENSALES DE CADA RESERVA ==========
-- Cada adulto elige obligatoriamente un plato principal y opcionalmente entrante y postre.
CREATE TABLE reservas_mesa_comensales (
    id SERIAL PRIMARY KEY,
    reserva_id INTEGER NOT NULL REFERENCES reservas_mesa(id) ON DELETE CASCADE,
    orden INTEGER NOT NULL,
    entrante_menu_id INTEGER REFERENCES menus(id) ON DELETE RESTRICT,
    principal_menu_id INTEGER NOT NULL REFERENCES menus(id) ON DELETE RESTRICT,
    postre_menu_id INTEGER REFERENCES menus(id) ON DELETE RESTRICT,

    CONSTRAINT uk_reserva_mesa_comensal_orden UNIQUE(reserva_id, orden)
);

CREATE INDEX idx_reservas_mesa_comensales_reserva ON reservas_mesa_comensales(reserva_id);

COMMENT ON TABLE reservas_mesa_comensales IS 'Platos elegidos por cada comensal adulto de una reserva.';

-- ========== PARÁMETROS DE MESAS (por local) ==========
-- aforo 0 = sin límite. horas_limite_* = horas antes del inicio del turno.
INSERT INTO parametros (local_id, clave, valor, tipo, descripcion, es_sistema)
SELECT l.id, p.clave, p.valor, p.tipo, p.descripcion, false
FROM locales l
CROSS JOIN (VALUES
    ('mesas.aforo_adultos_por_turno', '40', 'integer', 'Aforo máximo de comensales adultos por turno (0 = sin límite).'),
    ('mesas.aforo_ninos_por_turno', '0', 'integer', 'Aforo máximo de niños por turno, independiente del de adultos (0 = sin límite).'),
    ('mesas.horas_limite_edicion', '24', 'integer', 'Horas antes del inicio del turno a partir de las cuales no se puede editar una reserva.'),
    ('mesas.horas_limite_borrado', '24', 'integer', 'Horas antes del inicio del turno a partir de las cuales no se puede borrar una reserva.')
) AS p(clave, valor, tipo, descripcion)
ON CONFLICT (local_id, clave) DO NOTHING;

-- ========== PLANTILLA POR DEFECTO ==========
-- Jueves cena ... hasta lunes comida. Cada local puede cambiarla.
INSERT INTO plantillas_turno_mesa (local_id, nombre, orden, dias_desde_inicio, hora_inicio)
SELECT l.id, t.nombre, t.orden, t.dias, t.hora::TIME
FROM locales l
CROSS JOIN (VALUES
    ('Jueves cena', 1, 0, '21:00'),
    ('Viernes comida', 2, 1, '14:00'),
    ('Viernes cena', 3, 1, '21:00'),
    ('Sábado comida', 4, 2, '14:00'),
    ('Sábado cena', 5, 2, '21:00'),
    ('Domingo comida', 6, 3, '14:00'),
    ('Domingo cena', 7, 3, '21:00'),
    ('Lunes comida', 8, 4, '14:00')
) AS t(nombre, orden, dias, hora);
