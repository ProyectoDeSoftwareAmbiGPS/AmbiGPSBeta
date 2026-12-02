package com.ambigps.comprobantes;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ComprobanteApiTest {

    private static final String EJEMPLO = """
            {
              "idSolicitud": 10,
              "idReciclaje": 20,
              "fechaRecoleccion": "2026-12-02T10:30:00",
              "ciudadano": "Julián Alejandro Miño Cabrera",
              "reciclador": "Dar Nelli Rivera Ortega",
              "material": "Vidrio",
              "pesoKg": 2.50,
              "descripcion": "Botellas y frascos."
            }
            """;

    @LocalServerPort
    private int puerto;

    @Test
    void swaggerMuestraLaOperacionYLosDatosDeEjemplo() throws Exception {
        var cliente = HttpClient.newHttpClient();
        var interfaz = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + puerto + "/swagger-ui/index.html"))
                .GET().build();
        var html = cliente.send(interfaz, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, html.statusCode());
        assertTrue(html.body().contains("Swagger UI"));

        var definicion = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + puerto + "/v3/api-docs"))
                .GET().build();
        var respuesta = cliente.send(definicion, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, respuesta.statusCode());
        assertTrue(respuesta.body().contains("/api/comprobantes"));
        assertTrue(respuesta.body().contains("application/pdf"));
        assertTrue(respuesta.body().contains("2026-12-02T10:30:00"));
    }

    @Test
    void devuelveUnPdfConLosDatosDeLaRecoleccion() throws Exception {
        var respuesta = enviar(EJEMPLO);

        assertEquals(200, respuesta.statusCode());
        assertTrue(respuesta.headers().firstValue("Content-Type").orElse("")
                .startsWith("application/pdf"));
        assertTrue(respuesta.headers().firstValue("Content-Disposition").orElse("")
                .contains("comprobante-reciclaje-20.pdf"));
        try (var pdf = Loader.loadPDF(respuesta.body())) {
            assertEquals(1, pdf.getNumberOfPages());
            String texto = new PDFTextStripper().getText(pdf);
            assertTrue(texto.contains("Julián Alejandro Miño Cabrera"));
            assertTrue(texto.contains("Dar Nelli Rivera Ortega"));
            assertTrue(texto.contains("Vidrio"));
            assertTrue(texto.contains("2.50 kg"));
        }
    }

    @Test
    void rechazaPesoCeroYCamposObligatoriosAusentes() throws Exception {
        assertEquals(400, enviar(EJEMPLO.replace("2.50", "0")).statusCode());
        assertEquals(400, enviar("{}").statusCode());
    }

    @Test
    void rechazaJsonMalformado() throws Exception {
        assertEquals(400, enviar("{contenido incorrecto}").statusCode());
    }

    @Test
    void admiteCamposConLongitudMaximaYDescripcionOpcional() throws Exception {
        var datos = new ComprobanteRequest(10L, 20L, LocalDateTime.of(2026, 12, 2, 10, 30),
                "W".repeat(150), "W".repeat(150), "W".repeat(100),
                new BigDecimal("99999999.99"), "W".repeat(255));
        var servicio = new ComprobantePdfService();
        try (var pdf = Loader.loadPDF(servicio.generar(datos))) {
            assertEquals(1, pdf.getNumberOfPages());
            assertTrue(new PDFTextStripper().getText(pdf).contains("99999999.99 kg"));
        }
        assertEquals(200, enviar(EJEMPLO.replace(
                "\"descripcion\": \"Botellas y frascos.\"", "\"descripcion\": null")).statusCode());
    }

    private HttpResponse<byte[]> enviar(String json) throws Exception {
        var peticion = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + puerto + "/api/comprobantes"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return HttpClient.newHttpClient().send(peticion, HttpResponse.BodyHandlers.ofByteArray());
    }
}
