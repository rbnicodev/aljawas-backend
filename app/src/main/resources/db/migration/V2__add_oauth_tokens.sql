-- ========================================
-- ALJAWAS BACKEND - OAUTH TOKENS
-- Version: 2.0
-- Description: Tablas para gestionar tokens OAuth y refresh tokens
-- Date: 2026-11-20
-- ========================================

-- ========== OAUTH_TOKENS (Almacenar tokens de proveedores) ==========
CREATE TABLE oauth_tokens (
    id SERIAL PRIMARY KEY,
    usuario_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    
    proveedor VARCHAR(50) NOT NULL,  -- google, facebook, apple
    proveedor_usuario_id VARCHAR(255) NOT NULL,  -- ID del usuario en el proveedor
    
    -- Tokens
    access_token TEXT NOT NULL,
    refresh_token TEXT,
    id_token TEXT,  -- Para OpenID Connect
    
    -- Información del token
    token_type VARCHAR(50) DEFAULT 'Bearer',
    expires_in INTEGER,  -- Segundos hasta expiración
    scope VARCHAR(500),
    
    -- Metadatos
    email_proveedor VARCHAR(255),  -- Email desde el proveedor (para verificación)
    nombre_proveedor VARCHAR(255),  -- Nombre desde el proveedor
    foto_url VARCHAR(500),  -- URL de foto de perfil
    
    -- Timestamps
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expira_en TIMESTAMP,  -- Calculado como creado_en + expires_in segundos
    
    CONSTRAINT uk_oauth_tokens_usuario_proveedor UNIQUE(usuario_id, proveedor),
    CONSTRAINT uk_oauth_tokens_proveedor_id UNIQUE(proveedor, proveedor_usuario_id)
);

CREATE INDEX idx_oauth_tokens_usuario_id ON oauth_tokens(usuario_id);
CREATE INDEX idx_oauth_tokens_proveedor ON oauth_tokens(proveedor);
CREATE INDEX idx_oauth_tokens_proveedor_usuario_id ON oauth_tokens(proveedor_usuario_id);
CREATE INDEX idx_oauth_tokens_expira_en ON oauth_tokens(expira_en);

COMMENT ON TABLE oauth_tokens IS 'Almacena tokens OAuth de proveedores (Google, Facebook, Apple). Se usa para refrescar el JWT interno cuando expira.';


-- ========== REFRESH_TOKENS (Para JWT interno) ==========
CREATE TABLE refresh_tokens (
    id SERIAL PRIMARY KEY,
    usuario_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    
    -- Token
    token TEXT NOT NULL UNIQUE,
    
    -- Dispositivo
    dispositivo_id VARCHAR(255) NOT NULL,
    
    -- Información
    user_agent TEXT,
    ip_address VARCHAR(45),
    
    -- Timestamps
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expira_en TIMESTAMP NOT NULL,  -- Típicamente 7 días
    ultimo_uso_en TIMESTAMP,
    est_activo BOOLEAN DEFAULT true,
    
    CONSTRAINT uk_refresh_tokens_dispositivo UNIQUE(usuario_id, dispositivo_id)
);

CREATE INDEX idx_refresh_tokens_usuario_id ON refresh_tokens(usuario_id);
CREATE INDEX idx_refresh_tokens_token ON refresh_tokens(token);
CREATE INDEX idx_refresh_tokens_expira_en ON refresh_tokens(expira_en);
CREATE INDEX idx_refresh_tokens_est_activo ON refresh_tokens(est_activo);

COMMENT ON TABLE refresh_tokens IS 'Almacena refresh tokens para JWT interno. Permite refrescar JWT sin volver a autenticarse con el proveedor OAuth.';


-- ========== SESIONES_ACTIVAS (Sesiones de usuario) ==========
CREATE TABLE sesiones_activas (
    id SERIAL PRIMARY KEY,
    usuario_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    
    -- Dispositivo
    dispositivo_id VARCHAR(255) NOT NULL UNIQUE,
    
    -- Información del dispositivo
    user_agent TEXT,
    ip_address VARCHAR(45),
    navegador VARCHAR(100),
    sistema_operativo VARCHAR(100),
    
    -- Token JWT
    ultimo_jwt_token TEXT,
    
    -- Estado
    est_activa BOOLEAN DEFAULT true,
    
    -- Timestamps
    iniciado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    ultima_actividad_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    terminado_en TIMESTAMP,
    
    CONSTRAINT uk_sesiones_activas_dispositivo UNIQUE(dispositivo_id)
);

CREATE INDEX idx_sesiones_activas_usuario_id ON sesiones_activas(usuario_id);
CREATE INDEX idx_sesiones_activas_est_activa ON sesiones_activas(est_activa);
CREATE INDEX idx_sesiones_activas_dispositivo_id ON sesiones_activas(dispositivo_id);

COMMENT ON TABLE sesiones_activas IS 'Registra sesiones activas del usuario. Permite cerrar sesión de un dispositivo específico o de todos.';

