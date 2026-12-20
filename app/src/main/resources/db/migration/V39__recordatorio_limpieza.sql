-- Recordatorio por email para dejar el local limpio, recogido y con las existencias repuestas tras una reserva de día
ALTER TABLE reservas_day ADD COLUMN recordatorio_enviado_en TIMESTAMP;
