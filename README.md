## Ecommerce Crawler

Servicio de scraping para e‑commerce construido con Spring Boot 3 (WebFlux). El proyecto ofrece parsers conmutables (jsoup o selenium) mediante una factoría para cubrir tanto HTML estático como contenido cargado asíncronamente (p. ej., Paris.cl). Los datos se normalizan a DTOs y se persisten en MySQL mediante Spring Data JPA.

## Requisitos

- Java 17
- Maven 3.9+
- MySQL 8.x (local o en contenedor)
- Navegador para Selenium (Firefox por defecto; Chrome opcional)

## Qué Hace el Crawler

- Productos (Mercado Libre)
  - Recibe una URL de producto, extrae nombre, SKU, precios, disponibilidad, imágenes y URL origen.
  - Devuelve `ResponseProductDto` y permite persistirlo en BD.

- Categorías (Paris.cl)
  - Recorre todas las páginas de una categoría, lista y persiste todos los productos.
  - Con jsoup: útil si el HTML es estático y completo.
  - Con selenium: recomendado cuando el contenido se carga de forma asíncrona (esperas, renderizado y navegación por `?page=N`).

## Factoría de Parsers (jsoup / selenium)

- Interfaz común: `IParisParser` (`supportsUrl(url)`, `parseCategoryPage(url, page)`, `engine()`).
- Implementaciones:
  - `ParisParser` → `engine=jsoup` (rápido para HTML estático).
  - `ParisSeleniumParser` → `engine=selenium` (esperas y DOM listo antes de parsear).
- Selección en runtime: `crawler.paris.parser=selenium|jsoup` (factoría elige el parser cuyo `engine()` coincide con la propiedad).

## Parámetros de Configuración (application.properties)

- Base de datos
  - `spring.datasource.url` (p. ej. `jdbc:mysql://localhost:3306/crawler`)
  - `spring.datasource.username`, `spring.datasource.password`
  - `spring.jpa.hibernate.ddl-auto=update`

- Factoría (Paris)
  - `crawler.paris.parser=selenium|jsoup` (motor de parser para categorías)
  - `url.paris=paris.cl` (dominio soportado)
  - `crawler.page-delay-millis=200` (pausa entre `?page=N` y `?page=N+1`)

- Jsoup
  - `crawler.user.agent=Mozilla/5.0 ...`

- Selenium
  - `selenium.browser=firefox|chrome` (por defecto `firefox`)
  - `selenium.headless=true|false`
  - `selenium.timeout.seconds=15` (esperas dentro de cada página)
  - `selenium.min.products.per.page=30` (base para `ceil(total/30)`)
  - Opcional drivers: `selenium.geckodriver.version`, `selenium.chromedriver.version`

## Ejecución en Ambiente Local

1) Crear BD (si no existe)
   - `CREATE DATABASE crawler CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;`

2) Configurar credenciales (variables de entorno o `application.properties`)
   - `DB_WEBDB_DATASOURCE_URL=jdbc:mysql://localhost:3306/crawler`
   - `DB_WEBDB_USERNAME=root`
   - `DB_WEBDB_PASSWORD=123456`

3) Elegir motor para categorías (factoría)
   - `crawler.paris.parser=selenium` (recomendado para contenido asíncrono)

4) Ejecutar tests
   - `./mvnw test`

5) Levantar la aplicación
   - `./mvnw spring-boot:run`

6) Probar endpoints
   - Swagger UI: `http://localhost:8080/swagger-ui.html`
   - Producto (cURL):
     - `POST /api/crawler/product` body `{ "url": "https://articulo.mercadolibre.com/<ruta>" }`
   - Categoría (cURL):
     - `POST /api/crawler/category` body `{ "url": "https://www.paris.cl/tecnologia/celulares/smartphone/" }`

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

> Nota: Para ejecutar Selenium dentro del contenedor necesitas una imagen con navegador headless y drivers. En la práctica, suele ser más simple ejecutar Selenium en el host y dejar jsoup dentro del contenedor.

## Persistencia de Datos

- Entidades: `Product` y `ProductImage`.
- Dedupe por `sku`: antes de guardar se omiten productos existentes (y se deduplican listados en memoria) para evitar inserciones duplicadas.
- Resumen de guardado: al final se loguean totales de listados, guardados, duplicados e inválidos.

## Pruebas Unitarias

- `CategoryParisServiceTest`: agregación de páginas, cálculo de páginas y guardado con deduplicación.
- `ParisParserFactoryTest`: selección de parser por `ParserMode` y fallback.
- `ParisSeleniumParserTest`: `engine=selenium` y `supportsUrl(..)` en base a `url.paris`.
- Ejecutar: `./mvnw test`.

## Notas y Limitaciones

- El HTML de los sitios puede variar; los selectores podrían requerir mantenimiento.
- Ajusta `selenium.timeout.seconds` y `crawler.page-delay-millis` según latencia/carga de la web objetivo.
- Si el entorno no puede ejecutar navegadores, usa `crawler.paris.parser=jsoup` (con la limitación de contenido asíncrono).

