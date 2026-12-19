-- ========================================
-- ALJAWAS BACKEND - ADJUNTOS
-- Version: 35.0
-- Description: Archivos subidos (fotos de tickets y facturas, imágenes del tablón). El contenido está en disco
--              (aljawas.adjuntos.directorio); aquí solo los metadatos.
-- ========================================

CREATE TABLE adjuntos (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    ambito VARCHAR(20) NOT NULL,
    nombre VARCHAR(255) NOT NULL,
    tipo_mime VARCHAR(100) NOT NULL,
    tamano INTEGER NOT NULL,
    ruta VARCHAR(500) NOT NULL UNIQUE,
    subido_por INTEGER REFERENCES usuarios(id) ON DELETE SET NULL,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_adjunto_ambito CHECK (ambito IN ('TESORERIA', 'TABLON'))
);
CREATE INDEX idx_adjuntos_local ON adjuntos(local_id);

COMMENT ON TABLE adjuntos IS 'Archivos subidos. TESORERIA: justificantes, solo los ve quien lo subió y el tesorero. TABLON: los ve todo el local.';
COMMENT ON COLUMN adjuntos.ruta IS 'Ruta relativa al directorio de adjuntos.';

ALTER TABLE movimientos ADD CONSTRAINT fk_movimientos_adjunto
    FOREIGN KEY (adjunto_id) REFERENCES adjuntos(id) ON DELETE SET NULL;
