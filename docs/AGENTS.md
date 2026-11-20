# Guía de Workflow para Agentes - Aljawas Backend

**Documento de Referencia para Mantener Consistencia en el Desarrollo**

> Este documento define cómo trabajamos en este proyecto. Si abres este repositorio en otro PC o si otra persona continúa el trabajo, debe seguir estas pautas para no romper el flujo de trabajo.

---

## 1. Estructura del Proyecto

### Layout de Directorios
```
aljawas-backend/
├── pom.xml                          # POM padre del proyecto
├── app/                             # Módulo principal de la aplicación
│   ├── pom.xml
│   ├── src/main/java/
│   ├── src/main/resources/
│   │   └── application.properties   # Configuración centralizada
│   └── src/test/
├── auth/                            # Módulo de autenticación (MVP OAuth2)
│   ├── pom.xml
│   ├── src/main/java/
│   │   ├── annotation/              # @Secure, @RequiresRole, etc.
│   │   ├── dto/                     # Data transfer objects
│   │   ├── enums/                   # Enums (roles, etc.)
│   │   ├── filter/                  # Filtros JAX-RS (JwtFilter, etc.)
│   │   ├── model/                   # Entidades Panache
│   │   ├── oauth/                   # OAuth clients (Google, Facebook, Apple)
│   │   ├── resource/                # Endpoints REST
│   │   ├── service/                 # Lógica de negocio
│   │   └── util/                    # Utilidades
│   ├── src/main/resources/
│   └── src/test/java/
├── users/                           # Módulo de usuarios (vacío - Fase 2)
├── reservations/                    # Módulo de reservas
├── menus/                           # Módulo de menús
├── news/                            # Módulo de noticias
├── payments/                        # Módulo de pagos
├── shared/                          # Código compartido entre módulos
├── docs/                            # Documentación
│   ├── OAUTH_IMPLEMENTATION.md
│   ├── OAUTH_TESTING_GUIDE.md
│   ├── OAUTH_MVP_SUMMARY.md
│   ├── TEST_SUITE.md
│   ├── INTEGRATION_TESTS_TEMPLATE.md
│   ├── TODOS.md                     # Este archivo
│   └── AGENTS.md                    # Guía de workflow (tú estás aquí)
└── .git/                            # Control de versiones
```

### Módulos Maven
- **aljawas-backend**: POM padre (gestiona versiones)
- **shared**: Código compartido (modelos generales, utilidades comunes)
- **auth**: Autenticación y autorización (OAuth2, JWT, RBAC)
- **users**: Gestión de usuarios (Fase 2)
- **reservations**: Sistema de reservas
- **menus**: Gestión de menús
- **news**: Noticias y comunicados
- **payments**: Pagos
- **app**: Aplicación principal que agrupa todo

---

## 2. Convenciones de Código

### Naming Conventions

#### Clases
```java
// OAuth Clients (REST clients para providers)
public class GoogleOAuthClient { }
public class FacebookOAuthClient { }

// Services (lógica de negocio)
public class OAuthService { }
public class JwtService { }

// Resources (endpoints REST)
public class AuthResource { }

// Models (entidades Panache ORM)
public class OAuthToken extends PanacheEntity { }

// DTOs (transferencia de datos)
public class LoginResponse { }
public class JwtPayload { }

// Filters (filtros JAX-RS)
public class JwtFilter implements ContainerRequestFilter { }

// Utilities (clases estáticas)
public class JwtParser { }

// Enums
public enum UserRole { }

// Exceptions (excepciones personalizadas)
public class ForbiddenAccessException extends Exception { }
```

#### Métodos
```java
// OAuth flows
public LoginResponse procesarCallbackGoogle(String code, ...) { }
public LoginResponse procesarCallbackFacebook(String code, ...) { }
public LoginResponse procesarCallbackApple(String code, ...) { }

// JWT operations
public String generarJwt(Integer usuarioId, ...) { }
public RefreshToken generarRefreshToken(Integer usuarioId, ...) { }

// Utility methods
public static JwtPayload parseAndValidate(String token) { }
```

