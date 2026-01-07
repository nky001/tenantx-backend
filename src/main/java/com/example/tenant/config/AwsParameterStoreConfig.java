package com.example.tenant.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.GetParameterRequest;
import software.amazon.awssdk.services.ssm.model.GetParameterResponse;

import java.util.HashMap;
import java.util.Map;

public class AwsParameterStoreConfig implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final String PARAMETER_NAME = "/projects/tenant";
    
    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        ConfigurableEnvironment environment = applicationContext.getEnvironment();
        String profile = environment.getProperty("spring.profiles.active", "local");
        
        if (!"aws".equals(profile)) {
            return;
        }

        System.out.println("=== AWS Parameter Store Config Initializing ===");
        
        try {
            String region = environment.getProperty("aws.region", "us-east-1");
            System.out.println("AWS Region: " + region);
            
            SsmClient ssmClient = SsmClient.builder()
                    .region(Region.of(region))
                    .credentialsProvider(DefaultCredentialsProvider.create())
                    .build();

            String jsonConfig = getParameter(ssmClient, PARAMETER_NAME);
            ssmClient.close();

            if (jsonConfig == null || jsonConfig.isEmpty()) {
                System.err.println("No configuration found at: " + PARAMETER_NAME);
                System.err.println("Using environment variables as fallback");
                return;
            }

            System.out.println("Successfully retrieved SSM parameter");

            ObjectMapper mapper = new ObjectMapper();
            Map<String, Object> config = mapper.readValue(
                jsonConfig, 
                new TypeReference<Map<String, Object>>() {}
            );

            Map<String, Object> parameterStoreProperties = new HashMap<>();
            
            Object dbObj = config.get("db");
            if (dbObj instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> db = (Map<String, Object>) dbObj;
                if (db.get("url") != null) {
                    String dbUrl = db.get("url").toString();
                    if (dbUrl.startsWith("postgresql://")) {
                        String[] parts = dbUrl.split("@");
                        if (parts.length == 2) {
                            String credentials = parts[0].replace("postgresql://", "");
                            String hostAndDb = parts[1];
                            dbUrl = "jdbc:postgresql://" + hostAndDb;
                            String[] credParts = credentials.split(":");
                            if (credParts.length == 2 && db.get("username") == null) {
                                db.put("username", credParts[0]);
                            }
                            if (credParts.length == 2 && db.get("password") == null) {
                                db.put("password", credParts[1]);
                            }
                        }
                    }
                    parameterStoreProperties.put("spring.datasource.url", dbUrl);
                    System.out.println("Loaded database URL: " + dbUrl);
                }
                if (db.get("username") != null) {
                    parameterStoreProperties.put("spring.datasource.username", db.get("username"));
                    System.out.println("Loaded database username: " + db.get("username"));
                }
                if (db.get("password") != null) {
                    parameterStoreProperties.put("spring.datasource.password", db.get("password"));
                    System.out.println("Loaded database password: [REDACTED]");
                }
            }
            
            Object jwtObj = config.get("jwt");
            if (jwtObj instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> jwt = (Map<String, Object>) jwtObj;
                if (jwt.get("secret") != null) {
                    parameterStoreProperties.put("app.jwt.secret", jwt.get("secret"));
                }
            }
            
            Object emailObj = config.get("email");
            if (emailObj instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> email = (Map<String, Object>) emailObj;
                if (email.get("from") != null) {
                    parameterStoreProperties.put("app.email.from", email.get("from"));
                }
                if (email.get("sendgrid-api-key") != null) {
                    parameterStoreProperties.put("app.email.sendgrid-api-key", email.get("sendgrid-api-key"));
                }
                if (email.get("frontend-url") != null) {
                    parameterStoreProperties.put("app.email.frontend-url", email.get("frontend-url"));
                }
            }
            
            Object oauthObj = config.get("oauth");
            if (oauthObj instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> oauth = (Map<String, Object>) oauthObj;
                
                Object googleObj = oauth.get("google");
                if (googleObj instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> google = (Map<String, Object>) googleObj;
                    if (google.get("client-id") != null) {
                        parameterStoreProperties.put("app.oauth2.google.client-id", google.get("client-id"));
                    }
                }
                
                Object githubObj = oauth.get("github");
                if (githubObj instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> github = (Map<String, Object>) githubObj;
                    if (github.get("client-id") != null) {
                        parameterStoreProperties.put("app.oauth2.github.client-id", github.get("client-id"));
                    }
                    if (github.get("client-secret") != null) {
                        parameterStoreProperties.put("app.oauth2.github.client-secret", github.get("client-secret"));
                    }
                }
            }
            
            Object corsObj = config.get("cors");
            if (corsObj instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> cors = (Map<String, Object>) corsObj;
                if (cors.get("allowed-origins") != null) {
                    parameterStoreProperties.put("app.cors.allowed-origins", cors.get("allowed-origins"));
                }
            }

            environment.getPropertySources().addFirst(
                new MapPropertySource("aws-parameter-store", parameterStoreProperties)
            );
            
            System.out.println("=== SSM properties loaded successfully ===");
            System.out.println("Total properties loaded: " + parameterStoreProperties.size());

        } catch (Exception e) {
            System.err.println("=== FAILED to load AWS Parameter Store configuration ===");
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private String getParameter(SsmClient ssmClient, String parameterName) {
        try {
            GetParameterRequest request = GetParameterRequest.builder()
                    .name(parameterName)
                    .withDecryption(true)
                    .build();
            
            GetParameterResponse response = ssmClient.getParameter(request);
            return response.parameter().value();
        } catch (Exception e) {
            System.err.println("Failed to retrieve parameter: " + parameterName + " - " + e.getMessage());
            return null;
        }
    }
}
