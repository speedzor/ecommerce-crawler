package com.ecommerce.crawler.parser;

import com.ecommerce.crawler.service.parser.ParisParser;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

@Slf4j
class ParisParserSupportsUrlTest {

    @Test
    @DisplayName("supportsUrl devuelve true para dominio configurado de Paris")
    void supportsUrl_true() {
        ParisParser parser = new ParisParser();
        ReflectionTestUtils.setField(parser, "urlParis", "paris.cl");
        boolean ok = parser.supportsUrl("https://www.paris.cl/categoria/zapatillas");
        log.info("supportsUrl(paris.cl) => {}", ok);
        assertTrue(ok);
    }

    @Test
    @DisplayName("supportsUrl devuelve false para un dominio diferente")
    void supportsUrl_false() {
        ParisParser parser = new ParisParser();
        ReflectionTestUtils.setField(parser, "urlParis", "paris.cl");
        boolean ok = parser.supportsUrl("https://example.com/categoria");
        log.info("supportsUrl(example.com) => {}", ok);
        assertFalse(ok);
    }
}

