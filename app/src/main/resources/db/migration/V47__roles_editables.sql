-- ========================================
-- ALJAWAS BACKEND - ROLES EDITABLES POR EL LOCAL
-- Version: 47.0
-- Description: La junta edita los permisos de los roles de su local (y crea roles propios) desde la app.
--              Aquí solo se ponen descripciones claras a los roles de serie, que ahora se ven en pantalla.
-- ========================================

UPDATE roles SET descripcion = 'Reservar el local y mesas, leer el tablón, apuntar existencias y ver su cuenta'
WHERE nombre = 'usuario' AND NOT COALESCE(es_god, false);
UPDATE roles SET descripcion = 'Llevar las cuentas: cobros, gastos, cuotas y saldos'
WHERE nombre = 'tesorero' AND NOT COALESCE(es_god, false);
UPDATE roles SET descripcion = 'Publicar, editar y fijar avisos en el tablón'
WHERE nombre = 'noticias' AND NOT COALESCE(es_god, false);
UPDATE roles SET descripcion = 'Menús, precios, turnos y reservas de mesa de todos'
WHERE nombre = 'cuartelero' AND NOT COALESCE(es_god, false);
UPDATE roles SET descripcion = 'Todo: reservas, socios, perfiles, roles y ajustes del local'
WHERE nombre = 'administrador' AND NOT COALESCE(es_god, false);
