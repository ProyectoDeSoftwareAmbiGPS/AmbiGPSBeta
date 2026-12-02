package com.example.seven.AmbiGPSBeta.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class ComprobantesConfig {

    @Bean
    public RestClient comprobantesRestClient(
            @Value("${comprobantes.url}") String url,
            @Value("${comprobantes.connect-timeout-ms}") int conexionMs,
            @Value("${comprobantes.read-timeout-ms}") int respuestaMs) {
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(conexionMs))
                .build();
        JdkClientHttpRequestFactory solicitudes = new JdkClientHttpRequestFactory(http);
        solicitudes.setReadTimeout(Duration.ofMillis(respuestaMs));

        return RestClient.builder().baseUrl(url).requestFactory(solicitudes).build();
    }
}
