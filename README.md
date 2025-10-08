# Ecommerce Crawler

Servicio de scraping para e-commerce desarrollado con Spring Boot 3 (WebFlux) y Jsoup. Permite extraer información de productos individuales (Mercado Libre) y listados por categoría (Paris) y persistir los datos en MySQL utilizando Spring Data JPA.

## Tabla de Contenidos
- Descripción General
- Arquitectura
- Estructura de Carpetas
- Endpoints
- Configuración
- Ejecución
- Ejemplos de Uso (cURL)
- Persistencia de Datos
- Observabilidad y Documentación
- Pruebas
- Extensión (nuevos parsers)
- Notas y Limitaciones

## Descripción General
Este servicio expone endpoints REST para:
- Extraer datos de un producto individual a partir de su URL (ej.: Mercado Libre).
- Extraer productos desde una página de categoría (ej.: Paris), paginando y persistiendo todos los productos encontrados.

Los datos se normalizan a DTOs y se guardan en una base MySQL (tablas `products` y `product_images`).

Tecnologías principales:
- Java 17, Spring Boot 3.5.x, WebFlux
- Spring Data JPA, MySQL
- Jsoup (parseo HTML)
- springdoc-openapi (Swagger UI)
- Actuator (salud del servicio)

## Arquitectura
- Controller (`controller`): expone endpoints REST bajo `/api/crawler`.
- Services (`service.crawler`): orquestan el flujo de scraping y persistencia.
- Parsers (`service.parser`): capa de parsing por proveedor. Cada parser implementa una interfaz y decide si soporta una URL.
  - `IMercadoLibreParser` → `MercadoLibreParser`
  - `IParisParser` → `ParisParser`
- Persistencia:
  - Entidades JPA: `Product`, `ProductImage`
  - Repositorio: `ProductRepository`
- DTOs y modelos:
  - Requests: `RequestProductDto`, `RequestCategoryDto`
  - Responses: `ResponseProductDto`, `ResponseCategoryDto`
  - Modelo de proceso: `Category`
- Manejo de errores: `GlobalExceptionHandler` devuelve `ApiError` consistente para validaciones y errores de ejecución.
- Configuración HTTP reactiva: `WebClientDefault` (configura `WebClient` con SSL relajado y wiretap para logging bajo demanda).

Flujo principal (producto):
1) Controller recibe `POST /api/crawler/product` con `{ url }`.
2) El Service elige el parser por `supportsUrl(url)`.
3) El Parser descarga y parsea con Jsoup → `ResponseProductDto`.
4) El Service mapea a entidad JPA y persiste con `ProductRepository`.
5) Retorna `ResponseProductDto` al cliente.

Flujo principal (categoría):
1) Controller recibe `POST /api/crawler/category` con `{ url }`.
2) El Service usa el parser de Paris para leer la primera página, calcular total de páginas y paginar.
3) Concatena productos de todas las páginas y guarda todos (omitiendo duplicados por `sku`).
4) Retorna un `ResponseCategoryDto` con agregados (total páginas, productos, etc.).

## Estructura de Carpetas
```
src/
├─ main/
│  ├─ java/com/ecommerce/crawler/
│  │  ├─ config/                # WebClient y configuración HTTP
│  │  ├─ controller/            # REST controllers (CrawlController)
│  │  ├─ dto/                   # DTOs request/response
│  │  ├─ entity/                # Entidades JPA (Product, ProductImage)
│  │  ├─ handle/                # GlobalExceptionHandler (ApiError)
│  │  ├─ model/                 # Modelos de dominio de proceso (Category, ApiError)
│  │  ├─ repository/            # Spring Data JPA Repositories
│  │  ├─ service/
│  │  │  ├─ crawler/            # Servicios de orquestación de scraping
│  │  │  └─ parser/             # Parsers por proveedor (interfaces + impl)
│  │  └─ CrawlerApplication.java
│  └─ resources/
│     └─ application.properties # Configuración de app, DB y propiedades de parsers
└─ test/java/com/ecommerce/crawler/ # Pruebas unitarias
```

## Endpoints
- `POST /api/crawler/product`
  - Body: `{ "url": "<URL del producto>" }`
  - Respuesta: `ResponseProductDto`

- `POST /api/crawler/category`
  - Body: `{ "url": "<URL de la categoría>" }`
  - Respuesta: `ResponseCategoryDto` (agregados y conteos); además persiste todos los productos.

Manejo de errores: el `GlobalExceptionHandler` unifica errores de validación, argumentos inválidos, IO/parseo y excepciones genéricas en un payload `ApiError`.

OpenAPI/Swagger UI:
- Documentación en runtime: `http://localhost:8080/swagger-ui.html`
- Esquemas: `http://localhost:8080/v3/api-docs`

Actuator:
- Salud: `http://localhost:8080/actuator/health`

## Configuración
Archivo: `src/main/resources/application.properties`

Base de datos (variables de entorno con fallback por defecto):
- `DB_WEBDB_DATASOURCE_URL` (por defecto `jdbc:mysql://localhost:3306/crawler`)
- `DB_WEBDB_USERNAME` (por defecto `root`)
- `DB_WEBDB_PASSWORD` (por defecto `123456`)

JPA/Hibernate:
- `spring.jpa.hibernate.ddl-auto=update` (persistente). Para desarrollo efímero, usa `SPRING_JPA_HIBERNATE_DDL_AUTO=create-drop` como variable de entorno.

