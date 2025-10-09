package com.ecommerce.crawler.service.crawler;

import com.ecommerce.crawler.model.Category;
import com.ecommerce.crawler.dto.RequestCategoryDto;
import com.ecommerce.crawler.dto.ResponseCategoryDto;
import com.ecommerce.crawler.dto.ResponseProductDto;
import com.ecommerce.crawler.entity.Product;
import com.ecommerce.crawler.entity.ProductImage;
import com.ecommerce.crawler.repository.ProductRepository;
import com.ecommerce.crawler.service.parser.IParisParser;
import com.ecommerce.crawler.service.parser.ParisParserFactory;
import com.ecommerce.crawler.model.ParserMode;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryParisService {

    private final ProductRepository productRepository;
    private final List<IParisParser> parisParsers;

    @Value("${crawler.paris.parser}")
    private String parisParserStrategy;

    @Value("${selenium.min.products.per.page}")
    private int configuredProductsPerPage;

    @Value("${crawler.page-delay-millis}")
    private long pageDelayMillis;

    public ResponseCategoryDto crawlCategory(RequestCategoryDto requestCategoryDto) {

        log.info("Method 'Service - crawlCategory': Init.");

        log.info("Generating product data extraction for URL: {}", requestCategoryDto.getUrl());
        List<IParisParser> candidates = parisParsers.stream()
                .filter(p -> p.supportsUrl(requestCategoryDto.getUrl()))
                .toList();
        if (candidates.isEmpty()) {
            throw new IllegalArgumentException("No parser found for URL: " + requestCategoryDto.getUrl());
        }

        ParserMode mode = ParserMode.from(parisParserStrategy);
        IParisParser parser = new ParisParserFactory().select(candidates, mode);

        int currentPage = 1;
        int totalPages;

        try {
            log.info("[CategoryParis] Using parser engine: {}", parser.engine());
            Category firstPage = parser.parseCategoryPage(requestCategoryDto.getUrl(), currentPage);
            List<ResponseProductDto> allProducts = new ArrayList<>(firstPage.getProducts());

            int perPage = firstPage.getProductsPerPage() > 0 ? firstPage.getProductsPerPage() : configuredProductsPerPage;
            if (perPage <= 0) perPage = 30;
            int computedTotalPages = (int) Math.ceil((double) firstPage.getTotalProducts() / (double) perPage);
            if (computedTotalPages > 0) {
                totalPages = computedTotalPages;
                log.info("[CategoryParis] totalPages computed from totalProducts={} and perPage={} => {}", firstPage.getTotalProducts(), perPage, totalPages);
            } else {
                totalPages = firstPage.getTotalPages() == 0 ? 1 : firstPage.getTotalPages();
                log.info("[CategoryParis] totalPages from parser metadata => {}", totalPages);
            }
            log.info("[CategoryParis] Page {} of {} - products: {} (total expected: {})", currentPage, totalPages, firstPage.getProducts().size(), firstPage.getTotalProducts());

            for (currentPage = 2; currentPage <= totalPages; currentPage++) {
                if (pageDelayMillis > 0) {
                    try {
                        log.debug("[CategoryParis] Waiting {} ms before page {}", pageDelayMillis, currentPage);
                        Thread.sleep(pageDelayMillis);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }
                Category nextPage = parser.parseCategoryPage(requestCategoryDto.getUrl(), currentPage);
                log.info("[CategoryParis] Page {} of {} - products: {}", currentPage, totalPages, nextPage.getProducts().size());
                allProducts.addAll(nextPage.getProducts());
            }

            saveAllProducts(allProducts);

            ResponseCategoryDto result = new ResponseCategoryDto();
            result.setCategory(firstPage.getCategory());
            result.setProductsPerPage(firstPage.getProducts().size());
            result.setTotalPages(totalPages);
            result.setTotalProducts(firstPage.getTotalProducts());
            result.setTotalProductsExtracted(allProducts.size());
            result.setMessage(String.format("Engine=%s", parser.engine()));

            log.info("[CategoryParis] Full extraction: {} listed products (expected: {})", allProducts.size(), firstPage.getTotalProducts());
            return result;

        } catch (Exception e) {
            log.error("Error during category extraction: {}", e.getMessage(), e);
            throw new RuntimeException("Error processing category", e);
        }
    }

    @Transactional
    private void saveAllProducts(List<ResponseProductDto> productDtos) {
        int totalListed = productDtos != null ? productDtos.size() : 0;
        int savedCount = 0;
        int omittedDuplicate = 0;
        int omittedInvalidSku = 0;

        Set<String> seenSkus = new HashSet<>();

        for (ResponseProductDto dto : productDtos) {
            String rawSku = dto.getSku();
            String sku = rawSku != null ? rawSku.trim() : null;

            if (sku == null || sku.isEmpty()) {
                omittedInvalidSku++;
                log.debug("Invalid SKU, omitted (null/blank)");
                continue;
            }

            if (!seenSkus.add(sku)) {
                omittedDuplicate++;
                log.debug("Duplicate in batch, omitted: {}", sku);
                continue;
            }

            if (productRepository.existsBySku(sku)) {
                omittedDuplicate++;
                log.debug("Existing product, omitted: {}", sku);
                continue;
            }

            Product product = mapDtoToProduct(dto);

            if (dto.getImages() != null && !dto.getImages().isEmpty()) {
                dto.getImages().stream()
                        .map(this::mapUrlToProductImage)
                        .forEach(product::addImage);
            }

            productRepository.save(product);
            savedCount++;
        }

        log.info("[CategoryParis] Save summary -> listed: {}, saved: {}, duplicates_omitted: {}, invalidSku_omitted: {}",
                totalListed, savedCount, omittedDuplicate, omittedInvalidSku);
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
