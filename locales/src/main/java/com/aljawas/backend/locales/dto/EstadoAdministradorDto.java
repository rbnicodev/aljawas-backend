package com.aljawas.backend.locales.dto;

import com.aljawas.backend.users.service.AdministradorLocalService;

import java.util.List;

/**
 * Si el local tiene quien lo administre y cómo contactar. Es lo único que el god ve de un socio: nombre y email, y
 * solo de quien administra el local.
 */
public record EstadoAdministradorDto(AdministradorLocalService.EstadoAdministrador estado,
                                     List<AdministradorLocalService.Contacto> administradores) {
}
