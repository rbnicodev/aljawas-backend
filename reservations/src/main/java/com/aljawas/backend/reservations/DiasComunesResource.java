package com.aljawas.backend.reservations;

import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.reservations.dto.CrearDiaComunDto;
import com.aljawas.backend.reservations.dto.DiaComunDto;
import com.aljawas.backend.reservations.model.DiaComun;
import com.aljawas.backend.reservations.service.DiaComunService;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.error.ApiException;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.jboss.resteasy.reactive.ResponseStatus;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

import static com.aljawas.backend.auth.annotation.Permisos.*;

/**
 * Días comunes del local (fiestas, reuniones...): los ve cualquiera que vea las reservas y los marca
 * quien gestiona las reservas (reservations.editar). Esos días no se pueden reservar.
 */
@Path("/api/reservations/dias-comunes")
@Produces(MediaType.APPLICATION_JSON)
public class DiasComunesResource {

    private static final int TITULO_MAXIMO = 120;

    @Inject
    DiaComunService dias;

    @Context
    SecurityContext securityContext;

    /** GET /api/reservations/dias-comunes?desde=&hasta= (YYYY-MM-DD, incluidos) */
    @GET
    @Secure(permissions = {RESERVATIONS_LISTAR, RESERVATIONS_CREAR})
    public ApiResponse<List<DiaComunDto>> listar(@QueryParam("desde") String desde, @QueryParam("hasta") String hasta) {
        JwtPrincipal yo = principal();
        Integer local = Boolean.TRUE.equals(yo.isGod()) ? null : yo.getLocalId();
        return ApiResponse.success(dias.entre(local, fecha(desde), fecha(hasta)).stream().map(DiaComunDto::de).toList(),
            "Días comunes obtenidos");
    }

    /** POST /api/reservations/dias-comunes: marca un día como común. Errores: DIA_OCUPADO, DIA_COMUN (409). */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_EDITAR})
    @ResponseStatus(201)
    public ApiResponse<DiaComunDto> crear(CrearDiaComunDto peticion) {
        JwtPrincipal yo = principal();
        if (peticion == null || peticion.fecha() == null || peticion.titulo() == null || peticion.titulo().isBlank()) {
            throw new ApiException(Response.Status.BAD_REQUEST, "PETICION_INVALIDA", "fecha y titulo son obligatorios");
        }
        if (peticion.titulo().trim().length() > TITULO_MAXIMO) {
            throw new ApiException(Response.Status.BAD_REQUEST, "PETICION_INVALIDA",
                "El título admite como mucho " + TITULO_MAXIMO + " caracteres");
        }
        Integer local = peticion.localId() != null ? peticion.localId() : yo.getLocalId();
        if (local == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "PETICION_INVALIDA", "localId es obligatorio");
        }
        if (!yo.puedeAccederA(local)) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Local no encontrado");
        }
        if (peticion.fecha().isBefore(LocalDate.now())) {
            throw new ApiException(Response.Status.BAD_REQUEST, "FECHA_INVALIDA", "No se pueden marcar días pasados");
        }
        DiaComun dia = dias.crear(local, peticion.fecha(), peticion.titulo(), yo.getUserId());
        return ApiResponse.success(DiaComunDto.de(dia), "Día marcado como común");
    }

    /** DELETE /api/reservations/dias-comunes/{id}: el día vuelve a poder reservarse. */
    @DELETE
    @Path("/{id}")
    @Secure(permissions = {RESERVATIONS_EDITAR})
    public void eliminar(@PathParam("id") Integer id) {
        DiaComun dia = dias.porId(id)
            .filter(d -> principal().puedeAccederA(d.localId))
            .orElseThrow(() -> new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Día común no encontrado"));
        dias.eliminar(dia.id);
    }

    private JwtPrincipal principal() {
        return (JwtPrincipal) securityContext.getUserPrincipal();
    }

    private static LocalDate fecha(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(texto);
        } catch (DateTimeParseException e) {
            throw new ApiException(Response.Status.BAD_REQUEST, "FECHA_INVALIDA", "Formato de fecha inválido. Usa YYYY-MM-DD");
        }
    }
}
