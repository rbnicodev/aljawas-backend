package com.aljawas.backend.users.service;

import com.aljawas.backend.users.model.Usuario;
import com.aljawas.backend.users.dto.ActualizarUsuarioDto;
import com.aljawas.backend.users.dto.MisDatosDto;
import com.aljawas.backend.users.dto.CrearUsuarioDto;
import com.aljawas.backend.users.dto.PerfilDto;
import com.aljawas.backend.users.dto.UsuarioResponseDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@ApplicationScoped
public class UsuarioService {

    @PersistenceContext
    private EntityManager em;
    
    @Transactional
    public Usuario crearUsuario(String nombre, String email, Integer localId, String fotoUrl) {
        // Verificar que el usuario no existe
        Optional<Usuario> existing = obtenerPorEmail(email);
        if (existing.isPresent()) {
            return existing.get();
        }
        
        Usuario usuario = new Usuario(nombre, email, localId);
        usuario.setFotoUrl(fotoUrl);
        
        em.persist(usuario);
        return usuario;
    }
    
    @Transactional
    public Usuario actualizarUsuario(Integer id, String nombre, String fotoUrl) {
        Usuario usuario = em.find(Usuario.class, id);
        if (usuario == null) {
            return null;
        }
        
        if (nombre != null) {
            usuario.setNombre(nombre);
        }
        if (fotoUrl != null) {
            usuario.setFotoUrl(fotoUrl);
        }
        
        em.merge(usuario);
        return usuario;
    }
    
    public Optional<Usuario> obtenerPorId(Integer id) {
        try {
            Usuario usuario = em.find(Usuario.class, id);
            return Optional.ofNullable(usuario);
        } catch (Exception e) {
            return Optional.empty();
        }
    }
    
    public Optional<Usuario> obtenerPorEmail(String email) {
        try {
            Usuario usuario = em.createQuery(
                "SELECT u FROM Usuario u WHERE u.email = :email",
                Usuario.class
            ).setParameter("email", email)
            .getSingleResult();
            return Optional.of(usuario);
        } catch (Exception e) {
            return Optional.empty();
        }
    }
    
    public List<Usuario> obtenerPorLocal(Integer localId) {
        return obtenerPorLocal(localId, true);
    }

    /** Socios del local por número de socio: los activos, o los dados de baja. */
    public List<Usuario> obtenerPorLocal(Integer localId, boolean activos) {
        return em.createQuery("SELECT u FROM Usuario u WHERE u.localId = :localId AND u.activo = :activos "
                + "ORDER BY u.numeroSocio NULLS LAST, u.nombre", Usuario.class)
            .setParameter("localId", localId)
            .setParameter("activos", activos)
            .getResultList();
    }
    
