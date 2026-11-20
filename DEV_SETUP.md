# Development Quick Start Scripts

Este directorio contiene scripts y configuraciones para facilitar el desarrollo local.

## 📝 Scripts de Desarrollo

### macOS / Linux

#### 1. Iniciar todo (BD + Backend)

```bash
./dev-start.sh
```

**Qué hace**:
- Verifica Docker está corriendo
- Levanta docker-compose (BD + pgAdmin)
- Espera a que la BD esté lista
- Compila el backend
- Inicia en dev mode

#### 2. Parar todo

```bash
./dev-stop.sh
```

**Qué hace**:
- Detiene el backend (Ctrl+C en terminal)
- Detiene docker-compose
- Preserva datos de la BD

#### 3. Reset completo (si algo se rompe)

```bash
./dev-reset.sh
```

**Qué hace**:
- Detiene todo
- Elimina contenedores y volúmenes
- Levanta BD desde cero
- Aplica todas las migraciones Flyway
- Inicia backend

### Windows

Usa los mismos comandos desde PowerShell:

```powershell
.\dev-start.ps1
.\dev-stop.ps1
.\dev-reset.ps1
```

---

## 🎯 Usando Maven (Sin Scripts)

### Opción 1: Manual (Recomendado si ya tienes experiencia)

```bash
# Terminal 1: Levanta la BD
docker-compose up -d

# Terminal 2: Backend en dev mode
mvn -f app/pom.xml quarkus:dev
```

Flyway ejecutará automáticamente al startup.

### Opción 2: Con Perfil Maven (Automático)

```bash
# Una sola línea - levanta BD + backend
mvn -f app/pom.xml -Pdev quarkus:dev
```

**Qué hace**:
1. Levanta docker-compose (fase pre-integration-test)
2. Espera a que BD esté lista
3. Compila
4. Inicia dev mode
5. Flyway aplica migraciones automáticamente si la BD está vacía

---

## 🗄️ Flyway Behavior

### Si la BD está VACÍA
```
✅ Flyway crea todas las tablas (V1-V7)
✅ Aplica todas las migraciones en orden
✅ App inicia correctamente
```

### Si la BD ya EXISTE (con datos)
```
✅ Flyway verifica migraciones ejecutadas en tabla flyway_schema_history
✅ Solo aplica nuevas migraciones (si las hay)
✅ Preserva todos los datos existentes
```

### Si hay ERROR en migración
```
❌ Flyway pone BD en estado "locked"
✅ Solución: 
   docker exec aljawas-db psql -U postgres -d aljawas_dev
   DELETE FROM flyway_schema_history WHERE success = false;
   \q
   mvn -f app/pom.xml quarkus:dev
```

---

## 🔄 Workflow Típico de Desarrollo

### Día 1: Setup inicial
```bash
# Una sola vez
mvn -f app/pom.xml -Pdev quarkus:dev

# Espera a ver: "Listening on: http://0.0.0.0:8080"
# Abre: http://localhost:8080/swagger-ui
# ¡Listo!
```

### Día 2+: Continuar desarrollo
```bash
# Si dejaste containers corriendo:
mvn -f app/pom.xml quarkus:dev

# Si los paraste:
docker-compose up -d
mvn -f app/pom.xml quarkus:dev

# Si algo se rompió:
mvn -f app/pom.xml -Pdev-clean clean
mvn -f app/pom.xml -Pdev quarkus:dev
```

---

## 🌳 Git Flow (Desarrollo de Features)

**IMPORTANTE: Este proyecto usa Git Flow. Lee [AGENTS.md](./AGENTS.md) para detalles.**

### Iniciar Nueva Feature

```bash
# 1. Asegúrate que estás en develop con cambios sincronizados
git checkout develop
git pull origin develop

# 2. Crear feature branch
git checkout -b feature/nombre-descriptivo

# 3. Implementar feature con commits descriptivos
git add .
git commit -m "feat(scope): descripción

Detalles de los cambios
- Cambio 1
- Cambio 2

Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>"

# 4. Pushear feature branch
git push origin feature/nombre-descriptivo

# 5. Crear Pull Request en GitHub (base: develop)
# 6. Esperar aprobación del code review
# 7. Mergear en GitHub (con --no-ff)
# 8. Eliminar rama
git branch -d feature/nombre-descriptivo
git push origin --delete feature/nombre-descriptivo
```

### Mergear Cambios de Develop Localmente

```bash
# Si otro desarrollador mergeó cambios a develop:
git checkout feature/tu-rama
git fetch origin
git rebase origin/develop

# O si prefieres merge en lugar de rebase:
git merge origin/develop
```

### Reglas Estrictas

```
❌ NUNCA commits directos a master o develop
❌ NUNCA push sin crear feature branch
✅ SIEMPRE crea PR para code review
✅ SIEMPRE mergea con --no-ff
```

---


### "Cannot connect to Docker daemon"
```bash
# Verifica que Docker está corriendo
docker ps

# Si no, inicia Docker Desktop o daemon
```

### "port 5432 already in use"
```bash
# La BD ya está corriendo (buena señal!)
# Solo inicia el backend:
mvn -f app/pom.xml quarkus:dev

# O si necesitas reset:
docker-compose down -v
docker-compose up -d
mvn -f app/pom.xml quarkus:dev
```

### "Flyway migration failed"
```bash
# 1. Verifica los logs
docker-compose logs aljawas-db

# 2. Reset BD
docker-compose down -v

# 3. Inicia de nuevo
docker-compose up -d
mvn -f app/pom.xml quarkus:dev
```

### "Hot reload not working"
```bash
# En dev mode, presiona Ctrl+C y vuelve a ejecutar:
mvn -f app/pom.xml quarkus:dev
```

---

## 📋 Checklist Pre-Desarrollo

- [ ] Docker está corriendo
- [ ] Java 17+ instalado (`java -version`)
- [ ] Maven 3.8+ instalado (`mvn -v`)
- [ ] Clonaste el repositorio
- [ ] Leíste AGENTS.md
- [ ] Ejecutaste `docker-compose up -d`
- [ ] Ejecutaste `mvn -f app/pom.xml quarkus:dev`
- [ ] Accediste a http://localhost:8080/swagger-ui
- [ ] Probaste un endpoint en Swagger

---

## 🎯 Próximos Pasos

1. **Leer documentación**: `cat ../AGENTS.md`
2. **Ver endpoints**: http://localhost:8080/swagger-ui
3. **Acceder BD**: http://localhost:5050 (pgAdmin)
4. **Verificar logs**: `docker-compose logs -f aljawas-db`
5. **Comenzar desarrollo**: Modifica código en `src/` y recarga automáticamente

---

## 📚 Referencias

- Quarkus Dev Mode: https://quarkus.io/guides/maven-tooling#dev-mode
- Flyway: https://flywaydb.org/
- Docker Compose: https://docs.docker.com/compose/

---

**Versión**: 1.0  
**Última actualización**: 2026-11-20
