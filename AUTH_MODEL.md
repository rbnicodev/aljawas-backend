# 🔐 Modelo de Autenticación, Roles y Permisos

## Visión General

Aljawas Backend implementa un modelo **flexible y granular** de autorización:

```
Usuario N:1 Perfil N:M Rol N:M Permiso
```

Este modelo permite:
- ✅ Diferentes perfiles de usuario
- ✅ Combinación flexible de roles
- ✅ Restricción de datos por local
- ✅ Usuario god con acceso total
- ✅ Auditoría completa de acciones

---

## Componentes Principales

### 1. Usuarios

**Tabla**: `usuarios`

**Propiedades**:
- `id`: Identificador único
- `local_id`: Local al que pertenece (NULL si es god)
- `nombre_usuario`: Nombre único en el sistema
- `email`: Email único
- `nombre_completo`: Nombre completo del usuario
- `contrasena_hash`: Contraseña hasheada
- `perfil_id`: El perfil asignado al usuario (relación N:1; un usuario tiene un solo perfil)
- `es_god`: Boolean indicando si es administrador global
- `activo`: Boolean para soft-delete
- `bloqueado`: Boolean para bloquear usuario

**Tipos de Usuarios**:

#### Usuario Normal
```sql
-- Ejemplo: empleado de un local
INSERT INTO usuarios (local_id, nombre_usuario, email, perfil_id)
VALUES (1, 'pepe', 'pepe@local.es', 2);  -- local_id=1, perfil_id=2 (Tesorero)
```

**Restricción**: Solo ve/modifica datos de `local_id=1`

#### Usuario God
```sql
-- Ejemplo: administrador global
INSERT INTO usuarios (local_id, nombre_usuario, email, es_god)
VALUES (NULL, 'god', 'god@aljawas.local', true);  -- local_id=NULL, es_god=true
```

**Privilegio**: Ve/modifica datos de TODOS los locales

---

### 2. Perfiles

**Tabla**: `perfiles`

**Propiedades**:
- `id`: Identificador único
- `local_id`: Local al que pertenece el perfil
- `nombre`: Nombre del perfil (ej. "Tesorero", "Administrador Local")
- `descripcion`: Descripción clara
- `es_sistema`: Si es un perfil predefinido del sistema
- `activo`: Boolean para activar/desactivar

**Relación**: Un usuario tiene exactamente 1 perfil (N:1); un perfil lo tienen N usuarios

**Perfiles Predefinidos (V1)**:

| Perfil | Roles | Uso |
|--------|-------|-----|
| Usuario Estándar | usuario | Cliente/usuario básico |
| Tesorero | usuario + tesorero | Gestiona pagos |
| Redactor de Noticias | usuario + noticias | Publica noticias |
| Chef / Gestor Menús | usuario + menus | Gestiona menús |
| Administrador Local | administrador | Admin del local |

**Crear Nuevo Perfil** (pendiente: endpoint de admin no implementado todavía, ver checklist):

```json
POST /admin/perfiles   (planificado)
{
  "nombre": "Jefe de Sala",
  "descripcion": "Gestiona reservas y espacios",
  "roles": [1, 2, 3]  // IDs de roles: usuario, reservas_admin, ...
}
```

---

### 3. Roles

**Tabla**: `roles`

**Propiedades**:
- `id`: Identificador único
- `local_id`: Local al que pertenece (NULL si es rol global)
- `nombre`: Nombre único globalmente
- `descripcion`: Descripción clara
- `es_sistema`: Si es un rol predefinido
- `es_god`: Si es el rol god (acceso total)
- `activo`: Boolean para activar/desactivar

**Relación**: Un perfil tiene N roles y un rol puede estar en N perfiles (N:M via perfiles_roles)

**Roles Globales (Predefinidos, local_id=NULL)**:

| Rol | Descripción | Acceso |
|-----|-------------|--------|
| god | Administrador global | Total en todos los locales |
| usuario | Usuario básico | Autenticación, reservas propias |
| tesorero | Acceso a pagos | Gestión de pagos |
| noticias | Acceso a noticias | CRUD noticias |
| menus | Acceso a menús | CRUD menús |
| administrador | Admin del local | Todo en su local |

**Roles Locales** (Variantes por local, local_id=LOCAL_ID):
- Cada local puede tener variantes de los roles globales
- Los administradores del local pueden personalizar

