-- ========================================
-- ALJAWAS BACKEND - APROBACIÓN DE RESERVAS DE DÍA
-- Version: 46.0
-- Description: Una reserva de día nueva queda pendiente (confirmada = false) y ocupa el día hasta que alguien con
--              reservations.aprobar la aprueba o la rechaza (con motivo; rechazar libera el día).
--              Quien tiene ese permiso reserva ya aprobado.
-- ========================================

INSERT INTO permisos (codigo, nombre, descripcion, modulo, es_sistema)
VALUES ('reservations.aprobar', 'Aprobar reservas de día',
        'Recibir el aviso de cada reserva nueva y aprobarla o rechazarla', 'reservations', true);

INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r JOIN permisos p ON p.codigo = 'reservations.aprobar'
WHERE r.nombre = 'administrador'
ON CONFLICT (rol_id, permiso_id) DO NOTHING;

ALTER TABLE reservas_day
    ADD COLUMN rechazada BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN decidida_por INTEGER REFERENCES usuarios(id) ON DELETE SET NULL,
    ADD COLUMN fecha_decision TIMESTAMP;

COMMENT ON COLUMN reservas_day.confirmada IS 'Aprobada por alguien con reservations.aprobar; mientras no, está pendiente (pero ocupa el día)';
COMMENT ON COLUMN reservas_day.rechazada IS 'Rechazada al aprobar (va con cancelada = true y el motivo en motivo_cancelacion)';

-- Las que ya existían se hicieron sin aprobación: se dan por aprobadas
UPDATE reservas_day SET confirmada = true WHERE NOT cancelada;
