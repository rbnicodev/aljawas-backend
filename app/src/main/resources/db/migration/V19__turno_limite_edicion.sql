-- ========== LÍMITE DE EDICIÓN POR TURNO ==========
-- NULL = usar el parámetro global mesas.horas_limite_edicion del local.
ALTER TABLE turnos_mesa
    ADD COLUMN horas_limite_edicion INTEGER NULL,
    ADD CONSTRAINT chk_turnos_mesa_horas_limite_edicion CHECK (horas_limite_edicion IS NULL OR horas_limite_edicion >= 0);

COMMENT ON COLUMN turnos_mesa.horas_limite_edicion IS 'Horas antes del inicio del turno a partir de las cuales no se puede modificar ninguna reserva. NULL = global del local.';
