## Ecommerce Crawler

Servicio de scraping para e-commerce con Spring Boot 3 (WebFlux). Implementa parsers conmutables (jsoup o selenium) mediante una factoría para cubrir HTML estático y contenido cargado asíncronamente (Paris.cl). Los datos se normalizan a DTOs y se persisten en MySQL mediante Spring Data JPA.

## Índice

- Requisitos
- Qué hace el Crawler
- Arquitectura expresada en el proyecto
- Estructura de carpetas
- Flujo de scraping
- Factoría (jsoup / selenium)
- Configuración (application.properties)
- Ejecución en ambiente local
- Ejecución con Docker Desktop
- Endpoints
- Persistencia de datos (deduplicación)
- Pruebas unitarias
- Verificación y troubleshooting (Swagger/Actuator)
- Notas y limitaciones

## Requisitos

- Java 17
- Maven 3.9+
- MySQL 8.x (local o en contenedor)
- Navegador para Selenium (Firefox por defecto; Chrome opcional)

## Qué hace el Crawler

- Productos (Mercado Libre): recibe una URL de producto y extrae nombre, SKU, precios, disponibilidad, imágenes y URL origen. Devuelve `ResponseProductDto` y permite persistirlo en BD.
- Categorías (Paris.cl): recorre todas las páginas de una categoría, lista y persiste todos los productos (omite duplicados por `sku`).

## Arquitectura expresada en el proyecto

- Controllers (`controller`): exponen endpoints REST bajo `/api/crawler`.
- Services (`service.crawler`): orquestan scraping (elección de parser, iteración de páginas) y persistencia.
- Parsers (`service.parser`): extracción por proveedor. Dos motores para Paris: jsoup (HTML estático) y selenium (contenido asíncrono).
- Factoría (`ParisParserFactory`, `ParserMode`): selecciona el parser según `crawler.paris.parser` (jsoup|selenium).
- Persistencia: entidades `Product`, `ProductImage` y repositorio `ProductRepository`.
- Modelos/DTOs: `RequestProductDto`, `RequestCategoryDto`, `ResponseProductDto`, `ResponseCategoryDto`, `Category`.

## Estructura de carpetas

```
src/
  main/
    java/com/ecommerce/crawler/
      controller/            # Endpoints REST
      service/
        crawler/             # Orquestación (categoría/producto)
        parser/              # Parsers y factoría (jsoup/selenium)
      repository/            # Spring Data JPA
      entity/                # Product, ProductImage
      dto/                   # DTOs request/response
      model/                 # Category (agregados)
      handle/                # GlobalExceptionHandler
      CrawlerApplication.java
    resources/
      application.properties
  test/java/com/ecommerce/crawler/
```

## Flujo de scraping

- Producto: `POST /api/crawler/product` → el service elige parser (`supportsUrl`), el parser extrae y el service persiste.
- Categoría (Paris): `POST /api/crawler/category` → la factoría elige parser (jsoup/selenium). El parser de la página 1 calcula `totalPages` y lista productos; el service itera `page=2..totalPages` (con pausa) y guarda.

## Factoría (jsoup / selenium)

- `IParisParser` define `supportsUrl(url)` y `engine()`.
- `ParisParser` → `engine=jsoup`; `ParisSeleniumParser` → `engine=selenium`.
- `CategoryParisService` usa `ParisParserFactory` + `ParserMode` desde `crawler.paris.parser` para elegir la implementación compatible con la URL.

## Configuración (application.properties)

- Base de datos:
  - `spring.datasource.url` (p. ej. `jdbc:mysql://localhost:3306/crawler`)
  - `spring.datasource.username`, `spring.datasource.password`
  - `spring.jpa.hibernate.ddl-auto=update`
- Factoría (Paris):
  - `crawler.paris.parser=selenium|jsoup`
  - `url.paris=paris.cl`
- Navegación:
  - `crawler.page-delay-millis=200` (pausa entre `?page=N` y `?page=N+1`)
- Jsoup:
  - `crawler.user.agent=Mozilla/5.0 ...`
- Selenium:
  - `selenium.browser=firefox|chrome`
  - `selenium.headless=true|false`
  - `selenium.timeout.seconds=15`
  - `selenium.min.products.per.page=30`
  - Opcional drivers: `selenium.geckodriver.version`, `selenium.chromedriver.version`

