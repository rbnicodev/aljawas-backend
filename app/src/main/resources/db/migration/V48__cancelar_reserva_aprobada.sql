-- Una reserva aprobada (confirmada) se puede cancelar después: la regla de V4 que lo impedía es de cuando
-- nada se confirmaba y ahora hace fallar la cancelación de cualquier reserva aprobada.
ALTER TABLE reservas_day DROP CONSTRAINT IF EXISTS chk_reserva_day_no_doble_cancel;
