-- users.listar es un permiso de lectura de usuarios que todos los roles operativos necesitan:
-- cada usuario se ve a sí mismo, el tesorero ve quién ha pagado, etc. La lógica de negocio
-- limita qué registros se devuelven. Un rol creado desde BBDD para gestionar solo ajustes de la
-- app (sin admin.usuarios ni users.listar) no verá datos personales.
INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permisos p
WHERE r.es_god = false
  AND p.codigo = 'users.listar'
ON CONFLICT (rol_id, permiso_id) DO NOTHING;
