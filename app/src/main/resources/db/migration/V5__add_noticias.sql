-- ========================================
-- ALJAWAS BACKEND - NEWS/BULLETIN
-- Version: 5.0
-- Description: Crear tabla para noticias/tablón
-- Date: 2026-11-20
-- ========================================

-- ========== NOTICIAS (NEWS/BULLETIN BOARD) ==========
CREATE TABLE noticias (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE RESTRICT,
    titulo VARCHAR(255) NOT NULL,
    contenido TEXT NOT NULL,
    autor_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE RESTRICT,
    imagen_url VARCHAR(500),
    publicada BOOLEAN NOT NULL DEFAULT false,
    fecha_publicacion TIMESTAMP,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_noticias_local ON noticias(local_id);
CREATE INDEX idx_noticias_publicada ON noticias(publicada);
CREATE INDEX idx_noticias_fecha_pub ON noticias(fecha_publicacion);
CREATE INDEX idx_noticias_autor ON noticias(autor_id);

COMMENT ON TABLE noticias IS 'Tablón de noticias para cada local.';
COMMENT ON COLUMN noticias.publicada IS 'Si la noticia está visible públicamente.';
COMMENT ON COLUMN noticias.fecha_publicacion IS 'Fecha en la que se publica la noticia.';
