package com.aljawas.backend.mesas.service;

import com.aljawas.backend.mesas.model.MenuMesa;
import com.aljawas.backend.mesas.model.PlantillaTurnoMesa;
import com.aljawas.backend.mesas.model.PlatoMesa;
import com.aljawas.backend.mesas.model.ProgramaMesa;
import com.aljawas.backend.mesas.model.TurnoMesa;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Plantillas de turno (configuración por local), programas (una semana de fiestas) y platos por turno.
 */
@ApplicationScoped
public class ProgramaMesaService {

    @PersistenceContext
    private EntityManager em;

    @Inject
    ReservaMesaService reservas;

    public List<PlantillaTurnoMesa> plantillas(Integer localId) {
        return em.createQuery(
                "SELECT p FROM PlantillaTurnoMesa p WHERE p.localId = :localId ORDER BY p.orden", PlantillaTurnoMesa.class)
            .setParameter("localId", localId)
            .getResultList();
    }

    @Transactional
    public PlantillaTurnoMesa crearPlantilla(Integer localId, String nombre, Integer orden, Integer diasDesdeInicio, LocalTime horaInicio) {
        validarPlantilla(nombre, orden, diasDesdeInicio, horaInicio);
        PlantillaTurnoMesa plantilla = new PlantillaTurnoMesa();
        plantilla.setLocalId(localId);
        plantilla.setNombre(nombre.trim());
        plantilla.setOrden(orden);
        plantilla.setDiasDesdeInicio(diasDesdeInicio);
        plantilla.setHoraInicio(horaInicio);
        em.persist(plantilla);
        return plantilla;
    }

    public List<ProgramaMesa> programas(Integer localId) {
        return em.createQuery(
                "SELECT p FROM ProgramaMesa p WHERE p.localId = :localId ORDER BY p.fechaInicio DESC", ProgramaMesa.class)
            .setParameter("localId", localId)
            .getResultList();
    }

    /**
     * Crea el programa y genera un turno por cada plantilla activa: fecha = inicio + días de la plantilla.
     */
    @Transactional
    public ProgramaMesa crearPrograma(Integer localId, String nombre, LocalDate fechaInicio) {
        if (nombre == null || nombre.isBlank() || fechaInicio == null) {
            throw new MesasException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", "Indica nombre y fecha de inicio");
        }
        List<PlantillaTurnoMesa> activas = em.createQuery(
                "SELECT p FROM PlantillaTurnoMesa p WHERE p.localId = :localId AND p.activo = true ORDER BY p.orden",
                PlantillaTurnoMesa.class)
            .setParameter("localId", localId)
            .getResultList();
        if (activas.isEmpty()) {
            throw new MesasException(Response.Status.CONFLICT, "SIN_PLANTILLAS",
                "El local no tiene plantillas de turno activas");
        }

        ProgramaMesa programa = new ProgramaMesa();
        programa.setLocalId(localId);
        programa.setNombre(nombre.trim());
        programa.setFechaInicio(fechaInicio);
        em.persist(programa);

        for (PlantillaTurnoMesa plantilla : activas) {
            TurnoMesa turno = new TurnoMesa();
            turno.setLocalId(localId);
            turno.setProgramaId(programa.getId());
            turno.setPlantillaId(plantilla.getId());
            turno.setNombre(plantilla.getNombre());
            turno.setOrden(plantilla.getOrden());
            turno.setFecha(fechaInicio.plusDays(plantilla.getDiasDesdeInicio()));
            turno.setHoraInicio(plantilla.getHoraInicio());
            em.persist(turno);
            em.persist(new MenuMesa(localId, turno.getId()));
        }
        return programa;
    }

    /**
     * Cambia el nombre y, si cambia la fecha de inicio, mueve todos los turnos los mismos días. No se mueve un programa
     * que ya ha empezado ni a una fecha pasada.
     */
    @Transactional
    public ProgramaMesa actualizarPrograma(Integer id, String nombre, LocalDate fechaInicio) {
        if (nombre == null || nombre.isBlank() || fechaInicio == null) {
            throw new MesasException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", "Indica nombre y fecha de inicio");
        }
        ProgramaMesa programa = programa(id);
        long dias = java.time.temporal.ChronoUnit.DAYS.between(programa.getFechaInicio(), fechaInicio);
        if (dias != 0) {
            List<TurnoMesa> turnos = turnosDePrograma(id);
            LocalDateTime ahora = LocalDateTime.now();
            if (turnos.stream().anyMatch(t -> !t.inicio().isAfter(ahora))) {
                throw new MesasException(Response.Status.CONFLICT, "PROGRAMA_EMPEZADO",
                    "El programa ya ha empezado: mueve los turnos uno a uno");
            }
            if (turnos.stream().anyMatch(t -> !t.inicio().plusDays(dias).isAfter(ahora))) {
                throw new MesasException(Response.Status.BAD_REQUEST, "FECHA_INVALIDA", "Algún turno quedaría en el pasado");
            }
            turnos.forEach(t -> {
                t.setFecha(t.getFecha().plusDays(dias));
                t.setAvisoPlazoEn(null);
            });
            programa.setFechaInicio(fechaInicio);
            turnos.forEach(t -> reservas.recalcular(t, false));
        }
        programa.setNombre(nombre.trim());
        return programa;
    }

