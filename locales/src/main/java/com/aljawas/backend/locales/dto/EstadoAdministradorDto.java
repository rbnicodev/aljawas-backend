package com.aljawas.backend.locales.dto;

import com.aljawas.backend.users.service.AdministradorLocalService;

/** Si el local tiene quien lo administre. No dice quién es: el god no ve los datos de los socios. */
public record EstadoAdministradorDto(AdministradorLocalService.EstadoAdministrador estado) {
}