#### Variables
```java
// OAuth
String accessToken;
String refreshToken;
String clientId;
String clientSecret;
String redirectUri;

// JWT
String jwt;
String jwtSecret;
Integer expiresInHours;

// User data
Integer usuarioId;
String email;
Integer localId;
Boolean esGod;
Set<UserRole> roles;
```

#### Constants
```java
private static final String AUTHORIZATION_HEADER = "Authorization";
private static final String BEARER_PREFIX = "Bearer ";
private static final Long TOKEN_EXPIRATION_SECONDS = 86400L;
private static final Integer JWT_EXPIRATION_HOURS = 24;
```

### Logging
```java
// En clases @ApplicationScoped o con Logger inyectado
private static final Logger log = Logger.getLogger(ClassName.class);

// Niveles según contexto
log.debug("Validating JWT for user: " + userId);     // Operaciones normales
log.info("User authenticated: " + email);              // Eventos importantes
log.warn("Token refresh failed for user: " + userId);  // Anomalías
log.error("OAuth callback error: " + provider, e);     // Errores críticos
```

### Comments
- Solo comentar código que NO es obvio
- NO comentar getters/setters triviales
- Explicar WHY, no WHAT
- Usar `/** JavaDoc */` para métodos públicos

```java
// BIEN
// Facebook devuelve picture en estructura anidada Picture.data.url
String pictureUrl = userInfo.picture.data.url;

// NO BIEN - obvio por el código
String pictureUrl = userInfo.picture.data.url; // Obtener URL de foto

// BIEN - cuando es complejo
// Validamos que el token no esté expirado comparando epoch seconds
long currentTimeInSeconds = System.currentTimeMillis() / 1000;
if (expiration < currentTimeInSeconds) {
    throw new RuntimeException("Token has expired");
}
```

---

## 3. Git Workflow

### Ramas
```
master              # Producción estable (protegida)
  ↑
develop             # Rama de integración (rama principal de desarrollo)
  ↑
feature/*           # Ramas de features
  ├── feature/oauth-authentication     ✅ COMPLETADA
  ├── feature/rbac-roles               (PRÓXIMA)
  ├── feature/user-profiles            (FUTURA)
  └── feature/xxx

hotfix/*            # Ramas de correcciones críticas
  └── hotfix/jwt-expiration-bug
```

### Convenciones de Commits

```bash
# Commits DEBEN tener:
# 1. Tipo de cambio
# 2. Descripción corta (< 50 caracteres)
# 3. Descripción larga si es necesario
# 4. Referencia a issues si aplica
# 5. Co-authored-by trailer

# Tipos de commits
feat:   Nuevo feature o funcionalidad
fix:    Corrección de bugs
docs:   Cambios de documentación
test:   Nuevos tests o cambios en tests
refactor: Refactorización sin cambiar funcionalidad
chore:  Tasks administrativas, dependencias

# Ejemplos buenos
git commit -m "feat: implement Facebook OAuth callback flow

- Add exchangeCodeForToken method to FacebookOAuthClient
- Implement procesarCallbackFacebook in OAuthService
- Handle nested picture data from Facebook API

Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>"

git commit -m "test: add 6 new JWT filter tests

- Test JWT validation success path
- Test expired token rejection
- Test malformed JWT handling

Fixes: #123

Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>"

git commit -m "docs: update OAuth implementation guide"

git commit -m "chore: bump quarkus version to 3.31.2"
```

### Flujo de Features

#### 1. Crear Feature Branch
```bash
git checkout develop
git pull origin develop
git checkout -b feature/nombre-feature
```

