# 📦 Estrategia de Migraciones y Versionado de Base de Datos

## Visión General

Este proyecto utiliza **Flyway** como herramienta de migración de base de datos. Esto nos permite:

✅ **Versionado**: Cada cambio en la BD tiene un número de versión único
✅ **Reproducibilidad**: Mismo estado de BD en dev, staging y producción
✅ **Reversibilidad**: Podemos ver el historial completo de cambios
✅ **Colaboración**: Múltiples desarrolladores pueden trabajar sin conflictos
✅ **Automatización**: Las migraciones se ejecutan automáticamente al iniciar

---

## Estructura de Migraciones

```
app/src/main/resources/db/migration/
├── V1__create_base_schema.sql          # Esquema base y tablas genéricas
├── V2__add_espacios_table.sql          # Espacios del local (salas, terrazas, etc.)
├── V3__add_horarios_table.sql          # Configuración de horarios
├── V4__add_indices_performance.sql     # Índices para optimización
├── V5__add_menus_tables.sql            # Tablas de menús y platos
├── V6__add_reservations_tables.sql     # Tablas de reservas
└── ...
```

### Nomenclatura de Migraciones

Flyway requiere un formato específico:

```
V[VERSION]__[DESCRIPCION].sql
```

**Componentes:**
- **V** = Versión (obligatorio)
- **[VERSION]** = Número secuencial: 1, 2, 3, ... o 1.0, 1.1, 1.2, etc.
- **__** = Dos guiones bajos (separador obligatorio)
- **[DESCRIPCION]** = Descripción en inglés, palabras separadas por guiones

**Ejemplos correctos:**
- ✅ `V1__create_base_schema.sql`
- ✅ `V2__add_espacios_table.sql`
- ✅ `V3__add_horarios_table.sql`
- ✅ `V1_1__add_indices.sql` (para parches dentro de V1)

**Ejemplos incorrectos:**
- ❌ `V1_create_base_schema.sql` (un solo guión)
- ❌ `1__create_base_schema.sql` (sin V)
- ❌ `V_1__create_base_schema.sql` (versión mal formada)

---

## Fases de Desarrollo

### Fase 1: Tablas Base (ya completada ✅)

**V1__create_base_schema.sql** incluye:

```sql
📋 Tablas Base:
├── locales              # Establecimientos/tenants
├── roles                # Perfiles de usuario
├── permisos             # Catálogo de permisos
├── parametros           # Configuración por local
├── usuarios             # Usuarios del sistema
├── auditoria            # Registro de cambios
└── logs_aplicacion      # Logs del sistema

📊 Datos Iniciales:
├── 1 local de demostración (LOCAL_DEMO)
├── 3 roles básicos (Admin, Empleado, Cliente)
├── 1 usuario admin (admin@aljawas.local)
├── 22 permisos del sistema
└── 4 parámetros de configuración
```

### Fase 2: Espacios y Horarios (próximo commit)

```sql
-- Espacios del local (salas, terrazas, pistas, etc.)
CREATE TABLE espacios (...)

-- Horarios de operación
CREATE TABLE horarios (...)

-- Capacidades y configuraciones especiales
CREATE TABLE configuracion_espacios (...)
```

### Fase 3: Menús (próximo commit)

```sql
CREATE TABLE menu_categorias (...)
CREATE TABLE menu_platos (...)
CREATE TABLE menu_ingredientes (...)
```

### Fase 4: Reservas (próximo commit)

```sql
CREATE TABLE reservas (...)
CREATE TABLE detalles_reservas (...)
CREATE TABLE historial_reservas (...)
```

### Fase 5: Pagos

```sql
CREATE TABLE pagos (...)
CREATE TABLE lineas_pago (...)
CREATE TABLE metodos_pago (...)
```

---

## Configuración de Flyway

En **application.properties**:

```properties
# Habilita migraciones automáticas al iniciar
quarkus.flyway.migrate-at-start=true

# Crea baseline si es primera vez
quarkus.flyway.baseline-on-migrate=true

# Ubicación de migraciones
quarkus.flyway.locations=classpath:db/migration
```

En **desarrollo**, también puedes configurar:

```properties
# Para crear BD si no existe
quarkus.datasource.jdbc.url=jdbc:postgresql://localhost:5432/aljawas_dev?createDatabaseIfNotExists=true
```

---

## Workflow de Desarrollo

### 1️⃣ Cuando Necesitas Cambios de BD

**Paso 1: Crear archivo de migración**

```bash
# Siguiendo el número secuencial
touch app/src/main/resources/db/migration/V2__add_espacios_table.sql
```

