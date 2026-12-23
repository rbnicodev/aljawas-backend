package com.aljawas.backend.locales.service;

import com.aljawas.backend.locales.dto.AdministradorDto;
import com.aljawas.backend.locales.dto.CreateLocalDto;
import com.aljawas.backend.locales.dto.DatosLocalDto;
import com.aljawas.backend.locales.dto.LocalResponseDto;
import com.aljawas.backend.locales.model.Local;
import com.aljawas.backend.parametros.service.ParametrosInicializador;
import com.aljawas.backend.payments.service.TesoreriaService;
import com.aljawas.backend.users.model.Usuario;
import com.aljawas.backend.users.service.AdministradorLocalService;
import com.aljawas.backend.users.service.PerfilesInicializador;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import com.aljawas.backend.locales.dto.DatosAsociacionDto;
import com.aljawas.backend.shared.error.ApiException;
import jakarta.ws.rs.core.Response;

@ApplicationScoped
public class LocalService {

    @PersistenceContext
    EntityManager em;

    @Inject
    ParametrosInicializador parametrosInicializador;

    @Inject
    PerfilesInicializador perfilesInicializador;

    @Inject
    TesoreriaService tesoreria;

    @Inject
    AdministradorLocalService administradores;

    public List<Local> obtenerTodos() {
        return em.createQuery("SELECT l FROM Local l ORDER BY l.id", Local.class).getResultList();
    }

    public Optional<Local> obtenerPorId(Integer id) {
        return Optional.ofNullable(em.find(Local.class, id));
    }

    /**
     * Da de alta el local e inicializa sus parámetros, roles y perfiles en la misma transacción.
     *
     * @throws IllegalStateException si ya existe un local con ese código
     */
    @Transactional
    public Local crear(CreateLocalDto dto) {
        Long existentes = em.createQuery("SELECT COUNT(l) FROM Local l WHERE l.codigo = :codigo", Long.class)
            .setParameter("codigo", dto.getCodigo())
            .getSingleResult();
        if (existentes > 0) {
            throw new IllegalStateException("Ya existe un local con código " + dto.getCodigo());
        }

        Local local = new Local();
        local.setCodigo(dto.getCodigo());
        aplicarDatos(local, dto);
        em.persist(local);
        parametrosInicializador.inicializarLocal(local.getId());
        perfilesInicializador.inicializarLocal(local.getId());
        tesoreria.crearCajaInicial(local.getId());
        return local;
    }

    /** El local nuevo y su administrador (null si no se indicó). El enlace de acceso se envía después, ya confirmado. */
    public record LocalNuevo(Local local, Usuario administrador) {
    }

    @Transactional
    public LocalNuevo crearConAdministrador(CreateLocalDto dto) {
        Local local = crear(dto);
        em.flush();
        AdministradorDto admin = dto.getAdministrador();
        return new LocalNuevo(local, admin == null ? null
            : administradores.nombrar(local.getId(), admin.nombre(), admin.email()));
    }

    @Transactional
    public Optional<Local> actualizar(Integer id, DatosLocalDto dto) {
        return obtenerPorId(id).map(local -> {
            aplicarDatos(local, dto);
            return local;
        });
    }

    /**
     * Datos de la asociación que edita el administrador del local. Un texto vacío borra el dato; el resto de la
     * configuración técnica (zona horaria, idioma, moneda) no se toca.
     */
    @Transactional
    public Local actualizarDatosAsociacion(Integer id, DatosAsociacionDto dto) {
        Local local = obtenerPorId(id).orElseThrow(() ->
            new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Local no encontrado"));
        String nombre = texto(dto.nombre());
        if (nombre == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "CAMPO_REQUERIDO", "El nombre es obligatorio");
        }
        if (dto.fechaConstitucion() != null && dto.fechaConstitucion().isAfter(java.time.LocalDate.now())) {
            throw new ApiException(Response.Status.BAD_REQUEST, "FECHA_INVALIDA", "La fecha de constitución no puede ser futura");
        }
        String email = texto(dto.email());
        if (email != null && !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new ApiException(Response.Status.BAD_REQUEST, "EMAIL_INVALIDO", "El email no es válido");
        }
        local.setNombre(nombre);
        local.setDescripcion(texto(dto.descripcion()));
        local.setDireccion(texto(dto.direccion()));
        local.setCodigoPostal(texto(dto.codigoPostal()));
        local.setCiudad(texto(dto.ciudad()));
        local.setProvincia(texto(dto.provincia()));
        local.setTelefono(texto(dto.telefono()));
        local.setEmail(email);
        local.setWebsite(texto(dto.website()));
        String nif = texto(dto.nif());
        local.setNif(nif == null ? null : nif.replaceAll("[\\s.-]", "").toUpperCase(java.util.Locale.ROOT));
        local.setNumeroRegistro(texto(dto.numeroRegistro()));
        local.setFechaConstitucion(dto.fechaConstitucion());
        return local;
    }

