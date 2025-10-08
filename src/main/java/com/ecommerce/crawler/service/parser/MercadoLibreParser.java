package com.ecommerce.crawler.service.parser;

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
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
public class MercadoLibreParser implements IMercadoLibreParser{

    @Value("${url.mercado.libre}")
    private String urlMercadoLibre;

    @Value("${crawler.user.agent}")
    private String userAgent;

    @Override
    public boolean supportsUrl(String url) {
        return url.contains(urlMercadoLibre);
    }

    @Override
    public ResponseProductDto parseProduct(String url) {

        try {

            Document doc = Jsoup.connect(url).userAgent(userAgent).timeout(10_000).get();

            String sku = null;

            Elements skuMeta = doc.select("meta[itemprop=productID]");
            if (!skuMeta.isEmpty()) sku = skuMeta.attr("content");

            if (sku == null || sku.isBlank()) {
                Matcher m = Pattern.compile("/p/(MLA\\d+)").matcher(url);
                if (m.find()) sku = m.group(1);
            }

            String name = doc.selectFirst("h1.ui-pdp-title") != null
                          ? Objects.requireNonNull(doc.selectFirst("h1.ui-pdp-title")).text()
                          : doc.title();

            BigDecimal priceCurrent = null;
            Element priceEl = doc.selectFirst("span.andes-money-amount[itemprop='offers']");

            if (priceEl != null) {
                String raw = priceEl.text().replaceAll("[^\\d]", "");
                if (!raw.isEmpty()) priceCurrent = new BigDecimal(raw);
            }

            BigDecimal priceOld = null;
            Element oldPriceEl = doc.selectFirst("span.andes-money-amount[itemprop='offers']");

            if (oldPriceEl != null) {
                String raw = oldPriceEl.text().replaceAll("[^\\d]", "");
                if (!raw.isEmpty()) priceOld = new BigDecimal(raw);
            }

            List<String> images =  doc.select("figure.ui-pdp-gallery__figure img.ui-pdp-image").stream()
                                                                                                        .map(img -> img.attr("data-src"))
                                                                                                        .filter(urls -> !urls.isEmpty())
                                                                                                        .collect(Collectors.toList());

            String availability = doc.selectFirst("span.ui-pdp-buybox__quantity__available") != null ? "Available" : "Out of Stock";

            ResponseProductDto dto = new ResponseProductDto();
            dto.setSku(sku);
            dto.setName(name);
            dto.setPriceCurrent(priceCurrent);
            dto.setPriceOld(priceOld);
            dto.setImages(images);
            dto.setAvailability(availability);
            dto.setSourceUrl(url);

            return dto;

        } catch (IOException e) {
            throw new RuntimeException("Error fetching MercadoLibre page", e);
        }
    }

}