**Paso 2: Escribir el SQL**

```sql
-- ========================================
-- DESCRIPCIÓN: Crear tabla de espacios del local
-- Version: 2.0
-- Author: Tu nombre
-- ========================================

CREATE TABLE espacios (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    nombre VARCHAR(100) NOT NULL,
    tipo VARCHAR(50),  -- Sala, Terraza, Pista, etc.
    capacidad INTEGER,
    activo BOOLEAN DEFAULT true,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_espacios_local_nombre UNIQUE(local_id, nombre)
);

CREATE INDEX idx_espacios_local_id ON espacios(local_id);
CREATE INDEX idx_espacios_tipo ON espacios(tipo);

COMMENT ON TABLE espacios IS 'Espacios del local (salas, terrazas, pistas, etc.)';
```

**Paso 3: Iniciar servidor**

```bash
make dev
```

Flyway ejecutará automáticamente la migración.

**Paso 4: Verificar cambios**

```bash
# Conectarse a BD
psql postgresql://postgres:postgres@localhost:5432/aljawas_dev

# Ver tablas
\dt

# Ver historial de migraciones
SELECT * FROM flyway_schema_history;
```

### 2️⃣ Testing de Migraciones

```bash
# Ejecutar solo migraciones
make migrate

# Tests con nueva estructura
make test

# Verificación completa
make check
```

### 3️⃣ Commit y Push

```bash
# Commit con tipo convencional
git add app/src/main/resources/db/migration/

git commit -m "db: agregar tabla de espacios

- Tabla 'espacios' para definir áreas del local
- Campos: nombre, tipo, capacidad
- Relación con locales (multitenante)
- Índices para performance

Closes #123"

git push origin feature/agregar-espacios
```

---

## Estrategia Multilocal/Multitenante

### Principio Fundamental

**Todas las tablas de negocio deben tener `local_id` como clave foránea.**

Esto permite:
- 🔒 Aislamiento de datos entre locales
- 🎯 Configuración específica por local
- 📊 Reportes independientes
- 🔐 Seguridad de datos

### Ejemplo:

```sql
-- ❌ INCORRECTO: Sin referencia al local
CREATE TABLE reservas (
    id SERIAL PRIMARY KEY,
    usuario_id INTEGER,
    fecha DATE
);

-- ✅ CORRECTO: Con referencia al local
CREATE TABLE reservas (
    id SERIAL PRIMARY KEY,
    local_id INTEGER NOT NULL REFERENCES locales(id) ON DELETE CASCADE,
    usuario_id INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    fecha DATE,
    
    CONSTRAINT uk_reservas_local_usuario_fecha UNIQUE(local_id, usuario_id, fecha)
);

CREATE INDEX idx_reservas_local_id ON reservas(local_id);
```

### Convenciones

Para cada tabla de negocio:

1. **Incluir `local_id`** como primera columna de negocio
2. **Crear índice** en `local_id`
3. **Establecer constraint** `REFERENCES locales(id) ON DELETE CASCADE`
4. **Usar en unique constraints** cuando sea aplicable

---

## Versionado de Parámetros Generales

Los **parámetros generales** del sistema se versión en la tabla `parametros`:

```sql
-- Registrar en cada migración los parámetros nuevos
INSERT INTO parametros (local_id, clave, valor, tipo, descripcion, es_sistema)
SELECT id, 'MI_PARAMETRO_NUEVO', 'valor_defecto', 'string', 'Descripción', true
FROM locales WHERE codigo = 'LOCAL_DEMO';
```

### Parámetros Base (V1)

```
CAPACIDAD_MAXIMA_RESERVAS            = 100
DURACION_MINIMA_RESERVA_MINUTOS      = 15
ANTICIPACION_MAXIMA_DIAS             = 90
MONEDA_DEFECTO                       = EUR
```

### Próximos Parámetros (V2+)

```
HORARIO_APERTURA                     = 08:00
HORARIO_CIERRE                       = 23:00
PERMITIR_CANCELACION_MINUTOS_ANTES   = 60
COMISION_RESERVA_PORCENTAJE          = 10
```

---

## Auditoría de Cambios en BD

La tabla `auditoria` registra:

- 👤 Quién hizo el cambio (usuario)
- 🕐 Cuándo se hizo (timestamp)
- 📝 Qué se cambió (entidad y IDs)
- 🔄 Valores anteriores y nuevos
- 🌐 IP y navegador del usuario

### Ejemplo de Uso

