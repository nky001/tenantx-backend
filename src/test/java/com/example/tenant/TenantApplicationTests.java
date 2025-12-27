package com.example.tenant;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(
	classes = TenantApplication.class,
	webEnvironment = WebEnvironment.NONE
)
@ActiveProfiles("test")
class TenantApplicationTests {

	@Test
	void contextLoads() {
	}

}
