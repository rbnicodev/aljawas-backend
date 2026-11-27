-- ========================================
-- ALJAWAS BACKEND - TOOLTIP DE PARÁMETROS
-- Version: 22
-- Description: La columna descripcion de parametros pasa a llamarse tooltip.
-- ========================================

ALTER TABLE parametros RENAME COLUMN descripcion TO tooltip;

COMMENT ON COLUMN parametros.tooltip IS 'Texto de ayuda del parámetro, definido en parametros.properties.';
