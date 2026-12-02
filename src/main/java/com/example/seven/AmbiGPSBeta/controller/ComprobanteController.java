package com.example.seven.AmbiGPSBeta.controller;

import com.example.seven.AmbiGPSBeta.service.ComprobanteClient;
import com.example.seven.AmbiGPSBeta.service.ComprobanteDatosService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/reciclajes")
public class ComprobanteController {

    private final ComprobanteDatosService datosService;
    private final ComprobanteClient cliente;

    public ComprobanteController(ComprobanteDatosService datosService, ComprobanteClient cliente) {
        this.datosService = datosService;
        this.cliente = cliente;
    }

    @Operation(summary = "Descargar comprobante desde el microservicio",
            description = "Consulta el reciclaje en MySQL y pide su PDF al servicio de comprobantes. "
                    + "Requiere ADMIN o RECICLADOR, según la protección del grupo de rutas.")
    @ApiResponse(responseCode = "200", description = "Comprobante PDF",
            content = @Content(mediaType = "application/pdf",
                    schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "404", description = "Reciclaje inexistente", content = @Content)
    @ApiResponse(responseCode = "409", description = "Solicitud con datos incompletos", content = @Content)
    @ApiResponse(responseCode = "502", description = "Respuesta incorrecta del generador", content = @Content)
    @ApiResponse(responseCode = "503", description = "Generador no disponible", content = @Content)
    @ApiResponse(responseCode = "504", description = "Tiempo de espera agotado", content = @Content)
    @GetMapping("/{id}/comprobante")
    public ResponseEntity<byte[]> descargar(@PathVariable Long id) {
        byte[] pdf = cliente.generar(datosService.cargar(id));
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("comprobante-reciclaje-" + id + ".pdf").build().toString())
                .body(pdf);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail falloComprobante(ResponseStatusException error) {
        return ProblemDetail.forStatusAndDetail(error.getStatusCode(), error.getReason());
    }
}
