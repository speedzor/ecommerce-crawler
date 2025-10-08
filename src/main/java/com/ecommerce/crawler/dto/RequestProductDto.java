package com.ecommerce.crawler.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@ToString
public class RequestProductDto {
    @NotBlank(message = "The 'url' field cannot be null.")
    private String url;
}