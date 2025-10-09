# Ecommerce Crawler

Servicio de scraping para e-commerce con Spring Boot 3 (WebFlux). Implementa parsers conmutables (jsoup o selenium) mediante una factoría para cubrir HTML estático y contenido cargado asíncronamente (Paris.cl). Los datos se normalizan a DTOs y se persisten en MySQL con Spring Data JPA.

## Tabla de contenidos
- Descripción general
- Arquitectura
- Flujo de scraping
- Factoría (jsoup / selenium)
- Por qué Selenium para Paris.cl
- Configuración
- Ejecución
- Endpoints
- Persistencia de datos
- Pruebas
- Extensión
- Notas y limitaciones

## Descripción general
- Producto: normaliza un producto individual (ej. Mercado Libre) a `ResponseProductDto`.
- Categoría: recorre todas las páginas (ej. Paris.cl), lista productos y guarda en BD omitiendo duplicados por `sku`.

## Arquitectura
- Controller (`controller`): endpoints REST `/api/crawler`.
- Services (`service.crawler`): orquestan scraping y persistencia.
- Parsers (`service.parser`): capa de parsing por proveedor con selección por factoría.
  - Mercado Libre: `IMercadoLibreParser` + `MercadoLibreParser`
  - Paris: `IParisParser` + `ParisParser` (jsoup) y `ParisSeleniumParser` (selenium)
  - Factoría y modo: `ParisParserFactory`, `ParserMode` (jsoup|selenium)
- Persistencia: entidades `Product`, `ProductImage`; repositorio `ProductRepository`.
- Modelos/DTOs: `RequestProductDto`, `RequestCategoryDto`, `ResponseProductDto`, `ResponseCategoryDto`, `Category`.

## Flujo de scraping
- Producto: `POST /api/crawler/product` → el service elige parser (`supportsUrl`), el parser extrae y el service persiste.
- Categoría (Paris): `POST /api/crawler/category` → factoría elige parser (jsoup/selenium); el parser calcula `totalPages` y lista; el service itera `page=2..totalPages` (con pausa) y guarda.

## Factoría (jsoup / selenium)
- `IParisParser` define `supportsUrl(url)` y `engine()`.
- `ParisParser` → `engine=jsoup`; `ParisSeleniumParser` → `engine=selenium`.
- `CategoryParisService` usa `ParisParserFactory` + `ParserMode` desde `crawler.paris.parser` para elegir implementación compatible con la URL.

## Por qué Selenium para Paris.cl
- Las páginas de categoría cargan productos de forma asíncrona. Jsoup no ejecuta JavaScript ni espera el render final.
- Con Selenium se espera a tarjetas y al contador total de productos, se calcula `ceil(total/porPágina)` y se navega por `?page=N`.

## Configuración (application.properties)
- Base de datos: `spring.datasource.*`, `spring.jpa.hibernate.ddl-auto=update`.
- Selección de parser: `crawler.paris.parser=selenium|jsoup`.
- Dominios: `url.mercado.libre`, `url.paris`.
- User-Agent (Jsoup): `crawler.user.agent`.
- Pausa entre páginas: `crawler.page-delay-millis` (ms), por defecto 200.
- Selenium: `selenium.browser=firefox|chrome`, `selenium.headless=true|false`, `selenium.timeout.seconds`, `selenium.min.products.per.page`.
- Opcional drivers: `selenium.geckodriver.version`, `selenium.chromedriver.version`.

## Ejecución
- Iniciar: `./mvnw spring-boot:run`
- Empaquetar: `./mvnw clean package`
- Tests: `./mvnw test`

## Endpoints
- `POST /api/crawler/product` → body `{ "url": "https://..." }`, devuelve `ResponseProductDto`.
- `POST /api/crawler/category` → body `{ "url": "https://www.paris.cl/..." }`, devuelve `ResponseCategoryDto` y persiste productos.

## Persistencia de datos
- Entidades: `Product` y `ProductImage`.
- Guardado (categoría): se omiten `sku` duplicados; se loguea resumen con listados, guardados, duplicados e inválidos.

## Pruebas
- `CategoryParisServiceTest`: agregación/cálculo/guardado.
- `ParisParserFactoryTest`: selección por modo y fallback.
- `ParisSeleniumParserTest`: `engine=selenium` y `supportsUrl(..)`.

## Extensión
1) Crear interfaz/implementación en `service.parser`.
2) Implementar `supportsUrl` y el parseo a DTOs/modelos.
3) Seleccionar por factoría si aplica.
4) Añadir propiedades necesarias en `application.properties`.
5) Escribir pruebas unitarias.

## Notas y limitaciones

- El HTML de los sitios puede variar; los selectores podrían requerir mantenimiento.
- Ajusta `selenium.timeout.seconds` y `crawler.page-delay-millis` según latencia/carga.
