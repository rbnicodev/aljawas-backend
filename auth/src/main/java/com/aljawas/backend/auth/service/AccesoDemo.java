package com.aljawas.backend.auth.service;

import com.aljawas.backend.auth.service.PasswordAuthService.UsuarioAutenticado;

import java.util.Optional;

/**
 * Entrada a la demo con las credenciales públicas del README. La implementa {@code app} y solo responde cuando la
 * instalación es de demostración ({@code aljawas.demo.activa=true}); en producción no hay ninguna activa.
 */
public interface AccesoDemo {

    /** Si las credenciales son las de la demo, crea un local de prueba y devuelve su usuario; si no, vacío. */
    Optional<UsuarioAutenticado> entrar(String email, String password);
}
