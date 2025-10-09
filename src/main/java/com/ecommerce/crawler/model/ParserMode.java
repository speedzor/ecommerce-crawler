package com.ecommerce.crawler.model;

public enum ParserMode {
    JSOUP("jsoup"),
    SELENIUM("selenium");

    private final String key;

    ParserMode(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }

    public static ParserMode from(String value) {
        if (value == null) return JSOUP;
        String v = value.trim().toLowerCase();
        for (ParserMode m : values()) {
            if (m.key.equals(v)) return m;
        }
        return JSOUP;
    }
}

