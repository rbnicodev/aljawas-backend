-- ========================================
-- ALJAWAS BACKEND - DATOS DE LA ASOCIACIÓN
-- Version: 37.0
-- Description: Datos registrales del local como asociación (NIF, nº de registro, fecha de constitución),
--              que edita su administrador.
-- ========================================

ALTER TABLE locales
    ADD COLUMN nif VARCHAR(20),
    ADD COLUMN numero_registro VARCHAR(50),
    ADD COLUMN fecha_constitucion DATE;

COMMENT ON COLUMN locales.nif IS 'NIF (CIF) de la asociación.';
COMMENT ON COLUMN locales.numero_registro IS 'Número de inscripción en el registro de asociaciones.';
