-- Cuándo se avisó de que el turno está a punto de cerrar el plazo para apuntarse (una sola vez por turno)
ALTER TABLE turnos_mesa ADD COLUMN aviso_plazo_en TIMESTAMP;

COMMENT ON COLUMN turnos_mesa.aviso_plazo_en IS 'Notificación de últimas horas enviada; se borra si el turno cambia de día u hora';
