package com.ambigps.comprobantes;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ComprobanteRequest(
        @Schema(example = "10") @NotNull @Positive Long idSolicitud,
        @Schema(example = "20") @NotNull @Positive Long idReciclaje,
        @Schema(example = "2026-12-02T10:30:00") @NotNull LocalDateTime fechaRecoleccion,
        @Schema(example = "Julián Alejandro Miño Cabrera")
        @NotBlank @Size(max = 150) String ciudadano,
        @Schema(example = "Dar Nelli Rivera Ortega")
        @NotBlank @Size(max = 150) String reciclador,
        @Schema(example = "Vidrio") @NotBlank @Size(max = 100) String material,
        @Schema(example = "2.50")
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal pesoKg,
        @Schema(example = "Botellas y frascos entregados para reciclaje.")
        @Size(max = 255) String descripcion
) {
}
