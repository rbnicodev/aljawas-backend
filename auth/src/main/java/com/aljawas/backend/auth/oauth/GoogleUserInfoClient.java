package com.aljawas.backend.auth.oauth;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

/**
 * REST client del endpoint OIDC de datos de usuario de Google (https://openidconnect.googleapis.com/v1).
 * Devuelve los claims estándar (sub, email, email_verified, name, picture).
 */
@RegisterRestClient(configKey = "google-userinfo")
public interface GoogleUserInfoClient {

    /**
     * GET https://openidconnect.googleapis.com/v1/userinfo
     */
    @GET
    @Path("/userinfo")
    @Produces(MediaType.APPLICATION_JSON)
    GoogleUserInfo getUserInfo(
            @HeaderParam("Authorization") String authorization  // "Bearer {access_token}"
    );
}
