package com.aljawas.backend.auth.oauth;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

/**
 * REST client para Facebook Graph API
 */
@RegisterRestClient(configKey = "facebook-oauth")
public interface FacebookOAuthClient {
    
    /**
     * Intercambiar código de autorización por access token
     * POST https://graph.facebook.com/v18.0/oauth/access_token
     */
    @POST
    @Path("/oauth/access_token")
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    FacebookTokenResponse exchangeCodeForToken(
            @FormParam("client_id") String clientId,
            @FormParam("client_secret") String clientSecret,
            @FormParam("redirect_uri") String redirectUri,
            @FormParam("code") String code
    );
    
    /**
     * Obtener información del usuario
     * GET https://graph.facebook.com/v18.0/me?fields=id,name,email,picture
     */
    @GET
    @Path("/me")
    @Produces(MediaType.APPLICATION_JSON)
    FacebookUserInfo getUserInfo(
            @QueryParam("access_token") String accessToken,
            @QueryParam("fields") String fields  // "id,name,email,picture"
    );
}
