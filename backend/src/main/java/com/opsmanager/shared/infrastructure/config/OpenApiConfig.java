package com.opsmanager.shared.infrastructure.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Metadados do OpenAPI e esquema de segurança Bearer JWT usado a partir do M1. */
@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    OpenAPI opsManagerOpenApi() {
        return new OpenAPI()
                .info(
                        new Info()
                                .title("OpsManager API")
                                .version("v1")
                                .description(
                                        "API REST da plataforma SaaS de gestão operacional"
                                            + " empresarial. Endpoints autenticados usam Bearer JWT"
                                            + " (a partir do M1).")
                                .license(
                                        new License()
                                                .name("MIT")
                                                .url("https://opensource.org/licenses/MIT")))
                .components(
                        new Components()
                                .addSecuritySchemes(
                                        BEARER_AUTH,
                                        new SecurityScheme()
                                                .type(SecurityScheme.Type.HTTP)
                                                .scheme("bearer")
                                                .bearerFormat("JWT")));
    }
}
