package com.aljawas.backend.auth.oauth;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

/**
 * REST client para Facebook Graph API
 */
@RegisterRestClient
public interface FacebookOAuthClient {
    
    /**
     * Obtener información del usuario
     * GET https://graph.instagram.com/me?fields=id,name,email,picture
     */
    @GET
    @Path("/me")
    @Produces(MediaType.APPLICATION_JSON)
    FacebookUserInfo getUserInfo(
            @QueryParam("access_token") String accessToken,
            @QueryParam("fields") String fields  // "id,name,email,picture"
    );
}
