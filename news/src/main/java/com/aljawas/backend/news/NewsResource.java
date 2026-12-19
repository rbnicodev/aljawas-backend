package com.aljawas.backend.news;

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
    public Response listarNoticias(@QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        JwtPrincipal p = principal();
        Integer local = Boolean.TRUE.equals(p.isGod()) ? null : p.getLocalId();
        Pagina<NoticiaResponseDto> pagina = noticiaService.paginaPublicadas(local, PeticionPagina.de(page, pageSize))
            .map(noticiaService::convertirADto);
        return Response.ok(ApiResponse.paginada(pagina, "Noticias obtenidas exitosamente")).build();
    }
    
    /**
     * GET /api/news/{id} - Obtener una noticia específica
     */
    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_LISTAR})
    public Response obtenerNoticia(@PathParam("id") Integer id) {
        Noticia noticia = noticiaService.obtenerPorId(id).orElse(null);
        if (noticia == null || !principal().puedeAccederA(noticia.getLocalId())) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Noticia no encontrada"))
                .build();
        }
        
        NoticiaResponseDto dto = noticiaService.convertirADto(noticia);
        return Response.ok(ApiResponse.success(dto, "Noticia obtenida exitosamente")).build();
    }
    
    /**
     * GET /api/news/local/{localId} - Obtener noticias publicadas de un local
     */
    @GET
    @Path("/local/{localId}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_LISTAR})
    public Response obtenerNoticiasLocal(@PathParam("localId") Integer localId,
                                         @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        if (!principal().puedeAccederA(localId)) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Local no encontrado"))
                .build();
        }
        Pagina<NoticiaResponseDto> pagina = noticiaService.paginaPublicadas(localId, PeticionPagina.de(page, pageSize))
            .map(noticiaService::convertirADto);
        return Response.ok(ApiResponse.paginada(pagina, "Noticias del local obtenidas exitosamente")).build();
    }
    
    /**
     * POST /api/news - Crear una nueva noticia
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_CREAR})
    public Response crearNoticia(CreateNoticiaDto dto) {
        if (dto.getLocalId() == null || dto.getTitulo() == null || dto.getContenido() == null || dto.getAutorId() == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                .entity(ApiResponse.error("PETICION_INVALIDA", "localId, titulo, contenido y autorId son obligatorios"))
                .build();
        }

        if (!principal().puedeAccederA(dto.getLocalId())) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Local no encontrado"))
                .build();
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
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.success(responseDto, "Noticia creada exitosamente"))
            .build();
    }
    
    /**
     * PUT /api/news/{id} - Actualizar una noticia
     */
    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_EDITAR})
    public Response actualizarNoticia(@PathParam("id") Integer id, CreateNoticiaDto dto) {
        if (!noticiaDeLocalDelToken(id)) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Noticia no encontrada"))
                .build();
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
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Noticia no encontrada"))
                .build();
        }
        
        NoticiaResponseDto responseDto = noticiaService.convertirADto(noticia);
        return Response.ok(ApiResponse.success(responseDto, "Noticia actualizada exitosamente")).build();
    }
    
    /**
     * PUT /api/news/{id}/publish - Publicar una noticia
     */
    @PUT
    @Path("/{id}/publish")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_EDITAR})
    public Response publicarNoticia(@PathParam("id") Integer id) {
        if (!noticiaDeLocalDelToken(id)) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Noticia no encontrada"))
                .build();
        }
        Noticia noticia = noticiaService.actualizarNoticia(id, null, null, null, null, null, true);
        
        if (noticia == null) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Noticia no encontrada"))
                .build();
        }
        
        NoticiaResponseDto responseDto = noticiaService.convertirADto(noticia);
        return Response.ok(ApiResponse.success(responseDto, "Noticia publicada exitosamente")).build();
    }
    
    /**
     * DELETE /api/news/{id} - Eliminar una noticia
     */
    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_ELIMINAR})
    public Response eliminarNoticia(@PathParam("id") Integer id) {
        boolean eliminada = noticiaDeLocalDelToken(id) && noticiaService.eliminarNoticia(id);
        
        if (!eliminada) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Noticia no encontrada"))
                .build();
        }
        
        return Response.ok(ApiResponse.success(null, "Noticia eliminada exitosamente")).build();
    }
    
    @GET
    @Path("/health")
    @Produces(MediaType.APPLICATION_JSON)
    public String health() {
        return "{\"status\":\"healthy\"}";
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
