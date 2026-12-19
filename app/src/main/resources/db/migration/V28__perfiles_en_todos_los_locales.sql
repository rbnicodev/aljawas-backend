-- Hasta ahora solo LOCAL_DEMO (V1) tenía roles y perfiles: un local creado después no podía dar de alta
-- usuarios (el alta exige un perfil del local). Se siembran en los locales que no los tengan.
-- Desde esta versión el alta de un local los crea (PerfilesInicializador, mismos perfiles).

-- Roles del local, copiados de los roles globales del sistema
INSERT INTO roles (local_id, nombre, descripcion, es_sistema, es_god, activo)
SELECT l.id, g.nombre, g.descripcion, false, false, true
FROM locales l
CROSS JOIN roles g
WHERE g.local_id IS NULL AND g.es_sistema = true AND g.es_god = false
  AND NOT EXISTS (SELECT 1 FROM roles r WHERE r.local_id = l.id AND r.nombre = g.nombre);

-- Permisos de cada rol de local = los de su rol global
INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT rl.id, rp.permiso_id
FROM roles rl
JOIN roles g ON g.nombre = rl.nombre AND g.local_id IS NULL AND g.es_sistema = true AND g.es_god = false
JOIN roles_permisos rp ON rp.rol_id = g.id
WHERE rl.local_id IS NOT NULL
ON CONFLICT (rol_id, permiso_id) DO NOTHING;

-- Perfiles por defecto y sus roles
CREATE TEMPORARY TABLE perfiles_por_defecto (nombre VARCHAR(100), descripcion TEXT, rol VARCHAR(100));
INSERT INTO perfiles_por_defecto VALUES
    ('Usuario Estándar', 'Perfil básico para usuarios normales', 'usuario'),
    ('Tesorero', 'Perfil para gestionar pagos', 'usuario'),
    ('Tesorero', 'Perfil para gestionar pagos', 'tesorero'),
    ('Redactor de Noticias', 'Perfil para redactar noticias', 'usuario'),
    ('Redactor de Noticias', 'Perfil para redactar noticias', 'noticias'),
    ('Chef / Gestor de Menús', 'Perfil para gestionar menús', 'usuario'),
    ('Chef / Gestor de Menús', 'Perfil para gestionar menús', 'menus'),
    ('Administrador Local', 'Perfil de administrador del local', 'administrador');

INSERT INTO perfiles (local_id, nombre, descripcion, es_sistema, activo)
SELECT DISTINCT l.id, d.nombre, d.descripcion, true, true
FROM locales l
CROSS JOIN perfiles_por_defecto d
WHERE NOT EXISTS (SELECT 1 FROM perfiles pf WHERE pf.local_id = l.id AND pf.nombre = d.nombre);

INSERT INTO perfiles_roles (perfil_id, rol_id)
SELECT pf.id, r.id
FROM perfiles pf
JOIN perfiles_por_defecto d ON d.nombre = pf.nombre
JOIN roles r ON r.local_id = pf.local_id AND r.nombre = d.rol
ON CONFLICT (perfil_id, rol_id) DO NOTHING;

DROP TABLE perfiles_por_defecto;
