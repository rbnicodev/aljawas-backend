package com.aljawas.backend.mesas;

import org.jboss.resteasy.reactive.ResponseStatus;
import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.mesas.dto.ActualizarPlatoMesaRequest;
import com.aljawas.backend.mesas.dto.DisponibilidadTurnoResponse;
import com.aljawas.backend.mesas.dto.PlantillaTurnoRequest;
import com.aljawas.backend.mesas.dto.PlantillaTurnoResponse;
import com.aljawas.backend.mesas.dto.LimiteEdicionTurnoRequest;
import com.aljawas.backend.mesas.dto.MenuMesaResponse;
import com.aljawas.backend.mesas.dto.PlatoMesaRequest;
import com.aljawas.backend.mesas.dto.PlatoMesaResponse;
import com.aljawas.backend.mesas.dto.PrecioMenuTurnoRequest;
import com.aljawas.backend.mesas.dto.ProgramaMesaRequest;
import com.aljawas.backend.mesas.dto.ProgramaMesaResponse;
import com.aljawas.backend.mesas.dto.ReservaMesaRequest;
import com.aljawas.backend.mesas.dto.ReservaMesaResponse;
import com.aljawas.backend.mesas.dto.TurnoMesaResponse;
import com.aljawas.backend.mesas.model.PlatoMesa;
import com.aljawas.backend.mesas.model.TurnoMesa;
import com.aljawas.backend.mesas.service.MesasException;
import com.aljawas.backend.mesas.service.ParametrosMesaService;
import com.aljawas.backend.mesas.service.PermisosService;
import com.aljawas.backend.mesas.service.ProgramaMesaService;
import com.aljawas.backend.mesas.service.ReservaMesaService;
import com.aljawas.backend.shared.ApiResponse;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import java.util.List;
import java.util.Map;

