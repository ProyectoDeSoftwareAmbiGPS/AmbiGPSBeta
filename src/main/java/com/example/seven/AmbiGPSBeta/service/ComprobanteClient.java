package com.example.seven.AmbiGPSBeta.service;

import com.example.seven.AmbiGPSBeta.dto.ComprobanteRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;

@Service
public class ComprobanteClient {

    private final RestClient comprobantesRestClient;

    public ComprobanteClient(RestClient comprobantesRestClient) {
        this.comprobantesRestClient = comprobantesRestClient;
    }

    public byte[] generar(ComprobanteRequest datos) {
        try {
            var respuesta = comprobantesRestClient.post().uri("/api/comprobantes")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_PDF)
                    .body(datos).retrieve().toEntity(byte[].class);
            byte[] pdf = respuesta.getBody();
            MediaType tipo = respuesta.getHeaders().getContentType();
            if (tipo == null || !MediaType.APPLICATION_PDF.isCompatibleWith(tipo)
                    || pdf == null || pdf.length < 5
                    || !new String(pdf, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-")) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "El generador respondió sin un documento PDF válido.");
            }
            return pdf;
        } catch (ResourceAccessException error) {
            for (Throwable causa = error; causa != null; causa = causa.getCause()) {
                if (causa instanceof HttpTimeoutException || causa instanceof SocketTimeoutException) {
                    throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT,
                            "El generador de comprobantes superó el tiempo de espera.", error);
                }
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El generador de comprobantes no está disponible. Intenta nuevamente.", error);
        } catch (RestClientResponseException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "El generador de comprobantes rechazó la solicitud o tuvo un error.", error);
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No fue posible interpretar la respuesta del generador.", error);
        }
    }
}