```sql
-- Ver cambios en usuarios
SELECT * FROM auditoria
WHERE entidad = 'usuarios' AND usuario_id = 5
ORDER BY creado_en DESC
LIMIT 10;

-- Ver cambios en parámetros
SELECT * FROM auditoria
WHERE entidad = 'parametros' AND accion = 'UPDATE'
ORDER BY creado_en DESC;
```

---

## Reverts y Correcciones

### Situación: Migración con Error

Si una migración tiene error:

#### ❌ NO hagas esto:

```bash
# No modifiques una migración ya ejecutada
# Flyway no volverá a ejecutarla
nano V1__create_base_schema.sql  # ❌ No funciona
```

#### ✅ HAZLO ASÍ:

```bash
# 1. Crear nueva migración que corrija el error
touch app/src/main/resources/db/migration/V2__fix_typo_in_usuarios.sql
```

```sql
-- V2__fix_typo_in_usuarios.sql
-- Corregir error de V1

ALTER TABLE usuarios RENAME COLUMN contrasena_hash TO password_hash;
```

```bash
# 2. Reiniciar servidor
make dev
```

### Desarrollo Local: Resetear BD

Si necesitas resetear todo durante desarrollo:

```bash
# 1. Borrar BD localmente
dropdb aljawas_dev

# 2. Crear BD nueva
createdb aljawas_dev

# 3. Iniciar servidor (Flyway ejecutará todas las migraciones desde 0)
make dev
```

---

## Estructura Recomendada de Migraciones

```
V1__create_base_schema.sql
├─ locales
├─ roles
├─ permisos
├─ parametros
├─ usuarios
├─ auditoria
└─ logs_aplicacion

V2__add_espacios_table.sql
├─ espacios
└─ configuracion_espacios

V3__add_horarios_table.sql
├─ horarios
└─ excepciones_horarios

V4__add_indices_performance.sql
├─ Índices adicionales
├─ Vistas materiализadas
└─ Funciones PostgreSQL

V5__add_menus_tables.sql
├─ menu_categorias
├─ menu_platos
└─ menu_ingredientes

V6__add_reservations_tables.sql
├─ reservas
├─ detalles_reservas
└─ historial_reservas

V7__add_payments_tables.sql
├─ pagos
├─ lineas_pago
└─ metodos_pago

V8__add_news_tables.sql
├─ noticias
└─ categorias_noticias
```

---

## Checklist para Nueva Migración

Antes de hacer commit de una nueva migración:

- [ ] Archivo sigue nomenclatura `V[N]__[descripcion].sql`
- [ ] Versión es secuencial (V2 después de V1)
- [ ] Todas las tablas de negocio tienen `local_id`
- [ ] Incluye `CREATE INDEX` para claves foráneas y búsquedas comunes
- [ ] Incluye `COMMENT ON TABLE` explicando el propósito
- [ ] `ON DELETE CASCADE` para mantener integridad referencial
- [ ] Datos iniciales incluidos si son tablas de configuración
- [ ] SQL es idempotente (ejecutar 2 veces = mismo resultado)
- [ ] Testeado localmente: `make dev` sin errores
- [ ] Commit message sigue convencionales (`db: agregar tabla X`)

---

## Ayuda y Recursos

### Comandos Útiles

```bash
# Ver todas las migraciones ejecutadas
psql -U postgres -d aljawas_dev -c "SELECT * FROM flyway_schema_history;"

# Ver tabla reciente
psql -U postgres -d aljawas_dev -c "\d espacios"

# Exportar esquema actual
pg_dump -U postgres -d aljawas_dev --schema-only > schema.sql
```

### Documentación Oficial

- 📖 [Flyway Documentation](https://flywaydb.org/documentation/)
- 🦆 [PostgreSQL Docs](https://www.postgresql.org/docs/)
- 🚀 [Quarkus Flyway Extension](https://quarkus.io/guides/flyway)

### Problemas Comunes

| Problema | Causa | Solución |
|----------|-------|----------|
| "Migración no se ejecuta" | Archivo mal nombrado | Verificar formato `V[N]__` |
| "Tabla ya existe" | Migración ejecutada 2 veces | No modificar migraciones antiguas |
| "Referencia circular" | A → B → A | Reorganizar orden de creación |
| "Llave foránea quebrada" | Cascada incorrecta | Usar `ON DELETE CASCADE` |

---

## Resumen

✅ **Flyway** gestiona versionado automático de BD
✅ **Multilocal** con `local_id` en cada tabla
✅ **Auditoría** completa de cambios
✅ **Parámetros** genéricos y versionados
✅ **Reproducible** en dev, staging, producción

**Próxima migración**: V2 con tablas de espacios 📋
