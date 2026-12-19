-- El hash de local se descarta: el local se obtiene del JWT del usuario, no de la URL
ALTER TABLE locales DROP CONSTRAINT uk_locales_hash;
ALTER TABLE locales DROP COLUMN hash;
