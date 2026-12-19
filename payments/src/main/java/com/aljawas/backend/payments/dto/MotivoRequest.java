package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Motivo de una anulación o de un rechazo. */
public record MotivoRequest(@NotBlank @Size(max = 255) String motivo) {
}
