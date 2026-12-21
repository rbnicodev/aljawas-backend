package com.aljawas.backend.users.service;

import com.aljawas.backend.auth.service.PermisosUsuarioService;
import com.aljawas.backend.users.dto.CapacidadDto;
import com.aljawas.backend.users.dto.GuardarRolDto;
import com.aljawas.backend.users.dto.RolDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Roles del local y sus permisos. La junta no marca permisos técnicos sino capacidades del {@link #CATALOGO}
 * («Publicar y editar avisos»), y cada una concede los permisos que necesita. Los permisos que no están en ninguna
 * capacidad (heredados o internos) se conservan tal cual; entrar y salir de la app los tiene siempre todo rol.
 */
@ApplicationScoped
public class RolesService {

    public static final String GESTIONAR_PERFILES = "admin.perfiles";
    private static final List<String> SIEMPRE = List.of("auth.login", "auth.logout");

    /** Roles de serie y cómo se muestran. */
    public static final Map<String, String> POR_DEFECTO = Map.of(
        "usuario", "Socio",
        "tesorero", "Tesorería",
        "noticias", "Tablón",
        "cuartelero", "Cuartelero",
        "administrador", "Administración");

    public static final List<CapacidadDto> CATALOGO = List.of(
        new CapacidadDto("reservas.ver", "Reservas", "Ver el calendario de reservas",
            "Quién tiene el local cada día", List.of("reservations.listar")),
        new CapacidadDto("reservas.reservar", "Reservas", "Reservar días",
            "Pedir el local para un día", List.of("reservations.listar", "reservations.crear")),
        new CapacidadDto("reservas.cancelar", "Reservas", "Cancelar sus reservas",
            "Anular un día que había reservado", List.of("reservations.listar", "reservations.cancelar")),
        new CapacidadDto("reservas.gestionar", "Reservas", "Gestionar las reservas de todos",
            "Reservar o cancelar en nombre de otro, días comunes y recordatorio de limpieza",
            List.of("reservations.listar", "reservations.editar", "reservations.cancelar")),
        new CapacidadDto("reservas.aprobar", "Reservas", "Aprobar o rechazar reservas de día",
            "Recibe un email con cada reserva nueva", List.of("reservations.listar", "reservations.aprobar")),
        new CapacidadDto("mesas.reservar", "Comidas y cenas", "Reservar mesa",
            "Ver los turnos y menús y apuntarse", List.of("mesas.listar", "mesas.reservar", "menus.listar")),
        new CapacidadDto("mesas.gestionar", "Comidas y cenas", "Organizar comidas y cenas",
            "Menús, precios, turnos y reservas de mesa de todos", List.of("mesas.listar", "mesas.gestionar",
                "menus.listar", "menus.crear", "menus.editar", "menus.eliminar")),
        new CapacidadDto("tablon.leer", "Tablón", "Leer el tablón", "Avisos y noticias del local",
            List.of("news.listar")),
        new CapacidadDto("tablon.publicar", "Tablón", "Publicar y editar avisos", "También fijarlos y borrarlos",
            List.of("news.listar", "news.crear", "news.editar", "news.eliminar")),
        new CapacidadDto("existencias.usar", "Existencias", "Apuntar lo que gasta y repone",
            "Lo gastado se le carga en su cuenta hasta que lo repone", List.of("inventario.usar")),
        new CapacidadDto("existencias.gestionar", "Existencias", "Gestionar existencias",
            "Productos, precios, compras, recuentos y lo que debe cada socio",
            List.of("inventario.usar", "inventario.gestionar")),
        new CapacidadDto("tesoreria.ver", "Tesorería", "Ver la tesorería",
            "Movimientos, cuentas y saldos de todos los socios", List.of("payments.listar")),
        new CapacidadDto("tesoreria.llevar", "Tesorería", "Llevar las cuentas",
            "Cobros, gastos, cuotas y ajustes de tesorería", List.of("payments.listar", "payments.procesar",
                "payments.reembolso")),
        new CapacidadDto("socios.ver", "Socios", "Ver la lista de socios",
            "Para elegir a alguien al reservar, en mesas o en pagos", List.of("users.listar")),
        new CapacidadDto("socios.gestionar", "Socios", "Dar de alta y gestionar socios",
            "Altas, bajas, datos y perfil de cada socio", List.of("users.listar", "users.crear", "users.editar",
                "users.eliminar", "admin.usuarios")),
        new CapacidadDto("local.ajustes", "El local", "Cambiar los ajustes del local",
            "Datos de la asociación y normas", List.of("admin.parametros")),
        new CapacidadDto("local.perfiles", "El local", "Gestionar perfiles y roles",
            "Qué puede hacer cada socio", List.of(GESTIONAR_PERFILES)));

    private static final Set<String> CUBIERTOS = CATALOGO.stream().flatMap(c -> c.permisos().stream())
        .collect(Collectors.toSet());

    @Inject
    EntityManager em;

    @Inject
    PermisosUsuarioService permisosUsuario;

    @SuppressWarnings("unchecked")
    public List<RolDto> listar(Integer localId) {
        List<Object[]> filas = em.createNativeQuery("""
                SELECT r.id, r.nombre, r.descripcion,
                       (SELECT COUNT(*) FROM perfiles_roles pr JOIN perfiles pf ON pf.id = pr.perfil_id
                        WHERE pr.rol_id = r.id AND pf.activo)
                FROM roles r WHERE r.local_id = :l AND r.activo AND NOT COALESCE(r.es_god, false) ORDER BY r.id
                """).setParameter("l", localId).getResultList();
        Map<Integer, Set<String>> permisos = new HashMap<>();
        ((List<Object[]>) em.createNativeQuery("""
                SELECT rp.rol_id, p.codigo FROM roles_permisos rp JOIN roles r ON r.id = rp.rol_id
                JOIN permisos p ON p.id = rp.permiso_id WHERE r.local_id = :l
                """).setParameter("l", localId).getResultList())
            .forEach(f -> permisos.computeIfAbsent(((Number) f[0]).intValue(), k -> new TreeSet<>()).add((String) f[1]));
        List<RolDto> roles = new ArrayList<>();
        for (Object[] f : filas) {
            Integer id = ((Number) f[0]).intValue();
            String nombre = (String) f[1];
            Set<String> suyos = permisos.getOrDefault(id, Set.of());
            List<String> capacidades = CATALOGO.stream().filter(c -> suyos.containsAll(c.permisos()))
                .map(CapacidadDto::clave).toList();
            roles.add(new RolDto(id, nombre, POR_DEFECTO.getOrDefault(nombre, nombre), (String) f[2], capacidades,
                List.copyOf(suyos), ((Number) f[3]).intValue(), POR_DEFECTO.containsKey(nombre)));
        }
        return roles;
    }

    @Transactional
    public RolDto crear(Integer localId, GuardarRolDto dto, Integer solicitanteId) {
        String nombre = nombre(dto.nombre());
        if (nombre == null) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "CAMPO_REQUERIDO", "El nombre del rol es obligatorio");
        }
        validarNombreLibre(localId, nombre, null);
        Number id = (Number) em.createNativeQuery("""
                INSERT INTO roles (local_id, nombre, descripcion, es_sistema, es_god, activo, creado_en, actualizado_en)
                VALUES (:l, :n, :d, false, false, true, now(), now()) RETURNING id
                """)
            .setParameter("l", localId).setParameter("n", nombre).setParameter("d", texto(dto.descripcion()))
            .getSingleResult();
        fijarPermisos(id.intValue(), capacidades(dto.capacidades()));
        return buscar(localId, id.intValue());
    }

    /** Quien edita no puede quedarse sin poder gestionar perfiles y roles: no podría deshacerlo. */
    @Transactional
    public RolDto actualizar(Integer localId, Integer id, GuardarRolDto dto, Integer solicitanteId) {
        RolDto rol = buscar(localId, id);
        boolean gestionaba = gestionaPerfiles(solicitanteId);
        if (dto.nombre() != null && !rol.porDefecto()) {
            String nombre = nombre(dto.nombre());
            if (nombre == null) {
                throw new UsuarioException(Response.Status.BAD_REQUEST, "CAMPO_REQUERIDO", "El nombre del rol es obligatorio");
            }
            validarNombreLibre(localId, nombre, id);
            em.createNativeQuery("UPDATE roles SET nombre = :n, actualizado_en = now() WHERE id = :id")
                .setParameter("n", nombre).setParameter("id", id).executeUpdate();
        }
        if (dto.descripcion() != null) {
            em.createNativeQuery("UPDATE roles SET descripcion = :d, actualizado_en = now() WHERE id = :id")
                .setParameter("d", texto(dto.descripcion())).setParameter("id", id).executeUpdate();
        }
        if (dto.capacidades() != null) {
            Set<String> nuevos = capacidades(dto.capacidades());
            // Se conservan los permisos que no están en el catálogo
            rol.permisos().stream().filter(p -> !CUBIERTOS.contains(p)).forEach(nuevos::add);
            fijarPermisos(id, nuevos);
        }
        noSeBloquea(gestionaba, solicitanteId);
        return buscar(localId, id);
    }

    @Transactional
    public void eliminar(Integer localId, Integer id) {
        RolDto rol = buscar(localId, id);
        if (rol.porDefecto()) {
            throw new UsuarioException(Response.Status.CONFLICT, "ROL_POR_DEFECTO", "Los roles de serie no se pueden borrar");
        }
        if (rol.perfiles() > 0) {
            throw new UsuarioException(Response.Status.CONFLICT, "ROL_EN_USO",
                "Lo usan " + rol.perfiles() + (rol.perfiles() == 1 ? " perfil" : " perfiles") + ": quítalo de ellos antes");
        }
        em.createNativeQuery("DELETE FROM roles_permisos WHERE rol_id = :id").setParameter("id", id).executeUpdate();
        em.createNativeQuery("DELETE FROM roles WHERE id = :id").setParameter("id", id).executeUpdate();
    }

    public RolDto buscar(Integer localId, Integer id) {
        return listar(localId).stream().filter(r -> r.id().equals(id)).findFirst()
            .orElseThrow(() -> new UsuarioException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Rol no encontrado"));
    }

    /** ¿Puede ahora gestionar perfiles y roles? (Leído de la base de datos, no del token.) */
    public boolean gestionaPerfiles(Integer usuarioId) {
        return permisosUsuario.permisosDe(usuarioId).contains(GESTIONAR_PERFILES);
    }

    /** Si quien hace el cambio podía gestionar perfiles y roles y con el cambio ya no, se deshace todo. */
    public void noSeBloquea(boolean gestionabaAntes, Integer solicitanteId) {
        if (gestionabaAntes && !gestionaPerfiles(solicitanteId)) {
            throw new UsuarioException(Response.Status.CONFLICT, "AUTO_BLOQUEO",
                "Te quedarías sin poder gestionar perfiles y roles: déjalo en otro rol de tu perfil antes");
        }
    }

    private void fijarPermisos(Integer rolId, Set<String> codigos) {
        em.createNativeQuery("DELETE FROM roles_permisos WHERE rol_id = :id").setParameter("id", rolId).executeUpdate();
        em.createNativeQuery("""
                INSERT INTO roles_permisos (rol_id, permiso_id)
                SELECT :id, p.id FROM permisos p WHERE p.codigo IN (:codigos)
                """).setParameter("id", rolId).setParameter("codigos", codigos).executeUpdate();
    }

    /** Permisos de las capacidades pedidas, más los de entrar y salir. */
    private static Set<String> capacidades(List<String> claves) {
        Set<String> permisos = new LinkedHashSet<>(SIEMPRE);
        for (String clave : claves == null ? List.<String>of() : claves) {
            CapacidadDto c = CATALOGO.stream().filter(x -> x.clave().equals(clave)).findFirst()
                .orElseThrow(() -> new UsuarioException(Response.Status.BAD_REQUEST, "CAPACIDAD_INVALIDA",
                    "Capacidad desconocida: " + clave));
            permisos.addAll(c.permisos());
        }
        return permisos;
    }

    private void validarNombreLibre(Integer localId, String nombre, Integer excluir) {
        boolean deSerie = POR_DEFECTO.entrySet().stream()
            .anyMatch(e -> e.getKey().equalsIgnoreCase(nombre) || e.getValue().equalsIgnoreCase(nombre));
        Number n = (Number) em.createNativeQuery(
                "SELECT COUNT(*) FROM roles WHERE local_id = :l AND lower(nombre) = lower(:n) AND id <> :id")
            .setParameter("l", localId).setParameter("n", nombre).setParameter("id", excluir == null ? -1 : excluir)
            .getSingleResult();
        if (deSerie || n.longValue() > 0 || "god".equalsIgnoreCase(nombre)) {
            throw new UsuarioException(Response.Status.CONFLICT, "ROL_DUPLICADO", "Ya hay un rol con ese nombre");
        }
    }

    private static String nombre(String v) {
        String t = texto(v);
        if (t != null && t.length() > 60) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "NOMBRE_LARGO", "El nombre no puede superar 60 caracteres");
        }
        return t;
    }

    private static String texto(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
