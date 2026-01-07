package com.example.tenant;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
     
@Configuration 
public class OpenApiConfig { 
 
    @Value("${app.api.base-url}")
    private String apiBaseUrl; 

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI() 
                .info(new Info()
                        .title("TenantX API")
                        .version("1.0")
                        .description("Multi-tenant task management API"))
                .addServersItem(new Server().url("https://tenantx-api.niti.life").description("Production API Server"));
    }
}