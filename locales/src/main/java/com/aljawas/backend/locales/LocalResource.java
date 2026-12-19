package com.aljawas.backend.locales;

import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.locales.dto.CreateLocalDto;
import com.aljawas.backend.locales.dto.DatosLocalDto;
import com.aljawas.backend.locales.dto.LocalResponseDto;
import com.aljawas.backend.locales.model.Local;
import com.aljawas.backend.locales.service.LocalService;
import com.aljawas.backend.shared.ApiResponse;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Gestión de locales. Solo el usuario god puede administrarlos.
 */
@Path("/api/locales")
public class LocalResource {

    @Inject
    LocalService localService;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public Response listarLocales() {
        List<LocalResponseDto> dtos = localService.obtenerTodos().stream()
            .map(localService::convertirADto)
            .collect(Collectors.toList());
        return Response.ok(ApiResponse.success(dtos, "Locales obtenidos exitosamente")).build();
    }

    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public Response obtenerLocal(@PathParam("id") Integer id) {
        return localService.obtenerPorId(id)
            .map(local -> Response.ok(ApiResponse.success(
                localService.convertirADto(local), "Local obtenido exitosamente")).build())
            .orElseGet(() -> noEncontrado(id));
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public Response crearLocal(@Valid CreateLocalDto dto) {
        try {
            Local local = localService.crear(dto);
            return Response.status(Response.Status.CREATED)
                .entity(ApiResponse.success(localService.convertirADto(local), "Local creado exitosamente"))
                .build();
        } catch (IllegalStateException e) {
            return Response.status(Response.Status.CONFLICT)
                .entity(ApiResponse.error("CONFLICTO", e.getMessage()))
                .build();
        }
    }

    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public Response actualizarLocal(@PathParam("id") Integer id, @Valid DatosLocalDto dto) {
        return localService.actualizar(id, dto)
            .map(local -> Response.ok(ApiResponse.success(
                localService.convertirADto(local), "Local actualizado exitosamente")).build())
            .orElseGet(() -> noEncontrado(id));
    }

    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public Response desactivarLocal(@PathParam("id") Integer id) {
        if (!localService.desactivar(id)) {
            return noEncontrado(id);
        }
        return Response.ok(ApiResponse.success(null, "Local desactivado exitosamente")).build();
    }

    private Response noEncontrado(Integer id) {
        return Response.status(Response.Status.NOT_FOUND)
            .entity(ApiResponse.error("NO_ENCONTRADO", "Local no encontrado: " + id))
            .build();
    }
}
