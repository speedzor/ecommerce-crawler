package com.ecommerce.crawler.service.crawler;

import com.ecommerce.crawler.dto.RequestProductDto;
import com.ecommerce.crawler.dto.ResponseProductDto;
import com.ecommerce.crawler.entity.Product;
import com.ecommerce.crawler.entity.ProductImage;
import com.ecommerce.crawler.repository.ProductRepository;
import com.ecommerce.crawler.service.parser.IMercadoLibreParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.text.ParseException;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductMercadoLibreService {

    private final ProductRepository productRepository;
    private final List<IMercadoLibreParser> mercadoLibreParsers;

    public ResponseProductDto crawlAndSaveProduct(RequestProductDto requestProductDto) throws ParseException {

        log.info("Method 'Service - crawlAndSaveProduct': Init.");

        log.info("Generating product data extraction for URL: {}", requestProductDto.getUrl());
        IMercadoLibreParser parser = mercadoLibreParsers.stream()
                                                        .filter(p -> p.supportsUrl(requestProductDto.getUrl()))
                                                        .findFirst()
                                                        .orElseThrow(() -> new IllegalArgumentException("No parser found for URL: " + requestProductDto.getUrl()));

        ResponseProductDto responseProductDto = parser.parseProduct(requestProductDto.getUrl());
        log.info("ResponseProductDto extracted: {}", responseProductDto);

        Product product = mapDtoToEntity(responseProductDto);

        log.info("Saving product with SKU: {}", product.getSku());
        productRepository.save(product);
        return responseProductDto;
    }

    private Product mapDtoToEntity(ResponseProductDto responseProductDto) {

        Product product = new Product();
        product.setSku(responseProductDto.getSku());
        product.setName(responseProductDto.getName());
        product.setPriceCurrent(responseProductDto.getPriceCurrent());
        product.setPriceOld(responseProductDto.getPriceOld());
        product.setAvailability(responseProductDto.getAvailability());
        product.setSourceUrl(responseProductDto.getSourceUrl());

        List<String> imageUrls = responseProductDto.getImages();
        if (imageUrls != null && !imageUrls.isEmpty()) {
            for (String url : imageUrls) {
                ProductImage image = new ProductImage();
                image.setUrl(url);
                product.addImage(image);
            }
        }

        return product;
    }
}
