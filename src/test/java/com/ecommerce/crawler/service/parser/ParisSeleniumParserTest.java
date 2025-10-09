package com.ecommerce.crawler.service.parser;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.*;

@Slf4j
class ParisSeleniumParserTest {

    @Test
    void engine_and_supportsUrl() throws Exception {
        ParisSeleniumParser parser = new ParisSeleniumParser();

        // Inject urlParis via reflection
        Field f = ParisSeleniumParser.class.getDeclaredField("urlParis");
        f.setAccessible(true);
        f.set(parser, "paris.cl");

        log.info("[Test] engine() should be 'selenium'");
        assertEquals("selenium", parser.engine());
        log.info("[Test] supportsUrl() should be true for domain and false for others");
        assertTrue(parser.supportsUrl("https://www.paris.cl/tecnologia/celulares/smartphone/"));
        assertFalse(parser.supportsUrl("https://example.com"));
    }
}
