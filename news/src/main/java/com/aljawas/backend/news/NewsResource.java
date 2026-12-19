package com.aljawas.backend.news;

import org.jboss.resteasy.reactive.ResponseStatus;
import com.aljawas.backend.shared.error.ApiException;
import com.aljawas.backend.news.service.NoticiaService;
import com.aljawas.backend.news.dto.NoticiaResponseDto;
import com.aljawas.backend.news.dto.CreateNoticiaDto;
import com.aljawas.backend.news.model.Noticia;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import static com.aljawas.backend.auth.annotation.Permisos.*;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;
import java.util.List;
import java.util.stream.Collectors;

@Path("/api/news")
public class NewsResource {
    
    @Inject
    private NoticiaService noticiaService;
    
    @Context
    private SecurityContext securityContext;
    
    /**
     * GET /api/news - Listar todas las noticias publicadas
     */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_LISTAR})
    public ApiResponse<List<NoticiaResponseDto>> listarNoticias(@QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        JwtPrincipal p = principal();
        Integer local = Boolean.TRUE.equals(p.isGod()) ? null : p.getLocalId();
        Pagina<NoticiaResponseDto> pagina = noticiaService.paginaPublicadas(local, PeticionPagina.de(page, pageSize))
            .map(noticiaService::convertirADto);
        return ApiResponse.paginada(pagina, "Noticias obtenidas exitosamente");
    }
    
    /**
     * GET /api/news/{id} - Obtener una noticia específica
     */
    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_LISTAR})
    public ApiResponse<NoticiaResponseDto> obtenerNoticia(@PathParam("id") Integer id) {
        Noticia noticia = noticiaService.obtenerPorId(id).orElse(null);
        if (noticia == null || !principal().puedeAccederA(noticia.getLocalId())) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Noticia no encontrada");
        }
        
        NoticiaResponseDto dto = noticiaService.convertirADto(noticia);
        return ApiResponse.success(dto, "Noticia obtenida exitosamente");
    }
    
    /**
     * GET /api/news/local/{localId} - Obtener noticias publicadas de un local
     */
    @GET
    @Path("/local/{localId}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_LISTAR})
    public ApiResponse<List<NoticiaResponseDto>> obtenerNoticiasLocal(@PathParam("localId") Integer localId,
                                         @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        if (!principal().puedeAccederA(localId)) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Local no encontrado");
        }
        Pagina<NoticiaResponseDto> pagina = noticiaService.paginaPublicadas(localId, PeticionPagina.de(page, pageSize))
            .map(noticiaService::convertirADto);
        return ApiResponse.paginada(pagina, "Noticias del local obtenidas exitosamente");
    }
    
    /**
     * POST /api/news - Crear una nueva noticia
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_CREAR})
    @ResponseStatus(201)
    public ApiResponse<NoticiaResponseDto> crearNoticia(CreateNoticiaDto dto) {
        if (dto.getLocalId() == null || dto.getTitulo() == null || dto.getContenido() == null || dto.getAutorId() == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "PETICION_INVALIDA", "localId, titulo, contenido y autorId son obligatorios");
        }

        if (!principal().puedeAccederA(dto.getLocalId())) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Local no encontrado");
        }
        
        Noticia noticia = noticiaService.crearNoticia(
            dto.getLocalId(),
            dto.getTitulo(),
            dto.getSubtitulo(),
            dto.getContenido(),
            dto.getPie(),
            dto.getAutorId(),
            dto.getImagenUrl()
        );
        
        NoticiaResponseDto responseDto = noticiaService.convertirADto(noticia);
        return ApiResponse.success(responseDto, "Noticia creada exitosamente");
    }
    
    /**
     * PUT /api/news/{id} - Actualizar una noticia
     */
    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_EDITAR})
    public ApiResponse<NoticiaResponseDto> actualizarNoticia(@PathParam("id") Integer id, CreateNoticiaDto dto) {
        if (!noticiaDeLocalDelToken(id)) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Noticia no encontrada");
        }
        Noticia noticia = noticiaService.actualizarNoticia(
            id,
            dto.getTitulo(),
            dto.getSubtitulo(),
            dto.getContenido(),
            dto.getPie(),
            dto.getImagenUrl(),
            null
        );
        
        if (noticia == null) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Noticia no encontrada");
        }
        
        NoticiaResponseDto responseDto = noticiaService.convertirADto(noticia);
        return ApiResponse.success(responseDto, "Noticia actualizada exitosamente");
    }
    
    /**
     * PUT /api/news/{id}/publish - Publicar una noticia
     */
    @PUT
    @Path("/{id}/publish")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_EDITAR})
    public ApiResponse<NoticiaResponseDto> publicarNoticia(@PathParam("id") Integer id) {
        if (!noticiaDeLocalDelToken(id)) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Noticia no encontrada");
        }
        Noticia noticia = noticiaService.actualizarNoticia(id, null, null, null, null, null, true);
        
        if (noticia == null) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Noticia no encontrada");
        }
        
        NoticiaResponseDto responseDto = noticiaService.convertirADto(noticia);
        return ApiResponse.success(responseDto, "Noticia publicada exitosamente");
    }
    
    /**
     * DELETE /api/news/{id} - Eliminar una noticia
     */
    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_ELIMINAR})
    public ApiResponse<Void> eliminarNoticia(@PathParam("id") Integer id) {
        boolean eliminada = noticiaDeLocalDelToken(id) && noticiaService.eliminarNoticia(id);
        
        if (!eliminada) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Noticia no encontrada");
        }
        
        return ApiResponse.success(null, "Noticia eliminada exitosamente");
    }

    private JwtPrincipal principal() {
        return (JwtPrincipal) securityContext.getUserPrincipal();
    }

    private boolean noticiaDeLocalDelToken(Integer id) {
        return noticiaService.obtenerPorId(id)
            .map(n -> principal().puedeAccederA(n.getLocalId()))
            .orElse(false);
    }
}
