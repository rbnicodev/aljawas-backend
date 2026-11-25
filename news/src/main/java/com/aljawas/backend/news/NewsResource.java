package com.aljawas.backend.news;

import com.aljawas.backend.news.service.NoticiaService;
import com.aljawas.backend.news.dto.NoticiaResponseDto;
import com.aljawas.backend.news.dto.CreateNoticiaDto;
import com.aljawas.backend.news.model.Noticia;
import com.aljawas.backend.users.dto.ApiResponse;
import com.aljawas.backend.auth.annotation.Secure;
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
    public Response listarNoticias() {
        try {
            List<Noticia> noticias = noticiaService.obtenerTodas();
            List<NoticiaResponseDto> dtos = noticias.stream()
                .filter(n -> n.getPublicada())
                .map(noticiaService::convertirADto)
                .collect(Collectors.toList());
            
            return Response.ok(ApiResponse.success(dtos, "Noticias obtenidas exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener noticias: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/news/{id} - Obtener una noticia específica
     */
    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_LISTAR})
    public Response obtenerNoticia(@PathParam("id") Integer id) {
        try {
            Noticia noticia = noticiaService.obtenerPorId(id).orElse(null);
            if (noticia == null) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Noticia no encontrada"))
                    .build();
            }
            
            if (!noticia.getPublicada()) {
                return Response.status(Response.Status.FORBIDDEN)
                    .entity(ApiResponse.error("FORBIDDEN", "Esta noticia no está publicada"))
                    .build();
            }
            
            NoticiaResponseDto dto = noticiaService.convertirADto(noticia);
            return Response.ok(ApiResponse.success(dto, "Noticia obtenida exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener noticia: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/news/local/{localId} - Obtener noticias publicadas de un local
     */
    @GET
    @Path("/local/{localId}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_LISTAR})
    public Response obtenerNoticiasLocal(@PathParam("localId") Integer localId) {
        try {
            List<Noticia> noticias = noticiaService.obtenerPublicadasPorLocal(localId);
            List<NoticiaResponseDto> dtos = noticias.stream()
                .map(noticiaService::convertirADto)
                .collect(Collectors.toList());
            
            return Response.ok(ApiResponse.success(dtos, "Noticias del local obtenidas exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener noticias: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * POST /api/news - Crear una nueva noticia
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_CREAR})
    public Response crearNoticia(CreateNoticiaDto dto) {
        try {
            if (dto.getLocalId() == null || dto.getTitulo() == null || dto.getContenido() == null || dto.getAutorId() == null) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("INVALID_REQUEST", "localId, titulo, contenido y autorId son obligatorios"))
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
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al crear noticia: " + e.getMessage()))
                .build();
        }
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
        try {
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
                    .entity(ApiResponse.error("NOT_FOUND", "Noticia no encontrada"))
                    .build();
            }
            
            NoticiaResponseDto responseDto = noticiaService.convertirADto(noticia);
            return Response.ok(ApiResponse.success(responseDto, "Noticia actualizada exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al actualizar noticia: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * PUT /api/news/{id}/publish - Publicar una noticia
     */
    @PUT
    @Path("/{id}/publish")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_EDITAR})
    public Response publicarNoticia(@PathParam("id") Integer id) {
        try {
            Noticia noticia = noticiaService.actualizarNoticia(id, null, null, null, null, null, true);
            
            if (noticia == null) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Noticia no encontrada"))
                    .build();
            }
            
            NoticiaResponseDto responseDto = noticiaService.convertirADto(noticia);
            return Response.ok(ApiResponse.success(responseDto, "Noticia publicada exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al publicar noticia: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * DELETE /api/news/{id} - Eliminar una noticia
     */
    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {NEWS_ELIMINAR})
    public Response eliminarNoticia(@PathParam("id") Integer id) {
        try {
            boolean eliminada = noticiaService.eliminarNoticia(id);
            
            if (!eliminada) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Noticia no encontrada"))
                    .build();
            }
            
            return Response.ok(ApiResponse.success(null, "Noticia eliminada exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al eliminar noticia: " + e.getMessage()))
                .build();
        }
    }
    
    @GET
    @Path("/health")
    @Produces(MediaType.APPLICATION_JSON)
    public String health() {
        return "{\"status\":\"healthy\"}";
    }
}
