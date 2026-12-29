-- Se dejan de guardar claves de acceso que nadie leía (JWT de cada sesión y tokens de Google, Facebook y Apple) y se
-- borran las que había. Las columnas se quedan, vacías, para que la versión anterior pueda volver si falla un despliegue.
UPDATE sesiones_activas SET ultimo_jwt_token = NULL WHERE ultimo_jwt_token IS NOT NULL;

ALTER TABLE oauth_tokens ALTER COLUMN access_token DROP NOT NULL;
UPDATE oauth_tokens SET access_token = NULL, refresh_token = NULL, id_token = NULL;

COMMENT ON TABLE oauth_tokens IS 'Cuentas de proveedores (Google, Facebook, Apple) vinculadas a usuarios. No se guardan sus tokens.';

-- Repetido: ux_movimientos_cuota_mes (V45) es el mismo índice único
DROP INDEX IF EXISTS uk_movimientos_cuota;
