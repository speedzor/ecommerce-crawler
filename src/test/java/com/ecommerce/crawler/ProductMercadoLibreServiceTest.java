package com.ecommerce.crawler;

import com.ecommerce.crawler.dto.RequestProductDto;
import com.ecommerce.crawler.dto.ResponseProductDto;
import com.ecommerce.crawler.entity.Product;
import com.ecommerce.crawler.repository.ProductRepository;
import com.ecommerce.crawler.service.crawler.ProductMercadoLibreService;
import com.ecommerce.crawler.service.parser.IMercadoLibreParser;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.text.ParseException;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@Slf4j
class ProductMercadoLibreServiceTest {

    private ProductRepository productRepository;
    private IMercadoLibreParser parser;
    private ProductMercadoLibreService service;

    @BeforeEach
    void setUp() {
        productRepository = mock(ProductRepository.class);
        parser = mock(IMercadoLibreParser.class);
        service = new ProductMercadoLibreService(productRepository, Collections.singletonList(parser));
    }

    @Test
    void testCrawlAndSaveProduct_success() throws ParseException {
        RequestProductDto requestDto = new RequestProductDto();
        requestDto.setUrl("http://test-url.com");

        ResponseProductDto responseDto = new ResponseProductDto();
        responseDto.setSku("SKU123");
        responseDto.setName("Test Product");
        responseDto.setPriceCurrent(BigDecimal.valueOf(100.0));
        responseDto.setPriceOld(BigDecimal.valueOf(120.0));
        responseDto.setAvailability(String.valueOf(true));
        responseDto.setSourceUrl("http://test-url.com");
        responseDto.setImages(Collections.singletonList("http://image.com/img.jpg"));

        when(parser.supportsUrl(anyString())).thenReturn(true);
        when(parser.parseProduct(anyString())).thenReturn(responseDto);

        ResponseProductDto result = service.crawlAndSaveProduct(requestDto);

        assertNotNull(result);
        assertEquals("SKU123", result.getSku());
        verify(productRepository, times(1)).save(any(Product.class));
        verify(parser, times(1)).parseProduct("http://test-url.com");
    }

    @Test
    void testCrawlAndSaveProduct_noParserFound() {
        RequestProductDto requestDto = new RequestProductDto();
        requestDto.setUrl("http://unknown-url.com");

        when(parser.supportsUrl(anyString())).thenReturn(false);

        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            service.crawlAndSaveProduct(requestDto);
        });

        log.error("Excepción capturada: " + exception.getMessage());
        assertTrue(exception.getMessage().contains("No parser found for URL"));
    }
}
