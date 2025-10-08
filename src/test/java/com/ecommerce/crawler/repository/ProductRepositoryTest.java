package com.ecommerce.crawler.repository;

import com.ecommerce.crawler.entity.Product;
import com.ecommerce.crawler.entity.ProductImage;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@Slf4j
@DataJpaTest
class ProductRepositoryTest {

    @Autowired
    private ProductRepository repository;

    @Test
    @DisplayName("Guarda producto con imágenes y permite consultas por SKU y URL")
    void saveAndFindProduct() {
        Product p = new Product();
        p.setSku("SKU-ABC");
        p.setName("Producto ABC");
        p.setPriceCurrent(BigDecimal.valueOf(12345));
        p.setPriceOld(BigDecimal.valueOf(15000));
        p.setAvailability("Available");
        p.setSourceUrl("/p/SKU-ABC");

        ProductImage i1 = new ProductImage();
        i1.setUrl("http://img/1.jpg");
        ProductImage i2 = new ProductImage();
        i2.setUrl("http://img/2.jpg");
        p.addImage(i1);
        p.addImage(i2);

        log.info("Guardando producto con SKU {} y {} imágenes", p.getSku(), p.getImages().size());
        Product saved = repository.save(p);
        assertNotNull(saved.getId());

        assertTrue(repository.existsBySku("SKU-ABC"));
        assertTrue(repository.findBySku("SKU-ABC").isPresent());
        assertTrue(repository.findBySourceUrl("/p/SKU-ABC").isPresent());

        Product reloaded = repository.findBySku("SKU-ABC").orElseThrow();
        log.info("Recuperado producto {} con {} imágenes", reloaded.getSku(), reloaded.getImages().size());
        assertEquals(2, reloaded.getImages().size());
    }
}

