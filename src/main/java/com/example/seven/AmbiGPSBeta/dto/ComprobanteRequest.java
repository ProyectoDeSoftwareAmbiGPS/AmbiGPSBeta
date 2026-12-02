package com.example.seven.AmbiGPSBeta.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ComprobanteRequest(
        Long idSolicitud,
        Long idReciclaje,
        LocalDateTime fechaRecoleccion,
        String ciudadano,
        String reciclador,
        String material,
        BigDecimal pesoKg,
        String descripcion
) {
}