    public List<Usuario> obtenerTodos() {
        try {
            return em.createQuery(
                "SELECT u FROM Usuario u WHERE u.activo = true ORDER BY u.nombre",
                Usuario.class
            ).getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    /**
     * Usuarios que el solicitante puede ver: god ve todos, quien gestiona usuarios ve los de su local,
     * el resto solo se ve a sí mismo.
     */
    public List<Usuario> obtenerVisiblesPara(Integer solicitanteId, Integer solicitanteLocalId,
                                             boolean esGod, boolean gestionaUsuarios) {
        return obtenerVisiblesPara(solicitanteId, solicitanteLocalId, esGod, gestionaUsuarios, true);
    }

    /** Como el anterior; con activos = false, los dados de baja (solo para quien gestiona usuarios). */
    public List<Usuario> obtenerVisiblesPara(Integer solicitanteId, Integer solicitanteLocalId,
                                             boolean esGod, boolean gestionaUsuarios, boolean activos) {
        if (esGod && solicitanteLocalId == null) {
            return activos ? obtenerTodos() : List.of();
        }
        if (esGod || gestionaUsuarios) {
            return solicitanteLocalId == null ? List.of() : obtenerPorLocal(solicitanteLocalId, activos);
        }
        if (!activos) {
            return List.of();
        }
        return obtenerPorId(solicitanteId)
            .filter(Usuario::getActivo)
            .map(List::of)
            .orElse(List.of());
    }

    public boolean esVisiblePara(Usuario usuario, Integer solicitanteId, Integer solicitanteLocalId,
                                 boolean esGod, boolean gestionaUsuarios) {
        if (esGod) {
            return true;
        }
        if (gestionaUsuarios) {
            return solicitanteLocalId != null && solicitanteLocalId.equals(usuario.getLocalId());
        }
        return usuario.getId().equals(solicitanteId);
    }

    /**
     * Alta de usuario por un administrador (o el god). El perfil debe pertenecer al mismo local.
     */
    @Transactional
    public Usuario crearPorAdmin(CrearUsuarioDto dto, Integer localId) {
        requerirTexto(dto.nombre(), "nombre");
        requerirTexto(dto.email(), "email");
        if (dto.perfilId() == null) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "PERFIL_REQUERIDO", "Debe indicar un perfil");
        }
        validarLocal(localId);
        validarPerfil(dto.perfilId(), localId);
        validarUnicidad(dto.email(), null);

        Usuario usuario = new Usuario(dto.nombre().trim(), dto.email().trim().toLowerCase(Locale.ROOT), localId);
        usuario.setFotoUrl(dto.fotoUrl());
        usuario.setPerfilId(dto.perfilId());
        usuario.setRequiereCambioContrasena(true);
        usuario.setNumeroSocio(dto.numeroSocio() != null ? dto.numeroSocio() : siguienteNumero(localId));
        usuario.setTelefono(texto(dto.telefono()));
        usuario.setDni(dni(dto.dni()));
        usuario.setDireccion(texto(dto.direccion()));
        usuario.setCodigoPostal(texto(dto.codigoPostal()));
        usuario.setLocalidad(texto(dto.localidad()));
        usuario.setProvincia(texto(dto.provincia()));
        usuario.setFechaNacimiento(dto.fechaNacimiento());
        usuario.setFechaAlta(dto.fechaAlta() != null ? dto.fechaAlta() : LocalDate.now());
        validarDatosDeSocio(usuario, null);
        em.persist(usuario);
        return usuario;
    }

    /** El propio socio edita sus datos personales; lo demás (email, nº de socio, perfil, alta) queda igual. */
    @Transactional
    public Usuario actualizarMisDatos(Integer id, MisDatosDto dto) {
        return actualizarPorAdmin(id, new ActualizarUsuarioDto(dto.nombre(), null, null, null, null, null, null,
            dto.telefono(), dto.dni(), dto.direccion(), dto.codigoPostal(), dto.localidad(), dto.provincia(),
            dto.fechaNacimiento(), null));
    }

