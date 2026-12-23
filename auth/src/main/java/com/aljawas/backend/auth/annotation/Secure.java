package com.aljawas.backend.auth.annotation;

import jakarta.ws.rs.NameBinding;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Anotación para marcar endpoints que requieren autenticación JWT
 */
@NameBinding
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface Secure {
    /**
     * Permisos requeridos: basta con tener uno de ellos (si está vacío, solo requiere estar autenticado)
     */
    String[] permissions() default {};
    
    /**
     * Si es true, solo el usuario god puede acceder
     */
    boolean godOnly() default false;

    /**
     * El usuario god administra la plataforma y no accede a los datos de los socios: solo entra en los endpoints
     * marcados con {@code godOnly} o con {@code god = true} (configuración y su propia cuenta). En el resto recibe 403,
     * también en los que solo piden estar autenticado. Al marcar uno, comprobar que no devuelve datos personales.
     */
    boolean god() default false;
}
