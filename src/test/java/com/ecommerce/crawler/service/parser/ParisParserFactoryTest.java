package com.ecommerce.crawler.service.parser;

import com.ecommerce.crawler.model.Category;
import com.ecommerce.crawler.model.ParserMode;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.text.ParseException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Slf4j
class ParisParserFactoryTest {

    static class FakeJsoup implements IParisParser {
        @Override public boolean supportsUrl(String url) { return true; }
        @Override public Category parseCategoryPage(String url, int page) throws ParseException, IOException { return null; }
        @Override public String engine() { return "jsoup"; }
    }

    static class FakeSelenium implements IParisParser {
        @Override public boolean supportsUrl(String url) { return true; }
        @Override public Category parseCategoryPage(String url, int page) throws ParseException, IOException { return null; }
        @Override public String engine() { return "selenium"; }
    }

    @Test
    void select_prefers_engine_match() {
        ParisParserFactory factory = new ParisParserFactory();
        IParisParser jsoup = new FakeJsoup();
        IParisParser selenium = new FakeSelenium();

        log.info("[Test] Selecting jsoup engine");
        IParisParser pickedJsoup = factory.select(List.of(jsoup, selenium), ParserMode.JSOUP);
        assertEquals("jsoup", pickedJsoup.engine());

        log.info("[Test] Selecting selenium engine");
        IParisParser pickedSelenium = factory.select(List.of(jsoup, selenium), ParserMode.SELENIUM);
        assertEquals("selenium", pickedSelenium.engine());
    }

    @Test
    void select_fallback_first_when_no_match() {
        ParisParserFactory factory = new ParisParserFactory();
        IParisParser only = new FakeJsoup();
        log.info("[Test] Fallback to first candidate when no engine matches");
        IParisParser picked = factory.select(List.of(only), ParserMode.SELENIUM);
        assertSame(only, picked);
    }
}
