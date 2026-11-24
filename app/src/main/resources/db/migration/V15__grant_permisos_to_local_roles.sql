-- V1 creó los roles por local (local_id NOT NULL, es_sistema=false) pero no les asignó permisos.
-- Copiamos a cada rol de local los permisos de su equivalente global (mismo nombre, local_id NULL).
INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT rl.id, rg_perm.permiso_id
FROM roles rl
JOIN roles rg ON rg.nombre = rl.nombre
             AND rg.local_id IS NULL
             AND rg.es_sistema = true
             AND rg.es_god = false
JOIN roles_permisos rg_perm ON rg_perm.rol_id = rg.id
WHERE rl.local_id IS NOT NULL
ON CONFLICT (rol_id, permiso_id) DO NOTHING;
