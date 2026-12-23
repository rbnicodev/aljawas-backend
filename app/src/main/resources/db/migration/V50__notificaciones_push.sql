-- Dispositivos (navegador o app en la pantalla de inicio) que han aceptado notificaciones push
CREATE TABLE push_dispositivos (
    id          SERIAL PRIMARY KEY,
    usuario_id  INTEGER       NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    endpoint    VARCHAR(1000) NOT NULL UNIQUE,
    p256dh      VARCHAR(100)  NOT NULL,
    auth        VARCHAR(40)   NOT NULL,
    silenciados VARCHAR(200)  NOT NULL DEFAULT '',
    creado_en   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    visto_en    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_push_dispositivos_usuario ON push_dispositivos (usuario_id);

COMMENT ON COLUMN push_dispositivos.endpoint IS 'Dirección que da el navegador para enviarle notificaciones; identifica al dispositivo';
COMMENT ON COLUMN push_dispositivos.silenciados IS 'Tipos apagados (TipoNotificacion), separados por comas';
