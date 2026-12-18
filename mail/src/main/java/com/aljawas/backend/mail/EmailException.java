package com.aljawas.backend.mail;

public class EmailException extends RuntimeException {

    public EmailException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
