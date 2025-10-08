package com.ecommerce.crawler.service;

import com.ecommerce.crawler.dto.RequestCategoryDto;
import com.ecommerce.crawler.dto.ResponseCategoryDto;
import com.ecommerce.crawler.dto.ResponseProductDto;
import com.ecommerce.crawler.model.Category;
import com.ecommerce.crawler.repository.ProductRepository;
import com.ecommerce.crawler.service.crawler.CategoryParisService;
import com.ecommerce.crawler.service.parser.IParisParser;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Slf4j
class CategoryParisServiceTest {

    private ProductRepository productRepository;
    private IParisParser parser;
    private CategoryParisService service;

    @BeforeEach
    void setUp() {
        productRepository = mock(ProductRepository.class);
        parser = mock(IParisParser.class);
        service = new CategoryParisService(productRepository, List.of(parser));
    }

    private ResponseProductDto prod(String sku) {
        ResponseProductDto p = new ResponseProductDto();
        p.setSku(sku);
        p.setName("P-" + sku);
        p.setPriceCurrent(BigDecimal.TEN);
        p.setAvailability("Available");
        p.setImages(List.of("http://img/" + sku + ".jpg"));
        p.setSourceUrl("/p/" + sku);
        return p;
    }

    private Category page(String name, int page, int totalPages, int totalProducts, List<ResponseProductDto> products) {
        Category c = new Category();
        c.setCategory(name);
        c.setPage(page);
        c.setTotalPages(totalPages);
        c.setTotalProducts(totalProducts);
        c.setProductsPerPage(products.size());
        c.setProducts(products);
        return c;
    }

    @Test
    @DisplayName("crawlCategory agrega todas las páginas, omite duplicados y persiste")
    void crawlCategory_aggregatesAndPersists() throws Exception {
        String url = "http://paris/cat/zapatillas";
        when(parser.supportsUrl(anyString())).thenReturn(true);

        // Página 1 (2 productos) y total 2 páginas
        List<ResponseProductDto> p1 = new ArrayList<>();
        p1.add(prod("SKU1"));
        p1.add(prod("SKU2"));
        Category first = page("Zapatillas", 1, 2, 3, p1);

        // Página 2 (1 producto duplicado y 1 nuevo)
        List<ResponseProductDto> p2 = new ArrayList<>();
        p2.add(prod("SKU2")); // duplicado
        p2.add(prod("SKU3")); // nuevo
        Category second = page("Zapatillas", 2, 2, 3, p2);

        when(parser.parseCategoryPage(url, 1)).thenReturn(first);
        when(parser.parseCategoryPage(url, 2)).thenReturn(second);

        // existsBySku: true sólo para SKU2 (duplicado)
        when(productRepository.existsBySku("SKU1")).thenReturn(false);
        when(productRepository.existsBySku("SKU2")).thenReturn(true);
        when(productRepository.existsBySku("SKU3")).thenReturn(false);

        RequestCategoryDto req = new RequestCategoryDto(url);

        log.info("Ejecutando crawlCategory para URL: {}", url);
        ResponseCategoryDto resp = service.crawlCategory(req);

        assertNotNull(resp);
        assertEquals("Zapatillas", resp.getCategory());
        assertEquals(2, resp.getTotalPages());
        assertEquals(3, resp.getTotalProducts());
        assertEquals(4, resp.getTotalProductsExtracted()); // sumatoria de productos listados (2+2)

        // saves: SKU1 y SKU3 (2 guardados; SKU2 omitido por duplicado)
        verify(productRepository, times(2)).save(any());
    }
}

