# Revisión y Corrección de POMs del Proyecto

## Objetivo
Revisar todos los archivos `pom.xml` del proyecto para permitir que se compile y arranque correctamente, incluso sin código fuente adicional.

## Cambios Realizados

### 1. Corrección de Sintaxis en shared/pom.xml
**Archivo**: `shared/pom.xml`
- Eliminada configuración malformada del plugin jandex
- Se limpió la sección `<build>`

### 2. Remoción de Plugin jandex-maven-plugin
**Archivos modificados**:
- `pom.xml` (parent)
- `shared/pom.xml`
- `auth/pom.xml`
- `users/pom.xml`
- `menus/pom.xml`
- `reservations/pom.xml`
- `news/pom.xml`
- `payments/pom.xml`

**Razón**: El plugin `org.jboss.jandex:jandex-maven-plugin:3.2.3` no está disponible en Maven Central. Quarkus gestiona automáticamente el indexado de anotaciones sin necesidad de este plugin.

### 3. Actualización de Dependencias de Testing
**Cambio**: `quarkus-junit5` → `quarkus-junit`

**Archivos actualizados**:
- `auth/pom.xml`
- `users/pom.xml`
- `menus/pom.xml`
- `reservations/pom.xml`
- `news/pom.xml`
- `payments/pom.xml`
- `app/pom.xml`

**Razón**: En Quarkus 3.31.2, el artefacto fue relocalizado de `quarkus-junit5` a `quarkus-junit`.

### 4. Código Fuente Mínimo
Se crearon las siguientes clases Java para permitir la compilación:

#### Punto de Entrada
- **app/src/main/java/com/aljawas/backend/app/Application.java**
  - Clase principal anotada con `@QuarkusMain`
  - Inicia la aplicación Quarkus

#### Modelos Compartidos
- **shared/src/main/java/com/aljawas/backend/shared/ApiResponse.java**
  - Clase genérica de respuesta reutilizable

#### Recursos REST de Módulos
Se creó un recurso REST en cada módulo de negocio:
- **auth/src/main/java/com/aljawas/backend/auth/AuthResource.java**
- **users/src/main/java/com/aljawas/backend/users/UsersResource.java**
- **menus/src/main/java/com/aljawas/backend/menus/MenusResource.java**
- **reservations/src/main/java/com/aljawas/backend/reservations/ReservationsResource.java**
- **news/src/main/java/com/aljawas/backend/news/NewsResource.java**
- **payments/src/main/java/com/aljawas/backend/payments/PaymentsResource.java**

Cada uno expone:
- Path: `/[módulo]`
- Endpoint: `/[módulo]/health`
- Método: GET
- Response: `{"status":"healthy"}`

## Verificación

### Compilación
```bash
cd /home/rmunoz/repos/aljawas-backend
mvn clean install -DskipTests
```

**Resultado**: ✅ BUILD SUCCESS

### Ejecución
```bash
cd app
mvn quarkus:dev
```

**Endpoints disponibles**:
- `GET /health` - Health check de Quarkus
- `GET /auth/health` - Health check del módulo Auth
- `GET /users/health` - Health check del módulo Users
- `GET /menus/health` - Health check del módulo Menus
- `GET /reservations/health` - Health check del módulo Reservations
- `GET /news/health` - Health check del módulo News
- `GET /payments/health` - Health check del módulo Payments

## Estructura del Proyecto

```
aljawas-backend/
├── pom.xml (parent)
├── shared/
│   ├── pom.xml
│   └── src/main/java/com/aljawas/backend/shared/
│       └── ApiResponse.java
├── auth/
│   ├── pom.xml
│   └── src/main/java/com/aljawas/backend/auth/
│       └── AuthResource.java
├── users/
│   ├── pom.xml
│   └── src/main/java/com/aljawas/backend/users/
│       └── UsersResource.java
├── menus/
│   ├── pom.xml
│   └── src/main/java/com/aljawas/backend/menus/
│       └── MenusResource.java
├── reservations/
│   ├── pom.xml
│   └── src/main/java/com/aljawas/backend/reservations/
│       └── ReservationsResource.java
├── news/
│   ├── pom.xml
│   └── src/main/java/com/aljawas/backend/news/
│       └── NewsResource.java
├── payments/
│   ├── pom.xml
│   └── src/main/java/com/aljawas/backend/payments/
│       └── PaymentsResource.java
└── app/
    ├── pom.xml
    ├── src/main/resources/application.properties
    └── src/main/java/com/aljawas/backend/app/
        └── Application.java
```

## Configuración de Aplicación

**Archivo**: `app/src/main/resources/application.properties`

Configuración existente preservada:
- Indexación de dependencias de Quarkus para todos los módulos
- Nombre de aplicación: `aljawas-backend`
- Versión: `0.1.0-SNAPSHOT`

## Próximos Pasos

1. Implementar lógica de negocio en cada módulo
2. Configurar base de datos PostgreSQL (ya configurada en properties)
3. Implementar seguridad OIDC (ya configurada como deshabilitada)
4. Agregar pruebas unitarias
5. Configurar CI/CD

## Notas

- El proyecto está listo para desarrollo con `mvn quarkus:dev`
- La configuración de base de datos está predefinida pero OIDC está deshabilitado
- Todos los módulos son compilables y la aplicación arranca sin errores
