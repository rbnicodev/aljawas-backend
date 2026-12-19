package com.aljawas.backend.adjuntos;

import static com.aljawas.backend.auth.annotation.Permisos.NEWS_CREAR;
import static com.aljawas.backend.auth.annotation.Permisos.NEWS_EDITAR;
import static com.aljawas.backend.auth.annotation.Permisos.PAYMENTS_LISTAR;

import com.aljawas.backend.adjuntos.dto.AdjuntoResponse;
import com.aljawas.backend.adjuntos.model.Adjunto;
import com.aljawas.backend.adjuntos.service.AdjuntoException;
import com.aljawas.backend.adjuntos.service.AdjuntosService;
import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.shared.ApiResponse;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import java.util.Locale;
import org.jboss.resteasy.reactive.ResponseStatus;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.multipart.FileUpload;

/**
 * Subida y descarga de archivos. Un justificante de tesorería solo lo ven quien lo subió y quien tiene
 * {@code payments.listar}; una imagen del tablón, todo el local.
 */
@Path("/api/adjuntos")
public class AdjuntosResource {

    @Inject
    AdjuntosService adjuntos;

    @Context
    SecurityContext securityContext;

    /** {@code ambito}: TESORERIA (por defecto) o TABLON (exige poder redactar en el tablón). */
    @POST
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    @Produces(MediaType.APPLICATION_JSON)
    @ResponseStatus(201)
    @Secure
    public ApiResponse<AdjuntoResponse> subir(@RestForm("archivo") FileUpload archivo, @RestForm("ambito") String ambito) {
        JwtPrincipal p = principal();
        if (p.getLocalId() == null) {
            throw new AdjuntoException(Response.Status.FORBIDDEN, "SIN_LOCAL", "El usuario no tiene local asignado");
        }
        if (archivo == null) {
            throw new AdjuntoException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", "Falta el archivo");
        }
        Adjunto.Ambito destino;
        try {
            destino = ambito == null || ambito.isBlank() ? Adjunto.Ambito.TESORERIA
                : Adjunto.Ambito.valueOf(ambito.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new AdjuntoException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", "Ámbito no válido");
        }
        if (destino == Adjunto.Ambito.TABLON && !p.tienePermiso(NEWS_CREAR) && !p.tienePermiso(NEWS_EDITAR)) {
            throw new AdjuntoException(Response.Status.FORBIDDEN, "SIN_PERMISOS", "No puedes subir imágenes al tablón");
        }
        return ApiResponse.success(adjuntos.guardar(p.getLocalId(), p.getUserId(), destino, archivo.uploadedFile(),
            archivo.fileName()), "Archivo subido");
    }

    /** Contenido del archivo. No cambia nunca, así que el navegador lo puede guardar en caché. */
    @GET
    @Path("/{id}")
    @Produces({"image/jpeg", "image/png", "image/webp", "image/heic", "application/pdf"})
    @Secure
    public Response descargar(@PathParam("id") Integer id) {
        JwtPrincipal p = principal();
        Adjunto a = adjuntos.obtener(id);
        boolean visible = p.puedeAccederA(a.getLocalId()) && (a.ambito() == Adjunto.Ambito.TABLON
            || p.getUserId().equals(a.getSubidoPor()) || p.tienePermiso(PAYMENTS_LISTAR));
        if (!visible) {
            throw AdjuntoException.noEncontrado();
        }
        return Response.ok(adjuntos.archivo(a).toFile(), a.getTipoMime())
            .header("Cache-Control", "private, max-age=31536000, immutable")
            .header("Content-Disposition", "inline; filename=\"" + a.getNombre().replaceAll("[^\\p{L}\\p{N} ._-]", "_") + "\"")
            .header("X-Content-Type-Options", "nosniff")
            .build();
    }

    private JwtPrincipal principal() {
        return (JwtPrincipal) securityContext.getUserPrincipal();
    }
}
