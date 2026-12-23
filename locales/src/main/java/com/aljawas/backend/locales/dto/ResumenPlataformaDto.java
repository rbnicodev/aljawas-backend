package com.aljawas.backend.locales.dto;

import com.aljawas.backend.users.service.AdministradorLocalService;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Estado de la plataforma para el god. Solo totales: ningún dato de un socio ni de las cuentas de un local.
 *
 * @param version          versión desplegada del backend
 * @param arrancadoEn      último arranque del servidor
 * @param migracion        última migración aplicada a la BBDD
 * @param tamanoBaseDatos  bytes que ocupa la BBDD
 * @param proveedoresOAuth proveedores de acceso configurados (google, apple...)
 */
public record ResumenPlataformaDto(String version, LocalDateTime arrancadoEn, String migracion, Long tamanoBaseDatos,
                                   List<String> proveedoresOAuth, List<UsoLocal> locales) {

    /**
     * @param socios        socios de alta
     * @param administrador si tiene quien lo administre
     * @param bytesAdjuntos lo que ocupan sus fotos y documentos
     */
    public record UsoLocal(Integer localId, String codigo, String nombre, Boolean activo, Integer socios,
                           AdministradorLocalService.EstadoAdministrador administrador, Long bytesAdjuntos) {
    }
}