    private static String texto(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    /**
     * Desactivación lógica: no se borra nada, pero sus usuarios no pueden entrar (los que estén dentro, hasta que
     * caduque su token) y no se le generan cuotas ni avisos.
     */
    @Transactional
    public boolean desactivar(Integer id) {
        return obtenerPorId(id).map(local -> {
            local.setActivo(false);
            return true;
        }).orElse(false);
    }

    @Transactional
    public Optional<Local> reactivar(Integer id) {
        return obtenerPorId(id).map(local -> {
            local.setActivo(true);
            return local;
        });
    }

    public LocalResponseDto convertirADto(Local local) {
        LocalResponseDto dto = new LocalResponseDto();
        dto.setId(local.getId());
        dto.setCodigo(local.getCodigo());
        dto.setNombre(local.getNombre());
        dto.setDescripcion(local.getDescripcion());
        dto.setDireccion(local.getDireccion());
        dto.setCiudad(local.getCiudad());
        dto.setProvincia(local.getProvincia());
        dto.setCodigoPostal(local.getCodigoPostal());
        dto.setTelefono(local.getTelefono());
        dto.setEmail(local.getEmail());
        dto.setWebsite(local.getWebsite());
        dto.setImagenUrl(local.getImagenUrl());
        dto.setZonaHoraria(local.getZonaHoraria());
        dto.setIdiomaPorDefecto(local.getIdiomaPorDefecto());
        dto.setMoneda(local.getMoneda());
        dto.setActivo(local.getActivo());
        dto.setNif(local.getNif());
        dto.setNumeroRegistro(local.getNumeroRegistro());
        dto.setFechaConstitucion(local.getFechaConstitucion());
        dto.setCreadoEn(local.getCreadoEn());
        dto.setActualizadoEn(local.getActualizadoEn());
        return dto;
    }

    private void aplicarDatos(Local local, DatosLocalDto dto) {
        local.setNombre(dto.getNombre());
        local.setDescripcion(dto.getDescripcion());
        local.setDireccion(dto.getDireccion());
        local.setCiudad(dto.getCiudad());
        local.setProvincia(dto.getProvincia());
        local.setCodigoPostal(dto.getCodigoPostal());
        local.setTelefono(dto.getTelefono());
        local.setEmail(dto.getEmail());
        local.setWebsite(dto.getWebsite());
        local.setImagenUrl(dto.getImagenUrl());
        // Sin indicar, se conserva lo que tuviera; en un local nuevo, los de España
        local.setZonaHoraria(primero(texto(dto.getZonaHoraria()), local.getZonaHoraria(), "Europe/Madrid"));
        local.setIdiomaPorDefecto(primero(texto(dto.getIdiomaPorDefecto()), local.getIdiomaPorDefecto(), "es"));
        local.setMoneda(primero(texto(dto.getMoneda()), local.getMoneda(), "EUR"));
        if (!ZoneId.getAvailableZoneIds().contains(local.getZonaHoraria())) {
            throw new ApiException(Response.Status.BAD_REQUEST, "ZONA_HORARIA_INVALIDA",
                "Zona horaria no válida: " + local.getZonaHoraria());
        }
    }

    private static String primero(String... valores) {
        return Stream.of(valores).filter(Objects::nonNull).findFirst().orElseThrow();
    }
}
