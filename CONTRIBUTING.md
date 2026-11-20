# Guía de Contribución

Gracias por tu interés en contribuir a Aljawas Backend. Este documento proporciona directrices y procedimientos para contribuir al proyecto.

## 📋 Tabla de Contenidos

1. [Código de Conducta](#código-de-conducta)
2. [Cómo Contribuir](#cómo-contribuir)
3. [Proceso de Pull Request](#proceso-de-pull-request)
4. [Estándares de Código](#estándares-de-código)
5. [Commits](#commits)
6. [Testing](#testing)
7. [Documentación](#documentación)

## 🤝 Código de Conducta

Este proyecto se rige por un Código de Conducta. Al participar, se espera que respetes el siguiente código:

- Sé respetuoso y considerado en todas las interacciones
- Acepta críticas constructivas de buena fe
- Enfócate en lo que es mejor para la comunidad
- Muestra empatía con otros miembros

## 🔧 Cómo Contribuir

### 1. Fork del Repositorio

```bash
# Haz fork del repositorio en GitHub
# Clona tu fork
git clone https://github.com/[tu-usuario]/aljawas-backend.git
cd aljawas-backend

# Añade upstream
git remote add upstream https://github.com/[propietario]/aljawas-backend.git
```

### 2. Crear Rama de Desarrollo

```bash
# Actualiza main
git fetch upstream
git checkout main
git merge upstream/main

# Crea rama de feature
git checkout -b feature/nombre-de-feature
```

### 3. Hacer Cambios

- Edita los archivos necesarios
- Mantén los cambios enfocados en un objetivo
- Escribe código limpio y bien documentado

### 4. Commits Locales

```bash
# Revisa los cambios
git status
git diff

# Añade cambios
git add .

# Haz commit con mensaje descriptivo
git commit -m "feat(modulo): descripción clara del cambio"
```

## 🔄 Proceso de Pull Request

### Antes de Enviar

1. **Actualiza tu rama** con los últimos cambios de upstream:
   ```bash
   git fetch upstream
   git rebase upstream/develop
   ```

2. **Ejecuta tests locales**:
   ```bash
   mvn clean verify
   ```

3. **Revisa tu código**:
   ```bash
   git log --oneline origin/develop..HEAD
   git diff origin/develop
   ```

### Enviando el PR

1. **Push a tu fork**:
   ```bash
   git push origin feature/nombre-de-feature
   ```

2. **Crea un Pull Request** en GitHub con:
   - Título claro y descriptivo
   - Descripción detallada del cambio
   - Referencia a issues relacionados (#123)
   - Checklist de verificación

3. **Plantilla de PR**:
   ```markdown
   ## Descripción
   Breve descripción del cambio.

   ## Tipo de Cambio
   - [ ] Bug fix
   - [ ] New feature
   - [ ] Breaking change
   - [ ] Documentation update

   ## Cambios Propuestos
   - Cambio 1
   - Cambio 2

   ## Testing
   - [ ] Tests unitarios agregados/actualizados
   - [ ] Tests de integración pasan
   - [ ] No hay regresiones

   ## Checklist
   - [ ] Mi código sigue el estilo del proyecto
   - [ ] He ejecutado `mvn clean verify` localmente
   - [ ] La documentación está actualizada
   - [ ] Mis commits tienen mensajes descriptivos

   Closes #123
   ```

### Durante la Revisión

- Responde a comentarios de forma oportuna
- Haz cambios solicitados en nuevos commits
- Reclama nuevas revisiones cuando esté listo
- Mantén la conversación profesional y constructiva

## 📐 Estándares de Código

### Java

- **Estilo**: Google Java Style Guide
- **Formato**: 4 espacios de indentación
- **Límite de línea**: 120 caracteres
- **Nomenclatura**:
  - Clases: `PascalCase` (ej: `UserService`)
  - Métodos: `camelCase` (ej: `getUserById`)
  - Constantes: `UPPER_SNAKE_CASE` (ej: `MAX_USERS`)

### Calidad de Código

```bash
# Ejecutar análisis
mvn clean verify

# Verificar estilo
mvn checkstyle:check

# Análisis estático
mvn pmd:check
```

### Convenciones

- Usa `final` para variables que no cambien
- Prefiere `var` para tipos obvios en Java 10+
- Evita `null`, usa `Optional`
- Documenta con JavaDoc métodos públicos
- Mantén métodos pequeños y enfocados

Ejemplo:

```java
/**
 * Obtiene un usuario por su ID.
 *
 * @param userId el ID del usuario
 * @return Optional con el usuario si existe
 * @throws IllegalArgumentException si el ID es inválido
 */
public Optional<User> getUserById(Long userId) {
    if (userId <= 0) {
        throw new IllegalArgumentException("User ID must be positive");
    }
    return userRepository.findById(userId);
}
```

## 📝 Commits

### Formato

Usamos [Conventional Commits](https://www.conventionalcommits.org/):

```
<type>(<scope>): <subject>

<body>

<footer>
```

### Tipos

- `feat`: Nueva característica
- `fix`: Corrección de bug
- `docs`: Cambios en documentación
- `style`: Cambios de formato/estilo
- `refactor`: Refactorización sin cambios funcionales
- `perf`: Mejoras de rendimiento
- `test`: Cambios en tests
- `chore`: Cambios en build, dependencias, etc
- `ci`: Cambios en CI/CD

### Ejemplos

```bash
# Característica nueva
git commit -m "feat(users): agregar endpoint para obtener perfil de usuario"

# Corrección de bug
git commit -m "fix(auth): resolver validación de token OIDC expirado"

# Documentación
git commit -m "docs: actualizar instrucciones de instalación"

# Con cuerpo
git commit -m "feat(menus): agregar filtros avanzados

- Filtro por categoría
- Filtro por disponibilidad
- Filtro por rango de precio"
```

## 🧪 Testing

### Requisitos

- **Cobertura mínima**: 80% en métodos públicos
- **Tests unitarios**: Escribir para toda lógica nueva
- **Tests de integración**: Para endpoints REST

### Ejecutar Tests

```bash
# Tests unitarios
mvn test

# Tests de integración
mvn verify

# Tests específicos
mvn test -Dtest=UserServiceTest

# Con reporte de cobertura
mvn jacoco:report
```

### Estructura de Tests

```java
@QuarkusTest
class UserServiceTest {
    
    @Inject
    UserService userService;
    
    @Test
    void shouldGetUserById() {
        // Given
        Long userId = 1L;
        
        // When
        Optional<User> result = userService.getUserById(userId);
        
        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(userId);
    }
    
    @Test
    void shouldThrowExceptionForInvalidId() {
        // Given
        Long invalidId = -1L;
        
        // When/Then
        assertThatThrownBy(() -> userService.getUserById(invalidId))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
```

## 📚 Documentación

### Tipos de Documentación

1. **JavaDoc**: Para APIs públicas
2. **Comentarios**: Para lógica compleja
3. **README**: Instrucciones de uso
4. **CHANGELOG**: Cambios por versión

### JavaDoc Obligatorio

- Clases públicas
- Métodos públicos
- Parámetros complejos
- Valores de retorno importantes
- Excepciones lanzadas

Ejemplo:

```java
/**
 * Gestiona operaciones de usuarios.
 * Proporciona funcionalidades para crear, actualizar y eliminar usuarios.
 *
 * @author Tu Nombre
 * @version 1.0
 */
public class UserService {
    
    /**
     * Crea un nuevo usuario.
     *
     * @param createUserRequest datos del usuario a crear
     * @return el usuario creado
     * @throws IllegalArgumentException si los datos son inválidos
     * @throws DuplicateEmailException si el email ya existe
     */
    public User createUser(CreateUserRequest createUserRequest) {
        // implementación
    }
}
```

## 🎯 Checklist Final

Antes de enviar tu PR, verifica:

- [ ] Código compilado sin errores: `mvn clean compile`
- [ ] Tests pasados: `mvn test`
- [ ] Verificación completa: `mvn clean verify`
- [ ] Commits con mensajes descriptivos
- [ ] Código sigue estándares del proyecto
- [ ] Documentación actualizada
- [ ] Sin cambios sin relacionar
- [ ] Rama actualizada con upstream

## 🚀 Después de Merge

Una vez tu PR es mergeado:

1. Elimina tu rama local: `git branch -d feature/nombre`
2. Elimina tu rama remota: `git push origin --delete feature/nombre`
3. Actualiza tu local: `git fetch upstream && git checkout develop && git merge upstream/develop`

## ❓ Ayuda

- **Issues**: Usa etiquetas para categorizar
- **Discussions**: Para preguntas y debates
- **Wiki**: Documentación técnica
- **Email**: contacto@aljawas.com

---

¡Gracias por contribuir a Aljawas Backend!
