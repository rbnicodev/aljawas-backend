.PHONY: help build test run dev clean install docker-build docker-run setup lint docs

# Color output
BLUE := \033[0;34m
GREEN := \033[0;32m
YELLOW := \033[1;33m
NC := \033[0m

PROJECT_NAME := aljawas-backend
VERSION := 0.1.0-SNAPSHOT

help: ## Mostrar esta ayuda
	@echo "$(BLUE)═══════════════════════════════════════════════════════════$(NC)"
	@echo "$(BLUE)Aljawas Backend - Comandos Disponibles$(NC)"
	@echo "$(BLUE)═══════════════════════════════════════════════════════════$(NC)"
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | sort | awk 'BEGIN {FS = ":.*?## "}; {printf "$(GREEN)%-20s$(NC) %s\n", $$1, $$2}'
	@echo ""

setup: ## Configuración inicial del proyecto
	@echo "$(BLUE)Configurando proyecto...$(NC)"
	@chmod +x setup.sh
	@./setup.sh
	@echo "$(GREEN)✓ Configuración completada$(NC)"

install: ## Instalar dependencias y compilar
	@echo "$(BLUE)Compilando proyecto...$(NC)"
	@mvn clean install -DskipTests -q
	@echo "$(GREEN)✓ Compilación exitosa$(NC)"

build: ## Compilar sin tests
	@echo "$(BLUE)Compilando...$(NC)"
	@mvn clean compile -q
	@echo "$(GREEN)✓ Compilación completada$(NC)"

test: ## Ejecutar tests unitarios
	@echo "$(BLUE)Ejecutando tests...$(NC)"
	@mvn test
	@echo "$(GREEN)✓ Tests completados$(NC)"

test-integration: ## Ejecutar tests de integración
	@echo "$(BLUE)Ejecutando tests de integración...$(NC)"
	@mvn verify
	@echo "$(GREEN)✓ Tests de integración completados$(NC)"

run: ## Compilar y empaquetar (JAR)
	@echo "$(BLUE)Creando paquete JAR...$(NC)"
	@mvn clean package -DskipTests -q
	@echo "$(GREEN)✓ JAR creado en target/$(NC)"

dev: ## Ejecutar en modo desarrollo (hot reload)
	@echo "$(BLUE)Iniciando servidor en modo desarrollo...$(NC)"
	@cd app && mvn quarkus:dev

dev-debug: ## Ejecutar en modo desarrollo con debugging remoto
	@echo "$(BLUE)Iniciando servidor con debugging en puerto 5005...$(NC)"
	@cd app && mvn -Ddebug quarkus:dev

prod: ## Compilar para producción
	@echo "$(BLUE)Compilando para producción...$(NC)"
	@mvn clean package -DskipTests -Dquarkus.package.type=uber-jar
	@echo "$(GREEN)✓ JAR de producción creado$(NC)"

clean: ## Limpiar artifacts de compilación
	@echo "$(BLUE)Limpiando...$(NC)"
	@mvn clean
	@rm -rf target/ .quarkus/
	@echo "$(GREEN)✓ Proyecto limpiado$(NC)"

lint: ## Verificar estilo de código
	@echo "$(BLUE)Verificando estilo de código...$(NC)"
	@mvn checkstyle:check pmd:check -q
	@echo "$(GREEN)✓ Verificación completada$(NC)"

format: ## Formatear código
	@echo "$(BLUE)Formateando código...$(NC)"
	@mvn spotless:apply -q
	@echo "$(GREEN)✓ Código formateado$(NC)"

docs: ## Generar documentación JavaDoc
	@echo "$(BLUE)Generando documentación...$(NC)"
	@mvn javadoc:javadoc
	@echo "$(GREEN)✓ Documentación generada en target/site/apidocs$(NC)"

coverage: ## Generar reporte de cobertura de tests
	@echo "$(BLUE)Generando reporte de cobertura...$(NC)"
	@mvn jacoco:report
	@echo "$(GREEN)✓ Reporte disponible en target/site/jacoco/index.html$(NC)"

check: ## Ejecutar verificación completa (compile + test + lint)
	@echo "$(BLUE)Ejecutando verificación completa...$(NC)"
	@mvn clean verify
	@echo "$(GREEN)✓ Verificación completada$(NC)"

logs: ## Seguir logs de desarrollo
	@echo "$(BLUE)Siguiendo logs (Ctrl+C para salir)...$(NC)"
	@tail -f logs/quarkus.log 2>/dev/null || echo "No hay archivo de log aún"

docker-build: ## Construir imagen Docker
	@echo "$(BLUE)Construyendo imagen Docker...$(NC)"
	@docker build -t $(PROJECT_NAME):$(VERSION) .
	@echo "$(GREEN)✓ Imagen Docker construida$(NC)"

docker-run: ## Ejecutar contenedor Docker
	@echo "$(BLUE)Ejecutando contenedor Docker...$(NC)"
	@docker run -p 8080:8080 --env-file .env $(PROJECT_NAME):$(VERSION)

git-setup: ## Configurar git flow
	@echo "$(BLUE)Configurando git flow...$(NC)"
	@git checkout -b develop 2>/dev/null || git checkout develop
	@git config commit.template .gitmessage
	@echo "$(GREEN)✓ Git flow configurado$(NC)"

git-status: ## Mostrar estado de git
	@echo "$(BLUE)Estado del repositorio:$(NC)"
	@git status

git-log: ## Mostrar últimos commits
	@echo "$(BLUE)Últimos 10 commits:$(NC)"
	@git log --oneline -10

modules: ## Listar todos los módulos
	@echo "$(BLUE)Módulos del proyecto:$(NC)"
	@ls -1 | grep -E "^(shared|auth|users|menus|reservations|news|payments|app)$$"

dependencies: ## Listar dependencias del proyecto
	@echo "$(BLUE)Dependencias principales:$(NC)"
	@mvn dependency:tree -q | head -30

update-deps: ## Actualizar dependencias
	@echo "$(BLUE)Buscando actualizaciones de dependencias...$(NC)"
	@mvn versions:display-dependency-updates -q

help-git: ## Mostrar comandos git útiles
	@echo "$(BLUE)═══════════════════════════════════════════════════════════$(NC)"
	@echo "$(BLUE)Comandos Git Útiles$(NC)"
	@echo "$(BLUE)═══════════════════════════════════════════════════════════$(NC)"
	@echo "$(YELLOW)Crear feature:$(NC)"
	@echo "  git checkout -b feature/nombre-feature"
	@echo ""
	@echo "$(YELLOW)Crear bugfix:$(NC)"
	@echo "  git checkout -b bugfix/nombre-bug"
	@echo ""
	@echo "$(YELLOW)Hacer commit:$(NC)"
	@echo "  git add ."
	@echo "  git commit -m 'feat(modulo): descripción'"
	@echo ""
	@echo "$(YELLOW)Actualizar desde upstream:$(NC)"
	@echo "  git fetch upstream"
	@echo "  git rebase upstream/develop"
	@echo ""
	@echo "$(YELLOW)Crear PR:$(NC)"
	@echo "  git push origin feature/nombre-feature"
	@echo ""

.DEFAULT_GOAL := help
