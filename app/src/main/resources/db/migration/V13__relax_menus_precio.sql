-- El precio de reserva de mesa es por menú de turno (turnos_mesa.precio_menu_*).
-- Los platos pueden tener precio 0 (p. ej. todos a 0 salvo el principal).
ALTER TABLE menus DROP CONSTRAINT chk_precio_positivo;
ALTER TABLE menus ADD CONSTRAINT chk_precio_no_negativo CHECK (precio >= 0);
