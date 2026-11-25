-- ========== SUBTÍTULO Y PIE EN NOTICIAS ==========
-- Equivalentes a subtitle y footer de BoardEntry en la app original.
ALTER TABLE noticias
    ADD COLUMN subtitulo VARCHAR(255),
    ADD COLUMN pie TEXT;

COMMENT ON COLUMN noticias.subtitulo IS 'Subtítulo de la noticia (opcional).';
COMMENT ON COLUMN noticias.pie IS 'Texto de pie de la noticia (opcional).';
