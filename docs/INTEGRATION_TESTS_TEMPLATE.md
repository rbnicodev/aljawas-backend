# Integration Tests - Auth Module (Template for Implementation)

## Overview

Integration tests for the OAuth2/JWT authentication system. These tests use Quarkus test framework with actual dependency injection and database interactions.

**Current Status:** Template ready for implementation

## Test Files to Create

### 1. **JwtServiceIntegrationTest.java**
Location: `auth/src/test/java/com/aljawas/backend/auth/service/`

Tests for JWT generation with actual SmallRye JWT signing.

**Tests to Implement:**
```java
@QuarkusTest
class JwtServiceIntegrationTest {
    
    @Inject
    JwtService jwtService;
    
    @Test
    void shouldGenerateAndSignValidJwt() {
        // Test actual JWT signing with private key
        // Verify signature using public key
    }
    
    @Test
    void shouldGenerateRefreshTokenAndPersist() {
        // Test refresh token generation and database persistence
        // Verify token is saved and retrievable
    }
    
    @Test
    void shouldRefreshJwtWithValidToken() {
        // Test JWT refresh with valid refresh token
        // Verify new JWT is generated
    }
    
    @Test
    void shouldRejectExpiredRefreshToken() {
        // Test refresh token expiration validation
    }
    
    @Test
    void shouldRevokeAllUserTokens() {
        // Test terminating all user sessions
    }
}
```

### 2. **OAuthServiceIntegrationTest.java**
Location: `auth/src/test/java/com/aljawas/backend/auth/service/`

Tests for OAuth callback processing with mocked REST clients.

**Tests to Implement:**
```java
@QuarkusTest
class OAuthServiceIntegrationTest {
    
    @Inject
    OAuthService oauthService;
    
    @InjectMock
    GoogleOAuthClient googleOAuthClientMock;
    
    @InjectMock
    JwtService jwtServiceMock;
    
    @Test
    void shouldProcessGoogleOAuthCallbackSuccessfully() {
        // Test full Google OAuth flow:
        // 1. Mock token exchange
        // 2. Mock user info retrieval
        // 3. Verify user creation
        // 4. Verify JWT generation
        // 5. Verify session creation
    }
    
    @Test
    void shouldProcessAppleOAuthCallbackWithIdToken() {
        // Test Apple OAuth flow with id_token parsing
        // Verify JWT claims extraction from id_token
    }
    
    @Test
    void shouldHandleOAuthTokenExpiration() {
        // Test token expiration calculation and storage
    }
    
    @Test
    void shouldHandleOAuthErrors() {
        // Test error handling for provider API failures
    }
}
```

### 3. **AuthResourceIntegrationTest.java**
Location: `auth/src/test/java/com/aljawas/backend/auth/resource/`

Tests for REST API endpoints.

**Tests to Implement:**
```java
@QuarkusTest
class AuthResourceIntegrationTest {
    
    @Test
    @WithUser
    void shouldGetGoogleOAuthUrl() {
        // Test: GET /api/auth/oauth/google/url?state=xyz
        // Expected: Valid OAuth URL returned
    }
    
    @Test
    void shouldProcessGoogleOAuthCallback() {
        // Test: GET /api/auth/oauth/google/callback?code=xyz&state=xyz
        // Expected: LoginResponse with JWT and refresh token
    }
    
    @Test
    void shouldRefreshToken() {
        // Test: POST /api/auth/refresh
        // Expected: New JWT token
    }
    
    @Test
    void shouldLogoutAndInvalidateTokens() {
        // Test: POST /api/auth/logout
        // Expected: All tokens revoked
    }
    
    @Test
    void shouldValidateJwtOnProtectedEndpoints() {
        // Test: Access protected endpoint without JWT
        // Expected: 401 Unauthorized
    }
}
```

### 4. **JwtValidationIntegrationTest.java**
Location: `auth/src/test/java/com/aljawas/backend/auth/filter/`

Tests for JWT validation and authorization.

**Tests to Implement:**
```java
@QuarkusTest
class JwtValidationIntegrationTest {
    
    @Test
    void shouldValidateJwtSignature() {
        // Test JWT signature validation
    }
    
    @Test
    void shouldRejectExpiredJwt() {
        // Test expired token rejection
    }
    
    @Test
    void shouldExtractUserClaimsFromJwt() {
        // Test claim extraction (usuario_id, local_id, roles)
    }
    
    @Test
    void shouldEnforceLocalIdAuthorization() {
        // Test that users can only access their local's data
    }
    
    @Test
    void shouldAllowGodUserAccess() {
        // Test that god users can access all locals
    }
    
    @Test
    void shouldValidateRolePermissions() {
        // Test role-based authorization
    }
}
```

## Test Data Setup

### Database Setup
```sql
-- Clean database before tests
TRUNCATE TABLE users CASCADE;
TRUNCATE TABLE oauth_tokens CASCADE;
TRUNCATE TABLE refresh_tokens CASCADE;
TRUNCATE TABLE sesiones_activas CASCADE;
TRUNCATE TABLE locales CASCADE;
TRUNCATE TABLE perfiles CASCADE;
TRUNCATE TABLE roles CASCADE;

-- Insert test users
INSERT INTO users (id, email, nombre) VALUES (1, 'test@example.com', 'Test User');
INSERT INTO users (id, email, nombre, es_god) VALUES (999, 'god@example.com', 'God User', true);

-- Insert test locale
INSERT INTO locales (id, nombre) VALUES (1, 'Test Local');

-- Insert test roles
INSERT INTO roles (id, nombre) VALUES (1, 'USER');
INSERT INTO roles (id, nombre) VALUES (2, 'ADMIN');
```

