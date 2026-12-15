package com.ias.prueba.infrastructure.entrypoints.web.error;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

/**
 * Errores técnicos → ProblemDetail: validación 400, concurrencia 409, inesperados 500 "Error interno".
 * Nunca se loguean valores de entrada; el stacktrace solo va al log en los inesperados.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class TecnicoExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TecnicoExceptionHandler.class);

    @ExceptionHandler(WebExchangeBindException.class)
    public ProblemDetail beanValidation(WebExchangeBindException ex) {
        return validacionDeCampos(ErroresValidacion.de(ex));
    }

    /** Validación de método: body con @Valid más un encabezado con @Size en el mismo endpoint. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail validacionMetodo(HandlerMethodValidationException ex) {
        return validacionDeCampos(ErroresValidacion.de(ex));
    }

    /** JSON mal formado, tipo inválido o encabezado obligatorio ausente (p. ej. Idempotency-Key). */
    @ExceptionHandler(ServerWebInputException.class)
    public ProblemDetail entradaMalFormada(ServerWebInputException ex) {
        log.warn("Entrada mal formada: {}", ex.getClass().getSimpleName());
        return validacion(List.of(new ErrorCampo("peticion", "Cuerpo o encabezados inválidos")));
    }

    @ExceptionHandler({DuplicateKeyException.class, OptimisticLockingFailureException.class})
    public ProblemDetail conflictoConcurrencia(RuntimeException ex) {
        log.warn("Conflicto de concurrencia: {}", ex.getClass().getSimpleName());
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, "La solicitud entró en conflicto con otra, reintente");
        problema.setTitle("Conflicto");
        return problema;
    }

    /** Ruta inexistente (404), método no permitido (405), media type (415): se respeta el estado de Spring. */
    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail estadoHttp(ResponseStatusException ex) {
        log.warn("Petición rechazada status={}", ex.getStatusCode().value());
        return ProblemDetail.forStatus(ex.getStatusCode());
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail inesperado(Exception ex) {
        log.error("Error inesperado", ex);
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno");
        problema.setTitle("Error interno");
        return problema;
    }

    private static ProblemDetail validacionDeCampos(List<ErrorCampo> errores) {
        log.warn("Validación fallida campos={}", errores.stream().map(ErrorCampo::campo).toList());
        return validacion(errores);
    }

    private static ProblemDetail validacion(List<ErrorCampo> errores) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Datos de entrada inválidos");
        problema.setTitle("Solicitud inválida");
        problema.setProperty("errores", errores);
        return problema;
    }
}
