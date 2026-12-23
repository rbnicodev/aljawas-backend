package com.aljawas.backend.auth.filter;

import jakarta.enterprise.context.RequestScoped;

/** Valor anterior y nuevo de lo que cambia la petición en curso, para que {@link AuditoriaGodFilter} los anote. */
@RequestScoped
public class DetalleAuditoria {

    private String antes;
    private String despues;

    public void cambio(String antes, String despues) {
        this.antes = antes;
        this.despues = despues;
    }

    String antes() {
        return antes;
    }

    String despues() {
        return despues;
    }
}
