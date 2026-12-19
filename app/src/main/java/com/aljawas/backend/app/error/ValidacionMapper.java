package com.aljawas.backend.app.error;

import com.aljawas.backend.shared.ApiResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.util.stream.Collectors;

/**
 * Los fallos de Bean Validation ({@code @Valid}, {@code @NotBlank}...) usan el formato de error común
 * en lugar del propio de Quarkus: 400 {@code DATOS_INVALIDOS} con los mensajes de cada campo.
 * Vive en app porque no todos los módulos dependen de Hibernate Validator.
 */
public class ValidacionMapper {

    @ServerExceptionMapper
    public Response validacion(ConstraintViolationException e) {
        String mensaje = e.getConstraintViolations().stream()
            .map(ConstraintViolation::getMessage)
            .sorted()
            .collect(Collectors.joining("; "));
        return Response.status(Response.Status.BAD_REQUEST)
            .type(MediaType.APPLICATION_JSON)
            .entity(ApiResponse.error("DATOS_INVALIDOS", mensaje.isBlank() ? "Datos no válidos" : mensaje))
            .build();
    }
}
