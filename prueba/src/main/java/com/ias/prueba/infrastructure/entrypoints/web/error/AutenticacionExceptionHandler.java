package com.ias.prueba.infrastructure.entrypoints.web.error;

import com.ias.prueba.domain.exception.CredencialesInvalidasException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Errores del inicio de sesión (ADR-018). Separado de GlobalExceptionHandler para respetar el límite de 10 métodos
 * por clase; la prioridad alta evita que el handler genérico de Exception lo tape. Se loguea el usuario, nunca la
 * clave.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AutenticacionExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(AutenticacionExceptionHandler.class);

    @ExceptionHandler(CredencialesInvalidasException.class)
    public ProblemDetail credencialesInvalidas(CredencialesInvalidasException ex) {
        log.warn("Inicio de sesión fallido usuario={}", sinSaltosDeLinea(ex.getUsuario()));
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        problema.setTitle("No autenticado");
        return problema;
    }

    /** Evita inyección de líneas falsas en el log con un usuario que traiga \r o \n. */
    private static String sinSaltosDeLinea(String valor) {
        return valor.replaceAll("[\\r\\n]", "_");
    }
}
