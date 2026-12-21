package com.aljawas.backend.auth.annotation;

/**
 * Códigos de permiso tal como figuran en la tabla {@code permisos} y en el claim {@code permissions} del JWT.
 */
public final class Permisos {

    public static final String AUTH_LOGOUT = "auth.logout";

    public static final String USERS_LISTAR = "users.listar";
    public static final String USERS_CREAR = "users.crear";
    public static final String USERS_EDITAR = "users.editar";
    public static final String USERS_ELIMINAR = "users.eliminar";

    public static final String RESERVATIONS_LISTAR = "reservations.listar";
    public static final String RESERVATIONS_CREAR = "reservations.crear";
    public static final String RESERVATIONS_EDITAR = "reservations.editar";
    public static final String RESERVATIONS_CANCELAR = "reservations.cancelar";
    public static final String RESERVATIONS_APROBAR = "reservations.aprobar";

    public static final String MENUS_LISTAR = "menus.listar";
    public static final String MENUS_CREAR = "menus.crear";
    public static final String MENUS_EDITAR = "menus.editar";
    public static final String MENUS_ELIMINAR = "menus.eliminar";

    public static final String NEWS_LISTAR = "news.listar";
    public static final String NEWS_CREAR = "news.crear";
    public static final String NEWS_EDITAR = "news.editar";
    public static final String NEWS_ELIMINAR = "news.eliminar";

    public static final String PAYMENTS_LISTAR = "payments.listar";
    public static final String PAYMENTS_PROCESAR = "payments.procesar";

    public static final String MESAS_LISTAR = "mesas.listar";
    public static final String MESAS_RESERVAR = "mesas.reservar";
    public static final String MESAS_GESTIONAR = "mesas.gestionar";

    public static final String INVENTARIO_USAR = "inventario.usar";
    public static final String INVENTARIO_GESTIONAR = "inventario.gestionar";

    public static final String ADMIN_USUARIOS = "admin.usuarios";
    public static final String ADMIN_PARAMETROS = "admin.parametros";
    public static final String ADMIN_PERFILES = "admin.perfiles";

    private Permisos() {
    }
}
