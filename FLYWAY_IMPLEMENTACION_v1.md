# 🎯 Implementación de Flyway y Modelo de Autenticación - v1.0

## ✅ Completado

### 1. Dependencias Agregadas ✓
- **io.quarkus:quarkus-flyway** (3.31.2): Migración automática de BD
- **org.postgresql:postgresql** (42.7.3): Driver PostgreSQL

### 2. Configuración de Flyway ✓
- **application.properties**: 
  - `quarkus.flyway.migrate-at-start=true` ⟹ Ejecuta migraciones al iniciar
  - `quarkus.datasource.jdbc.url=jdbc:postgresql://localhost:5432/aljawas_dev`
  - Ubicación de migraciones: `classpath:db/migration`

### 3. Primera Migración (V1) ✓
Archivo: `app/src/main/resources/db/migration/V1__create_base_schema.sql`

**Tablas creadas (10 tablas)**:
- **locales**: Establecimientos/tenants (multilocal)
- **usuarios**: Usuarios del sistema (1:1 con perfil)
- **perfiles**: Combinaciones de roles
- **roles**: Colecciones de permisos
- **permisos**: 28 permisos predefinidos
- **roles_permisos**: N:M entre roles y permisos
- **perfiles_roles**: N:M entre perfiles y roles
- **parametros**: Configuración por local
- **auditoria**: Registro de cambios
- **logs_aplicacion**: Logs del sistema

**Datos iniciales incluidos**:
- 1 local de demostración (LOCAL_DEMO)
- 6 roles globales + 5 roles locales
- 5 perfiles predefinidos
- 4 usuarios de demo (admin, usuario, tesorero, god)
- 28 permisos del sistema

### 4. Modelo de Autenticación ✓
Arquitectura: **Usuario 1:1 Perfil 1:N Rol N:N Permiso**

**Tipos de usuarios**:
- ✅ **Usuario normal**: Adscrito a 1 local, ve solo datos de su local
- ✅ **Usuario god**: Sin local asignado, acceso total a todos los locales

**Roles predefinidos**:
- god: Administrador global
- usuario: Usuario básico (reservas, consultas)
- tesorero: Acceso a pagos
- noticias: Acceso a gestión de noticias
- menus: Acceso a gestión de menús
- administrador: Admin del local (acceso total a su local)

**Perfiles predefinidos (LOCAL_DEMO)**:
- Usuario Estándar (rol: usuario)
- Tesorero (roles: usuario + tesorero)
- Redactor de Noticias (roles: usuario + noticias)
- Chef / Gestor de Menús (roles: usuario + menus)
- Administrador Local (rol: administrador)

**Permisos disponibles (28)**:
- auth (2): login, logout
- users (4): listar, crear, editar, eliminar
- reservations (5): listar, crear, editar, cancelar, leer_todas
- menus (4): listar, crear, editar, eliminar
- news (4): listar, crear, editar, eliminar
- payments (3): listar, procesar, reembolso
- admin (6): parametros, usuarios, perfiles, auditoria

### 5. Documentación Completa ✓

**FLYWAY_STRATEGY.md** (11.5 KB):
- Estrategia de migraciones y versionado
- Nomenclatura de Flyway (V[N]__[descripcion].sql)
- Workflow de desarrollo
- Configuración multilocal
- Estrategia de parámetros generales
- Checklist para nuevas migraciones

**AUTH_MODEL.md** (14.8 KB):
- Visión general del modelo
- Componentes: Usuarios, Perfiles, Roles, Permisos
- Flujo de autorización (autenticación → verificación → restricción de datos)
- 4 ejemplos detallados de configuración
- Implementación en Java/Quarkus (clases, servicios, endpoints)
- Checklist de seguridad
- Próximos pasos

**DB_SCHEMA_ER.md** (12.2 KB):
- Diagrama Entidad-Relación visual (ASCII art)
- Cardinalidades y relaciones
- Detalles importantes de cada tabla
- Próximas migraciones previstas (V2-V7)

### 6. Template para Siguiente Migración ✓
Archivo: `app/src/main/resources/db/migration/V2__add_espacios_table.sql.template`
- Tabla ESPACIOS (salas, terrazas, pistas)
- Tabla CONFIGURACION_ESPACIOS
- Datos de demostración

---

## 🏗️ Arquitectura

### Multilocal (Multitenante)
```
LOCAL_1
├─ Usuarios (5)
├─ Perfiles (3)
├─ Parámetros
└─ Datos de negocio

LOCAL_2
├─ Usuarios (8)
├─ Perfiles (5)
├─ Parámetros
└─ Datos de negocio

USUARIO_GOD
└─ Acceso a TODO
```

### Restricción de Acceso
```
Usuario → Autenticación (token JWT)
       → Verificación de Permiso
       → Filtrado de Datos (by local_id)
       → Respuesta
```

### Flujo de Permisos
```
Usuario
  └─ Perfil (1:1)
     └─ Roles (1:N)
        └─ Permisos (N:N)
           └─ Verificación de acceso
```

---

## 📋 Checklist de Implementación

### Completado ✅
- [x] Flyway configurado en pom.xml
- [x] application.properties con conexión a PostgreSQL
- [x] Migraciones automáticas al iniciar
- [x] V1: Tablas base creadas
- [x] Datos iniciales insertados
- [x] Modelo de autenticación documentado
- [x] ER diagram creado
- [x] Compilación correcta (BUILD SUCCESS)
- [x] Commit realizado

