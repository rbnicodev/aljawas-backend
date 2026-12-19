-- Avisos fijados: salen arriba del tablón hasta que se desfijan.
ALTER TABLE noticias ADD COLUMN fijada BOOLEAN NOT NULL DEFAULT false;
CREATE INDEX idx_noticias_local_publicada ON noticias(local_id, publicada, fijada DESC, fecha_publicacion DESC);
