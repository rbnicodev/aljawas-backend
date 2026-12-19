package com.aljawas.backend.news;

import com.aljawas.backend.auth.service.JwtService;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static io.restassured.RestAssured.given;

@QuarkusTest
@QuarkusTestResource(TestJwtKeys.class)
class NewsResourceTest {

    @Inject
    JwtService jwtService;

    private String tokenUsuarioLocal(Integer localId) {
        return jwtService.generarJwt(2, "usuario@aljawas.local", localId, false,
                Set.of("news.listar"), "test-device");
    }

    @Test
    void usuarioLocalPuedeListarNoticiasDeSuLocal() {
        given()
            .header("Authorization", "Bearer " + tokenUsuarioLocal(2))
            .when().get("/api/news/local/2")
            .then().statusCode(200);
    }

    @Test
    void usuarioLocalNoPuedeListarNoticiasDeOtroLocal() {
        given()
            .header("Authorization", "Bearer " + tokenUsuarioLocal(2))
            .when().get("/api/news/local/1")
            .then().statusCode(404);
    }

    @Test
    void noticiaInexistenteDevuelve404() {
        given()
            .header("Authorization", "Bearer " + tokenUsuarioLocal(2))
            .when().get("/api/news/999")
            .then().statusCode(404);
    }
}
