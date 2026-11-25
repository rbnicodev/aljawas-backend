-- ========================================
-- ALJAWAS BACKEND - FACTURAS HISTÓRICAS DE MENÚS
-- Version: 21.0
-- Description: Agrupa los cobros de menús anteriores a V18 en una factura histórica por usuario y local.
-- ========================================

ALTER TABLE facturas ADD COLUMN historica BOOLEAN NOT NULL DEFAULT FALSE;
COMMENT ON COLUMN facturas.historica IS 'Factura creada a partir de cobros de menús anteriores a las facturas. No la gestiona la reserva.';

-- Concepto distinto de menus_mesa para no chocar con uk_facturas_usuario_concepto ni con la sincronización de reservas.
INSERT INTO facturas (local_id, usuario_id, concepto, descripcion, importe, historica, fecha_creacion, fecha_actualizacion)
SELECT local_id, usuario_id, 'menus_mesa_historico', 'Menús de mesas anteriores a las facturas', SUM(monto), TRUE,
       MIN(fecha_creacion), MAX(fecha_actualizacion)
FROM pagos
WHERE factura_id IS NULL
  AND usuario_id IS NOT NULL
  AND descripcion = 'Menús de mesas (turnos)'
GROUP BY local_id, usuario_id;

UPDATE pagos p
SET factura_id = f.id
FROM facturas f
WHERE f.historica
  AND f.local_id = p.local_id
  AND f.usuario_id = p.usuario_id
  AND p.factura_id IS NULL
  AND p.usuario_id IS NOT NULL
  AND p.descripcion = 'Menús de mesas (turnos)';