#### 2. Desarrollar (Commits frecuentes)
```bash
# Cambios pequeños y lógicos
git add src/main/java/com/aljawas/backend/auth/oauth/FacebookOAuthClient.java
git commit -m "feat: add Facebook token exchange endpoint"

git add auth/src/test/java/com/aljawas/backend/auth/filter/JwtFilterTest.java
git commit -m "test: add JWT filter validation tests"

git add docs/TODOS.md
git commit -m "docs: update TODO list with RBAC tasks"
```

#### 3. Mantener Feature Actualizada
```bash
git fetch origin
git rebase origin/develop  # NO git merge (mantener historial limpio)
```

#### 4. Antes de Merge
```bash
# 1. Compilar y tests en local
mvn clean install

# 2. Verificar que todo compila y tests pasan
# 3. Revisar commits
git log origin/develop..HEAD

# 4. Rebasar si hay cambios en develop
git rebase origin/develop

# 5. Force push si rebaseamos
git push origin feature/nombre-feature -f
```

#### 5. Merge a Develop
```bash
git checkout develop
git pull origin develop
git merge --no-ff feature/nombre-feature  # --no-ff crea merge commit
git push origin develop

# Eliminar feature branch
git branch -d feature/nombre-feature
git push origin -d feature/nombre-feature
```

#### 6. Release (Crear Tag)
```bash
git tag -a v0.1.0-oauth-mvp -m "OAuth2 MVP with Google, Facebook, Apple OAuth..."
git push origin v0.1.0-oauth-mvp
```

### Reglas Importantes
- ❌ NUNCA commitear a master directamente
- ❌ NUNCA forzar push a develop
- ✅ SIEMPRE rebasar feature branches antes de merge
- ✅ SIEMPRE escribir commit messages descriptivos
- ✅ SIEMPRE incluir Co-authored-by trailer
- ✅ Un feature = una rama = un Pull Request lógico

---

## 4. Desarrollo Local

### Setup Inicial (Primera vez)
```bash
# 1. Clonar repositorio
git clone https://github.com/aljawas/aljawas-backend.git
cd aljawas-backend

# 2. Verificar que tienes Java 25
java -version  # Debe ser Java 25 o superior

# 3. Crear archivo local.properties con configuración local
cat > local.properties << EOF
# Local development settings
app.oauth.base-url=http://localhost:8080
app.jwt.secret=dev-secret-key-do-not-use-in-production

# OAuth credentials (get from your provider dashboards)
app.oauth.google.client-id=YOUR_GOOGLE_CLIENT_ID
app.oauth.google.client-secret=YOUR_GOOGLE_CLIENT_SECRET
app.oauth.facebook.client-id=YOUR_FACEBOOK_CLIENT_ID
app.oauth.facebook.client-secret=YOUR_FACEBOOK_CLIENT_SECRET
app.oauth.apple.client-id=YOUR_APPLE_CLIENT_ID
app.oauth.apple.client-secret=YOUR_APPLE_CLIENT_SECRET
EOF

# 4. Verificar que git está configurado
git config user.name "Tu Nombre"
git config user.email "tu.email@example.com"

# 5. Build inicial
mvn clean install
```

### Workflow Diario

#### Antes de Comenzar (cada sesión)
```bash
# 1. Estar en develop
git checkout develop

# 2. Actualizar rama
git pull origin develop

# 3. Crear/cambiar a feature branch
git checkout feature/nombre-o-existente

# 4. Verificar estado
git status
```

#### Durante Desarrollo
```bash
# 1. Compilar frecuentemente
mvn -pl auth clean compile

# 2. Ejecutar solo los tests afectados
mvn -pl auth test -Dtest=JwtFilterTest

# 3. Commits pequeños y lógicos
git add archivo1.java archivo2.java
git commit -m "feat: descripción corta y específica"

# 4. Push frecuente a tu rama
git push origin feature/nombre-feature
```

#### Antes de Terminar (cada sesión)
```bash
# 1. Compilar y tests completos del módulo afectado
mvn -pl auth clean test

# 2. Build de la aplicación completa
mvn clean install

# 3. Revisar que no quedan cambios sin commitear
git status

# 4. Ver últimos commits
git log --oneline -5
```

