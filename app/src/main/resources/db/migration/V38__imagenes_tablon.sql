-- ========================================
-- ALJAWAS BACKEND - FOTOS EN EL TABLÓN
-- Version: 38.0
-- Description: Una noticia puede llevar varias fotos (adjuntos del ámbito TABLON), en orden. La primera es la
--              portada en el listado.
-- ========================================

CREATE TABLE noticia_imagenes (
    noticia_id INTEGER NOT NULL REFERENCES noticias(id) ON DELETE CASCADE,
    orden INTEGER NOT NULL,
    adjunto_id INTEGER NOT NULL REFERENCES adjuntos(id) ON DELETE CASCADE,
    PRIMARY KEY (noticia_id, orden)
);
CREATE INDEX idx_noticia_imagenes_adjunto ON noticia_imagenes(adjunto_id);

COMMENT ON TABLE noticia_imagenes IS 'Fotos de cada noticia del tablón, en orden (0 = portada).';
