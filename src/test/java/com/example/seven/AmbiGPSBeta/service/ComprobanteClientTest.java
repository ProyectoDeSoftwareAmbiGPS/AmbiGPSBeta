package com.example.seven.AmbiGPSBeta.service;

import com.example.seven.AmbiGPSBeta.config.ComprobantesConfig;
import com.example.seven.AmbiGPSBeta.dto.ComprobanteRequest;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ComprobanteClientTest {

    private HttpServer servidor;
    private String url;

    @BeforeEach
    void iniciar() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        url = "http://127.0.0.1:" + servidor.getAddress().getPort();
        servidor.start();
    }

    @AfterEach
    void cerrar() {
        servidor.stop(0);
    }

    @Test
    void enviaLosDatosPorHttpYDevuelveElPdf() {
        byte[] pdf = "%PDF-1.7\ncomprobante de prueba".getBytes(StandardCharsets.US_ASCII);
        AtomicReference<String> cuerpo = new AtomicReference<>();
        servidor.createContext("/api/comprobantes", intercambio -> {
            assertEquals("POST", intercambio.getRequestMethod());
            cuerpo.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            intercambio.getResponseHeaders().set("Content-Type", "application/pdf");
            intercambio.sendResponseHeaders(200, pdf.length);
            intercambio.getResponseBody().write(pdf);
            intercambio.close();
        });

        assertArrayEquals(pdf, cliente(2000).generar(datos()));
        assertTrue(cuerpo.get().contains("\"idReciclaje\":20"));
        assertTrue(cuerpo.get().contains("2026-12-02T10:30:00"));
        assertTrue(cuerpo.get().contains("Vidrio"));
    }

    @Test
    void servicioDetenidoProduce503() {
        servidor.stop(0);
        var error = assertThrows(ResponseStatusException.class,
                () -> cliente(2000).generar(datos()));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
    }

    @Test
    void respuestaLentaProduce504() {
        servidor.createContext("/api/comprobantes", intercambio -> {
            try {
                Thread.sleep(350);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            } finally {
                intercambio.close();
            }
        });

        var error = assertThrows(ResponseStatusException.class,
                () -> cliente(100).generar(datos()));
        assertEquals(HttpStatus.GATEWAY_TIMEOUT, error.getStatusCode());
    }

    @Test
    void falloDelGeneradorProduce502() {
        servidor.createContext("/api/comprobantes", intercambio -> {
            intercambio.sendResponseHeaders(500, -1);
            intercambio.close();
        });

        var error = assertThrows(ResponseStatusException.class,
                () -> cliente(2000).generar(datos()));
        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
    }

    @Test
    void respuestaQueNoEsPdfProduce502() {
        servidor.createContext("/api/comprobantes", intercambio -> {
            byte[] json = "{}".getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().set("Content-Type", "application/json");
            intercambio.sendResponseHeaders(200, json.length);
            intercambio.getResponseBody().write(json);
            intercambio.close();
        });

        var error = assertThrows(ResponseStatusException.class,
                () -> cliente(2000).generar(datos()));
        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
    }

    private ComprobanteClient cliente(int timeoutMs) {
        return new ComprobanteClient(new ComprobantesConfig()
                .comprobantesRestClient(url, 1000, timeoutMs));
    }

    private ComprobanteRequest datos() {
        return new ComprobanteRequest(10L, 20L, LocalDateTime.of(2026, 12, 2, 10, 30),
                "Ciudadano de prueba", "Reciclador de prueba", "Vidrio", new BigDecimal("2.50"), null);
    }
}
