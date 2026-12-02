package com.ambigps.comprobantes;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
@RequestMapping("/api/comprobantes")
public class ComprobanteController {

    private final ComprobantePdfService servicio;

    public ComprobanteController(ComprobantePdfService servicio) {
        this.servicio = servicio;
    }

    @Operation(summary = "Generar comprobante PDF",
            description = "Recibe los datos de una recolección y devuelve el documento descargable.")
    @ApiResponse(responseCode = "200", description = "Comprobante generado",
            content = @Content(mediaType = "application/pdf",
                    schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos", content = @Content)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> generar(@Valid @RequestBody ComprobanteRequest datos)
            throws IOException {
        byte[] pdf = servicio.generar(datos);
        String archivo = "comprobante-reciclaje-" + datos.idReciclaje() + ".pdf";

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(archivo).build().toString())
                .body(pdf);
    }
}
