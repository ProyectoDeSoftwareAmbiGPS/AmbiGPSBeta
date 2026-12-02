package com.example.seven.AmbiGPSBeta.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI ambiGpsOpenApi() {
        String esquemaJwt = "bearerAuth";
        return new OpenAPI()
                .info(new Info().title("AmbiGPS - Sustentación final").version("v1"))
                .components(new Components().addSecuritySchemes(esquemaJwt,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP)
                                .scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(esquemaJwt));
    }

    @Bean
    OpenApiCustomizer rutasDeSustentacion() {
        return api -> {
            Paths rutas = api.getPaths();
            var login = rutas.get("/api/auth/login").getPost();
            var materiales = rutas.get("/api/tipos-material").getGet();
            var roles = rutas.get("/api/roles").getGet();
            var comprobante = rutas.get("/api/reciclajes/{id}/comprobante").getGet();
            var reciclajes = rutas.get("/api/reciclajes").getGet();
            var crearSolicitud = rutas.get("/api/solicitudes").getPost();
            var consultarSolicitud = rutas.get("/api/solicitudes/{id}").getGet();
            var asignar = rutas.get("/api/solicitudes/{id}/asignar/{idReciclador}").getPatch();
            var estado = rutas.get("/api/solicitudes/{id}/estado/{estado}").getPatch();
            var crearReciclaje = rutas.get("/api/reciclajes").getPost();

            String nombreGrupo = "Pruebas de la guía";
            List<String> grupo = List.of(nombreGrupo);
            String grupoComprobantes = "Microservicio de comprobantes";
            String flujo = "Flujo de recolección";
            api.setTags(List.of(new Tag().name(nombreGrupo), new Tag().name(flujo),
                    new Tag().name(grupoComprobantes)));
            crearSolicitud.setTags(List.of(flujo));
            consultarSolicitud.setTags(List.of(flujo));
            asignar.setTags(List.of(flujo));
            estado.setTags(List.of(flujo));
            crearReciclaje.setTags(List.of(flujo));
            login.setTags(grupo);
            materiales.setTags(grupo);
            roles.setTags(grupo);
            comprobante.setTags(List.of(grupoComprobantes));
            reciclajes.setTags(List.of(grupoComprobantes));
            login.setSecurity(List.of());

            api.setPaths(new Paths()
                    .addPathItem("/api/auth/login", new PathItem().post(login))
                    .addPathItem("/api/tipos-material", new PathItem().get(materiales))
                    .addPathItem("/api/roles", new PathItem().get(roles))
                    .addPathItem("/api/solicitudes", new PathItem().post(crearSolicitud))
                    .addPathItem("/api/solicitudes/{id}", new PathItem().get(consultarSolicitud))
                    .addPathItem("/api/solicitudes/{id}/asignar/{idReciclador}", new PathItem().patch(asignar))
                    .addPathItem("/api/solicitudes/{id}/estado/{estado}", new PathItem().patch(estado))
                    .addPathItem("/api/reciclajes", new PathItem().get(reciclajes).post(crearReciclaje))
                    .addPathItem("/api/reciclajes/{id}/comprobante", new PathItem().get(comprobante)));
        };
    }
}
