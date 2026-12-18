-- Enlaces de un solo uso para establecer (alta) o recuperar (olvido) la contraseña.
-- Solo se guarda el hash SHA-256 del token; el token en claro viaja únicamente por email.
CREATE TABLE tokens_contrasena (
    id SERIAL PRIMARY KEY,
    usuario_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expira_en TIMESTAMP NOT NULL,
    usado_en TIMESTAMP,
    creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_tokens_contrasena_usuario ON tokens_contrasena(usuario_id);
