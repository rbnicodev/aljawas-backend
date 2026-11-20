#!/bin/bash

# Script de configuración inicial para Aljawas Backend
# Uso: ./setup.sh

set -e

echo "╔═══════════════════════════════════════════════════════════════╗"
echo "║          Configuración Inicial - Aljawas Backend              ║"
echo "╚═══════════════════════════════════════════════════════════════╝"
echo ""

# Colores
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Función para imprimir mensajes
print_status() {
    echo -e "${BLUE}[*]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[✓]${NC} $1"
}

print_error() {
    echo -e "${RED}[✗]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[!]${NC} $1"
}

# Verificar requisitos
print_status "Verificando requisitos..."

if ! command -v java &> /dev/null; then
    print_error "Java no está instalado. Por favor instala Java 25+"
    exit 1
fi

JAVA_VERSION=$(java -version 2>&1 | grep -oP 'version "\K[^"]+')
print_success "Java $JAVA_VERSION encontrado"

if ! command -v mvn &> /dev/null; then
    print_error "Maven no está instalado. Por favor instala Maven 3.9+"
    exit 1
fi

MVN_VERSION=$(mvn -v | grep "Apache Maven" | awk '{print $3}')
print_success "Maven $MVN_VERSION encontrado"

if ! command -v git &> /dev/null; then
    print_error "Git no está instalado"
    exit 1
fi

print_success "Git encontrado"

echo ""
print_status "Configurando variables de entorno..."

# Crear archivo .env si no existe
if [ ! -f .env ]; then
    cp .env.example .env
    print_success ".env creado a partir de .env.example"
    print_warning "Asegúrate de actualizar .env con tus valores específicos"
else
    print_success ".env ya existe"
fi

echo ""
print_status "Compilando el proyecto..."

mvn clean install -DskipTests -q

if [ $? -eq 0 ]; then
    print_success "Compilación exitosa"
else
    print_error "La compilación falló"
    exit 1
fi

echo ""
print_status "Verificando estructura de directorios..."

# Verificar que existan todos los módulos
MODULES=("shared" "auth" "users" "menus" "reservations" "news" "payments" "app")

for module in "${MODULES[@]}"; do
    if [ -d "$module" ]; then
        print_success "Módulo $module encontrado"
    else
        print_error "Módulo $module no encontrado"
        exit 1
    fi
done

echo ""
print_status "Verificando git..."

if [ -d .git ]; then
    print_success "Repositorio git inicializado"
    
    # Verificar ramas
    CURRENT_BRANCH=$(git rev-parse --abbrev-ref HEAD)
    print_success "Rama actual: $CURRENT_BRANCH"
    
    # Crear ramas de desarrollo si no existen
    if ! git rev-parse --verify develop &> /dev/null; then
        print_status "Creando rama develop..."
        git checkout -b develop
        print_success "Rama develop creada"
    else
        print_success "Rama develop ya existe"
    fi
else
    print_error "Repositorio git no inicializado"
    exit 1
fi

echo ""
print_status "Verificando base de datos..."

if command -v psql &> /dev/null; then
    if psql -U postgres -d aljawas -c "SELECT 1" &> /dev/null; then
        print_success "Base de datos aljawas existe"
    else
        print_warning "Base de datos aljawas no existe"
        read -p "¿Deseas crear la base de datos? (s/n) " -n 1 -r
        echo
        if [[ $REPLY =~ ^[Ss]$ ]]; then
            createdb -U postgres aljawas
            print_success "Base de datos aljawas creada"
        fi
    fi
else
    print_warning "PostgreSQL CLI no encontrado. Por favor instala postgresql-client"
fi

echo ""
echo "╔═══════════════════════════════════════════════════════════════╗"
echo "║                   ✓ Configuración Completada                  ║"
echo "╚═══════════════════════════════════════════════════════════════╝"
echo ""

echo "Próximos pasos:"
echo "  1. Revisa y actualiza el archivo .env"
echo "  2. Inicia el servidor con: cd app && mvn quarkus:dev"
echo "  3. Accede a http://localhost:8080"
echo ""
echo "Comandos útiles:"
echo "  mvn clean install -DskipTests     - Compilar sin tests"
echo "  mvn clean verify                  - Compilar y ejecutar tests"
echo "  cd app && mvn quarkus:dev         - Ejecutar en desarrollo"
echo "  mvn clean                         - Limpiar artifacts"
echo ""

print_success "¡Todo listo para comenzar el desarrollo!"
