package com.ecommerce.crawler.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ResponseCategoryDto {
    private String category;
    private int productsPerPage;
    private int totalPages;
    private int totalProducts;
    private int totalProductsExtracted;
    private String message;
}