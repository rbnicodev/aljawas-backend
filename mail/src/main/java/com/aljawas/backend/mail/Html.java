package com.aljawas.backend.mail;

/** Ayudas para componer el HTML de los emails. */
public final class Html {

    private Html() {
    }

    /** Texto escrito por una persona (nombres, notas, motivos), listo para meterlo en el HTML. Null = vacío. */
    public static String escapar(String texto) {
        return texto == null ? "" : texto.replace("&", "&amp;").replace("<", "&lt;")
            .replace(">", "&gt;").replace("\"", "&quot;");
    }
}
