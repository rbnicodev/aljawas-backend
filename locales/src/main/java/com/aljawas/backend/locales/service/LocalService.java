package com.aljawas.backend.locales.service;

import com.aljawas.backend.locales.dto.CreateLocalDto;
import com.aljawas.backend.locales.dto.DatosLocalDto;
import com.aljawas.backend.locales.dto.LocalResponseDto;
import com.aljawas.backend.locales.model.Local;
import com.aljawas.backend.parametros.service.ParametrosInicializador;
import com.aljawas.backend.payments.service.TesoreriaService;
import com.aljawas.backend.users.service.PerfilesInicializador;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Optional;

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

    @Transactional
    public Optional<Local> actualizar(Integer id, DatosLocalDto dto) {
        return obtenerPorId(id).map(local -> {
            aplicarDatos(local, dto);
            return local;
        });
    }

    /**
     * Desactivación lógica: los parámetros y reservas del local siguen referenciándolo.
     */
    @Transactional
    public boolean desactivar(Integer id) {
        return obtenerPorId(id).map(local -> {
            local.setActivo(false);
            return true;
        }).orElse(false);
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
        local.setZonaHoraria(dto.getZonaHoraria());
        local.setIdiomaPorDefecto(dto.getIdiomaPorDefecto());
        local.setMoneda(dto.getMoneda());
    }
}
