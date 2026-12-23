package com.aljawas.backend.locales.service;

import com.aljawas.backend.locales.dto.MensajeGeneralDto;
import com.aljawas.backend.locales.dto.MensajeGeneralDto.Estado;
import com.aljawas.backend.locales.dto.PublicarMensajeDto;
import com.aljawas.backend.shared.ajustes.Ajuste;
import com.aljawas.backend.shared.ajustes.Ajustes;
import com.aljawas.backend.shared.error.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Map;

/**
 * El mensaje para todos los usuarios, que puede programarse y caducar. Hay uno solo: publicar otro lo sustituye.
 * <p>
 * El texto es el ajuste {@link Ajuste#AVISO_GENERAL}. Su programación va al lado, en la misma tabla, pero fuera del
 * catálogo: no se edita suelta. Se decide al leerlo si toca verlo, así que no hace falta ninguna tarea.
 */
@ApplicationScoped
public class MensajeGeneralService {

    static final String CLAVE_DESDE = Ajuste.AVISO_GENERAL.clave + ".desde";
    static final String CLAVE_HORAS = Ajuste.AVISO_GENERAL.clave + ".horas";
    private static final int HORAS_MAXIMAS = 24 * 365;
    private static final DateTimeFormatter LEGIBLE = DateTimeFormatter.ofPattern("d/M/yyyy H:mm");

    @Inject
    Ajustes ajustes;

    public MensajeGeneralDto obtener() {
        Map<String, String> guardados = ajustes.guardados();
        String texto = guardados.getOrDefault(Ajuste.AVISO_GENERAL.clave, ajustes.porDefecto(Ajuste.AVISO_GENERAL));
        String desde = guardados.get(CLAVE_DESDE);
        String horas = guardados.get(CLAVE_HORAS);
        return mensaje(texto, desde == null ? null : LocalDateTime.parse(desde), horas == null ? null : Integer.valueOf(horas),
            LocalDateTime.now());
    }

    /** Lo que ven los usuarios ahora mismo; vacío si no hay nada, si aún no toca o si ya caducó. */
    public String textoVisible() {
        MensajeGeneralDto mensaje = obtener();
        return mensaje.estado() == Estado.VISIBLE ? mensaje.texto() : "";
    }

    @Transactional
    public MensajeGeneralDto publicar(PublicarMensajeDto dto) {
        if (dto == null || dto.texto() == null || dto.texto().isBlank()) {
            throw invalido("CAMPO_REQUERIDO", "Escribe el mensaje");
        }
        String texto = Ajuste.AVISO_GENERAL.validar(dto.texto()).orElseThrow(() ->
            invalido("VALOR_INVALIDO", "No puede superar " + Ajuste.AVISO_GENERAL.maximo + " caracteres"));
        if (dto.horas() != null && (dto.horas() < 1 || dto.horas() > HORAS_MAXIMAS)) {
            throw invalido("VALOR_INVALIDO", "Las horas deben estar entre 1 y " + HORAS_MAXIMAS);
        }
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime desde = (dto.desde() == null ? ahora : dto.desde()).truncatedTo(ChronoUnit.MINUTES);
        MensajeGeneralDto mensaje = mensaje(texto, desde, dto.horas(), ahora);
        // Una fecha pasada vale (p. ej. al corregir el texto de uno que ya se ve), salvo que no fuese a verse nunca
        if (mensaje.estado() == Estado.CADUCADO) {
            throw invalido("FECHA_INVALIDA", "Con esa fecha y esas horas ya habría caducado");
        }
        ajustes.guardar(Ajuste.AVISO_GENERAL.clave, texto);
        ajustes.guardar(CLAVE_DESDE, desde.toString());
        if (dto.horas() == null) {
            ajustes.restaurar(CLAVE_HORAS);
        } else {
            ajustes.guardar(CLAVE_HORAS, dto.horas().toString());
        }
        return mensaje;
    }

    @Transactional
    public void quitar() {
        ajustes.restaurar(Ajuste.AVISO_GENERAL.clave);
        quitarProgramacion();
    }

    /** El texto cambiado como un ajuste más (así lo hacía la app hasta la 1.16) se ve ya y no caduca. */
    @Transactional
    public void quitarProgramacion() {
        ajustes.restaurar(CLAVE_DESDE);
        ajustes.restaurar(CLAVE_HORAS);
    }

    /** El mensaje y sus fechas en una línea, para el registro de cambios. */
    public static String resumen(MensajeGeneralDto m) {
        if (m.estado() == Estado.SIN_MENSAJE) {
            return "";
        }
        return (m.desde() == null ? "" : "Desde " + m.desde().format(LEGIBLE)
            + (m.hasta() == null ? "" : " hasta " + m.hasta().format(LEGIBLE)) + ": ") + m.texto();
    }

    static MensajeGeneralDto mensaje(String texto, LocalDateTime desde, Integer horas, LocalDateTime ahora) {
        if (texto.isBlank()) {
            return new MensajeGeneralDto("", null, null, null, Estado.SIN_MENSAJE);
        }
        // Con la zona horaria: 24 horas son 24 horas también el día que cambia la hora
        LocalDateTime hasta = desde == null || horas == null ? null
            : desde.atZone(ZoneId.systemDefault()).plusHours(horas).toLocalDateTime();
        Estado estado = desde != null && ahora.isBefore(desde) ? Estado.PROGRAMADO
            : hasta != null && !ahora.isBefore(hasta) ? Estado.CADUCADO : Estado.VISIBLE;
        return new MensajeGeneralDto(texto, desde, horas, hasta, estado);
    }

    private static ApiException invalido(String codigo, String mensaje) {
        return new ApiException(Response.Status.BAD_REQUEST, codigo, mensaje);
    }
}
