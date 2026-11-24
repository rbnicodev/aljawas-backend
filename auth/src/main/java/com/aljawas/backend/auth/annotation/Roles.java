package com.aljawas.backend.auth.annotation;

/**
 * Nombres de rol tal como figuran en la tabla {@code roles} y en el claim {@code roles} del JWT.
 */
public final class Roles {

    public static final String USUARIO = "usuario";
    public static final String TESORERO = "tesorero";
    public static final String NOTICIAS = "noticias";
    public static final String MENUS = "menus";
    public static final String ADMINISTRADOR = "administrador";

    private Roles() {
    }
}
