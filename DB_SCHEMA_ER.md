# 🗂️ Diagrama Entidad-Relación (ER) - Base de Datos Aljawas v1

```
┌────────────────────────────────────────────────────────────────────────────┐
│                                                                            │
│               DIAGRAMA ENTIDAD-RELACIÓN - ALJAWAS BACKEND                 │
│                    Sistema Multi-Local de Establecimientos                │
│                                                                            │
│                    Modelo: Usuario 1:1 Perfil 1:N Rol                    │
│                                                                            │
└────────────────────────────────────────────────────────────────────────────┘


                                   ┌──────────────┐
                                   │   LOCALES    │
                                   ├──────────────┤
                                   │* id          │
                                   │  codigo      │
                                   │  nombre      │
                                   │  direccion   │
                                   │  ciudad      │
                                   │  activo      │
                                   │  creado_en   │
                                   └──────┬───────┘
                                          │ 1
        ┌─────────────────────────────────┼─────────────────────────────────┐
        │                                 │                                 │
        │                             N   │  N                          N   │
        │                                 │                                 │
        │         ┌───────────────────────▼──────────────────┐              │
        │         │  USUARIOS (Usuario 1:1 Perfil)          │              │
        │         ├─────────────────────────────────────────┤              │
        │         │* id                                      │              │
        │         │  local_id (FK) → locales (NULL=god)     │              │
        │         │  nombre_usuario                          │              │
        │         │  email                                   │              │
        │         │  nombre_completo                         │              │
        │         │  contrasena_hash                         │              │
        │         │  perfil_id (FK) ──────────────┐         │              │
        │         │  es_god                        │         │              │
        │         │  activo                        │         │              │
        │         │  bloqueado                     │         │              │
        │         │  creado_en                     │         │              │
        │         └─────────────────────────────────│─────────┘              │
        │                                           │                       │
        │                                           │ 1                      │
        │         ┌──────────────────────────────────▼─────────────────────┐ │
        │         │  PERFILES (1:N de Rol)                                 │ │
        │         ├────────────────────────────────────────────────────────┤ │
        │         │* id                                                    │ │
        │         │  local_id (FK) → locales                              │ │
        │         │  nombre                                               │ │
        │         │  descripcion                                          │ │
        │         │  es_sistema                                           │ │
        │         │  activo                                               │ │
        │         │  creado_en                                            │ │
        │         └────────────────┬─────────────────────────────────────────┤ │
        │                          │ N:N (via perfiles_roles)               │
        │                          │                                        │
        │         ┌────────────────▼──────────────────┐                    │
        │         │  PERFILES_ROLES                   │                    │
        │         ├───────────────────────────────────┤                    │
        │         │* id                               │                    │
        │         │  perfil_id (FK)                   │                    │
        │         │  rol_id (FK) ──────────┐          │                    │
        │         │  creado_en              │          │                    │
        │         └───────────────────────────────────┘                    │
        │                                      │                           │
        │                                      │ N                         │
        │                                      │                           │
        │         ┌────────────────────────────▼──────────────────┐        │
        │         │  ROLES (Globales o por Local)                │        │
        │         ├─────────────────────────────────────────────┤        │
        │         │* id                                         │        │
        │         │  local_id (FK) → locales (NULL=global)     │        │
        │         │  nombre (UNIQUE)                           │        │
        │         │  descripcion                               │        │
        │         │  es_sistema                                │        │
        │         │  es_god (true solo para rol "god")        │        │
        │         │  activo                                    │        │
        │         │  creado_en                                 │        │
        │         └────────────┬────────────────────────────────┘        │
        │                      │ N:N (via roles_permisos)               │
        │                      │                                        │
        │         ┌────────────▼─────────────────────┐                 │
        │         │  ROLES_PERMISOS                  │                 │
        │         ├────────────────────────────────┤                 │
        │         │* id                            │                 │
        │         │  rol_id (FK)                   │                 │
        │         │  permiso_id (FK) ──────┐       │                 │
        │         │  creado_en              │       │                 │
        │         └────────────────────────────────┘                 │
        │                                      │                      │
        │                                      │ N                    │
        │                                      │                      │
        │         ┌────────────────────────────▼──────────────────┐   │
        │         │  PERMISOS (Global - todos los locales)        │   │
        │         ├─────────────────────────────────────────────┤   │
        │         │* id                                         │   │
        │         │  codigo (UNIQUE - ej. "auth.login")        │   │
        │         │  nombre                                    │   │
        │         │  descripcion                               │   │
        │         │  modulo (auth, users, reservations, etc)   │   │
        │         │  es_sistema                                │   │
        │         │  creado_en                                 │   │
        │         └─────────────────────────────────────────────┘   │
        │                                                             │
        │         ┌─────────────────────────────────────────────┐   │
        │         │  PARAMETROS (Configuración por local)       │   │
        │         ├──────────────────────────────────────────┤   │
        │         │* id                                      │   │
        │         │  local_id (FK) → locales                │───►
        │         │  clave                                  │   │
        │         │  valor                                  │   │
        │         │  tipo                                   │   │
        │         │  descripcion                            │   │
        │         │  es_sistema                             │   │
        │         │  creado_en                              │   │
        │         └──────────────────────────────────────────┘   │
        │                                                         │
        │         ┌──────────────────────────────────────────┐   │
        │         │  AUDITORIA (Registro de cambios)         │   │
        │         ├─────────────────────────────────────────┤   │
        │         │* id                                      │   │
        │         │  local_id (FK) → locales                │───┤
        │         │  usuario_id (FK) → usuarios             │   │
        │         │  entidad                                 │   │
        │         │  entidad_id                              │   │
        │         │  accion (CREATE/UPDATE/DELETE)          │   │
        │         │  cambios_anteriores                      │   │
        │         │  cambios_nuevos                          │   │
        │         │  creado_en                               │   │
        │         └──────────────────────────────────────────┘   │
        │                                                         │
        │         ┌──────────────────────────────────────────┐   │
        │         │  LOGS_APLICACION (Logs de debugging)    │   │
        │         ├─────────────────────────────────────────┤   │
        │         │* id                                      │   │
        │         │  local_id (FK) → locales                │───┤
        │         │  usuario_id (FK) → usuarios             │   │
        │         │  nivel (DEBUG/INFO/WARN/ERROR)          │   │
        │         │  modulo                                  │   │
        │         │  mensaje                                 │   │
        │         │  excepcion                               │   │
        │         │  stack_trace                             │   │
        │         │  creado_en                               │   │
        │         └──────────────────────────────────────────┘   │
        │                                                         │
        └─────────────────────────────────────────────────────────┘


LEYENDA:
─────────────────────────────────────────
*     = Primary Key (PK)
(FK)  = Foreign Key
1     = Cardinalidad 1
N     = Cardinalidad N
│ →   = Relación
NULL  = Valor NULL permitido (para god)
N:N   = Many-to-Many (a través de tabla puente)
1:1   = One-to-One
1:N   = One-to-Many


DETALLES IMPORTANTES:
─────────────────────────────────────────

1. USUARIOS
   - Usuario normal: local_id NOT NULL
   - Usuario god: local_id IS NULL, es_god = true
   - 1:1 con PERFILES

2. PERFILES
   - Combinación de roles
   - Pertenece a un local específico
   - Es creado/editado por administrador del local

3. ROLES
   - Globales (local_id = NULL): usuario, tesorero, noticias, menus, administrador, god
   - Locales (local_id NOT NULL): variantes del local
   - Nombre UNIQUE globalmente

4. PERMISOS
   - Tabla global (todos los locales comparten)
   - 28 permisos predefinidos en V1
   - Asignados a roles via ROLES_PERMISOS

5. RESTRICCIÓN DE DATOS
   - Todas las tablas de negocio tienen local_id
   - ON DELETE CASCADE mantiene integridad
   - Usuarios normales filtraban por su local_id
   - God sin restricciones

6. AUDITORÍA
   - Registra cambios en BD
   - Incluye usuario_id y local_id
   - Cambios anteriores y nuevos en JSONB
```

---

## Próximas Migraciones

### V2: Espacios del Local
```
Tablas:
├─ ESPACIOS (salas, terrazas, pistas)
└─ CONFIGURACION_ESPACIOS (parámetros especiales)
```

### V3: Horarios
```
Tablas:
├─ HORARIOS (apertura/cierre por día)
└─ EXCEPCIONES_HORARIOS (cierres especiales)
```

### V4: Menús
```
Tablas:
├─ MENU_CATEGORIAS
├─ MENU_PLATOS
└─ MENU_INGREDIENTES
```

### V5: Reservas
```
Tablas:
├─ RESERVAS
├─ DETALLES_RESERVAS
└─ HISTORIAL_RESERVAS
```

### V6: Pagos
```
Tablas:
├─ PAGOS
├─ LINEAS_PAGO
└─ METODOS_PAGO
```

### V7: Noticias
```
Tablas:
├─ CATEGORIAS_NOTICIAS
└─ NOTICIAS
```

---

Generado: 2026-11-20
Versión: 1.0
Modelo: Usuario 1:1 Perfil 1:N Rol N:N Permiso
