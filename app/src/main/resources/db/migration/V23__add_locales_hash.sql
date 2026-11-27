-- Hash opaco por local para identificar el local en las URLs del frontend (/{hash}/...)
ALTER TABLE locales ADD COLUMN hash VARCHAR(32);

UPDATE locales SET hash = REPLACE(gen_random_uuid()::text, '-', '') WHERE hash IS NULL;

ALTER TABLE locales ALTER COLUMN hash SET NOT NULL;
ALTER TABLE locales ADD CONSTRAINT uk_locales_hash UNIQUE (hash);