## Ejecución en ambiente local

1) Crear BD (si no existe): `CREATE DATABASE crawler CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;`
2) Configurar credenciales (variables de entorno o properties): `DB_WEBDB_DATASOURCE_URL`, `DB_WEBDB_USERNAME`, `DB_WEBDB_PASSWORD`.
3) Elegir motor para categorías: `crawler.paris.parser=selenium` (recomendado para contenido asíncrono).
4) Ejecutar tests: `./mvnw test`
5) Levantar la app: `./mvnw spring-boot:run`
6) Probar endpoints:
   - Producto: `POST /api/crawler/product` body `{ "url": "https://articulo.mercadolibre.com/<ruta>" }`
   - Categoría: `POST /api/crawler/category` body `{ "url": "https://www.paris.cl/tecnologia/celulares/smartphone/" }`

## Ejecución con Docker Desktop

- Solo BD en Docker (app en host)
  - `docker run --name mysql-crawler -e MYSQL_ROOT_PASSWORD=123456 -e MYSQL_DATABASE=crawler -p 3306:3306 -d mysql:8`
  - Ajusta `DB_WEBDB_DATASOURCE_URL=jdbc:mysql://localhost:3306/crawler` y ejecuta `./mvnw spring-boot:run` en el host.

- BD y App con docker-compose (app usando jsoup dentro del contenedor)
  - docker-compose.yml (ejemplo):
```
version: "3.8"
services:
  db:
    image: mysql:8
    environment:
      MYSQL_ROOT_PASSWORD: 123456
      MYSQL_DATABASE: crawler
    ports:
      - "3306:3306"
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost"]
      interval: 10s
      timeout: 5s
      retries: 10

  app:
    build: .
    environment:
      DB_WEBDB_DATASOURCE_URL: jdbc:mysql://db:3306/crawler
      DB_WEBDB_USERNAME: root
      DB_WEBDB_PASSWORD: 123456
      PARIS_PARSER: jsoup
    ports:
      - "8080:8080"
    depends_on:
      db:
        condition: service_healthy
```

  - Dockerfile (ejemplo):
```
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY . .
RUN mvn -q -DskipTests clean package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/app.jar"]
```

  - Comandos:
    - `docker compose up -d --build`
    - `docker compose logs -f app`
  - Nota: Para ejecutar Selenium dentro del contenedor necesitas una imagen con navegador headless y drivers. Suele ser más simple ejecutar Selenium en el host y dejar jsoup dentro del contenedor.

## Endpoints

- `POST /api/crawler/product` → body `{ "url": "https://..." }` → `ResponseProductDto`.
- `POST /api/crawler/category` → body `{ "url": "https://www.paris.cl/..." }` → `ResponseCategoryDto` y persistencia de productos.

## Persistencia de datos (deduplicación)

- Entidades: `Product` y `ProductImage`.
- Antes de persistir se omiten productos ya existentes por `sku` (y se deduplican listados en memoria).
- Se registra un resumen de guardado: listados, guardados, duplicados e inválidos.

## Pruebas unitarias

- `CategoryParisServiceTest`: agregación/cálculo/guardado.
- `ParisParserFactoryTest`: selección por `ParserMode` y fallback.
- `ParisSeleniumParserTest`: `engine=selenium` y `supportsUrl(..)`.
- Ejecutar: `./mvnw test`.

## Verificación y troubleshooting (Swagger/Actuator)

- Health: `GET /actuator/health` → debe responder `{"status":"UP"}`.
- OpenAPI JSON: `GET /v3/api-docs`.
- Swagger UI: `GET /swagger-ui.html` (o `/swagger-ui/index.html`).
- Si 8080 está ocupado: arranca con `-Dspring-boot.run.arguments=--server.port=8081` o detén el proceso en 8080.
- Si usas base-path/proxy, añade el prefijo a las rutas anteriores.

## Notas y limitaciones

- Respeta Términos de Servicio y `robots.txt` de los sitios objetivo.
- El HTML de los sitios puede variar; los selectores podrían requerir mantenimiento.
- Ajusta `selenium.timeout.seconds` y `crawler.page-delay-millis` según latencia/carga.
