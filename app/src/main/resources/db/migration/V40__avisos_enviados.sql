-- Avisos periódicos por email ya enviados (p. ej. el aviso mensual de deudas), para no repetirlos en el mismo periodo
CREATE TABLE avisos_enviados (
    local_id   INTEGER     NOT NULL REFERENCES locales (id) ON DELETE CASCADE,
    tipo       VARCHAR(40) NOT NULL,
    periodo    VARCHAR(20) NOT NULL,
    enviados   INTEGER     NOT NULL,
    fallidos   INTEGER     NOT NULL,
    enviado_en TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (local_id, tipo, periodo)
);