    /**
     * Edición parcial: los campos null no se modifican. El local no cambia.
     */
    @Transactional
    public Usuario actualizarPorAdmin(Integer id, ActualizarUsuarioDto dto) {
        Usuario usuario = cargar(id);
        String nombre = dto.nombre() != null ? dto.nombre().trim() : usuario.getNombre();
        String email = dto.email() != null ? dto.email().trim().toLowerCase(Locale.ROOT) : usuario.getEmail();
        requerirTexto(nombre, "nombre");
        requerirTexto(email, "email");
        validarUnicidad(email, id);

        if (dto.perfilId() != null) {
            validarPerfil(dto.perfilId(), usuario.getLocalId());
            usuario.setPerfilId(dto.perfilId());
        }
        usuario.setNombre(nombre);
        usuario.setEmail(email);
        if (dto.fotoUrl() != null) {
            usuario.setFotoUrl(dto.fotoUrl());
        }
        if (dto.activo() != null && !dto.activo().equals(usuario.getActivo())) {
            usuario.setActivo(dto.activo());
            usuario.setFechaBaja(dto.activo() ? null : LocalDate.now());
        }
        if (dto.numeroSocio() != null) {
            usuario.setNumeroSocio(dto.numeroSocio());
        }
        if (dto.telefono() != null) {
            usuario.setTelefono(texto(dto.telefono()));
        }
        if (dto.dni() != null) {
            usuario.setDni(dni(dto.dni()));
        }
        if (dto.direccion() != null) {
            usuario.setDireccion(texto(dto.direccion()));
        }
        if (dto.codigoPostal() != null) {
            usuario.setCodigoPostal(texto(dto.codigoPostal()));
        }
        if (dto.localidad() != null) {
            usuario.setLocalidad(texto(dto.localidad()));
        }
        if (dto.provincia() != null) {
            usuario.setProvincia(texto(dto.provincia()));
        }
        if (dto.fechaNacimiento() != null) {
            usuario.setFechaNacimiento(dto.fechaNacimiento());
        }
        if (dto.fechaAlta() != null) {
            usuario.setFechaAlta(dto.fechaAlta());
        }
        validarDatosDeSocio(usuario, id);
        if (Boolean.TRUE.equals(dto.bloqueado())) {
            usuario.setBloqueado(true);
        } else if (Boolean.FALSE.equals(dto.bloqueado())) {
            usuario.desbloquear();
        }
        return usuario;
    }

    /** Baja lógica: deja de estar activo (no puede entrar ni se le cargan cuotas) y se conserva su histórico. */
    @Transactional
    public void desactivar(Integer id) {
        Usuario usuario = cargar(id);
        if (usuario.getActivo()) {
            usuario.setActivo(false);
            usuario.setFechaBaja(LocalDate.now());
        }
    }

    /** Siguiente número de socio libre del local. */
    public int siguienteNumero(Integer localId) {
        Object max = em.createNativeQuery("SELECT COALESCE(MAX(numero_socio), 0) FROM usuarios WHERE local_id = :l")
            .setParameter("l", localId).getSingleResult();
        return ((Number) max).intValue() + 1;
    }

