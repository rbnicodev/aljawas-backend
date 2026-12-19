-- El perfil "Chef / Gestor de Menús" pasa a ser "Cuartelero": además de los platos, gestiona precios,
-- programas, turnos y las reservas de mesa de cualquiera y sin plazos (mesas.gestionar).
UPDATE roles
SET nombre = 'cuartelero',
    descripcion = 'Cuartelero: menús, precios, turnos y reservas de mesa sin plazos'
WHERE nombre = 'menus' AND es_god = false;

INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id
FROM roles r
JOIN permisos p ON p.codigo IN ('mesas.gestionar', 'reservations.listar')
WHERE r.nombre = 'cuartelero'
ON CONFLICT (rol_id, permiso_id) DO NOTHING;

UPDATE perfiles
SET nombre = 'Cuartelero',
    descripcion = 'Gestiona los menús, precios, turnos y reservas de mesa del local'
WHERE nombre = 'Chef / Gestor de Menús';
