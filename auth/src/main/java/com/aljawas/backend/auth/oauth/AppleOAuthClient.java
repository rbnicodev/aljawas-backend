package com.aljawas.backend.auth.oauth;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

/**
 * REST client para Apple OAuth
 * https://developer.apple.com/documentation/sign_in_with_apple
 */
@RegisterRestClient(configKey = "apple-oauth")
public interface AppleOAuthClient {
    
    /**
     * Intercambiar authorization code por access token
     * POST https://appleid.apple.com/auth/token
     */
    @POST
    @Path("/auth/token")
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    @Produces(MediaType.APPLICATION_JSON)
    AppleTokenResponse exchangeCodeForToken(
            @FormParam("code") String code,
            @FormParam("client_id") String clientId,
            @FormParam("client_secret") String clientSecret,
            @FormParam("redirect_uri") String redirectUri,
            @FormParam("grant_type") String grantType  // "authorization_code"
    );
}
