package com.aljawas.backend.auth.oauth;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

/**
 * REST client del endpoint de tokens de Google (https://oauth2.googleapis.com).
 * Los datos del usuario están en otro host: {@link GoogleUserInfoClient}.
 */
@RegisterRestClient(configKey = "google-oauth")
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
}