### IDE Setup (Recomendado)

#### IntelliJ IDEA
```
1. File → Open → Seleccionar carpeta aljawas-backend
2. Debe detectar automáticamente POM Maven
3. IDE → Preferences → Maven → Runner
   - VM options: -Xmx2G
4. IDE → Preferences → Java → Compiler
   - Target bytecode version: 25
5. Configurar Run Configuration para Quarkus:
   - Run → Edit Configurations
   - Add New → Maven
   - Command line: quarkus:dev
   - Working directory: $PROJECT_DIR/app
```

#### VS Code
```
1. Instalar extensiones:
   - Extension Pack for Java
   - Maven for Java
   - Quarkus Tools
2. Abrir carpeta del proyecto
3. Crear .vscode/settings.json:
   {
     "java.compile.nullAnalysis.mode": "automatic",
     "maven.executable.preferMavenFromPath": true
   }
```

### Comandos Maven Frecuentes

```bash
# Compilar módulo específico
mvn -pl auth clean compile

# Ejecutar tests de un módulo
mvn -pl auth test

# Ejecutar solo una clase de test
mvn -pl auth test -Dtest=JwtFilterTest

# Build completo (todos los módulos)
mvn clean install

# Build sin tests
mvn clean install -DskipTests

# Ejecutar aplicación en desarrollo
mvn -f app/pom.xml quarkus:dev

# Generar reporte de cobertura
mvn -pl auth jacoco:report

# Verificar dependencias
mvn dependency:tree -pl auth

# Limpiar local Maven cache
mvn clean -pl auth
rm -rf ~/.m2/repository/com/aljawas
```

---

## 5. Testing

### Principios
- ✅ Un test por comportamiento (no por clase)
- ✅ Nombres descriptivos: `testJwtValidationSuccessPath()`
- ✅ Arrange-Act-Assert pattern
- ✅ Mocks para dependencias externas
- ✅ Tests independientes (sin orden específico)
- ❌ NO tests de implementación interna
- ❌ NO hardcoding de valores

### Estructura de Test
```java
@DisplayName("Nombre Descriptivo")
class MyFeatureTest {
    
    private MyService service;
    private MockedDependency dependency;
    
    @BeforeEach
    void setUp() {
        // Setup común para todos los tests
        dependency = mock(MockedDependency.class);
        service = new MyService(dependency);
    }
    
    @Test
    @DisplayName("Should do X when Y condition is met")
    void testXWhenY() {
        // ARRANGE
        String input = "test";
        when(dependency.call(input)).thenReturn("result");
        
        // ACT
        String output = service.process(input);
        
        // ASSERT
        assertEquals("expected", output);
        verify(dependency).call(input);
    }
    
    @Test
    @DisplayName("Should throw exception when Z")
    void testExceptionWhenZ() {
        // ARRANGE
        when(dependency.fail()).thenThrow(new RuntimeException("error"));
        
        // ACT & ASSERT
        assertThrows(RuntimeException.class, () -> service.failOperation());
    }
}
```

### Cobertura de Tests
- Mínimo 80% de cobertura en código crítico (OAuth, JWT)
- 100% en rutas happy-path
- Cubrir edge cases y error handling
- Tests de integración para flujos complejos

### Ejecutar Tests
```bash
# Tests del módulo auth
mvn -pl auth test

# Tests de clase específica
mvn -pl auth test -Dtest=JwtFilterTest

# Tests de método específico
mvn -pl auth test -Dtest=JwtFilterTest#testParseAndValidateValidJwt

# Con reporte de cobertura
mvn -pl auth test jacoco:report

# Ver reporte
open target/site/jacoco/index.html
```

---

## 6. Documentación

