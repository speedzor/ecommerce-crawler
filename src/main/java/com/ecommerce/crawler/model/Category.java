package com.ecommerce.crawler.model;

import com.ecommerce.crawler.dto.ResponseProductDto;
import lombok.*;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode
public class Category {
    private String category;
    private int page;
    private int totalPages;
    private int totalProducts;
    private int productsPerPage;
    private List<ResponseProductDto> products;
}