    /** Borra el programa con sus turnos, menús y platos. Con reservas no se borra. */
    @Transactional
    public void eliminarPrograma(Integer id) {
        ProgramaMesa programa = programa(id);
        if (reservasEn("t.programaId = :id", id) > 0) {
            throw new MesasException(Response.Status.CONFLICT, "PROGRAMA_CON_RESERVAS",
                "El programa tiene reservas: bórralas antes o deja el programa");
        }
        em.remove(programa);
        em.flush();
    }

    /** Añade un turno a mano (p. ej. una cena extra), con su menú vacío. */
    @Transactional
    public TurnoMesa crearTurno(Integer programaId, String nombre, LocalDate fecha, LocalTime horaInicio) {
        ProgramaMesa programa = programa(programaId);
        validarTurno(nombre, fecha, horaInicio);
        Integer orden = em.createQuery("SELECT COALESCE(MAX(t.orden), 0) FROM TurnoMesa t WHERE t.programaId = :id", Integer.class)
            .setParameter("id", programaId)
            .getSingleResult();
        TurnoMesa turno = new TurnoMesa();
        turno.setLocalId(programa.getLocalId());
        turno.setProgramaId(programaId);
        turno.setNombre(nombre.trim());
        turno.setOrden(orden + 1);
        turno.setFecha(fecha);
        turno.setHoraInicio(horaInicio);
        em.persist(turno);
        em.persist(new MenuMesa(programa.getLocalId(), turno.getId()));
        return turno;
    }

    /** Cambia nombre, día u hora. Un turno que ya ha empezado no se mueve. */
    @Transactional
    public TurnoMesa actualizarTurno(Integer id, String nombre, LocalDate fecha, LocalTime horaInicio) {
        TurnoMesa turno = turno(id);
        boolean mueve = !fecha.equals(turno.getFecha()) || !horaInicio.equals(turno.getHoraInicio());
        if (mueve) {
            validarTurno(nombre, fecha, horaInicio);
            if (!turno.inicio().isAfter(LocalDateTime.now())) {
                throw new MesasException(Response.Status.CONFLICT, "TURNO_INICIADO", "El turno ya ha empezado");
            }
            turno.setAvisoPlazoEn(null);
        } else if (nombre == null || nombre.isBlank()) {
            throw new MesasException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", "Indica el nombre del turno");
        }
        turno.setNombre(nombre.trim());
        turno.setFecha(fecha);
        turno.setHoraInicio(horaInicio);
        reservas.recalcular(turno, false);
        return turno;
    }

    /** Borra un turno sin reservas (con su menú y platos). */
    @Transactional
    public void eliminarTurno(Integer id) {
        TurnoMesa turno = turno(id);
        if (reservasEn("t.id = :id", id) > 0) {
            throw new MesasException(Response.Status.CONFLICT, "TURNO_CON_RESERVAS",
                "El turno tiene reservas: bórralas antes");
        }
        em.remove(turno);
        em.flush();
    }

    /**
     * Copia precios y platos de otro turno del mismo local. Los platos que ya existen en el destino (mismo nombre) se
     * dejan como están; el resto se añaden.
     */
    @Transactional
    public MenuMesa copiarMenu(Integer turnoDestinoId, Integer turnoOrigenId) {
        if (turnoDestinoId.equals(turnoOrigenId)) {
            throw new MesasException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", "Elige otro turno de origen");
        }
        TurnoMesa destino = turno(turnoDestinoId);
        TurnoMesa origen = turno(turnoOrigenId);
        if (!origen.getLocalId().equals(destino.getLocalId())) {
            throw new MesasException(Response.Status.NOT_FOUND, "TURNO_NO_ENCONTRADO", "Turno no encontrado");
        }
        MenuMesa menuOrigen = menuDeTurno(turnoOrigenId);
        MenuMesa menuDestino = menuDeTurno(turnoDestinoId);
        cambiarPrecios(menuDestino, destino, menuOrigen.getPrecioAdulto(), menuOrigen.getPrecioNino());
        java.util.Set<String> existentes = new java.util.HashSet<>();
        platosDeMenu(menuDestino.getId()).forEach(p -> existentes.add(p.getNombre()));
        for (PlatoMesa p : platosDeMenu(menuOrigen.getId())) {
            if (existentes.add(p.getNombre())) {
                PlatoMesa copia = new PlatoMesa(menuDestino.getId(), p.getTipo(), p.getNombre(), p.getDescripcion());
                copia.setDisponible(p.getDisponible());
                em.persist(copia);
            }
        }
        em.flush();
        return menuDestino;
    }

