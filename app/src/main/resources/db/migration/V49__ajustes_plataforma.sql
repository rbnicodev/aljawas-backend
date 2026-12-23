-- Configuración común que cambia el usuario god desde la app: ajustes de toda la plataforma (claves aljawas.*) y
-- valores con los que nacen los parámetros de los locales nuevos (misma clave que en la tabla parametros).
-- Solo hay fila para lo que se aparta del valor de fábrica.
CREATE TABLE ajustes_plataforma (
    clave          VARCHAR(100) PRIMARY KEY,
    valor          TEXT         NOT NULL,
    actualizado_en TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE ajustes_plataforma IS 'Valores cambiados por el god respecto a los de fábrica (application.properties y ParametrosPorDefecto).';

-- La auditoría de lo que hace el god se guarda en la tabla auditoria (V1, sin uso hasta ahora) con esta entidad
CREATE INDEX idx_auditoria_plataforma ON auditoria (id DESC) WHERE entidad = 'plataforma';
