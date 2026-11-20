# 🗄️ Flyway Database Migrations - Guía Completa

## 📌 Propósito

Flyway automáticamente versionea y aplica cambios de base de datos. No necesitas:
- Crear tablas manualmente
- Ejecutar SQL scripts a mano
- Recordar qué cambios ya se aplicaron

**Flyway hace todo automáticamente al startup**.

---

## 🎯 Comportamiento (IMPORTANTE)

### Escenario 1: BD VACÍA (Primera vez)

```
Startup de la app:
  1. Flyway verifica si existen tablas
  2. No encuentra nada
  3. Lee archivos V1__*.sql, V2__*.sql, ... en orden
  4. Ejecuta TODAS las migraciones secuencialmente
  5. Registra cada una en tabla flyway_schema_history
  6. App inicia correctamente

Resultado:
  ✅ Todas las tablas creadas (V1-V7)
  ✅ Schema completamente funcional
  ✅ BD lista para usar

Tiempo: ~2-3 segundos
```

### Escenario 2: BD YA EXISTE (Día siguiente)

```
Startup de la app:
  1. Flyway verifica tabla flyway_schema_history
  2. Lee qué migraciones ya fueron ejecutadas
  3. Ve que V1-V7 ya están marcadas como completadas
  4. Busca nuevas migraciones (V8, V9, etc)
  5. Si no hay nuevas, no hace nada
  6. App inicia correctamente

Resultado:
  ✅ Datos completamente preservados
  ✅ Ninguna tabla modificada
  ✅ Ningún dato perdido
  ✅ BD exactamente igual que antes

Tiempo: ~100ms (muy rápido)
```

### Escenario 3: BD TIENE DATOS, TÚ AGREGAS V8

```
Startup de la app:
  1. Flyway verifica tabla flyway_schema_history
  2. Ve que V1-V7 ya están ejecutadas
  3. Encuentra archivo V8__my_new_table.sql
  4. Ve que V8 NO está en historial
  5. Ejecuta solo V8
  6. Registra V8 como completada
  7. App inicia correctamente

Resultado:
  ✅ Datos viejos (de V1-V7) completamente preservados
  ✅ Nueva migración (V8) aplicada
  ✅ Desarrollo continúa sin problemas

Tiempo: ~1-2 segundos
```

---

## ⚠️ NUNCA HAGAS ESTO

### ❌ INCORRECTO: Editar archivo migrado ya ejecutado

```bash
# ❌ MAL - NO HAGAS ESTO
# Si ya ejecutaste V1__init.sql, NUNCA lo edites
# Flyway verifica el checksum y fallará
```

**Por qué?**
- Flyway calcula checksum (hash) de cada archivo
- Si el contenido cambia, el checksum cambia
- Flyway detecta cambio y falla
- BD queda en estado "locked"
- Necesitas intervención manual

**Solución si lo hiciste**:
```bash
# SOLO si accidentalmente editaste un archivo ejecutado:
docker exec aljawas-db psql -U postgres -d aljawas_dev
DELETE FROM flyway_schema_history WHERE success = false;
\q
# Luego reinicia backend
```

---

## ✅ CÓMO HACER CAMBIOS CORRECTAMENTE

### Crear Nueva Migración

```bash
# 1. Crear archivo con número secuencial
touch app/src/main/resources/db/migration/V8__my_description.sql

# 2. Escribir cambios (NUEVO SQL, no modificar V1-V7)
cat > app/src/main/resources/db/migration/V8__my_description.sql << 'EOF'
-- Descripción de qué hace esta migración
-- Ejemplo: Agregar tabla de auditoría

CREATE TABLE auditoria (
    id SERIAL PRIMARY KEY,
    tabla VARCHAR(100) NOT NULL,
    usuario_id INTEGER NOT NULL,
    accion VARCHAR(50) NOT NULL,
    datos_antiguos JSONB,
    datos_nuevos JSONB,
    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_auditoria_fecha ON auditoria(fecha_creacion);
EOF

# 3. Ejecutar app (Flyway corre automáticamente)
mvn -f app/pom.xml quarkus:dev
```

Flyway ejecutará automáticamente V8 y registrará en BD que se completó.

---

## 🗂️ Migraciones Actuales (V1-V7)

```
V1__init.sql
├── locales (tenants - locales de ocio)
├── roles (Usuario, Tesorero, Noticias, Menús, Admin, GOD)
├── perfiles (agrupar roles, 1:N)
├── usuarios (users, 1:1 con local excepto GOD)
└── oauth_tokens (guardamos tokens de proveedores)

V2__add_oauth.sql
└── oauth_tokens mejorada + refresh_tokens

V3__usuario_fields.sql
└── Campos adicionales a usuario

V4__add_reservas_day.sql
└── reservas_day (reservas por días)

V5__add_noticias.sql
└── noticias (boletín/news)

V6__add_menus.sql
└── menus (gestión de menús)

V7__add_pagos.sql
└── pagos (pagos de usuarios)
```

---

## 🔍 Ver Estado de Migraciones

### pgAdmin (Interfaz Visual)

```bash
# 1. Accede a http://localhost:5050
# 2. Email: admin@aljawas.local | Pass: admin
# 3. Query:
SELECT * FROM flyway_schema_history;
```