---

### 4. Permisos

**Tabla**: `permisos`

**Propiedades**:
- `id`: Identificador único
- `codigo`: Código único (ej. "auth.login")
- `nombre`: Nombre legible (ej. "Acceder al sistema")
- `descripcion`: Descripción clara
- `modulo`: Módulo al que pertenece
- `es_sistema`: Si es un permiso predefinido

**Relación**: Un rol tiene N permisos (N:N via roles_permisos)

**Permisos Predefinidos (28 total, V1)**:

```
📋 AUTH (2)
├── auth.login              Acceder al sistema
└── auth.logout             Salir del sistema

👥 USERS (4)
├── users.listar            Listar usuarios (sin admin.usuarios solo se ve a sí mismo)
├── users.crear             Crear usuarios
├── users.editar            Editar usuarios
└── users.eliminar          Eliminar usuarios

📅 RESERVATIONS (5)
├── reservations.listar     Listar reservas
├── reservations.crear      Crear reservas
├── reservations.editar     Editar reservas
├── reservations.cancelar   Cancelar reservas
└── reservations.leer_todas Ver reservas de otros

🍽️ MENUS (4)
├── menus.listar            Listar menús
├── menus.crear             Crear menús
├── menus.editar            Editar menús
└── menus.eliminar          Eliminar menús

📰 NEWS (4)
├── news.listar             Listar noticias
├── news.crear              Crear noticias
├── news.editar             Editar noticias
└── news.eliminar           Eliminar noticias

💳 PAYMENTS (3)
├── payments.listar         Listar pagos
├── payments.procesar       Procesar pagos
└── payments.reembolso      Realizar reembolsos

⚙️ ADMIN (6)
├── admin.parametros        Editar parámetros
├── admin.usuarios          Gestionar usuarios
├── admin.perfiles          Gestionar perfiles
└── admin.auditoria         Ver logs de auditoría
```

---

## Flujo de Autorización

### 1. Autenticación (login)

```
Usuario escribe nombre_usuario + contraseña
    ↓
BD valida credenciales (usuarios.contrasena_hash)
    ↓
Sistema genera token JWT con:
  - usuario.id
  - usuario.local_id
  - usuario.es_god
  - usuario.perfil_id
    ↓
Se devuelve token al cliente
```

### 2. Autorización (en cada request)

```
Cliente envía request con token JWT
    ↓
Sistema verifica token y extrae usuario.id
    ↓
Carga usuario desde BD + perfil + roles + permisos
    ↓
Verifica si usuario tiene permiso solicitado:
  - Si es_god=true → ✅ PERMITIDO
  - Si tiene permiso en su rol → ✅ PERMITIDO
  - Si no → ❌ DENEGADO (403 Forbidden)
    ↓
Ejecuta query filtrando por local_id del usuario
    ↓
Responde al cliente
```

### 3. Restricción de Datos

**REGLA FUNDAMENTAL**: Un usuario solo ve datos de su local (excepto god)

Implementación en queries:

```java
// En cualquier endpoint
@GET
public List<Reservas> listar() {
    Usuario usuario = getUsuarioActual();  // Del token JWT
    
    if (usuario.esGod()) {
        // God ve todo
        return Reservas.listAll();
    } else {
        // Usuario normal solo ve su local
        return Reservas.list("local_id", usuario.getLocalId());
    }
}
```

---

## Ejemplos de Configuración

### Ejemplo 1: Usuario Estándar

```
Usuario: usuario@aljawas.local
  └─ Local: LOCAL_DEMO (id=1)
  └─ Perfil: Usuario Estándar
     └─ Rol: usuario
        └─ Permisos:
           ├─ auth.login
           ├─ auth.logout
           ├─ reservations.listar        (solo sus reservas)
           ├─ reservations.crear
           ├─ menus.listar
           └─ news.listar
```

**Que PUEDE hacer**:
- ✅ Autenticarse
- ✅ Ver sus propias reservas
- ✅ Crear nuevas reservas
- ✅ Consultar menús y noticias

**Que NO PUEDE hacer**:
- ❌ Ver reservas de otros usuarios
- ❌ Editar/cancelar reservas de otros
- ❌ Acceder a pagos
- ❌ Crear/editar noticias o menús

### Ejemplo 2: Tesorero

