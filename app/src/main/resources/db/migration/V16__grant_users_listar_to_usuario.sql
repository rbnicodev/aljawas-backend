-- El rol usuario necesita users.listar; la lógica de negocio limita la respuesta al propio usuario
-- salvo que el llamante tenga admin.usuarios (o sea god).
INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permisos p
WHERE r.nombre = 'usuario'
  AND r.es_god = false
  AND p.codigo = 'users.listar'
ON CONFLICT (rol_id, permiso_id) DO NOTHING;
