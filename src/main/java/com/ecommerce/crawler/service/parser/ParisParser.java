package com.ecommerce.crawler.service.parser;

import com.ecommerce.crawler.model.Category;
import com.ecommerce.crawler.dto.ResponseProductDto;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ParisParser implements IParisParser {

    @Value("${url.paris}")
    private String urlParis;

    @Value("${crawler.user.agent}")
    private String userAgent;

    @Override
    public boolean supportsUrl(String url) {
        return url.contains(urlParis);
    }

    @Override
    public Category parseCategoryPage(String url, int page) throws IOException {

        String pagedUrl = url + "?page=" + page;
        Document doc = Jsoup.connect(pagedUrl).userAgent(userAgent).get();

        String category = doc.selectFirst("h1.ui-text-subtitle2-mobile") != null
                ? Objects.requireNonNull(doc.selectFirst("h1.ui-text-subtitle2-mobile")).text()
                : "";

        Element totalAllProductsText = doc.selectFirst("span[data-testid='productsCount-loading']");
        int totalAllProducts = Integer.parseInt(totalAllProductsText.text().replaceAll("[^\\d]", ""));

        Elements productContainers = doc.select("div[role='gridcell'].h-full");
        int totalPageProduct = productContainers.size();

        int totalPages= (int) Math.ceil((double) totalAllProducts / totalPageProduct);


        List<ResponseProductDto> products = productContainers.stream()
                                                              .map(this::mapElementToProductoData)
                                                              .collect(Collectors.toList());

        Category categoryModel = new Category();
        categoryModel.setCategory(category);
        categoryModel.setPage(page);
        categoryModel.setTotalPages(totalPages);
        categoryModel.setTotalProducts(totalAllProducts);
        categoryModel.setProductsPerPage(totalPageProduct);
        categoryModel.setProducts(products);
        return categoryModel;
    }

    @Override
    public String engine() {
        return "jsoup";
    }

    private ResponseProductDto mapElementToProductoData(Element container) {

        ResponseProductDto product = new ResponseProductDto();

        product.setSku(container.attr("data-cnstrc-item-id"));
        product.setName(container.attr("data-cnstrc-item-name"));
        product.setPriceCurrent(BigDecimal.valueOf(Long.parseLong(container.attr("data-cnstrc-item-price"))));

        List<String> images =  container.select("img[data-nimg='1']").stream()
                                                                              .map(img -> img.attr("srcset"))
                                                                              .filter(urls -> !urls.isEmpty())
                                                                              .collect(Collectors.toList());
        product.setImages(images);

        Element oldPriceEl = container.selectFirst("div[data-testid='paris-pod-price'] span");
        product.setPriceOld(oldPriceEl != null ? (BigDecimal.valueOf(Long.parseLong(oldPriceEl.text().replaceAll("[^\\d]", "")))) : null);

        boolean isAvailable = container.selectFirst("a[href]") != null;
        product.setAvailability(isAvailable ? "Available" : "Out of Stock");

        Element urlEl = container.selectFirst("a[href]");
        product.setSourceUrl(urlEl != null ? urlEl.attr("href") : null);

        return product;
    }

}