```
Usuario: tesorero@aljawas.local
  └─ Local: LOCAL_DEMO (id=1)
  └─ Perfil: Tesorero
     ├─ Rol: usuario
     │  └─ Permisos: auth, reservations.listar, menus.listar, news.listar
     └─ Rol: tesorero
        └─ Permisos:
           ├─ payments.listar
           ├─ payments.procesar
           └─ payments.reembolso
```

**Que PUEDE hacer**:
- ✅ Todo lo del usuario estándar
- ✅ Ver/procesar todos los pagos del local
- ✅ Hacer reembolsos

**Que NO PUEDE hacer**:
- ❌ Gestionar noticias/menús
- ❌ Crear usuarios
- ❌ Acceder a otros locales

### Ejemplo 3: Administrador Local

```
Usuario: admin@aljawas.local
  └─ Local: LOCAL_DEMO (id=1)
  └─ Perfil: Administrador Local
     └─ Rol: administrador
        └─ Permisos: (TODOS - 28 permisos)
           ├─ auth.*
           ├─ users.*
           ├─ reservations.*
           ├─ menus.*
           ├─ news.*
           ├─ payments.*
           └─ admin.*
```

**Que PUEDE hacer**:
- ✅ Absolutamente todo en su local
- ✅ Crear/editar/eliminar usuarios
- ✅ Crear/editar perfiles y permisos
- ✅ Ver auditoría
- ✅ Editar parámetros

**Que NO PUEDE hacer**:
- ❌ Acceder a otros locales
- ❌ Ser administrador global

### Ejemplo 4: Usuario God

```
Usuario: god@aljawas.local
  └─ Local: NULL (ninguno específico)
  └─ es_god: true
  └─ Acceso total a:
     ├─ Todos los locales
     ├─ Todos los usuarios
     ├─ Todos los datos
     └─ Sin restricciones
```

**Que PUEDE hacer**:
- ✅ Absolutamente todo en TODOS los locales
- ✅ Crear nuevos locales
- ✅ Crear usuarios god
- ✅ Acceder a datos de cualquier local
- ✅ Ver auditoría global

**Que NO PUEDE hacer**:
- ❌ Nada (acceso total)

---

## Implementación en Java/Quarkus

### Clase Usuario (con Hibernate Panache)

> Nota: los fragmentos de esta sección son ilustrativos y están desactualizados. Las entidades reales usan JPA sin Panache y el modelo es `usuarios.perfil_id` (N:1) → `perfiles`, `perfiles_roles` (N:M) → `roles`, `roles_permisos` (N:M) → `permisos`. Ver `app/src/main/resources/db/migration/` para el esquema vigente.

```java
@Entity
@Table(name = "usuarios")
public class Usuario extends PanacheEntity {
    @Column(nullable = false, unique = true)
    public String nombreUsuario;
    
    @Column(nullable = false, unique = true)
    public String email;
    
    @Column(name = "local_id")
    public Integer localId;
    
    @ManyToOne
    @JoinColumn(name = "perfil_id")
    public Perfil perfil;
    
    public Boolean esGod = false;
    public Boolean activo = true;
    public Boolean bloqueado = false;
    
    @Column(name = "contrasena_hash")
    public String contrasenaHash;
    
    // Métodos útiles
    public List<Rol> getRoles() {
        if (this.perfil == null) return Collections.emptyList();
        return this.perfil.getRoles();
    }
    
    public List<Permiso> getPermisos() {
        return this.getRoles().stream()
            .flatMap(r -> r.getPermisos().stream())
            .distinct()
            .collect(Collectors.toList());
    }
    
    public boolean tienePermiso(String codigoPermiso) {
        if (this.esGod) return true;  // God siempre tiene todos los permisos
        return this.getPermisos().stream()
            .anyMatch(p -> p.codigo.equals(codigoPermiso));
    }
}
```

### Clase Perfil

```java
@Entity
@Table(name = "perfiles")
public class Perfil extends PanacheEntity {
    @Column(nullable = false)
    public Integer localId;
    
    @Column(nullable = false)
    public String nombre;
    
    public String descripcion;
    public Boolean esSistema = false;
    public Boolean activo = true;
    
    @ManyToMany
    @JoinTable(
        name = "perfiles_roles",
        joinColumns = @JoinColumn(name = "perfil_id"),
        inverseJoinColumns = @JoinColumn(name = "rol_id")
    )
    public List<Rol> roles = new ArrayList<>();
    
    public List<Rol> getRoles() {
        return this.roles;
    }
}
```