### Ubicación
```
docs/
├── AGENTS.md                        # Esta guía
├── TODOS.md                         # Lista de tareas
├── OAUTH_IMPLEMENTATION.md          # Detalles técnicos OAuth
├── OAUTH_MVP_SUMMARY.md             # Resumen del MVP
├── OAUTH_TESTING_GUIDE.md           # Guía de testing
├── TEST_SUITE.md                    # Resultados de tests
├── INTEGRATION_TESTS_TEMPLATE.md    # Template para tests
└── RBAC_GUIDE.md                    # (Próximo - Fase 2)
```

### Convenciones
- Markdown format (.md)
- Título con #
- Tablas de contenido para docs largos
- Código con bloques ``` ```
- Links a archivos del proyecto
- Screenshots si es visual
- Actualizar cuando hay cambios significativos

---

## 7. Code Review Checklist

Antes de mergear a develop, verificar:

### Funcionalidad
- [ ] Feature está completo según especificación
- [ ] Código compila sin warnings
- [ ] Tests pasan al 100%
- [ ] No hay regresiones en tests existentes
- [ ] Error handling está completo

### Código
- [ ] Sigue naming conventions del proyecto
- [ ] No hay código duplicado
- [ ] Métodos tienen un solo propósito
- [ ] Logging está en nivel apropiado
- [ ] No hay hardcoding de valores

### Tests
- [ ] Mínimo 80% cobertura
- [ ] Tests son independientes
- [ ] Nombres de tests son descriptivos
- [ ] No hay tests pendientes (skip)

### Documentación
- [ ] README/docs actualizados
- [ ] Javadoc en métodos públicos
- [ ] Commit messages descriptivos
- [ ] TODOs actualizados si aplica

### Seguridad
- [ ] No hay credentials en código
- [ ] Validación de inputs
- [ ] Manejo correcto de excepciones
- [ ] Logs no exponen información sensible

---

## 8. Troubleshooting Común

### Problema: Tests fallan localmente
```bash
# Solución
1. Limpiar cache Maven
mvn -pl auth clean test

2. Regenerar archivos IDE
rm -rf .idea
rm -rf target

3. Verificar Java version
java -version  # Debe ser 25+

4. Ver error completo
mvn -pl auth test -e
```

### Problema: Compilación lenta
```bash
# Solución
mvn -DskipTests clean install  # Saltar tests
mvn -T 1C install              # Parallelizar builds
# Ajustar -Xmx en IDE settings a 2GB o más
```

### Problema: Cambios en Git no se ven
```bash
# Solución
git add .
git status          # Verificar estado
git reset           # Si agregaste algo que no querías
git checkout -- .   # Descartar cambios locales (cuidado!)
```

### Problema: Merge conflict
```bash
# Solución
1. Identificar archivos en conflicto
git status

2. Abrir archivo y buscar <<<<<<< HEAD
# Resolver manualmente o con herramienta
# (VSCode/IntelliJ muestran botones para resolver)

3. Después de resolver
git add archivo-resuelto
git commit -m "resolve merge conflict"
```

### Problema: "Branch has diverged"
```bash
# Solución
git rebase origin/develop  # (NO git merge)
git push origin feature/nombre-feature -f

# Explicación: rebase mantiene historial linpio
# -f force es necesario porque cambiamos historio local
```

---

## 9. Status Actual del Proyecto

### Fase Completada ✅
- **Fase 1: OAuth2 MVP**
  - [x] Google OAuth implementation
  - [x] Facebook OAuth implementation
  - [x] Apple OAuth implementation
  - [x] JWT Service (generation & validation)
  - [x] JWT Filter for protected endpoints
  - [x] Database models (OAuthToken, RefreshToken, SesionActiva)
  - [x] 67 unit tests (100% passing)
  - [x] Complete project build (SUCCESS)
  - [x] Merged to develop
  - [x] Tagged v0.1.0-oauth-mvp

