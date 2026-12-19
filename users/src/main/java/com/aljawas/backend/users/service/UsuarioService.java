package com.aljawas.backend.users.service;

import com.aljawas.backend.users.model.Usuario;
import com.aljawas.backend.users.dto.ActualizarUsuarioDto;
import com.aljawas.backend.users.dto.CrearUsuarioDto;
import com.aljawas.backend.users.dto.FacturaPagadaDto;
import com.aljawas.backend.users.dto.PerfilDto;
import com.aljawas.backend.users.dto.UsuarioResponseDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ApplicationScoped
public class UsuarioService {

    private static final String COBRADO_POR_FACTURA =
        "SELECT factura_id, SUM(monto) AS cobrado FROM pagos WHERE factura_id IS NOT NULL GROUP BY factura_id";
    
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
        try {
            return em.createQuery(
                "SELECT u FROM Usuario u WHERE u.localId = :localId AND u.activo = true ORDER BY u.nombre",
                Usuario.class
            ).setParameter("localId", localId)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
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
        if (esGod) {
            return obtenerTodos();
        }
        if (gestionaUsuarios) {
            return solicitanteLocalId == null ? List.of() : obtenerPorLocal(solicitanteLocalId);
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
        validarUnicidad(dto.nombre(), dto.email(), null);

        Usuario usuario = new Usuario(dto.nombre(), dto.email(), localId);
        usuario.setFotoUrl(dto.fotoUrl());
        usuario.setPerfilId(dto.perfilId());
        usuario.setRequiereCambioContrasena(true);
        em.persist(usuario);
        return usuario;
    }

    /**
     * Edición parcial: los campos null no se modifican. El local no cambia.
     */
    @Transactional
    public Usuario actualizarPorAdmin(Integer id, ActualizarUsuarioDto dto) {
        Usuario usuario = cargar(id);
        String nombre = dto.nombre() != null ? dto.nombre() : usuario.getNombre();
        String email = dto.email() != null ? dto.email() : usuario.getEmail();
        requerirTexto(nombre, "nombre");
        requerirTexto(email, "email");
        validarUnicidad(nombre, email, id);

        if (dto.perfilId() != null) {
            validarPerfil(dto.perfilId(), usuario.getLocalId());
            usuario.setPerfilId(dto.perfilId());
        }
        usuario.setNombre(nombre);
        usuario.setEmail(email);
        if (dto.fotoUrl() != null) {
            usuario.setFotoUrl(dto.fotoUrl());
        }
        if (dto.activo() != null) {
            usuario.setActivo(dto.activo());
        }
        if (Boolean.TRUE.equals(dto.bloqueado())) {
            usuario.setBloqueado(true);
        } else if (Boolean.FALSE.equals(dto.bloqueado())) {
            usuario.desbloquear();
        }
        return usuario;
    }

    /** Baja lógica: el usuario deja de estar activo y se conserva su histórico de facturas y pagos. */
    @Transactional
    public void desactivar(Integer id) {
        cargar(id).setActivo(false);
    }

    /** Usuario activo o no, lanza 404 si no existe. */
    public Usuario cargar(Integer id) {
        return obtenerPorId(id).orElseThrow(() ->
            new UsuarioException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Usuario no encontrado"));
    }

    /** Deuda pendiente: importes de las facturas del usuario menos lo cobrado por pagos ligados a cada factura. */
    public BigDecimal deudaPendiente(Integer usuarioId) {
        Object total = em.createNativeQuery(
                "SELECT COALESCE(SUM(f.importe - COALESCE(c.cobrado, 0)), 0) FROM facturas f "
                + "LEFT JOIN (" + COBRADO_POR_FACTURA + ") c ON c.factura_id = f.id "
                + "WHERE f.usuario_id = :usuarioId")
            .setParameter("usuarioId", usuarioId)
            .getSingleResult();
        return new BigDecimal(total.toString());
    }

    /** Facturas del usuario ya cubiertas por completo por sus pagos, más recientes primero. */
    @SuppressWarnings("unchecked")
    public List<FacturaPagadaDto> facturasPagadas(Integer usuarioId) {
        List<Object[]> filas = em.createNativeQuery(
                "SELECT f.id, f.concepto, f.descripcion, f.importe, COALESCE(c.cobrado, 0), f.fecha_creacion "
                + "FROM facturas f LEFT JOIN (" + COBRADO_POR_FACTURA + ") c ON c.factura_id = f.id "
                + "WHERE f.usuario_id = :usuarioId AND COALESCE(c.cobrado, 0) >= f.importe "
                + "ORDER BY f.fecha_creacion DESC")
            .setParameter("usuarioId", usuarioId)
            .getResultList();
        return filas.stream()
            .map(f -> new FacturaPagadaDto(
                (Integer) f[0], (String) f[1], (String) f[2], (BigDecimal) f[3], (BigDecimal) f[4],
                ((Timestamp) f[5]).toLocalDateTime()))
            .toList();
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

    public List<PerfilDto> listarPerfiles(Integer localId) {
        @SuppressWarnings("unchecked")
        List<Object[]> filas = em.createNativeQuery(
                "SELECT id, nombre, descripcion FROM perfiles WHERE local_id = :localId AND activo = true ORDER BY nombre")
            .setParameter("localId", localId)
            .getResultList();
        Map<Integer, List<String>> permisos = permisosPorPerfil(localId);
        return filas.stream()
            .map(f -> new PerfilDto((Integer) f[0], (String) f[1], (String) f[2],
                permisos.getOrDefault((Integer) f[0], List.of())))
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

    private void validarUnicidad(String nombre, String email, Integer excluirId) {
        String jpql = "SELECT COUNT(u) FROM Usuario u WHERE (u.email = :email OR u.nombre = :nombre)";
        if (excluirId != null) {
            jpql += " AND u.id <> :excluirId";
        }
        var consulta = em.createQuery(jpql, Long.class)
            .setParameter("email", email)
            .setParameter("nombre", nombre);
        if (excluirId != null) {
            consulta.setParameter("excluirId", excluirId);
        }
        if (consulta.getSingleResult() > 0) {
            throw new UsuarioException(Response.Status.CONFLICT, "USUARIO_DUPLICADO",
                "Ya existe un usuario con ese nombre o email");
        }
    }

    public UsuarioResponseDto convertirADto(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        UsuarioResponseDto dto = new UsuarioResponseDto(
            usuario.getId(),
            usuario.getNombre(),
            usuario.getEmail(),
            usuario.getFotoUrl(),
            usuario.getLocalId(),
            usuario.getEsGod(),
            usuario.getActivo(),
            usuario.getFechaCreacion(),
            usuario.getPerfilId()
        );
        dto.setBloqueado(Boolean.TRUE.equals(usuario.getBloqueado()));
        LocalDateTime hasta = usuario.getBloqueadoHasta();
        dto.setBloqueadoHasta(hasta != null && hasta.isAfter(LocalDateTime.now()) ? hasta : null);
        return dto;
    }
}
