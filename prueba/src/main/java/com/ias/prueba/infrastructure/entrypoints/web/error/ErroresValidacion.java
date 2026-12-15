package com.ias.prueba.infrastructure.entrypoints.web.error;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

/** Convierte errores de Bean Validation al formato del contrato: [{campo en snake_case, motivo}]. */
final class ErroresValidacion {

    private static final String SIN_MOTIVO = "valor inválido";

    private ErroresValidacion() {
    }

    static List<ErrorCampo> de(WebExchangeBindException ex) {
        return ex.getFieldErrors().stream()
                .map(ErroresValidacion::aErrorCampo)
                .toList();
    }

    /**
     * Si el controller valida además un encabezado (@Size en Idempotency-Key), Spring valida todo el método y
     * los errores del body llegan aquí: los del body por campo y los del encabezado con el nombre del parámetro.
     */
    static List<ErrorCampo> de(HandlerMethodValidationException ex) {
        return ex.getParameterValidationResults().stream()
                .flatMap(ErroresValidacion::erroresDe)
                .toList();
    }

    /** "nitPrestador" -> "nit_prestador". */
    static String aSnakeCase(String campo) {
        return campo.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
    }

    private static Stream<ErrorCampo> erroresDe(ParameterValidationResult resultado) {
        if (resultado instanceof ParameterErrors errores) {
            return errores.getFieldErrors().stream().map(ErroresValidacion::aErrorCampo);
        }
        String campo = aSnakeCase(Objects.requireNonNullElse(
                resultado.getMethodParameter().getParameterName(), "peticion"));
        return resultado.getResolvableErrors().stream().map(error -> new ErrorCampo(campo, motivo(error)));
    }

    private static ErrorCampo aErrorCampo(FieldError error) {
        return new ErrorCampo(aSnakeCase(error.getField()), motivo(error));
    }

    private static String motivo(MessageSourceResolvable error) {
        return Objects.requireNonNullElse(error.getDefaultMessage(), SIN_MOTIVO);
    }
}
