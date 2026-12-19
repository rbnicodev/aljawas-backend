package com.aljawas.backend.auth.resource;

import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.auth.service.JwtService;
import com.aljawas.backend.auth.service.PermisosUsuarioService;
import io.quarkus.arc.profile.IfBuildProfile;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.time.LocalDateTime;

/**
 * SOLO PARA DESARROLLO: solo existe en el perfil de build "dev" (quarkus:dev).
 * Genera JWT de prueba sin autenticación, por lo que no puede estar disponible en producción.
 */
@IfBuildProfile("dev")
@Path("/api/auth")
@Produces(MediaType.APPLICATION_JSON)
public class DevAuthResource {

    @Inject
    JwtService jwtService;

    @Inject
    PermisosUsuarioService permisosUsuarioService;

    /**
     * GET /api/auth/test-token
     */
    @GET
    @Path("/test-token")
    public Response generateTestToken(
            @QueryParam("usuario_id") @DefaultValue("1") Integer usuarioId,
            @QueryParam("email") @DefaultValue("admin@aljawas.local") String email,
            @QueryParam("local_id") @DefaultValue("1") Integer localId,
            @QueryParam("es_god") @DefaultValue("true") Boolean esGod) {
        String jwt = jwtService.generarJwt(
            usuarioId,
            email,
            localId,
            esGod,
            permisosUsuarioService.permisosDe(usuarioId),
            "swagger-test-device"
        );

        return Response.ok(ApiResponse.success(new TestTokenResponse(jwt), "Token de prueba generado")).build();
    }

    static class TestTokenResponse {
        public String token;
        public String type = "Bearer";
        public long expires_in = 3600;
        public String instructions;

        public TestTokenResponse(String token) {
            this.token = token;
            this.instructions = "Copy this token and use it in Swagger: click 'Authorize' and paste: Bearer " + token;
        }
    }
}