Parsers y User-Agent:
- `crawler.user.agent` (User-Agent para Jsoup)
- `URL_MERCADO_LIBRE` (por defecto `mercadolibre.com`) → usado en `MercadoLibreParser.supportsUrl(..)`
- `URL_PARIS` (por defecto `paris.cl`) → usado en `ParisParser.supportsUrl(..)`

Rate limit:
- `crawler.rate-limit-millis=500` (definido, actualmente no aplicado en el código de parsers; puede usarse para respetar límites del sitio).

## Ejecución
Requisitos:
- Java 17
- Maven 3.9+
- MySQL disponible y accesible según `application.properties`

Comandos:
- Compilar y correr: `./mvnw spring-boot:run`
- Empaquetar: `./mvnw clean package`
- Tests: `./mvnw test`

Puertos por defecto: `8080`

## Despliegue (Docker)
Requisitos:
- Docker y Docker Compose

Archivos:
- `Dockerfile`: build multi-stage (Maven + JRE 17)
- `docker-compose.yml`: orquesta MySQL 8.0 y la app

Comandos principales:
- Construir y levantar: `docker compose up -d --build`
- Ver estado: `docker compose ps`
- Ver logs de la app: `docker compose logs -f app`
- Detener y eliminar: `docker compose down`
- Detener y eliminar volúmenes (reset DB): `docker compose down -v`

Configuración en `docker-compose.yml`:
- Base de datos MySQL expuesta en `mysql:3306` con DB `crawler`.
- La app expone `8080` y recibe credenciales por variables de entorno:
  - `DB_WEBDB_DATASOURCE_URL=jdbc:mysql://mysql:3306/crawler`
  - `DB_WEBDB_USERNAME=crawler`
  - `DB_WEBDB_PASSWORD=crawler`
  - `SPRING_JPA_HIBERNATE_DDL_AUTO=update`
- Puedes ajustar `JAVA_OPTS` (memoria, GC) según necesidad.

Accesos útiles (una vez arriba):
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health: `http://localhost:8080/actuator/health`

## Ejemplos de Uso (cURL)
Producto (Mercado Libre):
```
curl -X POST http://localhost:8080/api/crawler/product \
  -H "Content-Type: application/json" \
  -d '{
    "url": "https://articulo.mercadolibre.com/<ruta-del-producto>"
  }'
```

Categoría (Paris):
```
curl -X POST http://localhost:8080/api/crawler/category \
  -H "Content-Type: application/json" \
  -d '{
    "url": "https://www.paris.cl/<ruta-de-categoria>"
  }'
```

## Persistencia de Datos
Entidades principales:
- `Product` (`products`): `id`, `sku`, `name`, `price_current`, `price_old`, `availability`, `source_url`, `scraped_at`.
- `ProductImage` (`product_images`): `id`, `url`, relación `ManyToOne` con `Product`.

Relaciones:
- `Product` 1─* `ProductImage` (cascade total y `orphanRemoval`).

Reglas de guardado:
- En extracción de categorías se omiten productos ya existentes por `sku`.

## Observabilidad y Documentación
- Actuator expone `health` para monitoreo básico.
- Swagger UI con `springdoc-openapi-starter-webflux-ui` para explorar y probar endpoints.
- Logging: el bean `WebClient` tiene `wiretap` habilitable para depuración de red (aunque los parsers usan conexiones Jsoup).

## Pruebas
- `ProductMercadoLibreServiceTest`: prueba de orquestación del service con mocks del parser y repositorio.
- `CrawlerApplicationTests`: carga de contexto básica.

Ejecutar: `./mvnw test`

## Extensión (nuevos parsers)
Para agregar un nuevo marketplace:
1) Crear una interfaz (o usar una existente si aplica) en `service.parser`.
2) Implementar la clase parser con `@Service`, aplicando:
   - `supportsUrl(String url)` para identificar si maneja la URL.
   - Método de parseo que retorne DTOs (`ResponseProductDto`, `Category`, etc.).
3) Inyectar la lista de parsers en el service (Spring lo hace automáticamente con `List<Interface>`).
4) Agregar propiedades necesarias en `application.properties` (dominio, user-agent, etc.).
5) Añadir pruebas unitarias con mocks para validar el flujo completo.

## Notas y Limitaciones
- Respeta los Términos de Servicio y `robots.txt` de los sitios objetivo; el scraping puede estar restringido.
- La estructura HTML de los sitios puede cambiar; los selectores de Jsoup podrían requerir mantenimiento.
- Actualmente los parsers usan llamadas bloqueantes de Jsoup dentro de una app WebFlux; si se requiere alta concurrencia, considerar migrar el fetch a `WebClient` no bloqueante o aislar en `Schedulers.boundedElastic()`.
- `crawler.rate-limit-millis` está definido pero no aplicado; puede incorporarse para evitar bloqueos por rate limiting.
- En `MercadoLibreParser`, el selector de precio antiguo podría necesitar ajuste según el HTML real del sitio.
- `spring.jpa.hibernate.ddl-auto=create-drop` borra y recrea el esquema en cada arranque (útil para desarrollo, no para producción).

---

Si necesitas que agregue más proveedores, pruebas adicionales o despliegue en contenedor (Docker), indícalo y lo integramos.