@Path("/api/mesas")
@Secure
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class MesasResource {

    private static final String LISTAR = "mesas.listar";
    private static final String GESTIONAR = "mesas.gestionar";
    private static final String RESERVAR = "mesas.reservar";

    @Inject
    ProgramaMesaService programas;

    @Inject
    ReservaMesaService reservas;

    @Inject
    ParametrosMesaService parametros;

    @Inject
    PermisosService permisos;

    @Context
    SecurityContext securityContext;

    @GET
    @Path("/parametros")
    public ApiResponse<Map<String,String>> obtenerParametros(@QueryParam("localId") Integer localId) {
        JwtPrincipal p = principal();
        permisos.requerir(p, LISTAR);
        return ok(parametros.obtener(localDe(p, localId)), "Parámetros de mesas");
    }

    @PUT
    @Path("/parametros")
    public ApiResponse<Map<String,String>> actualizarParametros(@QueryParam("localId") Integer localId, Map<String, String> valores) {
        JwtPrincipal p = principal();
        permisos.requerir(p, "admin.parametros");
        parametros.actualizar(localDe(p, localId), valores);
        return ok(parametros.obtener(localDe(p, localId)), "Parámetros actualizados");
    }

    @GET
    @Path("/plantillas")
    public ApiResponse<List<PlantillaTurnoResponse>> listarPlantillas(@QueryParam("localId") Integer localId) {
        JwtPrincipal p = principal();
        permisos.requerir(p, LISTAR);
        List<PlantillaTurnoResponse> data = programas.plantillas(localDe(p, localId)).stream()
            .map(PlantillaTurnoResponse::from).toList();
        return ok(data, "Plantillas de turno");
    }

    @POST
    @Path("/plantillas")
    @ResponseStatus(201)
    public ApiResponse<PlantillaTurnoResponse> crearPlantilla(@QueryParam("localId") Integer localId, @Valid PlantillaTurnoRequest req) {
        JwtPrincipal p = principal();
        permisos.requerir(p, GESTIONAR);
        var plantilla = programas.crearPlantilla(localDe(p, localId), req.nombre(), req.orden(),
            req.diasDesdeInicio(), req.horaInicio());
        return created(PlantillaTurnoResponse.from(plantilla), "Plantilla creada");
    }

    @GET
    @Path("/programas")
    public ApiResponse<List<ProgramaMesaResponse>> listarProgramas(@QueryParam("localId") Integer localId) {
        JwtPrincipal p = principal();
        permisos.requerir(p, LISTAR);
        List<ProgramaMesaResponse> data = programas.programas(localDe(p, localId)).stream()
            .map(ProgramaMesaResponse::from).toList();
        return ok(data, "Programas de mesas");
    }

    /** Crea un programa (p. ej. fiestas) y genera un turno por cada plantilla activa. */
    @POST
    @Path("/programas")
    @ResponseStatus(201)
    public ApiResponse<ProgramaMesaResponse> crearPrograma(@QueryParam("localId") Integer localId, @Valid ProgramaMesaRequest req) {
        JwtPrincipal p = principal();
        permisos.requerir(p, GESTIONAR);
        var programa = programas.crearPrograma(localDe(p, localId), req.nombre(), req.fechaInicio());
        return created(ProgramaMesaResponse.from(programa), "Programa creado con sus turnos");
    }

    @GET
    @Path("/programas/{id}/turnos")
    public ApiResponse<List<TurnoMesaResponse>> turnosDePrograma(@PathParam("id") Integer id) {
        JwtPrincipal p = principal();
        permisos.requerir(p, LISTAR);
        var programa = programas.programa(id);
        verificarLocal(p, programa.getLocalId());
        List<TurnoMesaResponse> data = programas.turnosDePrograma(id).stream()
            .map(TurnoMesaResponse::from).toList();
        return ok(data, "Turnos del programa");
    }

    @GET
    @Path("/turnos/{id}/menu")
    public ApiResponse<MenuMesaResponse> menuDeTurno(@PathParam("id") Integer id) {
        JwtPrincipal p = principal();
        permisos.requerir(p, LISTAR);
        verificarLocal(p, turnoAccesible(p, id).getLocalId());
        var menu = programas.menuDeTurno(id);
        return ok(MenuMesaResponse.from(menu, programas.platosDeMenu(menu.getId())), "Menú del turno");
    }

    @POST
    @Path("/turnos/{id}/menu/platos")
    @ResponseStatus(201)
    public ApiResponse<PlatoMesaResponse> crearPlato(@PathParam("id") Integer id, @Valid PlatoMesaRequest req) {
        JwtPrincipal p = principal();
        permisos.requerir(p, "menus.crear");
        TurnoMesa turno = turnoAccesible(p, id);
        var plato = programas.crearPlato(programas.menuDeTurno(turno.getId()), req.tipo(), req.nombre(), req.descripcion());
        return created(PlatoMesaResponse.from(plato), "Plato creado");
    }

    @PUT
    @Path("/platos/{id}")
    public ApiResponse<PlatoMesaResponse> actualizarPlato(@PathParam("id") Integer id, @Valid ActualizarPlatoMesaRequest req) {
        JwtPrincipal p = principal();
        permisos.requerir(p, "menus.editar");
        platoAccesible(p, id);
        var plato = programas.actualizarPlato(id, req.tipo(), req.nombre(), req.descripcion(), req.disponible());
        return ok(PlatoMesaResponse.from(plato), "Plato actualizado");
    }

    @DELETE
    @Path("/platos/{id}")
    public ApiResponse<Void> eliminarPlato(@PathParam("id") Integer id) {
        JwtPrincipal p = principal();
        permisos.requerir(p, "menus.eliminar");
        platoAccesible(p, id);
        programas.eliminarPlato(id);
        return ok(null, "Plato eliminado");
    }

    @PUT
    @Path("/plantillas/{id}")
    public ApiResponse<PlantillaTurnoResponse> actualizarPlantilla(@PathParam("id") Integer id, @Valid PlantillaTurnoRequest req) {
        JwtPrincipal p = principal();
        permisos.requerir(p, GESTIONAR);
        verificarLocal(p, programas.plantilla(id).getLocalId());
        var plantilla = programas.actualizarPlantilla(id, req.nombre(), req.orden(), req.diasDesdeInicio(), req.horaInicio());
        return ok(PlantillaTurnoResponse.from(plantilla), "Plantilla actualizada");
    }

    @DELETE
    @Path("/plantillas/{id}")
    public ApiResponse<Void> desactivarPlantilla(@PathParam("id") Integer id) {
        JwtPrincipal p = principal();
        permisos.requerir(p, GESTIONAR);
        verificarLocal(p, programas.plantilla(id).getLocalId());
        programas.desactivarPlantilla(id);
        return ok(null, "Plantilla desactivada");
    }

    /** Precio por menú de adulto y de niño del turno (el precio es por menú, no por plato). */
    /** Horas antes del inicio del turno hasta las que se puede editar (null = global del local). */
    @PUT
    @Path("/turnos/{id}/limite-edicion")
    public ApiResponse<TurnoMesaResponse> actualizarLimiteEdicion(@PathParam("id") Integer id, @Valid LimiteEdicionTurnoRequest req) {
        JwtPrincipal p = principal();
        permisos.requerir(p, GESTIONAR);
        verificarLocal(p, turnoAccesible(p, id).getLocalId());
        var turno = programas.actualizarLimiteEdicion(id, req.horasLimiteEdicion());
        return ok(TurnoMesaResponse.from(turno), "Límite de edición del turno actualizado");
    }

    @PUT
    @Path("/turnos/{id}/menu/precios")
    public ApiResponse<MenuMesaResponse> actualizarPrecios(@PathParam("id") Integer id, @Valid PrecioMenuTurnoRequest req) {
        JwtPrincipal p = principal();
        permisos.requerir(p, GESTIONAR);
        verificarLocal(p, turnoAccesible(p, id).getLocalId());
        var menu = programas.actualizarPreciosMenu(id, req.precioMenuAdulto(), req.precioMenuNino());
        return ok(MenuMesaResponse.from(menu, programas.platosDeMenu(menu.getId())), "Precios del menú actualizados");
    }

    @GET
    @Path("/turnos/{id}/disponibilidad")
    public ApiResponse<DisponibilidadTurnoResponse> disponibilidad(@PathParam("id") Integer id) {
        JwtPrincipal p = principal();
        permisos.requerir(p, LISTAR);
        DisponibilidadTurnoResponse data = reservas.disponibilidad(p, id);
        return ok(data, "Disponibilidad del turno");
    }

    @GET
    @Path("/turnos/{id}/reservas")
    public ApiResponse<List<ReservaMesaResponse>> reservasDeTurno(@PathParam("id") Integer id) {
        JwtPrincipal p = principal();
        List<ReservaMesaResponse> data = reservas.reservasDeTurno(p, id);
        return ok(data, "Reservas del turno");
    }

    @POST
    @Path("/turnos/{id}/reservas")
    @ResponseStatus(201)
    public ApiResponse<ReservaMesaResponse> reservar(@PathParam("id") Integer id, @Valid ReservaMesaRequest req) {
        JwtPrincipal p = principal();
        permisos.requerir(p, RESERVAR);
        return created(reservas.crear(p, id, req), "Reserva creada");
    }

    @GET
    @Path("/reservas/mias")
    public ApiResponse<List<ReservaMesaResponse>> misReservas(@QueryParam("localId") Integer localId) {
        JwtPrincipal p = principal();
        permisos.requerir(p, RESERVAR);
        List<ReservaMesaResponse> data = reservas.misReservas(p, localId);
        return ok(data, "Mis reservas");
    }

    @PUT
    @Path("/reservas/{id}")
    public ApiResponse<ReservaMesaResponse> actualizarReserva(@PathParam("id") Integer id, @Valid ReservaMesaRequest req) {
        JwtPrincipal p = principal();
        permisos.requerir(p, RESERVAR);
        return ok(reservas.actualizar(p, id, req), "Reserva actualizada");
    }

    @DELETE
    @Path("/reservas/{id}")
    public ApiResponse<Void> eliminarReserva(@PathParam("id") Integer id) {
        JwtPrincipal p = principal();
        permisos.requerir(p, RESERVAR);
        reservas.eliminar(p, id);
        return ApiResponse.success(null, "Reserva eliminada");
    }

    private JwtPrincipal principal() {
        return (JwtPrincipal) securityContext.getUserPrincipal();
    }

    /** Un usuario no god opera siempre sobre su local; el god debe indicar el localId. */
    private Integer localDe(JwtPrincipal p, Integer localIdSolicitado) {
        if (Boolean.TRUE.equals(p.isGod())) {
            if (localIdSolicitado == null) {
                throw new MesasException(Response.Status.BAD_REQUEST, "LOCAL_REQUERIDO",
                    "El usuario god debe indicar localId");
            }
            return localIdSolicitado;
        }
        if (localIdSolicitado != null && !localIdSolicitado.equals(p.getLocalId())) {
            throw new MesasException(Response.Status.NOT_FOUND, "NO_ENCONTRADO",
                "Recurso no encontrado");
        }
        return p.getLocalId();
    }

    private void verificarLocal(JwtPrincipal p, Integer localIdRecurso) {
        if (!Boolean.TRUE.equals(p.isGod()) && !localIdRecurso.equals(p.getLocalId())) {
            throw new MesasException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Recurso no encontrado");
        }
    }

    private TurnoMesa turnoAccesible(JwtPrincipal p, Integer turnoId) {
        TurnoMesa turno = programas.turno(turnoId);
        verificarLocal(p, turno.getLocalId());
        return turno;
    }

    private PlatoMesa platoAccesible(JwtPrincipal p, Integer platoId) {
        PlatoMesa plato = programas.plato(platoId);
        verificarLocal(p, programas.menu(plato.getMenuId()).getLocalId());
        return plato;
    }

    private static <T> ApiResponse<T> ok(T data, String mensaje) {
        return ApiResponse.success(data, mensaje);
    }

    private static <T> ApiResponse<T> created(T data, String mensaje) {
        return ApiResponse.success(data, mensaje);
    }
}
