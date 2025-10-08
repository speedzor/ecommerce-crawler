package com.ecommerce.crawler.service.crawler;

import com.ecommerce.crawler.model.Category;
import com.ecommerce.crawler.dto.RequestCategoryDto;
import com.ecommerce.crawler.dto.ResponseCategoryDto;
import com.ecommerce.crawler.dto.ResponseProductDto;
import com.ecommerce.crawler.entity.Product;
import com.ecommerce.crawler.entity.ProductImage;
import com.ecommerce.crawler.repository.ProductRepository;
import com.ecommerce.crawler.service.parser.IParisParser;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryParisService {

    private final ProductRepository productRepository;
    private final List<IParisParser> parisParsers;

    public ResponseCategoryDto crawlCategory(RequestCategoryDto requestCategoryDto) {

        log.info("Method 'Service - crawlCategory': Init.");

        log.info("Generating product data extraction for URL: {}", requestCategoryDto.getUrl());
        IParisParser parser = parisParsers.stream()
                .filter(p -> p.supportsUrl(requestCategoryDto.getUrl()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No parser found for URL: " + requestCategoryDto.getUrl()));

        int currentPage = 1;
        int totalPages;

        try {
            Category firstPage = parser.parseCategoryPage(requestCategoryDto.getUrl(), currentPage);
            List<ResponseProductDto> allProducts = new ArrayList<>(firstPage.getProducts());

            totalPages = firstPage.getTotalPages() == 0 ? 1 : firstPage.getTotalPages();
//            log.info("Page {} of {} - products: {}", currentPage, totalPages, firstPage.getProducts().size());

            for (currentPage = 2; currentPage <= totalPages; currentPage++) {
                Category nextPage = parser.parseCategoryPage(requestCategoryDto.getUrl(), currentPage);
//                log.info("Page {} of {} - products: {}", currentPage, totalPages, nextPage.getProducts().size());
                allProducts.addAll(nextPage.getProducts());
            }

            saveAllProducts(allProducts);

            ResponseCategoryDto result = new ResponseCategoryDto();
            result.setCategory(firstPage.getCategory());
            result.setProductsPerPage(firstPage.getProducts().size());
            result.setTotalPages(totalPages);
            result.setTotalProducts(firstPage.getTotalProducts());
            result.setTotalProductsExtracted(allProducts.size());
            result.setMessage(firstPage.getTotalProducts() == allProducts.size() ? "Synchronous extraction with the JSOUP tool" : "Asynchronous extraction, test with Selenium tool");

            log.info("Full extraction: {} saved products", allProducts.size());
            return result;

        } catch (Exception e) {
            log.error("Error during category extraction: {}", e.getMessage(), e);
            throw new RuntimeException("Error processing category", e);
        }
    }

    @Transactional
    private void saveAllProducts(List<ResponseProductDto> productDtos) {
        for (ResponseProductDto dto : productDtos) {
            if (productRepository.existsBySku(dto.getSku())) {
                log.debug("Existing product, omitted: {}", dto.getSku());
                continue;
            }

            Product product = mapDtoToProduct(dto);

            if (dto.getImages() != null && !dto.getImages().isEmpty()) {
                dto.getImages().stream()
                        .map(this::mapUrlToProductImage)
                        .forEach(product::addImage);
            }

            productRepository.save(product);
        }
    }

    private Product mapDtoToProduct(ResponseProductDto dto) {
        Product product = new Product();
        product.setSku(dto.getSku());
        product.setName(dto.getName());
        product.setPriceCurrent(dto.getPriceCurrent() != null ? dto.getPriceCurrent() : BigDecimal.ZERO);
        product.setPriceOld(dto.getPriceOld() != null ? dto.getPriceOld() : BigDecimal.ZERO);
        product.setAvailability(dto.getAvailability());
        product.setSourceUrl(dto.getSourceUrl());
        return product;
    }

    private ProductImage mapUrlToProductImage(String url) {
        ProductImage image = new ProductImage();
        String cleanUrl = url.split(",")[0];
        image.setUrl(cleanUrl.trim().replaceAll(" 256w", ""));
        return image;
    }
}
