package com.ambigps.comprobantes;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI comprobantesOpenApi() {
        return new OpenAPI().info(new Info()
                .title("AmbiGPS - Comprobantes PDF")
                .version("v1")
                .description("Generación de comprobantes a partir de datos enviados en JSON. "
                        + "El ejemplo contiene datos ficticios para la demostración."));
    }
}
