-- Bloqueo temporal tras demasiados intentos fallidos de login.
-- `bloqueado` pasa a ser solo el bloqueo manual de un administrador. Hasta ahora solo lo activaba
-- el bloqueo automático por intentos (sin caducidad), así que esos bloqueos se levantan aquí.
ALTER TABLE usuarios ADD COLUMN bloqueado_hasta TIMESTAMP;

UPDATE usuarios SET bloqueado = false, intentos_fallidos_login = 0 WHERE bloqueado = true;
