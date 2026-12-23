package com.aljawas.backend.locales;

import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.DetalleAuditoria;
import com.aljawas.backend.auth.service.AuditoriaGodService;
import com.aljawas.backend.locales.dto.AjusteDto;
import com.aljawas.backend.locales.dto.AvisoGeneralDto;
import com.aljawas.backend.locales.dto.GuardarAjusteDto;
import com.aljawas.backend.locales.dto.MensajeGeneralDto;
import com.aljawas.backend.locales.dto.PublicarMensajeDto;
import com.aljawas.backend.locales.dto.ResumenPlataformaDto;
import com.aljawas.backend.locales.service.MensajeGeneralService;
import com.aljawas.backend.locales.service.ResumenPlataformaService;
import com.aljawas.backend.mail.EmailException;
import com.aljawas.backend.mail.EmailService;
import com.aljawas.backend.parametros.dto.GuardarParametroComunDto;
import com.aljawas.backend.parametros.dto.ParametroComunDto;
import com.aljawas.backend.parametros.service.ParametrosComunesService;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.ajustes.Ajuste;
import com.aljawas.backend.shared.ajustes.Ajustes;
import com.aljawas.backend.shared.error.ApiException;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.jboss.logging.Logger;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Administración de la plataforma por el usuario god: estado general, configuración común y registro de sus cambios.
 * Los locales se gestionan en /api/locales y los parámetros de uno concreto en /api/parametros?localId=.
 * Nada de aquí devuelve datos de los socios ni de las cuentas de un local.
 */
@Path("/api/plataforma")
@Produces(MediaType.APPLICATION_JSON)
public class PlataformaResource {

    private static final Logger log = Logger.getLogger(PlataformaResource.class);

    @Inject
    Ajustes ajustes;

    @Inject
    ParametrosComunesService parametros;

    @Inject
    ResumenPlataformaService resumen;

    @Inject
    MensajeGeneralService mensajes;

    @Inject
    AuditoriaGodService registro;

    @Inject
    DetalleAuditoria auditoria;

    @Inject
    EmailService email;

    @Context
    SecurityContext securityContext;

    /** GET /api/plataforma/resumen - Versión, BBDD y uso de cada local en totales. */
    @GET
    @Path("/resumen")
    @Secure(godOnly = true)
    public ApiResponse<ResumenPlataformaDto> resumenPlataforma() {
        return ApiResponse.success(resumen.obtener(), "Estado de la plataforma");
    }

    // ========== MENSAJE PARA TODOS ==========

    /**
     * GET /api/plataforma/aviso - Mensaje general que toca ver ahora (vacío si no hay, si aún no ha llegado su hora o
     * si ya caducó). Público: también sale en el login.
     */
    @GET
    @Path("/aviso")
    public ApiResponse<AvisoGeneralDto> avisoGeneral() {
        return ApiResponse.success(new AvisoGeneralDto(mensajes.textoVisible()), "Aviso general");
    }

    /** GET /api/plataforma/aviso/programacion - El mensaje guardado con sus fechas, se vea ya o no. */
    @GET
    @Path("/aviso/programacion")
    @Secure(godOnly = true)
    public ApiResponse<MensajeGeneralDto> mensajeGeneral() {
        return ApiResponse.success(mensajes.obtener(), "Mensaje general");
    }

    /** PUT /api/plataforma/aviso - Publica o programa el mensaje. Hay uno solo: sustituye al anterior. */
    @PUT
    @Path("/aviso")
    @Consumes(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public ApiResponse<MensajeGeneralDto> publicarMensajeGeneral(PublicarMensajeDto dto) {
        String antes = MensajeGeneralService.resumen(mensajes.obtener());
        MensajeGeneralDto mensaje = mensajes.publicar(dto);
        auditoria.cambio(antes, MensajeGeneralService.resumen(mensaje));
        return ApiResponse.success(mensaje, "Mensaje guardado");
    }

    /** DELETE /api/plataforma/aviso - Quita el mensaje, se esté viendo o esté programado. */
    @DELETE
    @Path("/aviso")
    @Secure(godOnly = true)
    public void quitarMensajeGeneral() {
        String antes = MensajeGeneralService.resumen(mensajes.obtener());
        mensajes.quitar();
        auditoria.cambio(antes, "");
    }

    // ========== AJUSTES DE TODA LA PLATAFORMA ==========

    @GET
    @Path("/ajustes")
    @Secure(godOnly = true)
    public ApiResponse<List<AjusteDto>> listarAjustes() {
        Map<String, String> guardados = ajustes.guardados();
        return ApiResponse.success(Arrays.stream(Ajuste.values())
            .map(a -> AjusteDto.de(a, guardados.get(a.clave), ajustes.porDefecto(a))).toList(), "Ajustes de la plataforma");
    }

    /** PUT /api/plataforma/ajustes/{clave} - Cambia un ajuste. Vale al momento, sin reiniciar. */
    @PUT
    @Path("/ajustes/{clave}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public ApiResponse<AjusteDto> guardarAjuste(@PathParam("clave") String clave, GuardarAjusteDto dto) {
        Ajuste ajuste = ajuste(clave);
        if (dto == null || dto.valor() == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "CAMPO_REQUERIDO", "El campo valor es obligatorio");
        }
        String valor = ajuste.validar(dto.valor()).orElseThrow(() ->
            new ApiException(Response.Status.BAD_REQUEST, "VALOR_INVALIDO", switch (ajuste.tipo) {
                case INTEGER -> "Debe ser un número entero entre " + ajuste.minimo + " y " + ajuste.maximo;
                case BOOLEAN -> "Debe ser true o false";
                case STRING -> "No puede superar " + ajuste.maximo + " caracteres";
            }));
        String antes = ajustes.texto(ajuste);
        ajustes.guardar(ajuste.clave, valor);
        if (ajuste == Ajuste.AVISO_GENERAL) {
            mensajes.quitarProgramacion();
        }
        auditoria.cambio(antes, valor);
        return ApiResponse.success(AjusteDto.de(ajuste, valor, ajustes.porDefecto(ajuste)), "Ajuste guardado");
    }

