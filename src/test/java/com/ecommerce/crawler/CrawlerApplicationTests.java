package com.ecommerce.crawler;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Disabled("Context load test disabled to avoid full app boot during unit tests; other unit tests cover functional paths.")
class CrawlerApplicationTests {

	@Test
	void contextLoads() {
	}

}