### Próxima Fase 🚀
- **Fase 2: RBAC (Role-Based Access Control)**
  - [ ] Create UserRole enum
  - [ ] Create @RequiresRole annotation
  - [ ] Implement RoleValidationFilter
  - [ ] Add 8+ RBAC tests
  - [ ] Integration with OAuthService
  - [ ] Profile system (1:N roles)
  - [ ] Endpoints for role management

### Ramas Actuales
```
* develop              (HEAD) ← Próximo trabajo aquí
  feature/oauth-authentication (completada, puede eliminarse)
  master               (no tocar)
```

---

## 10. Checklist para Nuevos Desarrolladores

Si acabas de clonar el proyecto:

- [ ] `git checkout develop`
- [ ] `mvn clean install` (compilar y verificar)
- [ ] Leer OAUTH_MVP_SUMMARY.md (entender qué está hecho)
- [ ] Leer TODOS.md (ver próximo trabajo)
- [ ] Leer este documento (AGENTS.md)
- [ ] Configurar IDE con Java 25
- [ ] Crear feature branch para tu tarea
- [ ] Verificar que tests pasan: `mvn test`
- [ ] Seguir convenciones de este documento
- [ ] Comunicar cambios significativos antes de mergear

---

## 11. Contacto y Escalaciones

Cuando algo no esté claro o se necesite decisión:

### Decisiones de Arquitectura
- Revisar OAUTH_IMPLEMENTATION.md
- Revisar código de OAuth*Service.java
- Si no está documentado, crear issue/TODO

### Cambios de Convenciones
- Proponer en documento
- Agregar justificación
- Actualizar AGENTS.md

### Bugs o Issues
- Crear issue en GitHub (si existe)
- Referenciar en commits: `Fixes #123`
- Crear hotfix branch si es crítico

### Consultas Técnicas
- Revisar código relacionado
- Revisar documentación existente
- Preguntar/comentar en PR

---

## 12. Resumen Rápido

| Aspecto | Regla |
|--------|-------|
| **Rama Principal** | develop |
| **Crear Features** | feature/nombre-descriptivo |
| **Commits** | Pequeños, frecuentes, descriptivos |
| **Tests** | Siempre pasan antes de merge |
| **Compilar** | `mvn clean install` |
| **Merge** | `--no-ff` para mantener historial |
| **Código** | Sigue naming conventions |
| **Docs** | Actualizar cuando hay cambios |
| **Logging** | DEBUG/INFO para normal, WARN/ERROR para problemas |
| **Co-author** | Incluir siempre en commits |

---

**Documento Versión**: 1.0  
**Última Actualización**: 2026-11-20  
**Responsable**: OAuth2 MVP Team  
**Estado**: Vigente - Próximo Update: Post Fase 2

---

## Apéndice A: Comandos Rápidos

```bash
# Crear y cambiar a feature branch
git checkout -b feature/mi-tarea develop

# Ver qué cambios tienes localmente
git diff

# Ver qué va a ir en el commit
git diff --staged

# Ver historial
git log --oneline -10

# Descartar cambios en un archivo
git checkout -- ruta/archivo.java

# Rebasar mi rama con develop
git rebase origin/develop

# Commitear cambios
git commit -m "tipo: descripción breve"

# Pushear mi rama
git push origin feature/mi-tarea

# Mergear a develop (desde develop)
git merge --no-ff feature/mi-tarea

# Ver estado de git
git status

# Ver ramas locales
git branch

# Ver todas las ramas
git branch -a

# Cambiar de rama
git checkout nombre-rama

# Eliminar rama local
git branch -d nombre-rama

# Eliminar rama remota
git push origin -d nombre-rama

# Ver commits no pusheados
git log origin/develop..HEAD

# Ver tags
git tag

# Crear tag
git tag -a v0.X.X -m "descripción"

# Pushear tag
git push origin v0.X.X
```

---

**¡Bienvenido al proyecto! Sigue estas pautas y el desarrollo será fluido. 🚀**
