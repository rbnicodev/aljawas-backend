-- ========================================
-- ALJAWAS BACKEND - BASE SCHEMA V1
-- Version: 1.0
-- Description: Crear tablas base para sistema multilocal genérico
-- Architecture: Usuario 1:1 Perfil 1:N Rol
-- Date: 2026-11-20
-- ========================================

-- ========== LOCALES (TENANTS) ==========
CREATE TABLE locales (
    id SERIAL PRIMARY KEY,
    codigo VARCHAR(50) NOT NULL UNIQUE,
    nombre VARCHAR(255) NOT NULL,
    descripcion TEXT,
    direccion VARCHAR(255),
    ciudad VARCHAR(100),
    provincia VARCHAR(100),
    codigo_postal VARCHAR(10),
    telefono VARCHAR(20),
    email VARCHAR(255),
    website VARCHAR(255),
    imagen_url VARCHAR(500),
    
    -- Configuración
    zona_horaria VARCHAR(50) DEFAULT 'Europe/Madrid',
    idioma_por_defecto VARCHAR(10) DEFAULT 'es',
    moneda VARCHAR(3) DEFAULT 'EUR',
    
    -- Estado
    activo BOOLEAN DEFAULT true,
    
    -- Auditoría
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_locales_codigo UNIQUE(codigo)
);

CREATE INDEX idx_locales_activo ON locales(activo);
CREATE INDEX idx_locales_ciudad ON locales(ciudad);

COMMENT ON TABLE locales IS 'Tabla de locales/establecimientos. Cada local es una instancia independiente del sistema.';


