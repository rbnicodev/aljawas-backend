# 📤 Instrucciones para Publicar Ramas en GitHub

## Estado Actual

Tienes dos ramas sin publicar:
- ✅ `develop` - Parcialmente publicada (última actualización no pushada)
- ❌ `feature/oauth-authentication` - No publicada
- ❌ `v0.1.0-oauth-mvp` - Tag no publicado

## Requisitos

Para hacer push a GitHub necesitas autenticación. Tienes dos opciones:

### Opción 1: Personal Access Token (Recomendado)

1. Ve a GitHub → Settings → Developer Settings → Personal Access Tokens
2. Click "Generate new token (classic)"
3. Dale estos permisos:
   - ✅ repo (full control)
   - ✅ read:user
4. Copia el token generado

5. Configura en tu máquina:
```bash
git config --global credential.helper cache
git config --global credential.https://github.com.username rbnicodev
```

6. Ejecuta:
```bash
git push origin develop
git push origin feature/oauth-authentication
git push origin v0.1.0-oauth-mvp
```

Cuando te pida contraseña, **pega el token (no tu contraseña)**

### Opción 2: SSH (Más seguro a largo plazo)

1. Genera clave SSH:
```bash
ssh-keygen -t ed25519 -C "tu.email@gmail.com"
# Presiona Enter para todo (sin passphrase por ahora)
```

2. Agrega la clave pública a GitHub:
   - Ve a GitHub → Settings → SSH and GPG Keys
   - Click "New SSH key"
   - Pega el contenido de `~/.ssh/id_ed25519.pub`

3. Configura Git para usar SSH:
```bash
git remote set-url origin git@github.com:rbnicodev/aljawas-backend.git
```

4. Ahora puedes hacer push sin contraseña:
```bash
git push origin develop
git push origin feature/oauth-authentication
git push origin v0.1.0-oauth-mvp
```

### Opción 3: Usar `git push` directamente con URL y token

```bash
# Reemplaza TOKEN_AQUI con tu Personal Access Token
git push https://TOKEN_AQUI@github.com/rbnicodev/aljawas-backend.git develop
git push https://TOKEN_AQUI@github.com/rbnicodev/aljawas-backend.git feature/oauth-authentication
git push https://TOKEN_AQUI@github.com/rbnicodev/aljawas-backend.git v0.1.0-oauth-mvp
```

## Verificar Después de Publicar

Una vez que hayas hecho push:

```bash
# Ver todas las ramas remotas
git branch -r

# Ver tags remotos
git tag -l

# Deberías ver:
# origin/develop
# origin/feature/oauth-authentication
# v0.1.0-oauth-mvp
```

## Qué se Publicará

### Branch: develop
- Commits más recientes del MVP OAuth2
- Documentación completa (AGENTS.md, TODOS.md, etc)
- 67 tests pasando

### Branch: feature/oauth-authentication
- Rama de feature con implementación de Facebook OAuth
- JWT Validation Filter
- Tests adicionales

### Tag: v0.1.0-oauth-mvp
- Release del MVP OAuth2
- Incluye toda la funcionalidad de autenticación

---

**¿Necesitas ayuda?** Avísame una vez que hayas generado el token o clave SSH y puedo ayudarte a completar el push.
