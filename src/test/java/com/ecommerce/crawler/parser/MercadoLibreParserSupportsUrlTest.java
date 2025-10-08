package com.ecommerce.crawler.parser;

import com.ecommerce.crawler.service.parser.MercadoLibreParser;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

@Slf4j
class MercadoLibreParserSupportsUrlTest {

    @Test
    @DisplayName("supportsUrl devuelve true cuando la URL contiene el dominio configurado")
    void supportsUrl_true() {
        MercadoLibreParser parser = new MercadoLibreParser();
        ReflectionTestUtils.setField(parser, "urlMercadoLibre", "mercadolibre.com");
        boolean ok = parser.supportsUrl("https://articulo.mercadolibre.com/MLA-1234");
        log.info("supportsUrl(mercadolibre.com) => {}", ok);
        assertTrue(ok);
    }

    @Test
    @DisplayName("supportsUrl devuelve false cuando la URL no coincide")
    void supportsUrl_false() {
        MercadoLibreParser parser = new MercadoLibreParser();
        ReflectionTestUtils.setField(parser, "urlMercadoLibre", "mercadolibre.com");
        boolean ok = parser.supportsUrl("https://www.otro-sitio.com/item/123");
        log.info("supportsUrl(otro-sitio) => {}", ok);
        assertFalse(ok);
    }
}

