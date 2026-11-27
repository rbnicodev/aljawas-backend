package com.aljawas.backend.menus;

import com.aljawas.backend.menus.service.MenuService;
import com.aljawas.backend.menus.dto.MenuResponseDto;
import com.aljawas.backend.menus.dto.CreateMenuDto;
import com.aljawas.backend.menus.model.Menu;
import com.aljawas.backend.users.dto.ApiResponse;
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

@Path("/api/menus")
public class MenusResource {
    
    @Inject
    private MenuService menuService;
    
    @Context
    private SecurityContext securityContext;
    
    /**
     * GET /api/menus - Listar todos los menús disponibles
     */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {MENUS_LISTAR})
    public Response listarMenus() {
        try {
            JwtPrincipal p = principal();
            List<Menu> menus = menuService.obtenerTodos().stream()
                .filter(m -> p.puedeAccederA(m.getLocalId()))
                .collect(Collectors.toList());
            List<MenuResponseDto> dtos = menus.stream()
                .map(menuService::convertirADto)
                .collect(Collectors.toList());
            
            return Response.ok(ApiResponse.success(dtos, "Menús obtenidos exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener menús: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/menus/{id} - Obtener un menú específico
     */
    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {MENUS_LISTAR})
    public Response obtenerMenu(@PathParam("id") Integer id) {
        try {
            Menu menu = menuService.obtenerPorId(id).orElse(null);
            if (menu == null || !menu.getDisponible() || !principal().puedeAccederA(menu.getLocalId())) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Menú no encontrado"))
                    .build();
            }
            
            MenuResponseDto dto = menuService.convertirADto(menu);
            return Response.ok(ApiResponse.success(dto, "Menú obtenido exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener menú: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/menus/local/{localId} - Obtener menús disponibles de un local
     */
    @GET
    @Path("/local/{localId}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {MENUS_LISTAR})
    public Response obtenerMenusLocal(@PathParam("localId") Integer localId) {
        try {
            if (!principal().puedeAccederA(localId)) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Local no encontrado"))
                    .build();
            }
            List<Menu> menus = menuService.obtenerDisponiblesPorLocal(localId);
            List<MenuResponseDto> dtos = menus.stream()
                .map(menuService::convertirADto)
                .collect(Collectors.toList());
            
            return Response.ok(ApiResponse.success(dtos, "Menús del local obtenidos exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener menús: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * POST /api/menus - Crear un nuevo menú
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {MENUS_CREAR})
    public Response crearMenu(CreateMenuDto dto) {
        try {
            if (dto.getLocalId() == null || dto.getNombre() == null || dto.getPrecio() == null) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("INVALID_REQUEST", "localId, nombre y precio son obligatorios"))
                    .build();
            }

            if (!principal().puedeAccederA(dto.getLocalId())) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Local no encontrado"))
                    .build();
            }
            
            if (dto.getPrecio().signum() <= 0) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("INVALID_PRICE", "El precio debe ser mayor a 0"))
                    .build();
            }
            
            Menu menu = menuService.crearMenu(
                dto.getLocalId(),
                dto.getNombre(),
                dto.getPrecio(),
                dto.getDescripcion(),
                dto.getImagenUrl()
            );
            
            MenuResponseDto responseDto = menuService.convertirADto(menu);
            return Response.status(Response.Status.CREATED)
                .entity(ApiResponse.success(responseDto, "Menú creado exitosamente"))
                .build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al crear menú: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * PUT /api/menus/{id} - Actualizar un menú
     */
    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {MENUS_EDITAR})
    public Response actualizarMenu(@PathParam("id") Integer id, CreateMenuDto dto) {
        try {
            if (!menuDeLocalDelToken(id)) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Menú no encontrado"))
                    .build();
            }
            Menu menu = menuService.actualizarMenu(
                id,
                dto.getNombre(),
                dto.getPrecio(),
                dto.getDescripcion(),
                dto.getImagenUrl(),
                null
            );
            
            if (menu == null) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Menú no encontrado"))
                    .build();
            }
            
            MenuResponseDto responseDto = menuService.convertirADto(menu);
            return Response.ok(ApiResponse.success(responseDto, "Menú actualizado exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al actualizar menú: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * DELETE /api/menus/{id} - Eliminar un menú
     */
    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {MENUS_ELIMINAR})
    public Response eliminarMenu(@PathParam("id") Integer id) {
        try {
            boolean eliminado = menuDeLocalDelToken(id) && menuService.eliminarMenu(id);
            
            if (!eliminado) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Menú no encontrado"))
                    .build();
            }
            
            return Response.ok(ApiResponse.success(null, "Menú eliminado exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al eliminar menú: " + e.getMessage()))
                .build();
        }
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

    private boolean menuDeLocalDelToken(Integer id) {
        return menuService.obtenerPorId(id)
            .map(m -> principal().puedeAccederA(m.getLocalId()))
            .orElse(false);
    }
}