    private long reservasEn(String condicion, Integer id) {
        return em.createQuery("SELECT COUNT(r) FROM ReservaMesa r, TurnoMesa t WHERE r.turnoId = t.id AND " + condicion, Long.class)
            .setParameter("id", id)
            .getSingleResult();
    }

    private void validarTurno(String nombre, LocalDate fecha, LocalTime horaInicio) {
        if (nombre == null || nombre.isBlank() || fecha == null || horaInicio == null) {
            throw new MesasException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", "Indica nombre, día y hora del turno");
        }
        if (!LocalDateTime.of(fecha, horaInicio).isAfter(LocalDateTime.now())) {
            throw new MesasException(Response.Status.BAD_REQUEST, "FECHA_INVALIDA", "El turno no puede empezar en el pasado");
        }
    }

    public ProgramaMesa programa(Integer id) {
        ProgramaMesa programa = em.find(ProgramaMesa.class, id);
        if (programa == null) {
            throw new MesasException(Response.Status.NOT_FOUND, "PROGRAMA_NO_ENCONTRADO", "Programa no encontrado");
        }
        return programa;
    }

    public List<TurnoMesa> turnosDePrograma(Integer programaId) {
        return em.createQuery(
                "SELECT t FROM TurnoMesa t WHERE t.programaId = :programaId ORDER BY t.fecha, t.horaInicio, t.orden", TurnoMesa.class)
            .setParameter("programaId", programaId)
            .getResultList();
    }

    public TurnoMesa turno(Integer id) {
        TurnoMesa turno = em.find(TurnoMesa.class, id);
        if (turno == null) {
            throw new MesasException(Response.Status.NOT_FOUND, "TURNO_NO_ENCONTRADO", "Turno no encontrado");
        }
        return turno;
    }

    @Transactional
    public TurnoMesa actualizarLimiteEdicion(Integer turnoId, Integer horas) {
        if (horas != null && horas < 0) {
            throw new MesasException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", "Las horas de límite no pueden ser negativas");
        }
        TurnoMesa turno = turno(turnoId);
        turno.setHorasLimiteEdicion(horas);
        return turno;
    }

