package com.ecommerce.crawler.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sku")
    private String sku;

    @Column(name = "name")
    private String name;

    @Column(name = "price_current")
    private BigDecimal priceCurrent;

    @Column(name = "price_old")
    private BigDecimal priceOld;

    @Column(name = "availability")
    private String availability;

    @Column(name = "source_url")
    private String sourceUrl;

    @CreationTimestamp
    @Column(name = "scraped_at")
    private ZonedDateTime scrapedAt;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductImage> images = new ArrayList<>();

    public void addImage(ProductImage image) {
        this.images.add(image);
        image.setProduct(this);
    }


}