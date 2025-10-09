package com.ecommerce.crawler.handle;

import com.ecommerce.crawler.model.ApiError;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.reactive.resource.NoResourceFoundException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.text.ParseException;
import java.time.Instant;
import java.util.List;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleIllegalArgument(IllegalArgumentException ex, ServerWebExchange exchange) {
        log.warn("IllegalArgumentException: {}", ex.getMessage());
        ApiError apiError =   ApiError.builder().status(HttpStatus.BAD_REQUEST.value())
                                                .error("Invalid Argument")
                                                .message(ex.getMessage() != null ? ex.getMessage() : "An invalid argument was provided.")
                                                .path(exchange.getRequest().getPath().toString())
                                                .details(List.of("Verify the input parameters or URL format"))
                                                .timestamp(Instant.now())
                                                .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(apiError);
    }

    @ExceptionHandler(IOException.class)
    public ResponseEntity<ApiError> handleIOException(IOException ex, ServerWebExchange exchange) {
        log.error("IOException while connecting or parsing HTML: {}", ex.getMessage());
        ApiError apiError = ApiError.builder().status(HttpStatus.BAD_GATEWAY.value())
                                              .error("Bad Gateway")
                                              .message("Error while fetching or parsing remote content: " + ex.getMessage())
                                              .timestamp(Instant.now())
                                              .path(exchange.getRequest().getPath().toString())
                                              .build();

        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(apiError);
    }

    @ExceptionHandler(ParseException.class)
    public ResponseEntity<ApiError> handleParseException(ParseException ex, ServerWebExchange exchange) {
        log.error("ParseException: {}", ex.getMessage());
        ApiError apiError =   ApiError.builder().status(HttpStatus.UNPROCESSABLE_ENTITY.value())
                                                .error("Internal Server Error")
                                                .message(ex.getMessage())
                                                .timestamp(Instant.now())
                                                .path(exchange.getRequest().getPath().toString())
                                                .build();

        return ResponseEntity.unprocessableEntity().body(apiError);
    }

    @ExceptionHandler(WebExchangeBindException.class)
    public ResponseEntity<ApiError> handleValidationException(WebExchangeBindException ex) {
        log.error("Validation error: {}", ex.getMessage());
        List<String> errors = ex.getFieldErrors().stream()
                .map(error -> error.getDefaultMessage())
                .toList();

        ApiError apiError =   ApiError.builder().status(HttpStatus.BAD_REQUEST.value())
                                                .error("Validation Error")
                                                .message("One or more fields are invalid.")
                                                .details(errors)
                                                .timestamp(Instant.now())
                                                .build();

        return ResponseEntity.badRequest().body(apiError);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGenericException(Exception ex, ServerWebExchange exchange) {
        log.error("Unhandled Exception: ", ex);

        ApiError apiError =   ApiError.builder().status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                                                .error("Internal Server Error")
                                                .message(ex.getMessage())
                                                .timestamp(Instant.now())
                                                .build();

        return ResponseEntity.internalServerError().body(apiError);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public Mono<ResponseEntity<Void>> handleNoResourceFoundException(NoResourceFoundException ex) {
        // Ignorar silenciosamente peticiones a favicon.ico u otros recursos estáticos inexistentes
        if (ex.getMessage() != null && ex.getMessage().contains("favicon.ico")) {
            return Mono.just(ResponseEntity.notFound().build());
        }
        return Mono.just(ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }
}