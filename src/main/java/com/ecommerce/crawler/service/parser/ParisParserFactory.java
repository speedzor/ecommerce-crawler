package com.ecommerce.crawler.service.parser;

import com.ecommerce.crawler.model.ParserMode;

import java.util.List;

public class ParisParserFactory {

    public IParisParser select(List<IParisParser> candidates, ParserMode mode) {
        if (candidates == null || candidates.isEmpty()) {
            throw new IllegalArgumentException("No Paris parsers available");
        }

        // Prefer parser that matches desired engine
        for (IParisParser p : candidates) {
            if (p.engine() != null && p.engine().equalsIgnoreCase(mode.key())) {
                return p;
            }
        }

        // Fallback to first available
        return candidates.get(0);
    }
}