Verás:
```
version | description          | installed_by | success
--------|----------------------|--------------|--------
1       | init                 | postgres     | true
2       | add oauth            | postgres     | true
3       | usuario fields       | postgres     | true
4       | add reservas day     | postgres     | true
5       | add noticias         | postgres     | true
6       | add menus            | postgres     | true
7       | add pagos            | postgres     | true
```

### Línea de Comandos

```bash
docker exec aljawas-db psql -U postgres -d aljawas_dev
SELECT version, description, success FROM flyway_schema_history;
\q
```

---

## 🚨 Troubleshooting

### "Flyway migration failed"

**Síntoma**: App no inicia, ve error de Flyway

**Causa común**: Error SQL en migración

**Solución**:
```bash
# 1. Ver logs
docker-compose logs aljawas-db | grep -A5 "ERROR"

# 2. Revisar archivo migración (V1-V7)
# 3. Ver qué migración falló
# 4. Si es V8 (nueva tuya):
#    - Verifica SQL sea correcto
#    - Revisa sintaxis PostgreSQL

# 5. Reset BD (si es necesario)
docker-compose down -v
docker-compose up -d
mvn -f app/pom.xml quarkus:dev
```

### "Migration locked"

**Síntoma**: "Cannot release a lock that is not owned by this connection"

**Causa**: Migración anterior dejó lock

**Solución**:
```bash
docker exec aljawas-db psql -U postgres -d aljawas_dev
DELETE FROM flyway_schema_history WHERE success = false;
\q
mvn -f app/pom.xml quarkus:dev
```

### "Checksum mismatch"

**Síntoma**: "Detected resolved migration not applied to database"

**Causa**: Editaste archivo que ya fue ejecutado

**Solución**:
```bash
# OPCIÓN A: Revert tu cambio (vuelve archivo a original)
git checkout app/src/main/resources/db/migration/V1__init.sql

# OPCIÓN B: Crear nueva migración con cambio
# (crear V8__fix_v1.sql con el cambio deseado)

# Luego reinicia
mvn -f app/pom.xml quarkus:dev
```

---

## 💡 Best Practices

### ✅ Haz ESTO:

```sql
-- ✅ BIEN: Descripción clara
-- Migration: Crear tabla de logs
-- Propósito: Auditoría de cambios de usuarios
-- Fecha: 2026-11-20

CREATE TABLE audit_log (
    id SERIAL PRIMARY KEY,
    usuario_id INTEGER NOT NULL REFERENCES usuarios(id),
    accion VARCHAR(100) NOT NULL,
    fecha TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

### ✅ Migraciones Atómicas

```sql
-- ✅ BIEN: Una responsabilidad por migración
-- V8__add_audit_log.sql - Solo crea tabla audit
-- V9__add_audit_indexes.sql - Solo crea índices
-- V10__migrate_audit_data.sql - Solo migra datos
```

### ❌ No hagas ESTO:

```sql
-- ❌ MALO: Demasiadas cosas en una migración
-- V8__everything.sql
CREATE TABLE A (...)
CREATE TABLE B (...)
ALTER TABLE usuarios SET (...)
DROP TABLE old_users (...)
-- Difícil de debuggear si algo falla
```

---

## 🔄 Workflow Típico de Desarrollo

### Día 1: Setup
```bash
# BD vacía
./dev-start.sh
# Flyway ejecuta V1-V7, todo funciona
```

### Día 2: Agregar feature
```bash
# BD tiene datos de Día 1
# Creo V8__add_new_feature.sql
mvn -f app/pom.xml quarkus:dev
# Flyway solo ejecuta V8, preserva datos de V1-V7
```

### Día 3: Bug en Día 2
```bash
# No edito V8__add_new_feature.sql ❌
# En lugar eso, creo V9__fix_feature.sql ✅
# Flyway ejecuta V9, todo funciona
```

---

## 📊 Configuración (application.properties)

```properties
# Flyway se ejecuta automáticamente
quarkus.flyway.migrate-at-start=true

# Si BD vacía, crea baseline
quarkus.flyway.baseline-on-migrate=true

# Ubicación de migraciones
quarkus.flyway.locations=classpath:db/migration
```

---

## 🎯 En Resumen

| Acción | Qué Hacer | Qué NO Hacer |
|--------|-----------|-------------|
| **Cambios en BD existente** | Crear V8, V9, etc | Editar V1-V7 |
| **BD vacía al iniciar** | Flyway crea todo automático | Crear tablas a mano |
| **Preservar datos viejos** | Flyway lo hace automáticamente | Hacer backup manual |
| **Verificar migraciones** | Ver flyway_schema_history | Revisar archivos |
| **Reset completo** | `docker-compose down -v` | Eliminar BD a mano |

---

## 🌐 URLs Útiles

- [Flyway Documentation](https://flywaydb.org/documentation)
- [Flyway Maven Plugin](https://flywaydb.org/documentation/maven)
- [Flyway Best Practices](https://flywaydb.org/documentation/concepts/migrations)

---

## 📝 Resumen Ultra-Rápido

**Lo más importante**:
1. ✅ Flyway se ejecuta AUTOMÁTICO al startup
2. ✅ BD vacía → aplica todas las migraciones
3. ✅ BD existente → solo aplica nuevas, preserva datos
4. ❌ NUNCA edites archivos migrados ya ejecutados
5. ✅ Para cambios: crear V8, V9, V10, etc

---

**Versión**: 1.0  
**Última actualización**: 2026-11-20  
**Status**: ✅ Listo para usar
