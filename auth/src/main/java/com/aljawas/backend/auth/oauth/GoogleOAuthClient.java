package com.aljawas.backend.auth.oauth;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

/**
 * REST client para Google OAuth API
 * Usar con @RegisterRestClient
 */
@RegisterRestClient
public interface GoogleOAuthClient {
    
    /**
     * Intercambiar authorization code por access token
     * POST https://oauth2.googleapis.com/token
     */
    @POST
    @Path("/token")
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    @Produces(MediaType.APPLICATION_JSON)
    GoogleTokenResponse exchangeCodeForToken(
            @FormParam("code") String code,
            @FormParam("client_id") String clientId,
            @FormParam("client_secret") String clientSecret,
            @FormParam("redirect_uri") String redirectUri,
            @FormParam("grant_type") String grantType  // "authorization_code"
    );
    
    /**
     * Obtener información del usuario
     * GET https://www.googleapis.com/oauth2/v2/userinfo
     */
    @GET
    @Path("/userinfo")
    @Produces(MediaType.APPLICATION_JSON)
    GoogleUserInfo getUserInfo(
            @HeaderParam("Authorization") String authorization  // "Bearer {access_token}"
    );
}
