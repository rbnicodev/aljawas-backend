package com.aljawas.backend.shared.ajustes;

import java.util.Arrays;
import java.util.Optional;

/**
 * Configuración de toda la plataforma que el usuario god puede cambiar desde la app, sin volver a desplegar.
 * La clave es la misma de {@code application.properties}: de ahí sale el valor por defecto (o, si no está, de aquí),
 * y lo que cambie el god se guarda en la tabla {@code ajustes_plataforma} (ver {@link Ajustes}).
 * <p>
 * Nunca van aquí secretos (claves, contraseñas) ni nada que solo se lea al arrancar.
 */
public enum Ajuste {

    MAX_INTENTOS_FALLIDOS("aljawas.auth.max-intentos-fallidos", "Acceso", "5", 3, 20,
        "Contraseñas incorrectas seguidas antes de bloquear la cuenta temporalmente"),
    MINUTOS_BLOQUEO("aljawas.auth.minutos-bloqueo", "Acceso", "15", 1, 1440,
        "Minutos que dura el bloqueo temporal de la cuenta"),
    LIMITE_VENTANA_MINUTOS("aljawas.auth.limite.ventana-minutos", "Acceso", "15", 1, 1440,
        "Minutos en los que se cuentan las peticiones de acceso para aplicar los dos límites siguientes"),
    LIMITE_POR_IP("aljawas.auth.limite.por-ip", "Acceso", "50", 10, 10_000,
        "Peticiones de acceso permitidas desde una misma conexión (muchos socios pueden compartir la wifi del local)"),
    LIMITE_POR_EMAIL("aljawas.auth.limite.por-email", "Acceso", "10", 3, 1000,
        "Peticiones de acceso permitidas con un mismo email"),
    DIAS_SESION("aljawas.sesion.dias-inactividad", "Acceso", "7", 1, 90,
        "Días que se mantiene abierta la sesión de un dispositivo sin usar la app"),

    AVISOS_ACTIVOS("aljawas.avisos.activos", "Avisos por email", "true",
        "Envío de los avisos automáticos (deudas y recordatorio de limpieza) en todos los locales. Los que tocaran "
            + "mientras está desactivado pueden no enviarse después"),
    AVISOS_HORA("aljawas.avisos.hora", "Avisos por email", "10", 0, 23,
        "Hora del día (peninsular española) a la que se envían los avisos automáticos"),

    ADJUNTOS_MAX_BYTES("aljawas.adjuntos.max-bytes", "Archivos", "10485760", 1_048_576, 11_534_336,
        "Tamaño máximo en bytes de cada foto o PDF que se sube (1048576 = 1 MB)"),
    TABLON_MAX_IMAGENES("aljawas.tablon.max-imagenes", "Archivos", "10", 1, 20,
        "Fotos que admite como máximo una publicación del tablón"),

    AVISO_GENERAL("aljawas.plataforma.aviso", "Mensaje general", 500,
        "Mensaje para todos los usuarios de la app, p. ej. un corte previsto (vacío = no se muestra)");

    public enum Tipo { INTEGER, BOOLEAN, STRING }

    public final String clave;
    public final String seccion;
    public final Tipo tipo;
    public final String porDefecto;
    /** Valor mínimo, solo en los de tipo INTEGER. */
    public final Integer minimo;
    /** Valor máximo en los INTEGER y longitud máxima en los STRING. */
    public final Integer maximo;
    public final String descripcion;

    Ajuste(String clave, String seccion, String porDefecto, int minimo, int maximo, String descripcion) {
        this(clave, seccion, Tipo.INTEGER, porDefecto, minimo, maximo, descripcion);
    }

    Ajuste(String clave, String seccion, String porDefecto, String descripcion) {
        this(clave, seccion, Tipo.BOOLEAN, porDefecto, null, null, descripcion);
    }

    Ajuste(String clave, String seccion, int longitudMaxima, String descripcion) {
        this(clave, seccion, Tipo.STRING, "", null, longitudMaxima, descripcion);
    }

    Ajuste(String clave, String seccion, Tipo tipo, String porDefecto, Integer minimo, Integer maximo, String descripcion) {
        this.clave = clave;
        this.seccion = seccion;
        this.tipo = tipo;
        this.porDefecto = porDefecto;
        this.minimo = minimo;
        this.maximo = maximo;
        this.descripcion = descripcion;
    }

    public static Optional<Ajuste> deClave(String clave) {
        return Arrays.stream(values()).filter(a -> a.clave.equals(clave)).findFirst();
    }

    /** Valor limpio para guardar, o vacío si no vale para este ajuste. */
    public Optional<String> validar(String valor) {
        if (valor == null) {
            return Optional.empty();
        }
        String limpio = valor.trim();
        return switch (tipo) {
            case INTEGER -> {
                try {
                    int n = Integer.parseInt(limpio);
                    yield n < minimo || n > maximo ? Optional.empty() : Optional.of(String.valueOf(n));
                } catch (NumberFormatException e) {
                    yield Optional.empty();
                }
            }
            case BOOLEAN -> limpio.equalsIgnoreCase("true") || limpio.equalsIgnoreCase("false")
                ? Optional.of(limpio.toLowerCase(java.util.Locale.ROOT)) : Optional.empty();
            case STRING -> limpio.length() > maximo ? Optional.empty() : Optional.of(limpio);
        };
    }
}
