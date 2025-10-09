package com.ecommerce.crawler.service.parser;

import com.ecommerce.crawler.model.Category;

import java.io.IOException;
import java.text.ParseException;

public interface IParisParser {

    boolean supportsUrl(String url);
    Category parseCategoryPage(String url, int page) throws ParseException, IOException;
    default String engine() {
        return "jsoup";
    }
}
