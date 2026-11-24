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
}
