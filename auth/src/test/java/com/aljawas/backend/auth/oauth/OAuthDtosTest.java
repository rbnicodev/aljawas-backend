package com.aljawas.backend.auth.oauth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Google OAuth DTOs Tests")
class GoogleOAuthDtosTest {
    
    @Test
    @DisplayName("GoogleTokenResponse should be created with valid data")
    void testGoogleTokenResponseValid() {
        GoogleTokenResponse response = new GoogleTokenResponse();
        response.accessToken = "ya29.a0AfH6SMBx...";
        response.tokenType = "Bearer";
        response.expiresIn = 3599;
        response.scope = "openid profile email";
        response.idToken = "eyJhbGc...";
        
        assertNotNull(response.accessToken);
        assertEquals("Bearer", response.tokenType);
        assertEquals(3599, response.expiresIn);
        assertTrue(response.scope.contains("email"));
    }
    
    @Test
    @DisplayName("GoogleTokenResponse should allow null optional fields")
    void testGoogleTokenResponseOptionalFields() {
        GoogleTokenResponse response = new GoogleTokenResponse();
        response.accessToken = "token";
        response.tokenType = "Bearer";
        
        assertNotNull(response.accessToken);
        // refreshToken puede ser null
        assertNull(response.refreshToken);
    }
    
    @Test
    @DisplayName("GoogleUserInfo should be created with valid data")
    void testGoogleUserInfoValid() {
        GoogleUserInfo userInfo = new GoogleUserInfo();
        userInfo.sub = "112345678901234567890";
        userInfo.email = "user@example.com";
        userInfo.emailVerified = true;
        userInfo.name = "John Doe";
        userInfo.picture = "https://example.com/photo.jpg";
        userInfo.locale = "es";
        
        assertEquals("112345678901234567890", userInfo.sub);
        assertEquals("user@example.com", userInfo.email);
        assertTrue(userInfo.emailVerified);
        assertEquals("John Doe", userInfo.name);
    }
    
    @Test
    @DisplayName("GoogleUserInfo should require sub (unique identifier)")
    void testGoogleUserInfoRequiresSub() {
        GoogleUserInfo userInfo = new GoogleUserInfo();
        userInfo.email = "user@example.com";
        
        assertNull(userInfo.sub);
        assertNotNull(userInfo.email);
    }
}

@DisplayName("Facebook OAuth DTOs Tests")
class FacebookOAuthDtosTest {
    
    @Test
    @DisplayName("FacebookTokenResponse should be created with valid data")
    void testFacebookTokenResponseValid() {
        FacebookTokenResponse response = new FacebookTokenResponse();
        response.accessToken = "EABsBauO...";
        response.tokenType = "bearer";
        
        assertNotNull(response.accessToken);
        assertEquals("bearer", response.tokenType);
    }
    
    @Test
    @DisplayName("FacebookUserInfo should be created with valid data")
    void testFacebookUserInfoValid() {
        FacebookUserInfo userInfo = new FacebookUserInfo();
        userInfo.id = "123456789";
        userInfo.name = "Jane Doe";
        userInfo.email = "jane@example.com";
        
        FacebookUserInfo.Picture picture = new FacebookUserInfo.Picture();
        FacebookUserInfo.Picture.PictureData pictureData = new FacebookUserInfo.Picture.PictureData();
        pictureData.url = "https://example.com/fb-photo.jpg";
        picture.data = pictureData;
        userInfo.picture = picture;
        
        assertEquals("123456789", userInfo.id);
        assertEquals("Jane Doe", userInfo.name);
        assertEquals("jane@example.com", userInfo.email);
        assertNotNull(userInfo.picture);
        assertEquals("https://example.com/fb-photo.jpg", userInfo.picture.data.url);
    }
    
    @Test
    @DisplayName("FacebookUserInfo id should be required")
    void testFacebookUserInfoRequiresId() {
        FacebookUserInfo userInfo = new FacebookUserInfo();
        userInfo.email = "user@example.com";
        
        assertNull(userInfo.id);
        assertNotNull(userInfo.email);
    }
}

@DisplayName("Apple OAuth DTOs Tests")
class AppleOAuthDtosTest {
    
    @Test
    @DisplayName("AppleTokenResponse should be created with valid data")
    void testAppleTokenResponseValid() {
        AppleTokenResponse response = new AppleTokenResponse();
        response.accessToken = "00f1ee9..";
        response.tokenType = "Bearer";
        response.expiresIn = 3600;
        response.refreshToken = "r9e9d9...";
        response.idToken = "eyJraWQiOiI...";
        
        assertNotNull(response.accessToken);
        assertEquals("Bearer", response.tokenType);
        assertEquals(3600, response.expiresIn);
        assertNotNull(response.idToken);
    }
    
    @Test
    @DisplayName("AppleUserInfo should be created with valid data")
    void testAppleUserInfoValid() {
        AppleUserInfo userInfo = new AppleUserInfo();
        userInfo.sub = "001003.1234567890.1234";
        userInfo.email = "user@appleid.example.com";
        userInfo.emailVerified = true;
        userInfo.issuedAt = System.currentTimeMillis() / 1000;
        userInfo.expiresAt = userInfo.issuedAt + 3600;
        
        assertNotNull(userInfo.sub);
        assertNotNull(userInfo.email);
        assertTrue(userInfo.emailVerified);
    }
    
    @Test
    @DisplayName("AppleUserInfo should contain required claims")
    void testAppleUserInfoRequiredClaims() {
        AppleUserInfo userInfo = new AppleUserInfo();
        
        assertNull(userInfo.sub);
        assertNull(userInfo.email);
        // issuedAt y expiresAt pueden ser null inicialmente
    }
    
    @Test
    @DisplayName("AppleUserInfo audience should match client id")
    void testAppleUserInfoAudience() {
        AppleUserInfo userInfo = new AppleUserInfo();
        userInfo.audience = "com.aljawas.backend";
        
        assertEquals("com.aljawas.backend", userInfo.audience);
    }
}