    /** DELETE /api/plataforma/ajustes/{clave} - Vuelve al valor de fábrica. */
    @DELETE
    @Path("/ajustes/{clave}")
    @Secure(godOnly = true)
    public ApiResponse<AjusteDto> restaurarAjuste(@PathParam("clave") String clave) {
        Ajuste ajuste = ajuste(clave);
        String antes = ajustes.texto(ajuste);
        ajustes.restaurar(ajuste.clave);
        if (ajuste == Ajuste.AVISO_GENERAL) {
            mensajes.quitarProgramacion();
        }
        String porDefecto = ajustes.porDefecto(ajuste);
        auditoria.cambio(antes, porDefecto);
        return ApiResponse.success(AjusteDto.de(ajuste, null, porDefecto), "Ajuste restaurado");
    }

    private static Ajuste ajuste(String clave) {
        return Ajuste.deClave(clave).orElseThrow(() ->
            new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Ajuste no encontrado: " + clave));
    }

    // ========== PARÁMETROS COMUNES DE LOS LOCALES ==========

    /** GET /api/plataforma/parametros - Valores con los que nacen los parámetros de cada local nuevo. */
    @GET
    @Path("/parametros")
    @Secure(godOnly = true)
    public ApiResponse<List<ParametroComunDto>> listarParametrosComunes() {
        return ApiResponse.success(parametros.listar(), "Parámetros comunes");
    }

    /**
     * PUT /api/plataforma/parametros/{clave} - Cambia el valor para los locales nuevos y, con {@code aplicarATodos},
     * también en los que ya existen (la cuota no: PARAMETRO_DE_CADA_LOCAL, 409).
     */
    @PUT
    @Path("/parametros/{clave}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public ApiResponse<ParametroComunDto> guardarParametroComun(@PathParam("clave") String clave,
                                                                GuardarParametroComunDto dto) {
        if (dto == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "BODY_REQUERIDO", "Debe enviar el valor");
        }
        String antes = parametros.obtener(clave).valor();
        boolean todos = Boolean.TRUE.equals(dto.aplicarATodos());
        ParametroComunDto guardado = parametros.guardar(clave, dto.valor(), todos);
        auditoria.cambio(antes, guardado.valor() + (todos ? " (aplicado a todos los locales)" : ""));
        return ApiResponse.success(guardado, "Parámetro guardado");
    }

    /** DELETE /api/plataforma/parametros/{clave} - Vuelve al valor de fábrica. No cambia los locales que ya existen. */
    @DELETE
    @Path("/parametros/{clave}")
    @Secure(godOnly = true)
    public ApiResponse<ParametroComunDto> restaurarParametroComun(@PathParam("clave") String clave) {
        String antes = parametros.obtener(clave).valor();
        ParametroComunDto restaurado = parametros.restaurar(clave);
        auditoria.cambio(antes, restaurado.valor());
        return ApiResponse.success(restaurado, "Parámetro restaurado");
    }

    // ========== MANTENIMIENTO ==========

    /** GET /api/plataforma/auditoria - Lo que ha cambiado el god, de lo más reciente a lo más antiguo. */
    @GET
    @Path("/auditoria")
    @Secure(godOnly = true)
    public ApiResponse<List<AuditoriaGodService.CambioPlataforma>> auditoriaPlataforma(@QueryParam("page") Integer page,
                                                                                     @QueryParam("pageSize") Integer pageSize) {
        return ApiResponse.paginada(registro.pagina(PeticionPagina.de(page, pageSize)), "Registro de cambios");
    }

    /** POST /api/plataforma/correo-prueba - Envía un email al propio god para comprobar el correo saliente. */
    @POST
    @Path("/correo-prueba")
    @Secure(godOnly = true)
    public void probarCorreo() {
        try {
            email.enviar(securityContext.getUserPrincipal().getName(), "Prueba de correo de Aljawas",
                "<p>El correo saliente de Aljawas funciona.</p>", "El correo saliente de Aljawas funciona.");
        } catch (EmailException e) {
            log.error("Falló la prueba de correo", e);
            throw new ApiException(Response.Status.SERVICE_UNAVAILABLE, "EMAIL_NO_ENVIADO",
                "No se ha podido enviar el email. Revisa la configuración SMTP del servidor");
        }
    }
}
