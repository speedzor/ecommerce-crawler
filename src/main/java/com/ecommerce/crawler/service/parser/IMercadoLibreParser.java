package com.ecommerce.crawler.service.parser;

import com.ecommerce.crawler.dto.ResponseProductDto;
import java.text.ParseException;

public interface IMercadoLibreParser {

    boolean supportsUrl(String url);
    ResponseProductDto parseProduct(String url) throws ParseException;
}
