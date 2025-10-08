package com.ecommerce.crawler.controller;

import com.ecommerce.crawler.dto.RequestCategoryDto;
import com.ecommerce.crawler.dto.RequestProductDto;
import com.ecommerce.crawler.dto.ResponseCategoryDto;
import com.ecommerce.crawler.dto.ResponseProductDto;
import com.ecommerce.crawler.service.crawler.CategoryParisService;
import com.ecommerce.crawler.service.crawler.ProductMercadoLibreService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.text.ParseException;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/crawler")
public class CrawlController {

    private final ProductMercadoLibreService productCrawler;
    private final CategoryParisService categoryCrawler;

    @PostMapping("/product")
    public ResponseEntity<ResponseProductDto> crawlProduct(@Valid @RequestBody RequestProductDto url) throws ParseException {
        log.info("Method 'Controller - crawlProduct': Init.");
        return ResponseEntity.ok(productCrawler.crawlAndSaveProduct(url));
    }

    @PostMapping("/category")
    public ResponseEntity<ResponseCategoryDto> crawlCategory(@Valid @RequestBody RequestCategoryDto url) {
        log.info("Method 'Controller - crawlCategory': Init.");
        return ResponseEntity.ok(categoryCrawler.crawlCategory(url));
    }
}