    private void validarDatosDeSocio(Usuario u, Integer excluirId) {
        if (u.getNumeroSocio() != null) {
            if (u.getNumeroSocio() <= 0) {
                throw new UsuarioException(Response.Status.BAD_REQUEST, "NUMERO_SOCIO_INVALIDO",
                    "El número de socio debe ser mayor que cero");
            }
            if (repetido("numero_socio", u.getNumeroSocio(), u.getLocalId(), excluirId)) {
                throw new UsuarioException(Response.Status.CONFLICT, "NUMERO_SOCIO_DUPLICADO",
                    "Ya hay un socio con el número " + u.getNumeroSocio());
            }
        }
        if (u.getDni() != null && repetido("dni", u.getDni(), u.getLocalId(), excluirId)) {
            throw new UsuarioException(Response.Status.CONFLICT, "DNI_DUPLICADO", "Ya hay un socio con ese DNI");
        }
        if (u.getFechaNacimiento() != null && u.getFechaNacimiento().isAfter(LocalDate.now())) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "FECHA_INVALIDA", "La fecha de nacimiento no puede ser futura");
        }
    }

    private boolean repetido(String columna, Object valor, Integer localId, Integer excluirId) {
        Object n = em.createNativeQuery("SELECT COUNT(*) FROM usuarios WHERE local_id = :l AND " + columna + " = :v "
                + "AND id <> :id")
            .setParameter("l", localId).setParameter("v", valor).setParameter("id", excluirId == null ? -1 : excluirId)
            .getSingleResult();
        return ((Number) n).longValue() > 0;
    }

    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private static final String LETRAS_DNI = "TRWAGMYFPDXBNJZSQVHLCKE";

    /** DNI o NIE normalizado (mayúsculas, sin espacios ni guiones) y con la letra comprobada. Vacío = sin DNI. */
    static String dni(String valor) {
        String limpio = texto(valor);
        if (limpio == null) {
            return null;
        }
        limpio = limpio.replaceAll("[\\s.-]", "").toUpperCase(Locale.ROOT);
        if (!limpio.matches("[XYZ0-9][0-9]{7}[A-Z]")) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "DNI_INVALIDO", "El DNI o NIE no tiene un formato válido");
        }
        String numero = "XYZ".indexOf(limpio.charAt(0)) >= 0
            ? "XYZ".indexOf(limpio.charAt(0)) + limpio.substring(1, 8) : limpio.substring(0, 8);
        if (LETRAS_DNI.charAt(Integer.parseInt(numero) % 23) != limpio.charAt(8)) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "DNI_INVALIDO", "La letra del DNI o NIE no es correcta");
        }
        return limpio;
    }

    /** Usuario activo o no, lanza 404 si no existe. */
    public Usuario cargar(Integer id) {
        return obtenerPorId(id).orElseThrow(() ->
            new UsuarioException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Usuario no encontrado"));
    }

    private void requerirTexto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "CAMPO_REQUERIDO",
                "El campo " + campo + " es obligatorio");
        }
    }

    private void validarLocal(Integer localId) {
        long n = contar("SELECT COUNT(*) FROM locales WHERE id = :id AND activo = true", "id", localId);
        if (n == 0) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "LOCAL_INVALIDO", "El local no existe o está inactivo");
        }
    }

    @SuppressWarnings("unchecked")
    public List<PerfilDto> listarPerfiles(Integer localId) {
        List<Object[]> filas = em.createNativeQuery("""
                SELECT pf.id, pf.nombre, pf.descripcion, COALESCE(pf.es_sistema, false),
                       (SELECT COUNT(*) FROM usuarios u WHERE u.perfil_id = pf.id AND u.activo)
                FROM perfiles pf WHERE pf.local_id = :localId AND pf.activo = true ORDER BY pf.nombre
                """)
            .setParameter("localId", localId)
            .getResultList();
        Map<Integer, List<String>> permisos = permisosPorPerfil(localId);
        Map<Integer, List<String>> funciones = new HashMap<>();
        ((List<Object[]>) em.createNativeQuery("""
                SELECT pr.perfil_id, r.nombre FROM perfiles_roles pr
                JOIN perfiles pf ON pf.id = pr.perfil_id JOIN roles r ON r.id = pr.rol_id
                WHERE pf.local_id = :localId ORDER BY r.id
                """).setParameter("localId", localId).getResultList())
            .forEach(f -> funciones.computeIfAbsent(((Number) f[0]).intValue(), k -> new ArrayList<>()).add((String) f[1]));
        return filas.stream()
            .map(f -> {
                Integer id = ((Number) f[0]).intValue();
                return new PerfilDto(id, (String) f[1], (String) f[2], permisos.getOrDefault(id, List.of()),
                    funciones.getOrDefault(id, List.of()), ((Number) f[4]).intValue(), (Boolean) f[3]);
            })
            .toList();
    }

    private Map<Integer, List<String>> permisosPorPerfil(Integer localId) {
        @SuppressWarnings("unchecked")
        List<Object[]> filas = em.createNativeQuery("""
                SELECT DISTINCT pr.perfil_id, p.codigo
                FROM perfiles pf
                JOIN perfiles_roles pr ON pr.perfil_id = pf.id
                JOIN roles r ON r.id = pr.rol_id AND r.activo = true
                JOIN roles_permisos rp ON rp.rol_id = r.id
                JOIN permisos p ON p.id = rp.permiso_id
                WHERE pf.local_id = :localId
                ORDER BY p.codigo
                """)
            .setParameter("localId", localId)
            .getResultList();
        Map<Integer, List<String>> porPerfil = new HashMap<>();
        filas.forEach(f -> porPerfil.computeIfAbsent(((Number) f[0]).intValue(), k -> new ArrayList<>()).add((String) f[1]));
        return porPerfil;
    }

    private void validarPerfil(Integer perfilId, Integer localId) {
        long n = em.createNativeQuery(
                "SELECT COUNT(*) FROM perfiles WHERE id = :id AND local_id = :localId AND activo = true")
            .setParameter("id", perfilId)
            .setParameter("localId", localId)
            .getSingleResult() instanceof Number num ? num.longValue() : 0L;
        if (n == 0) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "PERFIL_INVALIDO",
                "El perfil no existe, está inactivo o pertenece a otro local");
        }
    }

    private long contar(String sql, String parametro, Object valor) {
        Object resultado = em.createNativeQuery(sql).setParameter(parametro, valor).getSingleResult();
        return resultado instanceof Number num ? num.longValue() : 0L;
    }

    private void validarUnicidad(String email, Integer excluirId) {
        String jpql = "SELECT COUNT(u) FROM Usuario u WHERE lower(u.email) = :email";
        if (excluirId != null) {
            jpql += " AND u.id <> :excluirId";
        }
        var consulta = em.createQuery(jpql, Long.class).setParameter("email", email.toLowerCase(Locale.ROOT));
        if (excluirId != null) {
            consulta.setParameter("excluirId", excluirId);
        }
        if (consulta.getSingleResult() > 0) {
            throw new UsuarioException(Response.Status.CONFLICT, "USUARIO_DUPLICADO", "Ya hay un usuario con ese email");
        }
    }

    public UsuarioResponseDto convertirADto(Usuario usuario) {
        return usuario == null ? null : convertirADtos(List.of(usuario)).getFirst();
    }

    /** Con el nombre del perfil y si ya ha entrado alguna vez (contraseña puesta o cuenta Google/Apple vinculada). */
    @SuppressWarnings("unchecked")
    public List<UsuarioResponseDto> convertirADtos(List<Usuario> usuarios) {
        if (usuarios.isEmpty()) {
            return List.of();
        }
        List<Integer> ids = usuarios.stream().map(Usuario::getId).toList();
        Map<Integer, String> perfiles = new HashMap<>();
        List<Integer> perfilIds = usuarios.stream().map(Usuario::getPerfilId).filter(java.util.Objects::nonNull).distinct().toList();
        if (!perfilIds.isEmpty()) {
            ((List<Object[]>) em.createNativeQuery("SELECT id, nombre FROM perfiles WHERE id IN (:ids)")
                .setParameter("ids", perfilIds).getResultList())
                .forEach(f -> perfiles.put(((Number) f[0]).intValue(), (String) f[1]));
        }
        java.util.Set<Integer> conOAuth = new java.util.HashSet<>();
        ((List<Number>) em.createNativeQuery("SELECT DISTINCT usuario_id FROM oauth_tokens WHERE usuario_id IN (:ids)")
            .setParameter("ids", ids).getResultList())
            .forEach(n -> conOAuth.add(n.intValue()));
        LocalDateTime ahora = LocalDateTime.now();
        return usuarios.stream().map(u -> new UsuarioResponseDto(u.getId(), u.getNombre(), u.getEmail(), u.getFotoUrl(),
            u.getLocalId(), u.getEsGod(), u.getActivo(), u.getFechaCreacion(), u.getPerfilId(), perfiles.get(u.getPerfilId()),
            Boolean.TRUE.equals(u.getBloqueado()),
            u.getBloqueadoHasta() != null && u.getBloqueadoHasta().isAfter(ahora) ? u.getBloqueadoHasta() : null,
            u.getNumeroSocio(), u.getTelefono(), u.getDni(), u.getDireccion(), u.getCodigoPostal(), u.getLocalidad(),
            u.getProvincia(), u.getFechaNacimiento(), u.getFechaAlta(), u.getFechaBaja(), u.getUltimoAcceso(),
            u.getContrasenaHash() == null && !conOAuth.contains(u.getId()))).toList();
    }
}
