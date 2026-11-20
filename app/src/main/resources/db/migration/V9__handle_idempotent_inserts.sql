-- Migration V9: Idempotent insert handling
-- This migration ensures that if V1 had conflicts, they are resolved gracefully
-- without failing the entire migration process

-- If flyway_schema_history shows that we're trying to insert duplicate roles,
-- this means the database already has data. This is OK - we can continue.

-- Note: This is a placeholder migration that documents the issue
-- The actual fix is to make sure the database starts clean or handles duplicates

-- Ensure we have all system roles that V1 should have created
-- If they already exist (from a previous failed migration), this won't duplicate them

-- Check if the basic roles exist
DO $$ 
BEGIN
    -- These will silently do nothing if roles already exist
    -- because V1 now has ON CONFLICT DO NOTHING
    
    IF NOT EXISTS (SELECT 1 FROM roles WHERE nombre = 'god' AND local_id IS NULL) THEN
        INSERT INTO roles (nombre, descripcion, es_sistema, es_god, activo)
        VALUES ('god', 'Administrador global del sistema', true, true, true);
    END IF;
    
    IF NOT EXISTS (SELECT 1 FROM roles WHERE nombre = 'usuario' AND local_id IS NULL) THEN
        INSERT INTO roles (nombre, descripcion, es_sistema, es_god, activo)
        VALUES ('usuario', 'Usuario básico (reservas, consultas)', true, false, true);
    END IF;
    
    IF NOT EXISTS (SELECT 1 FROM roles WHERE nombre = 'tesorero' AND local_id IS NULL) THEN
        INSERT INTO roles (nombre, descripcion, es_sistema, es_god, activo)
        VALUES ('tesorero', 'Acceso a pagos y finanzas', true, false, true);
    END IF;
    
    IF NOT EXISTS (SELECT 1 FROM roles WHERE nombre = 'noticias' AND local_id IS NULL) THEN
        INSERT INTO roles (nombre, descripcion, es_sistema, es_god, activo)
        VALUES ('noticias', 'Acceso a gestión de noticias', true, false, true);
    END IF;
    
    IF NOT EXISTS (SELECT 1 FROM roles WHERE nombre = 'menus' AND local_id IS NULL) THEN
        INSERT INTO roles (nombre, descripcion, es_sistema, es_god, activo)
        VALUES ('menus', 'Acceso a gestión de menús', true, false, true);
    END IF;
    
    IF NOT EXISTS (SELECT 1 FROM roles WHERE nombre = 'administrador' AND local_id IS NULL) THEN
        INSERT INTO roles (nombre, descripcion, es_sistema, es_god, activo)
        VALUES ('administrador', 'Administrador del local (acceso total a su local)', true, false, true);
    END IF;

    RAISE NOTICE 'System roles verified';
END $$;
