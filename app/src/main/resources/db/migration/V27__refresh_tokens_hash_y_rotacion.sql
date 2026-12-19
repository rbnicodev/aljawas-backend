-- Refresh tokens: se guarda solo su SHA-256 (hex) y rotan en cada uso.
-- token_anterior guarda el hash del token recién rotado para detectar su reutilización (robo).
ALTER TABLE refresh_tokens ADD COLUMN token_anterior VARCHAR(64);
ALTER TABLE refresh_tokens ADD COLUMN rotado_en TIMESTAMP;

-- Los tokens existentes siguen siendo válidos: se sustituyen por su hash
UPDATE refresh_tokens SET token = encode(sha256(convert_to(token, 'UTF8')), 'hex');

CREATE INDEX idx_refresh_tokens_token_anterior ON refresh_tokens(token_anterior);
