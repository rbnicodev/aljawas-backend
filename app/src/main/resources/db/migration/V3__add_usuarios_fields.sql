-- ========================================
-- ALJAWAS BACKEND - USUARIOS UPDATE V3
-- Version: 3.0
-- Description: Agregar campos de foto y actualizar tabla usuarios
-- Date: 2026-11-20
-- ========================================

-- Agregar columnas faltantes si no existen
ALTER TABLE usuarios
ADD COLUMN IF NOT EXISTS foto_url VARCHAR(500);

ALTER TABLE usuarios
RENAME COLUMN nombre_usuario TO nombre;

-- Agregar índice para búsquedas frecuentes
CREATE INDEX IF NOT EXISTS idx_usuarios_email ON usuarios(email);
CREATE INDEX IF NOT EXISTS idx_usuarios_local_id ON usuarios(local_id);
CREATE INDEX IF NOT EXISTS idx_usuarios_es_god ON usuarios(es_god);
CREATE INDEX IF NOT EXISTS idx_usuarios_activo ON usuarios(activo);

COMMENT ON COLUMN usuarios.foto_url IS 'URL de la foto de perfil del usuario (desde OAuth)';

-- ========== INSERTAR USUARIO DE DEMOSTRACIÓN OAUTH ==========
-- Insertar un usuario de demostración para testing
INSERT INTO usuarios (local_id, nombre, email, nombre_completo, foto_url, es_god, activo)
SELECT l.id, 'demo_oauth', 'demo.oauth@aljawas.local', 'Usuario OAuth Demo', 
       'https://lh3.googleusercontent.com/a/default-user', false, true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO'
ON CONFLICT (email) DO NOTHING;