    /** Cambia los precios del menú; las reservas ya hechas pasan a costar lo mismo que las nuevas. */
    @Transactional
    public MenuMesa actualizarPreciosMenu(Integer turnoId, BigDecimal precioAdulto, BigDecimal precioNino) {
        if (precioAdulto == null || precioNino == null || precioAdulto.signum() < 0 || precioNino.signum() < 0) {
            throw new MesasException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS",
                "Indica precio de menú de adulto y de niño (>= 0)");
        }
        MenuMesa menu = menuDeTurno(turnoId);
        cambiarPrecios(menu, turno(turnoId), precioAdulto.setScale(2, RoundingMode.HALF_UP),
            precioNino.setScale(2, RoundingMode.HALF_UP));
        return menu;
    }

    private void cambiarPrecios(MenuMesa menu, TurnoMesa turno, BigDecimal adulto, BigDecimal nino) {
        if (menu.getPrecioAdulto().compareTo(adulto) == 0 && menu.getPrecioNino().compareTo(nino) == 0) {
            return;
        }
        menu.setPrecioAdulto(adulto);
        menu.setPrecioNino(nino);
        reservas.recalcular(turno, true);
    }

    public MenuMesa menuDeTurno(Integer turnoId) {
        List<MenuMesa> menus = em.createQuery("SELECT m FROM MenuMesa m WHERE m.turnoId = :turnoId", MenuMesa.class)
            .setParameter("turnoId", turnoId)
            .getResultList();
        if (menus.isEmpty()) {
            throw new MesasException(Response.Status.NOT_FOUND, "MENU_NO_ENCONTRADO", "El turno no tiene menú");
        }
        return menus.get(0);
    }

    public List<PlatoMesa> platosDeMenu(Integer menuId) {
        return em.createQuery(
                "SELECT p FROM PlatoMesa p WHERE p.menuId = :menuId ORDER BY p.tipo, p.nombre", PlatoMesa.class)
            .setParameter("menuId", menuId)
            .getResultList();
    }

    @Transactional
    public PlatoMesa crearPlato(MenuMesa menu, String tipo, String nombre, String descripcion) {
        validarPlato(tipo, nombre);
        Long duplicados = em.createQuery(
                "SELECT COUNT(p) FROM PlatoMesa p WHERE p.menuId = :menuId AND p.nombre = :nombre", Long.class)
            .setParameter("menuId", menu.getId())
            .setParameter("nombre", nombre.trim())
            .getSingleResult();
        if (duplicados > 0) {
            throw new MesasException(Response.Status.CONFLICT, "PLATO_DUPLICADO", "Ya existe un plato con ese nombre en el menú");
        }
        PlatoMesa plato = new PlatoMesa(menu.getId(), tipo.trim().toLowerCase(), nombre.trim(),
            descripcion == null || descripcion.isBlank() ? null : descripcion.trim());
        em.persist(plato);
        return plato;
    }

    public PlatoMesa plato(Integer id) {
        PlatoMesa plato = em.find(PlatoMesa.class, id);
        if (plato == null) {
            throw new MesasException(Response.Status.NOT_FOUND, "PLATO_NO_ENCONTRADO", "Plato no encontrado");
        }
        return plato;
    }

    public MenuMesa menu(Integer id) {
        MenuMesa menu = em.find(MenuMesa.class, id);
        if (menu == null) {
            throw new MesasException(Response.Status.NOT_FOUND, "MENU_NO_ENCONTRADO", "Menú no encontrado");
        }
        return menu;
    }

    @Transactional
    public PlatoMesa actualizarPlato(Integer id, String tipo, String nombre, String descripcion, Boolean disponible) {
        validarPlato(tipo, nombre);
        PlatoMesa plato = plato(id);
        Long duplicados = em.createQuery(
                "SELECT COUNT(p) FROM PlatoMesa p WHERE p.menuId = :menuId AND p.nombre = :nombre AND p.id <> :id", Long.class)
            .setParameter("menuId", plato.getMenuId())
            .setParameter("nombre", nombre.trim())
            .setParameter("id", id)
            .getSingleResult();
        if (duplicados > 0) {
            throw new MesasException(Response.Status.CONFLICT, "PLATO_DUPLICADO", "Ya existe un plato con ese nombre en el menú");
        }
        plato.setTipo(tipo.trim().toLowerCase());
        plato.setNombre(nombre.trim());
        plato.setDescripcion(descripcion == null || descripcion.isBlank() ? null : descripcion.trim());
        if (disponible != null) {
            plato.setDisponible(disponible);
        }
        return plato;
    }

    /** Un plato usado en reservas no se borra: se rompería el histórico de comensales. */
    @Transactional
    public void eliminarPlato(Integer id) {
        PlatoMesa plato = plato(id);
        long enUso = ((Number) em.createNativeQuery(
                "SELECT COUNT(*) FROM reservas_mesa_comensales "
                    + "WHERE entrante_plato_id = :id OR principal_plato_id = :id OR postre_plato_id = :id")
            .setParameter("id", plato.getId())
            .getSingleResult()).longValue();
        if (enUso > 0) {
            throw new MesasException(Response.Status.CONFLICT, "PLATO_EN_USO", "El plato tiene reservas asociadas");
        }
        em.remove(plato);
    }

    public PlantillaTurnoMesa plantilla(Integer id) {
        PlantillaTurnoMesa plantilla = em.find(PlantillaTurnoMesa.class, id);
        if (plantilla == null) {
            throw new MesasException(Response.Status.NOT_FOUND, "PLANTILLA_NO_ENCONTRADA", "Plantilla no encontrada");
        }
        return plantilla;
    }

    @Transactional
    public PlantillaTurnoMesa actualizarPlantilla(Integer id, String nombre, Integer orden, Integer diasDesdeInicio, LocalTime horaInicio) {
        validarPlantilla(nombre, orden, diasDesdeInicio, horaInicio);
        PlantillaTurnoMesa plantilla = plantilla(id);
        plantilla.setNombre(nombre.trim());
        plantilla.setOrden(orden);
        plantilla.setDiasDesdeInicio(diasDesdeInicio);
        plantilla.setHoraInicio(horaInicio);
        return plantilla;
    }

    /** Baja lógica: los programas ya generados conservan su plantilla de origen. */
    @Transactional
    public void desactivarPlantilla(Integer id) {
        plantilla(id).setActivo(false);
    }

    private void validarPlato(String tipo, String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new MesasException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", "Indica el nombre del plato");
        }
        if (tipo == null || !PlatoMesa.TIPOS.contains(tipo.trim().toLowerCase())) {
            throw new MesasException(Response.Status.BAD_REQUEST, "TIPO_INVALIDO", "tipo debe ser entrante, principal o postre");
        }
    }

    private void validarPlantilla(String nombre, Integer orden, Integer diasDesdeInicio, LocalTime horaInicio) {
        if (nombre == null || nombre.isBlank() || orden == null || diasDesdeInicio == null || diasDesdeInicio < 0 || horaInicio == null) {
            throw new MesasException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS",
                "Indica nombre, orden, días desde el inicio (>= 0) y hora de inicio");
        }
    }
}