### Clase Rol

```java
@Entity
@Table(name = "roles")
public class Rol extends PanacheEntity {
    @Column(name = "local_id")
    public Integer localId;  // NULL = rol global
    
    @Column(nullable = false, unique = true)
    public String nombre;
    
    public String descripcion;
    public Boolean esSistema = false;
    public Boolean esGod = false;
    public Boolean activo = true;
    
    @ManyToMany
    @JoinTable(
        name = "roles_permisos",
        joinColumns = @JoinColumn(name = "rol_id"),
        inverseJoinColumns = @JoinColumn(name = "permiso_id")
    )
    public List<Permiso> permisos = new ArrayList<>();
    
    public List<Permiso> getPermisos() {
        return this.permisos;
    }
}
```

### Clase Permiso

```java
@Entity
@Table(name = "permisos")
public class Permiso extends PanacheEntity {
    @Column(nullable = false, unique = true)
    public String codigo;  // ej. "auth.login"
    
    @Column(nullable = false)
    public String nombre;
    
    public String descripcion;
    
    @Column(nullable = false)
    public String modulo;  // auth, users, reservations, etc.
    
    public Boolean esSistema = false;
}
```

### Servicio de Autorización

```java
@ApplicationScoped
public class AuthService {
    
    public Usuario getUsuarioActual() {
        // Extrae del contexto/token JWT (implementado en auth module)
        return SecurityContextHolder.getUsuario();
    }
    
    public void verificarPermiso(String codigoPermiso) {
        Usuario usuario = getUsuarioActual();
        if (!usuario.tienePermiso(codigoPermiso)) {
            throw new ForbiddenException("No tienes permiso: " + codigoPermiso);
        }
    }
    
    public <T> List<T> filtrarPorLocal(List<T> items, Function<T, Integer> getLocalId) {
        Usuario usuario = getUsuarioActual();
        
        if (usuario.esGod) {
            return items;  // God ve todo
        }
        
        // Filtrar por local del usuario
        return items.stream()
            .filter(item -> getLocalId.apply(item).equals(usuario.localId))
            .collect(Collectors.toList());
    }
}
```

### Uso en Endpoints

```java
@Path("/reservations")
@Produces(MediaType.APPLICATION_JSON)
public class ReservationsResource {
    
    @Inject
    AuthService authService;
    
    @GET
    public List<Reserva> listar() {
        authService.verificarPermiso("reservations.listar");
        
        Usuario usuario = authService.getUsuarioActual();
        
        if (usuario.esGod) {
            return Reserva.listAll();
        } else {
            return Reserva.list("local_id", usuario.localId);
        }
    }
    
    @POST
    public Reserva crear(Reserva reserva) {
        authService.verificarPermiso("reservations.crear");
        
        Usuario usuario = authService.getUsuarioActual();
        reserva.localId = usuario.localId;  // Asignar local automáticamente
        
        reserva.persist();
        return reserva;
    }
}
```

---

## Checklist de Seguridad

Antes de deployar, verifica:

- [ ] Todos los endpoints verifican permisos
- [ ] Queries filtran por `local_id` del usuario
- [ ] Usuarios god tienen acceso total
- [ ] Usuarios normales no pueden cambiar su local_id
- [ ] Contraseñas se hashean (nunca en texto plano)
- [ ] Tokens JWT expiran
- [ ] Auditoría registra acciones críticas
- [ ] Validar entrada en endpoints
- [ ] HTTPS en producción
- [ ] SQL injection prevenido (usar prepared statements)

---

## Próximos Pasos

1. ✅ Crear tablas (V1__create_base_schema.sql)
2. ⬜ Implementar AuthResource (login/logout)
3. ⬜ Implementar UsersResource (crear/editar usuarios)
4. ⬜ Implementar PerfilesResource (admin)
5. ⬜ Agregar validación de permisos en cada endpoint
6. ⬜ Crear tests de autorización

---

## Resumen

✅ **Usuario** → único en el sistema
✅ **Perfil** → combinación de roles (N:1 con usuario, un solo perfil por usuario)
✅ **Rol** → colección de permisos
✅ **Permiso** → acción específica
✅ **Usuario God** → acceso total
✅ **Restricción de datos** → solo su local
✅ **Auditoría** → registro de todo