-- ========== ROLES (SIN USUARIO ASIGNADO DIRECTO) ==========
-- Los roles se asignan a través de PERFILES
CREATE TABLE roles (
    id SERIAL PRIMARY KEY,
    local_id INTEGER REFERENCES locales(id) ON DELETE CASCADE,  -- NULL = rol global del sistema
    nombre VARCHAR(100) NOT NULL,
    descripcion TEXT,
    
    -- Propiedades especiales
    es_sistema BOOLEAN DEFAULT false,  -- Roles del sistema no pueden eliminarse
    es_god BOOLEAN DEFAULT false,       -- God: acceso total a todos los locales
    
    -- Estado
    activo BOOLEAN DEFAULT true,
    
    -- Auditoría
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_roles_local_id ON roles(local_id);
CREATE INDEX idx_roles_es_sistema ON roles(es_sistema);
CREATE INDEX idx_roles_es_god ON roles(es_god);
CREATE INDEX idx_roles_activo ON roles(activo);
CREATE UNIQUE INDEX idx_uk_roles_nombre_per_local ON roles(local_id, nombre) WHERE local_id IS NOT NULL;

COMMENT ON TABLE roles IS 'Roles: Administrador, Tesorero, Noticias, Menús, Usuario. Los roles globales tienen local_id=NULL. Los roles de god tienen es_god=true.';


-- ========== PERMISOS (Tabla Global) ==========
CREATE TABLE permisos (
    id SERIAL PRIMARY KEY,
    codigo VARCHAR(100) NOT NULL UNIQUE,
    nombre VARCHAR(255) NOT NULL,
    descripcion TEXT,
    modulo VARCHAR(50) NOT NULL,  -- auth, users, reservations, menus, news, payments, admin, etc.
    
    -- Propiedades
    es_sistema BOOLEAN DEFAULT false,  -- Permisos del sistema
    
    -- Auditoría
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_permisos_codigo UNIQUE(codigo)
);

CREATE INDEX idx_permisos_modulo ON permisos(modulo);
CREATE INDEX idx_permisos_es_sistema ON permisos(es_sistema);

COMMENT ON TABLE permisos IS 'Tabla de permisos disponibles en el sistema. Es global, no específica de cada local.';


-- ========== ROLES_PERMISOS (Many-to-Many) ==========
CREATE TABLE roles_permisos (
    id SERIAL PRIMARY KEY,
    rol_id INTEGER NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permiso_id INTEGER NOT NULL REFERENCES permisos(id) ON DELETE CASCADE,
    
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_roles_permisos UNIQUE(rol_id, permiso_id)
);

CREATE INDEX idx_roles_permisos_rol_id ON roles_permisos(rol_id);
CREATE INDEX idx_roles_permisos_permiso_id ON roles_permisos(permiso_id);

COMMENT ON TABLE roles_permisos IS 'Tabla de asociación entre roles y permisos (relación N:M).';


-- ========== PERFILES ==========
-- Un perfil puede tener múltiples roles
CREATE TABLE perfiles (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    nombre VARCHAR(100) NOT NULL,
    descripcion TEXT,
    
    -- Propiedades especiales
    es_sistema BOOLEAN DEFAULT false,  -- Perfiles del sistema no pueden eliminarse
    
    -- Estado
    activo BOOLEAN DEFAULT true,
    
    -- Auditoría
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_perfiles_local_nombre UNIQUE(local_id, nombre)
);

CREATE INDEX idx_perfiles_local_id ON perfiles(local_id);
CREATE INDEX idx_perfiles_es_sistema ON perfiles(es_sistema);
CREATE INDEX idx_perfiles_activo ON perfiles(activo);

COMMENT ON TABLE perfiles IS 'Perfiles: combinaciones de roles que pueden ser asignados a usuarios.';


-- ========== PERFILES_ROLES (Many-to-Many) ==========
CREATE TABLE perfiles_roles (
    id SERIAL PRIMARY KEY,
    perfil_id INTEGER NOT NULL REFERENCES perfiles(id) ON DELETE CASCADE,
    rol_id INTEGER NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_perfiles_roles UNIQUE(perfil_id, rol_id)
);

CREATE INDEX idx_perfiles_roles_perfil_id ON perfiles_roles(perfil_id);
CREATE INDEX idx_perfiles_roles_rol_id ON perfiles_roles(rol_id);

COMMENT ON TABLE perfiles_roles IS 'Tabla de asociación entre perfiles y roles (relación N:M).';


-- ========== USUARIOS ==========
-- Usuario 1:1 Perfil (aunque un usuario puede tener solo 1 perfil)
CREATE TABLE usuarios (
    id SERIAL PRIMARY KEY,
    local_id INTEGER REFERENCES locales(id) ON DELETE CASCADE,  -- NULL = usuario god
    nombre_usuario VARCHAR(100) NOT NULL UNIQUE,
    email VARCHAR(255) NOT NULL UNIQUE,
    nombre_completo VARCHAR(255),
    
    -- Contraseña (hasheada)
    contrasena_hash VARCHAR(255),
    
    -- Perfil (1:1)
    perfil_id INTEGER REFERENCES perfiles(id) ON DELETE SET NULL,
    
    -- Propiedades
    es_god BOOLEAN DEFAULT false,  -- God: acceso total a todos los locales
    requiere_cambio_contraseña BOOLEAN DEFAULT false,
    ultimo_acceso TIMESTAMP,
    intentos_fallidos_login INTEGER DEFAULT 0,
    
    -- Estado
    activo BOOLEAN DEFAULT true,
    bloqueado BOOLEAN DEFAULT false,
    
    -- Auditoría
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT chk_local_o_god CHECK (
        (es_god = true AND local_id IS NULL) OR
        (es_god = false AND local_id IS NOT NULL)
    )
);

CREATE INDEX idx_usuarios_local_id ON usuarios(local_id);
CREATE INDEX idx_usuarios_email ON usuarios(email);
CREATE INDEX idx_usuarios_es_god ON usuarios(es_god);
CREATE INDEX idx_usuarios_activo ON usuarios(activo);
CREATE INDEX idx_usuarios_bloqueado ON usuarios(bloqueado);

COMMENT ON TABLE usuarios IS 'Usuarios del sistema. Cada usuario (excepto god) pertenece a exactamente 1 local y tiene 1 perfil.';


-- ========== PARÁMETROS GENERALES ==========
CREATE TABLE parametros (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    clave VARCHAR(100) NOT NULL,
    valor TEXT NOT NULL,
    tipo VARCHAR(50) DEFAULT 'string',  -- string, integer, boolean, decimal, json
    descripcion TEXT,
    
    -- Propiedades
    es_sistema BOOLEAN DEFAULT false,  -- Parámetros del sistema no pueden modificarse
    
    -- Auditoría
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_parametros_local_clave UNIQUE(local_id, clave)
);

CREATE INDEX idx_parametros_local_id ON parametros(local_id);
CREATE INDEX idx_parametros_clave ON parametros(clave);

COMMENT ON TABLE parametros IS 'Tabla de parámetros de configuración específicos de cada local.';


-- ========== AUDITORÍA DE CAMBIOS ==========
CREATE TABLE auditoria (
    id SERIAL PRIMARY KEY,
    local_id INTEGER REFERENCES locales(id) ON DELETE CASCADE,
    usuario_id INTEGER REFERENCES usuarios(id) ON DELETE SET NULL,
    
    entidad VARCHAR(100) NOT NULL,
    entidad_id INTEGER,
    accion VARCHAR(20) NOT NULL,  -- CREATE, READ, UPDATE, DELETE
    
    -- Detalles del cambio
    cambios_anteriores JSONB,
    cambios_nuevos JSONB,
    
    ip_address VARCHAR(45),
    user_agent TEXT,
    
    -- Auditoría
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_auditoria_timestamp UNIQUE(creado_en, usuario_id, entidad)
);

CREATE INDEX idx_auditoria_local_id ON auditoria(local_id);
CREATE INDEX idx_auditoria_usuario_id ON auditoria(usuario_id);
CREATE INDEX idx_auditoria_entidad ON auditoria(entidad);
CREATE INDEX idx_auditoria_accion ON auditoria(accion);
CREATE INDEX idx_auditoria_creado_en ON auditoria(creado_en);

COMMENT ON TABLE auditoria IS 'Tabla de auditoría. Registra todos los cambios realizados en el sistema.';


-- ========== LOGS DE APLICACIÓN ==========
CREATE TABLE logs_aplicacion (
    id SERIAL PRIMARY KEY,
    local_id INTEGER REFERENCES locales(id) ON DELETE CASCADE,
    usuario_id INTEGER REFERENCES usuarios(id) ON DELETE SET NULL,
    
    nivel VARCHAR(20) NOT NULL,  -- DEBUG, INFO, WARN, ERROR
    modulo VARCHAR(100),
    mensaje TEXT NOT NULL,
    
    -- Detalles técnicos
    excepcion TEXT,
    stack_trace TEXT,
    
    ip_address VARCHAR(45),
    
    -- Auditoría
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_logs_local_id ON logs_aplicacion(local_id);
CREATE INDEX idx_logs_usuario_id ON logs_aplicacion(usuario_id);
CREATE INDEX idx_logs_nivel ON logs_aplicacion(nivel);
CREATE INDEX idx_logs_modulo ON logs_aplicacion(modulo);
CREATE INDEX idx_logs_creado_en ON logs_aplicacion(creado_en);

COMMENT ON TABLE logs_aplicacion IS 'Tabla de logs de la aplicación para debugging y monitoreo.';


-- ========== INSERTAR DATOS INICIALES ==========

-- 1. Insertar local de demostración
INSERT INTO locales (codigo, nombre, descripcion, ciudad, provincia, activo)
VALUES (
    'LOCAL_DEMO',
    'Local Demostración',
    'Local de prueba del sistema',
    'Madrid',
    'Madrid',
    true
);

-- 2. Insertar roles del sistema
INSERT INTO roles (nombre, descripcion, es_sistema, es_god, activo)
VALUES
    ('god', 'Administrador global del sistema', true, true, true),
    ('usuario', 'Usuario básico (reservas, consultas)', true, false, true),
    ('tesorero', 'Acceso a pagos y finanzas', true, false, true),
    ('noticias', 'Acceso a gestión de noticias', true, false, true),
    ('menus', 'Acceso a gestión de menús', true, false, true),
    ('administrador', 'Administrador del local (acceso total a su local)', true, false, true);

-- 3. Insertar roles específicos del local
INSERT INTO roles (local_id, nombre, descripcion, es_sistema, activo)
SELECT l.id, 'usuario', 'Usuario básico del local', false, true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

INSERT INTO roles (local_id, nombre, descripcion, es_sistema, activo)
SELECT l.id, 'tesorero', 'Tesorero del local', false, true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

INSERT INTO roles (local_id, nombre, descripcion, es_sistema, activo)
SELECT l.id, 'noticias', 'Gestor de noticias del local', false, true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

INSERT INTO roles (local_id, nombre, descripcion, es_sistema, activo)
SELECT l.id, 'menus', 'Gestor de menús del local', false, true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

INSERT INTO roles (local_id, nombre, descripcion, es_sistema, activo)
SELECT l.id, 'administrador', 'Administrador del local', false, true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

-- 4. Insertar permisos del sistema
INSERT INTO permisos (codigo, nombre, descripcion, modulo, es_sistema)
VALUES
    -- Auth
    ('auth.login', 'Acceder al sistema', 'Permiso para autenticarse', 'auth', true),
    ('auth.logout', 'Salir del sistema', 'Permiso para cerrar sesión', 'auth', true),
    
    -- Usuarios
    ('users.listar', 'Listar usuarios', 'Permiso para listar usuarios', 'users', true),
    ('users.crear', 'Crear usuarios', 'Permiso para crear nuevos usuarios', 'users', true),
    ('users.editar', 'Editar usuarios', 'Permiso para editar usuarios existentes', 'users', true),
    ('users.eliminar', 'Eliminar usuarios', 'Permiso para eliminar usuarios', 'users', true),
    
    -- Reservas
    ('reservations.listar', 'Listar reservas', 'Permiso para listar reservas', 'reservations', true),
    ('reservations.crear', 'Crear reservas', 'Permiso para crear nuevas reservas', 'reservations', true),
    ('reservations.editar', 'Editar reservas', 'Permiso para editar reservas existentes', 'reservations', true),
    ('reservations.cancelar', 'Cancelar reservas', 'Permiso para cancelar reservas', 'reservations', true),
    ('reservations.leer_todas', 'Leer todas las reservas', 'Permiso para ver reservas de otros usuarios', 'reservations', true),
    
    -- Menús
    ('menus.listar', 'Listar menús', 'Permiso para listar menús', 'menus', true),
    ('menus.crear', 'Crear menús', 'Permiso para crear nuevos menús', 'menus', true),
    ('menus.editar', 'Editar menús', 'Permiso para editar menús existentes', 'menus', true),
    ('menus.eliminar', 'Eliminar menús', 'Permiso para eliminar menús', 'menus', true),
    
    -- Noticias
    ('news.listar', 'Listar noticias', 'Permiso para listar noticias', 'news', true),
    ('news.crear', 'Crear noticias', 'Permiso para crear nuevas noticias', 'news', true),
    ('news.editar', 'Editar noticias', 'Permiso para editar noticias existentes', 'news', true),
    ('news.eliminar', 'Eliminar noticias', 'Permiso para eliminar noticias', 'news', true),
    
    -- Pagos
    ('payments.listar', 'Listar pagos', 'Permiso para listar pagos', 'payments', true),
    ('payments.procesar', 'Procesar pagos', 'Permiso para procesar pagos', 'payments', true),
    ('payments.reembolso', 'Realizar reembolsos', 'Permiso para reembolsar pagos', 'payments', true),
    
    -- Admin
    ('admin.parametros', 'Editar parámetros', 'Permiso para editar parámetros del sistema', 'admin', true),
    ('admin.usuarios', 'Gestionar usuarios', 'Permiso para gestionar usuarios del local', 'admin', true),
    ('admin.perfiles', 'Gestionar perfiles', 'Permiso para crear/editar perfiles del local', 'admin', true),
    ('admin.auditoria', 'Ver auditoría', 'Permiso para ver logs de auditoría', 'admin', true);

-- 5. Asignar permisos a rol "usuario"
INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r, permisos p
WHERE r.nombre = 'usuario' AND r.es_sistema = true
AND p.codigo IN ('auth.login', 'auth.logout', 'reservations.listar', 'reservations.crear', 'menus.listar', 'news.listar');

-- 6. Asignar permisos a rol "tesorero"
INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r, permisos p
WHERE r.nombre = 'tesorero' AND r.es_sistema = true
AND p.codigo IN ('auth.login', 'auth.logout', 'reservations.listar', 'payments.listar', 'payments.procesar', 'payments.reembolso');

-- 7. Asignar permisos a rol "noticias"
INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r, permisos p
WHERE r.nombre = 'noticias' AND r.es_sistema = true
AND p.codigo IN ('auth.login', 'auth.logout', 'news.listar', 'news.crear', 'news.editar', 'news.eliminar');

-- 8. Asignar permisos a rol "menus"
INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r, permisos p
WHERE r.nombre = 'menus' AND r.es_sistema = true
AND p.codigo IN ('auth.login', 'auth.logout', 'menus.listar', 'menus.crear', 'menus.editar', 'menus.eliminar');

-- 9. Asignar permisos a rol "administrador"
INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r, permisos p
WHERE r.nombre = 'administrador' AND r.es_sistema = true;

-- 10. Crear perfiles del local
INSERT INTO perfiles (local_id, nombre, descripcion, es_sistema, activo)
SELECT l.id, 'Usuario Estándar', 'Perfil básico para usuarios normales', true, true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

INSERT INTO perfiles (local_id, nombre, descripcion, es_sistema, activo)
SELECT l.id, 'Tesorero', 'Perfil para gestionar pagos', true, true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

INSERT INTO perfiles (local_id, nombre, descripcion, es_sistema, activo)
SELECT l.id, 'Redactor de Noticias', 'Perfil para redactar noticias', true, true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

INSERT INTO perfiles (local_id, nombre, descripcion, es_sistema, activo)
SELECT l.id, 'Chef / Gestor de Menús', 'Perfil para gestionar menús', true, true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

INSERT INTO perfiles (local_id, nombre, descripcion, es_sistema, activo)
SELECT l.id, 'Administrador Local', 'Perfil de administrador del local', true, true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

-- 11. Asignar roles a perfiles
-- Usuario Estándar = rol usuario
INSERT INTO perfiles_roles (perfil_id, rol_id)
SELECT pf.id, r.id FROM perfiles pf, roles r, locales l
WHERE pf.nombre = 'Usuario Estándar' AND r.nombre = 'usuario' 
AND r.local_id = l.id AND l.codigo = 'LOCAL_DEMO' AND pf.local_id = l.id;

-- Tesorero = rol usuario + tesorero
INSERT INTO perfiles_roles (perfil_id, rol_id)
SELECT pf.id, r.id FROM perfiles pf, roles r, locales l
WHERE pf.nombre = 'Tesorero' AND r.nombre IN ('usuario', 'tesorero')
AND r.local_id = l.id AND l.codigo = 'LOCAL_DEMO' AND pf.local_id = l.id;

-- Redactor de Noticias = rol usuario + noticias
INSERT INTO perfiles_roles (perfil_id, rol_id)
SELECT pf.id, r.id FROM perfiles pf, roles r, locales l
WHERE pf.nombre = 'Redactor de Noticias' AND r.nombre IN ('usuario', 'noticias')
AND r.local_id = l.id AND l.codigo = 'LOCAL_DEMO' AND pf.local_id = l.id;

-- Chef / Gestor de Menús = rol usuario + menus
INSERT INTO perfiles_roles (perfil_id, rol_id)
SELECT pf.id, r.id FROM perfiles pf, roles r, locales l
WHERE pf.nombre = 'Chef / Gestor de Menús' AND r.nombre IN ('usuario', 'menus')
AND r.local_id = l.id AND l.codigo = 'LOCAL_DEMO' AND pf.local_id = l.id;

-- Administrador Local = rol administrador
INSERT INTO perfiles_roles (perfil_id, rol_id)
SELECT pf.id, r.id FROM perfiles pf, roles r, locales l
WHERE pf.nombre = 'Administrador Local' AND r.nombre = 'administrador'
AND r.local_id = l.id AND l.codigo = 'LOCAL_DEMO' AND pf.local_id = l.id;

-- 12. Crear usuarios de demostración
INSERT INTO usuarios (local_id, nombre_usuario, email, nombre_completo, perfil_id, es_god, activo)
SELECT l.id, 'admin', 'admin@aljawas.local', 'Administrador Local', pf.id, false, true
FROM locales l, perfiles pf
WHERE l.codigo = 'LOCAL_DEMO' AND pf.nombre = 'Administrador Local' AND pf.local_id = l.id;

INSERT INTO usuarios (local_id, nombre_usuario, email, nombre_completo, perfil_id, es_god, activo)
SELECT l.id, 'usuario', 'usuario@aljawas.local', 'Usuario Estándar', pf.id, false, true
FROM locales l, perfiles pf
WHERE l.codigo = 'LOCAL_DEMO' AND pf.nombre = 'Usuario Estándar' AND pf.local_id = l.id;

INSERT INTO usuarios (local_id, nombre_usuario, email, nombre_completo, perfil_id, es_god, activo)
SELECT l.id, 'tesorero', 'tesorero@aljawas.local', 'Tesorero', pf.id, false, true
FROM locales l, perfiles pf
WHERE l.codigo = 'LOCAL_DEMO' AND pf.nombre = 'Tesorero' AND pf.local_id = l.id;

-- 13. Crear usuario god
INSERT INTO usuarios (local_id, nombre_usuario, email, nombre_completo, es_god, activo)
VALUES (NULL, 'god', 'god@aljawas.local', 'Administrador Global', true, true);

-- 14. Insertar parámetros generales del sistema
INSERT INTO parametros (local_id, clave, valor, tipo, descripcion, es_sistema)
SELECT l.id, 'CAPACIDAD_MAXIMA_RESERVAS', '100', 'integer', 'Capacidad máxima de reservas simultáneas', true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

INSERT INTO parametros (local_id, clave, valor, tipo, descripcion, es_sistema)
SELECT l.id, 'DURACION_MINIMA_RESERVA_MINUTOS', '15', 'integer', 'Duración mínima de una reserva en minutos', true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

INSERT INTO parametros (local_id, clave, valor, tipo, descripcion, es_sistema)
SELECT l.id, 'ANTICIPACION_MAXIMA_DIAS', '90', 'integer', 'Días de anticipación máxima para reservar', true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';

INSERT INTO parametros (local_id, clave, valor, tipo, descripcion, es_sistema)
SELECT l.id, 'MONEDA_DEFECTO', 'EUR', 'string', 'Moneda por defecto para el local', true
FROM locales l WHERE l.codigo = 'LOCAL_DEMO';
