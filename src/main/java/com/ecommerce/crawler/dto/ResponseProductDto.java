package com.ecommerce.crawler.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@ToString
public class ResponseProductDto {
    private String sku;
    private String name;
    private BigDecimal priceCurrent;
    private BigDecimal priceOld;
    private List<String> images;
    private String availability;
    private String sourceUrl;
}
