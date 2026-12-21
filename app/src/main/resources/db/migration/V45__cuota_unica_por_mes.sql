-- Un cargo manual a un socio con la categoría Cuotas es la cuota de su mes: se marca como tal
-- (solo el primero vigente por socio y mes, para no chocar con el índice de abajo).
UPDATE movimientos m SET origen = 'CUOTA', origen_ref = to_char(m.fecha, 'YYYY-MM')
WHERE m.id IN (
    SELECT DISTINCT ON (c.local_id, c.usuario_id, to_char(c.fecha, 'YYYY-MM'), c.anulado) c.id
    FROM movimientos c
    WHERE c.tipo = 'CARGO' AND c.origen IS NULL AND c.usuario_id IS NOT NULL
      AND c.categoria_id = (SELECT id FROM categorias_contables WHERE codigo = 'CUOTAS')
      AND (c.anulado OR NOT EXISTS (SELECT 1 FROM movimientos o WHERE o.local_id = c.local_id
          AND o.usuario_id = c.usuario_id AND o.origen = 'CUOTA' AND o.origen_ref = to_char(c.fecha, 'YYYY-MM')
          AND NOT o.anulado))
    ORDER BY c.local_id, c.usuario_id, to_char(c.fecha, 'YYYY-MM'), c.anulado, c.id
);

-- Nunca dos cuotas vigentes del mismo socio y mes (las anuladas no cuentan).
CREATE UNIQUE INDEX ux_movimientos_cuota_mes ON movimientos (local_id, usuario_id, origen_ref)
    WHERE origen = 'CUOTA' AND NOT anulado;
