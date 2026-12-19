package com.aljawas.backend.locales;

import org.jboss.resteasy.reactive.ResponseStatus;
import com.aljawas.backend.shared.error.ApiException;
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
    public ApiResponse<List<LocalResponseDto>> listarLocales() {
        List<LocalResponseDto> dtos = localService.obtenerTodos().stream()
            .map(localService::convertirADto)
            .collect(Collectors.toList());
        return ApiResponse.success(dtos, "Locales obtenidos exitosamente");
    }

    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public ApiResponse<LocalResponseDto> obtenerLocal(@PathParam("id") Integer id) {
        return localService.obtenerPorId(id)
            .map(local -> ApiResponse.success(
                localService.convertirADto(local), "Local obtenido exitosamente"))
            .orElseThrow(() -> noEncontrado(id));
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    @ResponseStatus(201)
    public ApiResponse<LocalResponseDto> crearLocal(@Valid CreateLocalDto dto) {
        try {
            Local local = localService.crear(dto);
            return ApiResponse.success(localService.convertirADto(local), "Local creado exitosamente");
        } catch (IllegalStateException e) {
            throw new ApiException(Response.Status.CONFLICT, "CONFLICTO", e.getMessage());
        }
    }

    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public ApiResponse<LocalResponseDto> actualizarLocal(@PathParam("id") Integer id, @Valid DatosLocalDto dto) {
        return localService.actualizar(id, dto)
            .map(local -> ApiResponse.success(
                localService.convertirADto(local), "Local actualizado exitosamente"))
            .orElseThrow(() -> noEncontrado(id));
    }

    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public ApiResponse<Void> desactivarLocal(@PathParam("id") Integer id) {
        if (!localService.desactivar(id)) {
            throw noEncontrado(id);
        }
        return ApiResponse.success(null, "Local desactivado exitosamente");
    }

    private ApiException noEncontrado(Integer id) {
        return new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Local no encontrado: " + id);
    }
}
