-- ABONO: lo contrario de un cargo. Rebaja lo que debe el socio y resta ingreso de su categoría (sobrante de una
-- derrama, descuento, cargo equivocado...). Como el cargo, no mueve dinero de ninguna cuenta.
ALTER TABLE movimientos DROP CONSTRAINT chk_movimiento_tipo;
ALTER TABLE movimientos ADD CONSTRAINT chk_movimiento_tipo CHECK (tipo IN
    ('INGRESO', 'GASTO', 'TRASPASO', 'CARGO', 'ABONO', 'COBRO', 'GASTO_SOCIO', 'PAGO_SOCIO'));

ALTER TABLE movimientos DROP CONSTRAINT chk_movimiento_forma;
ALTER TABLE movimientos ADD CONSTRAINT chk_movimiento_forma CHECK (
    (tipo IN ('INGRESO', 'GASTO') AND cuenta_id IS NOT NULL AND categoria_id IS NOT NULL
        AND cuenta_destino_id IS NULL AND usuario_id IS NULL)
    OR (tipo = 'TRASPASO' AND cuenta_id IS NOT NULL AND cuenta_destino_id IS NOT NULL
        AND cuenta_id <> cuenta_destino_id AND categoria_id IS NULL AND usuario_id IS NULL)
    OR (tipo IN ('CARGO', 'ABONO') AND usuario_id IS NOT NULL AND categoria_id IS NOT NULL
        AND cuenta_id IS NULL AND cuenta_destino_id IS NULL)
    OR (tipo IN ('COBRO', 'PAGO_SOCIO') AND usuario_id IS NOT NULL AND cuenta_id IS NOT NULL
        AND categoria_id IS NULL AND cuenta_destino_id IS NULL)
    OR (tipo = 'GASTO_SOCIO' AND usuario_id IS NOT NULL AND cuenta_id IS NULL AND cuenta_destino_id IS NULL
        AND (categoria_id IS NOT NULL OR estado <> 'CONFIRMADO'))
);
