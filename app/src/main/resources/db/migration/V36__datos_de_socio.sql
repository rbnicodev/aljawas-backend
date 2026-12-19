-- ========================================
-- ALJAWAS BACKEND - DATOS DE SOCIO
-- Version: 36.0
-- Description: Datos del libro de socios de la asociación: número de socio, fechas de alta y baja, DNI,
--              domicilio, teléfono y fecha de nacimiento. "nombre" pasa a ser el nombre y apellidos del socio.
-- ========================================

-- nombre deja de ser un "nombre de usuario" único: se entra con el email y dos socios pueden llamarse igual
ALTER TABLE usuarios DROP CONSTRAINT IF EXISTS usuarios_nombre_usuario_key;
ALTER TABLE usuarios DROP CONSTRAINT IF EXISTS usuarios_nombre_key;

-- nombre_completo se unifica en nombre
UPDATE usuarios SET nombre = nombre_completo WHERE nombre_completo IS NOT NULL AND btrim(nombre_completo) <> '';
ALTER TABLE usuarios DROP COLUMN nombre_completo;

ALTER TABLE usuarios
    ADD COLUMN numero_socio INTEGER,
    ADD COLUMN telefono VARCHAR(30),
    ADD COLUMN dni VARCHAR(20),
    ADD COLUMN direccion VARCHAR(255),
    ADD COLUMN codigo_postal VARCHAR(10),
    ADD COLUMN localidad VARCHAR(100),
    ADD COLUMN provincia VARCHAR(100),
    ADD COLUMN fecha_nacimiento DATE,
    ADD COLUMN fecha_alta DATE,
    ADD COLUMN fecha_baja DATE;

-- Números de socio correlativos por local, por antigüedad
UPDATE usuarios u SET numero_socio = n.numero
FROM (SELECT id, ROW_NUMBER() OVER (PARTITION BY local_id ORDER BY fecha_creacion, id) AS numero
      FROM usuarios WHERE local_id IS NOT NULL) n
WHERE u.id = n.id;

UPDATE usuarios SET fecha_alta = fecha_creacion::date WHERE local_id IS NOT NULL;
UPDATE usuarios SET fecha_baja = fecha_actualizacion::date WHERE local_id IS NOT NULL AND NOT activo;

CREATE UNIQUE INDEX uk_usuarios_numero_socio ON usuarios(local_id, numero_socio) WHERE numero_socio IS NOT NULL;
CREATE UNIQUE INDEX uk_usuarios_dni ON usuarios(local_id, dni) WHERE dni IS NOT NULL;

COMMENT ON COLUMN usuarios.nombre IS 'Nombre y apellidos del socio.';
COMMENT ON COLUMN usuarios.numero_socio IS 'Número de socio, único en el local.';
COMMENT ON COLUMN usuarios.fecha_baja IS 'Se rellena al dar de baja (activo = false) y se borra al readmitir.';
