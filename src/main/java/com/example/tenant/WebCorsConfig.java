package com.example.tenant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;

@Configuration
public class WebCorsConfig implements WebMvcConfigurer {

    private static final Logger logger = LoggerFactory.getLogger(WebCorsConfig.class);

    /**
     * Comma-separated list of allowed origins, e.g.
     * app.cors.allowed-origins=https://tenantx.niti.life
     */
    @Value("${app.cors.allowed-origins:}")
    private String allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String trimmed = (allowedOrigins == null ? "" : allowedOrigins.trim());

        if (!trimmed.isEmpty()) {
            String[] origins = Arrays.stream(trimmed.split(","))
                                     .map(String::trim)
                                     .filter(s -> !s.isEmpty())
                                     .toArray(String[]::new);

            logger.info("Configuring CORS for origins: {}", (Object) origins);
            registry.addMapping("/**")
                    .allowedOrigins(origins)
                    .allowedMethods("GET","POST","PUT","DELETE","PATCH","OPTIONS")
                    .allowedHeaders("Content-Type","Authorization")
                    .allowCredentials(true);
        } else {
            // Fallback: allow all origins but disable credentials to avoid invalid CORS response
            logger.warn("app.cors.allowed-origins is empty — allowing all origins without credentials. " +
                        "Set app.cors.allowed-origins to a specific origin for production.");
            registry.addMapping("/**")
                    .allowedOriginPatterns("*")
                    .allowedMethods("GET","POST","PUT","DELETE","PATCH","OPTIONS")
                    .allowedHeaders("*")
                    .allowCredentials(false);
        }
    }
}
