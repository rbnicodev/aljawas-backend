# Changelog

Todos los cambios notables en este proyecto serán documentados en este archivo.

El formato está basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.0.0/),
y este proyecto se adhiere a [Semantic Versioning](https://semver.org/es/).

## [Unreleased]

### Added
- Inicialización de proyecto Git
- Estructura base de microservicios Quarkus
- Módulos: auth, users, menus, reservations, news, payments, shared, app
- Configuración de Maven con 9 módulos
- Endpoints de health check en cada módulo
- Clase de respuesta genérica (ApiResponse)
- Configuración de CORS
- Documentación básica (README, CONTRIBUTING)
- Scripts de setup y Makefile para facilitar desarrollo
- Configuración de VSCode
- Plantilla de commits convencionales

### Changed
- Actualización de quarkus-junit5 a quarkus-junit
- Remoción de plugin jandex-maven-plugin no disponible

### Fixed
- Corrección de sintaxis en shared/pom.xml

## [0.1.0] - 2026-11-20

### Added
- Inicialización del proyecto
- Estructura base de microservicios
- Configuración Maven
- Documentación inicial

---

## Tipos de Cambios

**Added** para nuevas características.
**Changed** para cambios en funcionalidad existente.
**Deprecated** para funcionalidad que pronto será removida.
**Removed** para funcionalidad removida.
**Fixed** para correcciones de bugs.
**Security** para vulnerabilidades.

## Versionado

Este proyecto usa [Semantic Versioning](https://semver.org/es/):

- **MAJOR**: Cambios incompatibles en la API (X.0.0)
- **MINOR**: Nuevas características compatibles con versiones anteriores (0.X.0)
- **PATCH**: Correcciones de bugs (0.0.X)

Ejemplo: `1.2.3`
- 1 = versión mayor
- 2 = versión menor
- 3 = versión de parche

## Cómo Registrar Cambios

1. Crear una sección para cada cambio significativo
2. Usar los tipos de cambios anteriores
3. Mantener el formato consistente
4. Incluir referencias a issues cuando sea posible

Ejemplo:

```markdown
## [1.0.0] - 2026-12-01

### Added
- Nuevo endpoint para crear usuarios (#123)
- Autenticación con OIDC (#124)

### Fixed
- Corregir validación de email (#125)

### Breaking Changes
- Cambiar estructura de respuesta de API
```

## Publicación de Versiones

Para publicar una nueva versión:

1. Actualizar versión en pom.xml
2. Actualizar CHANGELOG.md
3. Crear tag: `git tag -a v1.0.0 -m "Versión 1.0.0"`
4. Push: `git push --tags`

---

**Última actualización:** 20 de Noviembre de 2026
