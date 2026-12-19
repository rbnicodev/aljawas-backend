package com.aljawas.backend.menus;

import org.jboss.resteasy.reactive.ResponseStatus;
import com.aljawas.backend.shared.error.ApiException;
import com.aljawas.backend.menus.service.MenuService;
import com.aljawas.backend.menus.dto.MenuResponseDto;
import com.aljawas.backend.menus.dto.CreateMenuDto;
import com.aljawas.backend.menus.model.Menu;
import com.aljawas.backend.shared.ApiResponse;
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
    public ApiResponse<List<MenuResponseDto>> listarMenus() {
        JwtPrincipal p = principal();
        List<Menu> menus = menuService.obtenerTodos().stream()
            .filter(m -> p.puedeAccederA(m.getLocalId()))
            .collect(Collectors.toList());
        List<MenuResponseDto> dtos = menus.stream()
            .map(menuService::convertirADto)
            .collect(Collectors.toList());
        
        return ApiResponse.success(dtos, "Menús obtenidos exitosamente");
    }
    
    /**
     * GET /api/menus/{id} - Obtener un menú específico
     */
    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {MENUS_LISTAR})
    public ApiResponse<MenuResponseDto> obtenerMenu(@PathParam("id") Integer id) {
        Menu menu = menuService.obtenerPorId(id).orElse(null);
        if (menu == null || !menu.getDisponible() || !principal().puedeAccederA(menu.getLocalId())) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Menú no encontrado");
        }
        
        MenuResponseDto dto = menuService.convertirADto(menu);
        return ApiResponse.success(dto, "Menú obtenido exitosamente");
    }
    
    /**
     * GET /api/menus/local/{localId} - Obtener menús disponibles de un local
     */
    @GET
    @Path("/local/{localId}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {MENUS_LISTAR})
    public ApiResponse<List<MenuResponseDto>> obtenerMenusLocal(@PathParam("localId") Integer localId) {
        if (!principal().puedeAccederA(localId)) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Local no encontrado");
        }
        List<Menu> menus = menuService.obtenerDisponiblesPorLocal(localId);
        List<MenuResponseDto> dtos = menus.stream()
            .map(menuService::convertirADto)
            .collect(Collectors.toList());
        
        return ApiResponse.success(dtos, "Menús del local obtenidos exitosamente");
    }
    
    /**
     * POST /api/menus - Crear un nuevo menú
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {MENUS_CREAR})
    @ResponseStatus(201)
    public ApiResponse<MenuResponseDto> crearMenu(CreateMenuDto dto) {
        if (dto.getLocalId() == null || dto.getNombre() == null || dto.getPrecio() == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "PETICION_INVALIDA", "localId, nombre y precio son obligatorios");
        }

        if (!principal().puedeAccederA(dto.getLocalId())) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Local no encontrado");
        }
        
        if (dto.getPrecio().signum() <= 0) {
            throw new ApiException(Response.Status.BAD_REQUEST, "PRECIO_INVALIDO", "El precio debe ser mayor a 0");
        }
        
        Menu menu = menuService.crearMenu(
            dto.getLocalId(),
            dto.getNombre(),
            dto.getPrecio(),
            dto.getDescripcion(),
            dto.getImagenUrl()
        );
        
        MenuResponseDto responseDto = menuService.convertirADto(menu);
        return ApiResponse.success(responseDto, "Menú creado exitosamente");
    }
    
    /**
     * PUT /api/menus/{id} - Actualizar un menú
     */
    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {MENUS_EDITAR})
    public ApiResponse<MenuResponseDto> actualizarMenu(@PathParam("id") Integer id, CreateMenuDto dto) {
        if (!menuDeLocalDelToken(id)) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Menú no encontrado");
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
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Menú no encontrado");
        }
        
        MenuResponseDto responseDto = menuService.convertirADto(menu);
        return ApiResponse.success(responseDto, "Menú actualizado exitosamente");
    }
    
    /**
     * DELETE /api/menus/{id} - Eliminar un menú
     */
    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {MENUS_ELIMINAR})
    public ApiResponse<Void> eliminarMenu(@PathParam("id") Integer id) {
        boolean eliminado = menuDeLocalDelToken(id) && menuService.eliminarMenu(id);
        
        if (!eliminado) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Menú no encontrado");
        }
        
        return ApiResponse.success(null, "Menú eliminado exitosamente");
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
