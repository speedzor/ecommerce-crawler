package com.ecommerce.crawler.service.parser;

import com.ecommerce.crawler.dto.ResponseProductDto;
import com.ecommerce.crawler.model.Category;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.SearchContext;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class ParisSeleniumParser implements IParisParser {

    @Value("${url.paris}")
    private String urlParis;

    @Value("${selenium.headless:true}")
    private boolean headless;

    @Value("${selenium.timeout.seconds:15}")
    private int timeoutSeconds;

    @Value("${selenium.min.products.per.page:30}")
    private int minProductsPerPage;

    @Value("${selenium.browser:firefox}")
    private String browser;

    @Value("${selenium.chromedriver.version:}")
    private String chromeDriverVersion;

    @Value("${selenium.geckodriver.version:}")
    private String geckoDriverVersion;

    @Override
    public boolean supportsUrl(String url) {
        return url != null && url.contains(urlParis);
    }

    @Override
    public String engine() {
        return "selenium";
    }

    @Override
    public Category parseCategoryPage(String url, int page) {
        String pagedUrl = buildPagedUrl(url, page);

        WebDriver driver = createDriver();
        try {
            log.info("[Selenium] Loading page {} -> {}", page, pagedUrl);
            driver.get(pagedUrl);

            new WebDriverWait(driver, Duration.ofSeconds(timeoutSeconds))
                    .until(d -> !driver.findElements(By.cssSelector("div[role='gridcell'].h-full")).isEmpty());

            // Espera estabilidad de tarjetas y que aparezca total de productos
            waitForStableProductCount(driver, Duration.ofSeconds(Math.max(2, timeoutSeconds / 3)));
            waitForProductsCountPresent(driver, Duration.ofSeconds(Math.max(2, timeoutSeconds / 3)));

            int initialCount = driver.findElements(By.cssSelector("div[role='gridcell'].h-full")).size();
            log.info("[Selenium] Page {} initial products: {}", page, initialCount);

            String category = textOrEmpty(driver, By.cssSelector("h1.ui-text-subtitle2-mobile"));

            int totalAllProducts = parseDigits(textOrEmpty(driver, By.cssSelector("span[data-testid='productsCount-loading']")));
            if (totalAllProducts == 0) {
                totalAllProducts = extractTotalProductsRobust(driver);
            }

            List<WebElement> productContainers = driver.findElements(By.cssSelector("div[role='gridcell'].h-full"));
            int totalPageProduct = productContainers.size();

            int totalPages = 1;
            if (totalAllProducts > 0) {
                totalPages = (int) Math.ceil(totalAllProducts / (double) minProductsPerPage);
                log.info("[Selenium] totalPages from counter: {} (totalProducts={})", totalPages, totalAllProducts);
            } else {
                Integer maxFromLinks = getMaxPageFromLinks(driver);
                if (maxFromLinks != null && maxFromLinks > 0) {
                    totalPages = maxFromLinks;
                    log.info("[Selenium] totalPages from anchors: {}", totalPages);
                }
            }
            if (totalPages < 1) totalPages = 1;

            List<ResponseProductDto> products = new ArrayList<>();
            for (WebElement container : productContainers) {
                products.add(mapElementToProduct(container));
            }

            Category categoryModel = new Category();
            categoryModel.setCategory(category);
            categoryModel.setPage(page);
            categoryModel.setTotalPages(totalPages);
            categoryModel.setTotalProducts(totalAllProducts);
            categoryModel.setProductsPerPage(totalPageProduct);
            categoryModel.setProducts(products);
            return categoryModel;

        } finally {
            try { driver.quit(); } catch (Exception ignore) {}
        }
    }

    private WebDriver createDriver() {
        if ("firefox".equalsIgnoreCase(browser)) {
            FirefoxOptions fx = new FirefoxOptions();
            if (headless) fx.addArguments("-headless");
            try {
                if (geckoDriverVersion != null && !geckoDriverVersion.isBlank()) {
                    io.github.bonigarcia.wdm.WebDriverManager.firefoxdriver().driverVersion(geckoDriverVersion).setup();
                } else {
                    io.github.bonigarcia.wdm.WebDriverManager.firefoxdriver().setup();
                }
            } catch (Throwable ignore) {}
            return new FirefoxDriver(fx);
        }

        ChromeOptions options = new ChromeOptions();
        if (headless) {
            options.addArguments("--headless=new");
        }
        options.addArguments("--no-sandbox", "--disable-dev-shm-usage");
        try {
            if (chromeDriverVersion != null && !chromeDriverVersion.isBlank()) {
                io.github.bonigarcia.wdm.WebDriverManager.chromedriver().driverVersion(chromeDriverVersion).setup();
            } else {
                io.github.bonigarcia.wdm.WebDriverManager.chromedriver().setup();
            }
        } catch (Throwable ignore) {}
        return new ChromeDriver(options);
    }

    private String buildPagedUrl(String inputUrl, int page) {
        if (inputUrl == null) return null;
        String base = inputUrl;
        String query = null;
        int qIdx = inputUrl.indexOf('?');
        if (qIdx >= 0) {
            base = inputUrl.substring(0, qIdx);
            query = inputUrl.substring(qIdx + 1);
        }

        List<String> params = new ArrayList<>();
        if (query != null && !query.isBlank()) {
            for (String p : query.split("&")) {
                if (p.isBlank()) continue;
                String key = p.split("=", 2)[0];
                if ("page".equalsIgnoreCase(key)) continue;
                params.add(p);
            }
        }
        params.add("page=" + page);
        return base + "?" + String.join("&", params);
    }

    private void waitForStableProductCount(WebDriver driver, Duration maxWait) {
        long end = System.currentTimeMillis() + maxWait.toMillis();
        int last = -1;
        int stableIterations = 0;
        while (System.currentTimeMillis() < end) {
            int current = driver.findElements(By.cssSelector("div[role='gridcell'].h-full")).size();
            if (current == last) {
                stableIterations++;
                if (stableIterations >= 2) return;
            } else {
                stableIterations = 0;
                last = current;
            }
            try { Thread.sleep(400); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
    }

    private void waitForProductsCountPresent(WebDriver driver, Duration maxWait) {
        long end = System.currentTimeMillis() + maxWait.toMillis();
        while (System.currentTimeMillis() < end) {
            String txt = textOrEmpty(driver, By.cssSelector("span[data-testid='productsCount-loading']"));
            if (parseDigits(txt) > 0) return;
            try { Thread.sleep(250); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
    }

    private int extractTotalProductsRobust(WebDriver driver) {
        List<By> selectors = List.of(
                By.cssSelector("[data-testid*='productsCount']"),
                By.cssSelector("[data-testid*='products-count']"),
                By.cssSelector("[class*='productsCount']"),
                By.cssSelector("[class*='products-count']"),
                By.cssSelector("span[data-testid='productsCount-loading']")

        );
        for (By by : selectors) {
            try {
                String txt = textOrEmpty(driver, by);
                int n = parseDigits(txt);
                if (n > 0) return n;
            } catch (Exception ignore) { }
        }
        List<WebElement> texts = new ArrayList<>();
        texts.addAll(driver.findElements(By.tagName("span")));
        texts.addAll(driver.findElements(By.tagName("div")));
        for (WebElement el : texts) {
            try {
                String t = normalize(el.getText());
                if (t.contains("producto")) {
                    int n = parseDigits(t);
                    if (n > 0) return n;
                }
            } catch (Exception ignore) { }
        }
        return 0;
    }

    private Integer getMaxPageFromLinks(WebDriver driver) {
        int max = 0;
        List<WebElement> anchors = driver.findElements(By.cssSelector("a[href*='?page='], a[href*='&page=']"));
        for (WebElement a : anchors) {
            try {
                String href = a.getAttribute("href");
                if (href == null) continue;
                int idx = href.indexOf("page=");
                if (idx < 0) continue;
                String tail = href.substring(idx + 5);
                String digits = tail.replaceAll("[^0-9]", "");
                if (digits.isEmpty()) continue;
                int val = Integer.parseInt(digits);
                if (val > max) max = val;
            } catch (Exception ignore) {}
        }
        return max > 0 ? max : null;
    }

    private static String textOrEmpty(WebDriver driver, By by) {
        try {
            WebElement el = driver.findElement(by);
            return el != null ? el.getText() : "";
        } catch (NoSuchElementException e) {
            return "";
        }
    }

    private static WebElement firstOrNull(SearchContext ctx, By by) {
        List<WebElement> found = ctx.findElements(by);
        return found.isEmpty() ? null : found.get(0);
    }

    private static String attr(WebElement el, String name) {
        String v = el.getAttribute(name);
        return v == null ? "" : v;
    }

    private static int parseDigits(String text) {
        if (text == null) return 0;
        String digits = text.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return 0;
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n.trim().toLowerCase();
    }

    private ResponseProductDto mapElementToProduct(WebElement container) {
        ResponseProductDto product = new ResponseProductDto();
        product.setSku(attr(container, "data-cnstrc-item-id"));
        product.setName(attr(container, "data-cnstrc-item-name"));
        product.setPriceCurrent(BigDecimal.valueOf(parseDigits(attr(container, "data-cnstrc-item-price"))));

        List<WebElement> imgs = container.findElements(By.cssSelector("img[data-nimg='1']"));
        List<String> images = new ArrayList<>();
        for (WebElement img : imgs) {
            String srcset = img.getAttribute("srcset");
            if (srcset != null && !srcset.isBlank()) {
                images.add(srcset);
            }
        }
        product.setImages(images);

        List<WebElement> oldPriceEls = container.findElements(By.xpath(".//div[@data-testid='paris-pod-price']//span[contains(@class,'ui-line-through')]"));
        String oldPriceText = oldPriceEls.isEmpty() ? "" : oldPriceEls.get(0).getAttribute("textContent").replaceAll("[^\\d]", "");
        product.setPriceOld(oldPriceText.isEmpty() ? BigDecimal.ZERO : new BigDecimal(oldPriceText));

        WebElement link = firstOrNull(container, By.cssSelector("a[href]"));
        product.setAvailability(link != null ? "Available" : "Out of Stock");
        product.setSourceUrl(link != null ? link.getAttribute("href") : null);
        return product;
    }
}
