package com.ecommerce.crawler.controller;

import com.ecommerce.crawler.dto.RequestCategoryDto;
import com.ecommerce.crawler.dto.RequestProductDto;
import com.ecommerce.crawler.dto.ResponseCategoryDto;
import com.ecommerce.crawler.dto.ResponseProductDto;
import com.ecommerce.crawler.service.crawler.CategoryParisService;
import com.ecommerce.crawler.service.crawler.ProductMercadoLibreService;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.math.BigDecimal;
import java.text.ParseException;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@Slf4j
@WebFluxTest(controllers = CrawlController.class)
class CrawlControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private ProductMercadoLibreService productService;

    @MockBean
    private CategoryParisService categoryService;

    @Test
    @DisplayName("POST /api/crawler/product -> 200 y retorna producto")
    void crawlProduct_success() throws Exception {
        ResponseProductDto dto = new ResponseProductDto();
        dto.setSku("SKU-123");
        dto.setName("Prod Test");
        dto.setPriceCurrent(BigDecimal.valueOf(9999));
        dto.setPriceOld(BigDecimal.valueOf(10999));
        dto.setImages(List.of("http://img/1.jpg"));
        dto.setAvailability("Available");
        dto.setSourceUrl("http://ml/p/sku-123");

        when(productService.crawlAndSaveProduct(any(RequestProductDto.class))).thenReturn(dto);

        log.info("Invocando endpoint de producto con URL válida");
        webTestClient.post()
                .uri("/api/crawler/product")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"url\":\"http://ml/p/sku-123\"}")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.sku").isEqualTo("SKU-123")
                .jsonPath("$.name").isEqualTo("Prod Test")
                .jsonPath("$.availability").isEqualTo("Available");
    }

    @Test
    @DisplayName("POST /api/crawler/product -> 422 cuando service lanza ParseException")
    void crawlProduct_parseException() throws Exception {
        when(productService.crawlAndSaveProduct(any(RequestProductDto.class)))
                .thenThrow(new ParseException("failed parsing", 0));

        log.info("Invocando endpoint de producto esperando 422 por ParseException");
        webTestClient.post()
                .uri("/api/crawler/product")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"url\":\"http://ml/p/sku-123\"}")
                .exchange()
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.status").isEqualTo(422)
                .jsonPath("$.error").isEqualTo("Internal Server Error");
    }

    @Test
    @DisplayName("POST /api/crawler/product -> 400 por validación cuando falta url")
    void crawlProduct_validationError() {
        log.info("Invocando endpoint de producto con body inválido");
        webTestClient.post()
                .uri("/api/crawler/product")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{}")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.error").isEqualTo("Validation Error");
    }

    @Test
    @DisplayName("POST /api/crawler/category -> 200 y retorna agregados")
    void crawlCategory_success() {
        ResponseCategoryDto resp = new ResponseCategoryDto();
        resp.setCategory("Zapatillas");
        resp.setProductsPerPage(24);
        resp.setTotalPages(3);
        resp.setTotalProducts(72);
        resp.setTotalProductsExtracted(72);
        resp.setMessage("Synchronous extraction with the JSOUP tool");

        when(categoryService.crawlCategory(any(RequestCategoryDto.class))).thenReturn(resp);

        log.info("Invocando endpoint de categoría con URL válida");
        webTestClient.post()
                .uri("/api/crawler/category")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"url\":\"http://paris/cat/zapatillas\"}")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.category").isEqualTo("Zapatillas")
                .jsonPath("$.totalPages").isEqualTo(3);
    }

    @Test
    @DisplayName("POST /api/crawler/category -> 400 cuando service lanza IllegalArgumentException")
    void crawlCategory_illegalArgument() {
        when(categoryService.crawlCategory(any(RequestCategoryDto.class)))
                .thenThrow(new IllegalArgumentException("No parser found for URL"));

        log.info("Invocando endpoint de categoría esperando 400 por IllegalArgumentException");
        webTestClient.post()
                .uri("/api/crawler/category")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"url\":\"http://unknown/site\"}")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.error").isEqualTo("Invalid Argument");
    }
}