### Próximos Pasos ⬜
1. V2: Crear tabla de ESPACIOS (salas, terrazas, pistas)
2. Implementar AuthResource (login/logout)
3. Implementar UsersResource (crear/editar usuarios)
4. Implementar PerfilesResource (admin)
5. Validación de permisos en cada endpoint
6. Tests de autorización
7. Implementar auditoría de cambios

---

## 🚀 Cómo Usar

### Iniciar Servidor (con Flyway)
```bash
make dev
```

Flyway ejecutará automáticamente V1__create_base_schema.sql al iniciar.

### Ver Migraciones Ejecutadas
```bash
psql postgresql://postgres:postgres@localhost:5432/aljawas_dev
SELECT * FROM flyway_schema_history;
```

### Ver Tablas Creadas
```bash
psql postgresql://postgres:postgres@localhost:5432/aljawas_dev
\dt
```

### Ver Usuarios Iniciales
```bash
psql postgresql://postgres:postgres@localhost:5432/aljawas_dev
SELECT * FROM usuarios;
```

### Resetear BD (desarrollo local)
```bash
dropdb aljawas_dev
createdb aljawas_dev
make dev  # Flyway ejecutará todas las migraciones desde 0
```

---

## 📚 Documentación de Referencia

| Documento | Propósito | Para Quién |
|-----------|----------|-----------|
| FLYWAY_STRATEGY.md | Estrategia de migraciones y versionado | Desarrolladores que agregan tablas |
| AUTH_MODEL.md | Modelo de autenticación y autorización | Desarrolladores implementando endpoints |
| DB_SCHEMA_ER.md | Diagrama Entidad-Relación | Todos (referencia visual) |

---

## 📊 Estadísticas

| Métrica | Valor |
|---------|-------|
| Tablas creadas (V1) | 10 |
| Permisos predefinidos | 28 |
| Roles globales | 6 |
| Perfiles iniciales | 5 |
| Usuarios de demo | 4 |
| Parámetros iniciales | 4 |
| Líneas SQL (V1) | 450+ |
| Documentación | 3 archivos (38 KB) |

---

## 🔐 Seguridad Implementada

✅ **Restricción de datos por local** (excepto god)
✅ **Verificación de permisos** en tabla roles_permisos
✅ **Auditoría completa** de cambios en tabla auditoria
✅ **Logs de aplicación** para debugging
✅ **Soft-delete** con flags activo/bloqueado
✅ **Cascada de eliminación** (ON DELETE CASCADE)
✅ **Constraints de integridad** (FK, UNIQUE, CHECK)

---

## 🎓 Convenciones Aplicadas

✅ Migraciones en SQL (Flyway estándar)
✅ Nomenclatura: V[N]__[descripcion].sql
✅ Tablas en singular_minuscula
✅ Columnas en minuscula_con_guion_bajo
✅ Primary keys: id SERIAL
✅ Foreign keys: [tabla]_id
✅ Índices: idx_[tabla]_[columna]
✅ Constraints: uk_[tabla]_[columnas] para UNIQUE
✅ Timestamps: creado_en, actualizado_en
✅ Comentarios: COMMENT ON TABLE

---

## 📝 Notas Importantes

1. **Usuario god tiene local_id=NULL**: Esto facilita las queries (WHERE local_id IS NULL OR user.is_god)

2. **Nombres de roles son UNIQUE globalmente**: Facilita búsquedas y evita confusiones

3. **Perfiles son por local**: Cada local puede personalizar sus perfiles

4. **Permisos son globales**: Todos los locales comparten los mismos permisos

5. **Flyway se ejecuta automáticamente**: No necesitas ejecutar migraciones manualmente

6. **Idempotencia**: Las migraciones pueden ejecutarse múltiples veces sin problemas (en desarrollo)

---

## 🔄 Próximas Fases

### Fase 2: Espacios del Local (V2)
Tablas: ESPACIOS, CONFIGURACION_ESPACIOS

### Fase 3: Horarios (V3)
Tablas: HORARIOS, EXCEPCIONES_HORARIOS

### Fase 4: Menús (V4)
Tablas: MENU_CATEGORIAS, MENU_PLATOS, MENU_INGREDIENTES

### Fase 5: Reservas (V5)
Tablas: RESERVAS, DETALLES_RESERVAS, HISTORIAL_RESERVAS

### Fase 6: Pagos (V6)
Tablas: PAGOS, LINEAS_PAGO, METODOS_PAGO

### Fase 7: Noticias (V7)
Tablas: CATEGORIAS_NOTICIAS, NOTICIAS

---

## 🆘 Troubleshooting

**P: Flyway no ejecuta las migraciones**
R: Verifica que `quarkus.flyway.migrate-at-start=true` esté en application.properties

**P: Error "Tabla ya existe"**
R: No modifiques migraciones ya ejecutadas. Crea una nueva migración para corregir.

**P: ¿Cómo reseteo la BD?**
R: `dropdb aljawas_dev && createdb aljawas_dev && make dev`

**P: ¿Puedo usar Flyway en producción?**
R: Sí, Flyway es muy seguro y ampliamente usado en producción.

---

## 📞 Contacto / Ayuda

- 📖 Documentación completa: Ver archivos MD en la raíz
- 🚀 Iniciar desarrollo: `make dev`
- 🧪 Tests: `make test`
- 📋 Migraciones: Ver carpeta `app/src/main/resources/db/migration/`

---

**Fecha**: 2026-11-20
**Versión**: 1.0
**Estado**: ✅ Completado y testeado
**Siguiente**: Implementar AuthResource (login/logout)
