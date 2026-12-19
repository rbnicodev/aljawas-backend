package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotNull;

public record ExencionRequest(@NotNull Boolean exento) {
}
