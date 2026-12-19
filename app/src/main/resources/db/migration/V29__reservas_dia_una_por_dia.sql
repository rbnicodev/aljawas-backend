-- Reservas de día: un único día reservado por local (entre las no canceladas).
-- La restricción anterior (usuario, fecha) contaba también las canceladas, así que cancelar y volver a
-- reservar el mismo día fallaba; además no impedía que dos socios reservaran el mismo día.
ALTER TABLE reservas_day DROP CONSTRAINT IF EXISTS uk_reserva_day_usuario_fecha;

CREATE UNIQUE INDEX uk_reservas_day_local_fecha_activa
    ON reservas_day (local_id, fecha_reserva)
    WHERE NOT cancelada;