### Mock Helpers
```java
// Google OAuth Mock Response
static GoogleTokenResponse mockGoogleTokenResponse() {
    GoogleTokenResponse response = new GoogleTokenResponse();
    response.accessToken = "mock-access-token";
    response.tokenType = "Bearer";
    response.expiresIn = 3600;
    response.idToken = "mock-id-token";
    return response;
}

// Google User Info Mock
static GoogleUserInfo mockGoogleUserInfo() {
    GoogleUserInfo userInfo = new GoogleUserInfo();
    userInfo.sub = "112345678901234567890";
    userInfo.email = "user@example.com";
    userInfo.name = "Test User";
    userInfo.picture = "https://example.com/photo.jpg";
    userInfo.emailVerified = true;
    return userInfo;
}

// Apple OAuth Mock Response
static AppleTokenResponse mockAppleTokenResponse() {
    AppleTokenResponse response = new AppleTokenResponse();
    response.accessToken = "mock-access-token";
    response.tokenType = "Bearer";
    response.expiresIn = 3600;
    response.idToken = "eyJhbGciOiJSUzI1NiIsImtpZCI6IlFCR1VJQTQ3TkkifQ..."; // Valid JWT
    return response;
}
```

## Running Integration Tests

### Run all integration tests
```bash
mvn -pl auth test -Dtest=*IntegrationTest
```

### Run specific integration test
```bash
mvn -pl auth test -Dtest=JwtServiceIntegrationTest
```

### Run all tests (unit + integration)
```bash
mvn -pl auth test
```

## Implementation Priority

1. **Phase 1 - JWT Integration Tests** (1-2 hours)
   - JwtServiceIntegrationTest
   - Focus on actual JWT signing and validation

2. **Phase 2 - OAuth Integration Tests** (2-3 hours)
   - OAuthServiceIntegrationTest with mocked REST clients
   - Focus on complete OAuth callback flows

3. **Phase 3 - API Integration Tests** (2-3 hours)
   - AuthResourceIntegrationTest with RestAssured
   - Focus on REST endpoint testing

4. **Phase 4 - Authorization Tests** (1-2 hours)
   - JwtValidationIntegrationTest
   - Focus on JWT validation and role-based access

## Key Testing Patterns

### Pattern: Mock OAuth Provider Response
```java
@Test
void testOAuthFlow() {
    // Arrange
    GoogleUserInfo userInfo = mockGoogleUserInfo();
    GoogleTokenResponse tokenResponse = mockGoogleTokenResponse();
    
    when(googleOAuthClientMock.exchangeCodeForToken(any(), any(), any(), any(), any()))
        .thenReturn(tokenResponse);
    
    when(googleOAuthClientMock.getUserInfo(any()))
        .thenReturn(userInfo);
    
    // Act
    LoginResponse response = oauthService.procesarCallbackGoogle("auth-code", "device-1", "UA", "IP");
    
    // Assert
    assertNotNull(response.jwt);
    assertEquals(userInfo.email, response.email);
}
```

### Pattern: Verify Database Persistence
```java
@Test
@Transactional
void testTokenPersistence() {
    // Arrange
    RefreshToken token = new RefreshToken();
    token.usuarioId = 1;
    token.token = "test-token";
    
    // Act
    token.persist();
    
    // Assert
    RefreshToken found = RefreshToken.findByToken("test-token");
    assertNotNull(found);
    assertEquals(1, found.usuarioId);
}
```

### Pattern: Test Protected Endpoint
```java
@Test
void testProtectedEndpointWithoutJwt() {
    // Act & Assert
    given()
        .when()
        .get("/api/protected/endpoint")
        .then()
        .statusCode(401);  // Unauthorized
}

@Test
void testProtectedEndpointWithValidJwt() {
    // Arrange
    String jwt = generateValidJwt();
    
    // Act & Assert
    given()
        .header("Authorization", "Bearer " + jwt)
        .when()
        .get("/api/protected/endpoint")
        .then()
        .statusCode(200);
}
```

## Checklist for Integration Tests

- [ ] All unit tests passing (61/61)
- [ ] JwtServiceIntegrationTest implemented and passing
- [ ] OAuthServiceIntegrationTest implemented and passing
- [ ] AuthResourceIntegrationTest implemented and passing
- [ ] JwtValidationIntegrationTest implemented and passing
- [ ] Database tests use H2 in-memory database
- [ ] All mocks properly configured
- [ ] Error scenarios tested
- [ ] Multi-tenant isolation verified
- [ ] Role-based authorization verified
- [ ] Integration tests documented

## References

- [Quarkus Testing Guide](https://quarkus.io/guides/getting-started-testing)
- [Mockito with Quarkus](https://quarkus.io/guides/getting-started-testing#using-mockito)
- [RestAssured Documentation](https://rest-assured.io/)
- [H2 Database](https://www.h2database.com/)
