package com.ias.prueba.infrastructure.entrypoints.web.error;

import java.util.List;
import java.util.Locale;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.support.WebExchangeBindException;

/** Convierte errores de Bean Validation al formato del contrato: [{campo en snake_case, motivo}]. */
final class ErroresValidacion {

    private ErroresValidacion() {
    }

    static List<ErrorCampo> de(WebExchangeBindException ex) {
        return ex.getFieldErrors().stream()
                .map(ErroresValidacion::aErrorCampo)
                .toList();
    }

    /** "nitPrestador" -> "nit_prestador". */
    static String aSnakeCase(String campo) {
        return campo.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
    }

    private static ErrorCampo aErrorCampo(FieldError error) {
        String motivo = error.getDefaultMessage() == null ? "valor inválido" : error.getDefaultMessage();
        return new ErrorCampo(aSnakeCase(error.getField()), motivo);
    }
}
