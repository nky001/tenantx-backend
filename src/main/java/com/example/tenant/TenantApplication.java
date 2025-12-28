package com.example.tenant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

@SpringBootApplication
public class TenantApplication {

	public static void main(String[] args) {
		new SpringApplicationBuilder(TenantApplication.class)
			.web(WebApplicationType.SERVLET)
			.run(args);
	}

}
