package com.aljawas.backend.news;

import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.notificaciones.Notificacion;
import com.aljawas.backend.notificaciones.TipoNotificacion;
import com.aljawas.backend.notificaciones.service.NotificacionesService;
import com.aljawas.backend.news.dto.CreateNoticiaDto;
import com.aljawas.backend.news.dto.NoticiaResponseDto;
import com.aljawas.backend.news.model.Noticia;
import com.aljawas.backend.news.service.NoticiaService;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.error.ApiException;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.jboss.resteasy.reactive.ResponseStatus;

import java.util.List;

import static com.aljawas.backend.auth.annotation.Permisos.*;

/**
 * Tablón del local. Todos leen lo publicado (fijadas primero); quien redacta ve además los borradores. El autor es
 * siempre el usuario del token.
 */
@Path("/api/news")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class NewsResource {

    @Inject
    NoticiaService noticias;

    @Inject
    NotificacionesService notificaciones;

    @Context
    SecurityContext securityContext;

    @GET
    @Secure(permissions = {NEWS_LISTAR})
    public ApiResponse<List<NoticiaResponseDto>> listarNoticias(@QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        Integer local = principal().getLocalId();
        return paginada(noticias.paginaPublicadas(local, PeticionPagina.de(page, pageSize)), "Noticias obtenidas exitosamente");
    }

    @GET
    @Path("/borradores")
    @Secure(permissions = {NEWS_CREAR, NEWS_EDITAR})
    public ApiResponse<List<NoticiaResponseDto>> borradores(@QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        Integer local = principal().getLocalId();
        return paginada(noticias.paginaBorradores(local, PeticionPagina.de(page, pageSize)), "Borradores");
    }

    /** Un borrador solo lo ve quien puede redactar. */
    @GET
    @Path("/{id}")
    @Secure(permissions = {NEWS_LISTAR})
    public ApiResponse<NoticiaResponseDto> obtenerNoticia(@PathParam("id") Integer id) {
        JwtPrincipal p = principal();
        Noticia noticia = accesible(id);
        if (!noticia.getPublicada() && !p.tienePermiso(NEWS_CREAR) && !p.tienePermiso(NEWS_EDITAR)) {
            throw noEncontrada();
        }
        return ApiResponse.success(noticias.convertirADto(noticia), "Noticia obtenida exitosamente");
    }

    @GET
    @Path("/local/{localId}")
    @Secure(permissions = {NEWS_LISTAR})
    public ApiResponse<List<NoticiaResponseDto>> obtenerNoticiasLocal(@PathParam("localId") Integer localId,
                                         @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        if (!principal().puedeAccederA(localId)) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Local no encontrado");
        }
        return paginada(noticias.paginaPublicadas(localId, PeticionPagina.de(page, pageSize)), "Noticias del local obtenidas exitosamente");
    }

    @POST
    @ResponseStatus(201)
    @Secure(permissions = {NEWS_CREAR})
    public ApiResponse<NoticiaResponseDto> crearNoticia(CreateNoticiaDto dto) {
        JwtPrincipal p = principal();
        Integer localId = dto.localId() != null ? dto.localId() : p.getLocalId();
        if (localId == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "LOCAL_REQUERIDO", "Indica localId");
        }
        if (!p.puedeAccederA(localId)) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Local no encontrado");
        }
        Noticia noticia = noticias.crear(localId, p.getUserId(), dto);
        if (noticia.getPublicada()) {
            notificar(noticia);
        }
        return ApiResponse.success(noticias.convertirADto(noticia),
            noticia.getPublicada() ? "Noticia publicada" : "Borrador guardado");
    }

    /** Cambia título, textos y si está fijada. Para publicar o retirar, {@code /publish}. */
    @PUT
    @Path("/{id}")
    @Secure(permissions = {NEWS_EDITAR})
    public ApiResponse<NoticiaResponseDto> actualizarNoticia(@PathParam("id") Integer id, CreateNoticiaDto dto) {
        accesible(id);
        return ApiResponse.success(noticias.convertirADto(noticias.actualizar(id, dto)), "Noticia actualizada exitosamente");
    }

    @PUT
    @Path("/{id}/publish")
    @Secure(permissions = {NEWS_EDITAR})
    public ApiResponse<NoticiaResponseDto> publicarNoticia(@PathParam("id") Integer id) {
        boolean yaPublicada = accesible(id).getPublicada();
        Noticia noticia = noticias.publicar(id, true);
        if (!yaPublicada) {
            notificar(noticia);
        }
        return ApiResponse.success(noticias.convertirADto(noticia), "Noticia publicada exitosamente");
    }

    /** La retira del tablón y vuelve a borradores. */
    @DELETE
    @Path("/{id}/publish")
    @Secure(permissions = {NEWS_EDITAR})
    public ApiResponse<NoticiaResponseDto> retirarNoticia(@PathParam("id") Integer id) {
        accesible(id);
        return ApiResponse.success(noticias.convertirADto(noticias.publicar(id, false)), "Noticia retirada");
    }

    @DELETE
    @Path("/{id}")
    @Secure(permissions = {NEWS_ELIMINAR})
    public ApiResponse<Void> eliminarNoticia(@PathParam("id") Integer id) {
        accesible(id);
        noticias.eliminar(id);
        return ApiResponse.success(null, "Noticia eliminada exitosamente");
    }

    private void notificar(Noticia n) {
        notificaciones.aLocal(n.getLocalId(), TipoNotificacion.TABLON, principal().getUserId(),
            new Notificacion("Nuevo en el tablón", n.getTitulo(), "/tablon/" + n.getId(), "noticia-" + n.getId()));
    }

    private Noticia accesible(Integer id) {
        return noticias.obtenerPorId(id)
            .filter(n -> principal().puedeAccederA(n.getLocalId()))
            .orElseThrow(NewsResource::noEncontrada);
    }

    private static ApiException noEncontrada() {
        return new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Noticia no encontrada");
    }

    private ApiResponse<List<NoticiaResponseDto>> paginada(Pagina<Noticia> pagina, String mensaje) {
        List<NoticiaResponseDto> datos = noticias.convertir(pagina.items());
        return ApiResponse.paginada(new Pagina<>(datos, pagina.total(), pagina.page(), pagina.pageSize()), mensaje);
    }

    private JwtPrincipal principal() {
        return (JwtPrincipal) securityContext.getUserPrincipal();
    }
}
