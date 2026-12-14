package com.ias.prueba.infrastructure.entrypoint.rest;

import com.ias.prueba.domain.exception.DatoInvalidoException;
import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.infrastructure.entrypoint.rest.dto.out.ErrorCampo;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

/**
 * Traduce excepciones a ProblemDetail (RFC 9457). Negocio y validación en WARN; inesperados en ERROR.
 * Nunca se loguean valores de entrada (documentos, nombres, salarios) ni se exponen mensajes técnicos.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String ERRORES = "errores";

    @ExceptionHandler(DatoInvalidoException.class)
    public ProblemDetail datoInvalido(DatoInvalidoException ex) {
        log.warn("Dato inválido campo={}", ex.getCampo());
        return validacion(List.of(new ErrorCampo(ex.getCampo(), ex.getMotivo())));
    }

    @ExceptionHandler(WebExchangeBindException.class)
    public ProblemDetail beanValidation(WebExchangeBindException ex) {
        List<ErrorCampo> errores = ErroresValidacion.de(ex);
        log.warn("Validación fallida campos={}", errores.stream().map(ErrorCampo::campo).toList());
        return validacion(errores);
    }

    @ExceptionHandler(ServerWebInputException.class)
    public ProblemDetail entradaMalFormada(ServerWebInputException ex) {
        log.warn("Entrada mal formada: {}", ex.getReason());
        return validacion(List.of(new ErrorCampo("cuerpo", "JSON mal formado o tipo de dato inválido")));
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ProblemDetail reglaNegocio(ReglaNegocioException ex) {
        log.warn("Regla de negocio rechazada codigo={}", ex.getCodigo());
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
        problema.setTitle("Solicitud rechazada por regla de negocio");
        problema.setProperty("codigo", ex.getCodigo().name());
        problema.setProperty("detalle", ex.getMessage());
        return problema;
    }

    @ExceptionHandler(NoEncontradoException.class)
    public ProblemDetail noEncontrado(NoEncontradoException ex) {
        log.warn("Recurso no encontrado");
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problema.setTitle("No encontrado");
        return problema;
    }

    @ExceptionHandler({DuplicateKeyException.class, OptimisticLockingFailureException.class})
    public ProblemDetail conflicto(RuntimeException ex) {
        log.warn("Conflicto de concurrencia: {}", ex.getClass().getSimpleName());
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, "La solicitud entró en conflicto, reintente");
        problema.setTitle("Conflicto");
        return problema;
    }

    /** Sin autenticación en el contexto (p. ej. AnalistaAutenticado sin JWT): 401, nunca 500. */
    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail noAutenticado(AuthenticationException ex) {
        log.warn("Petición sin autenticación válida: {}", ex.getClass().getSimpleName());
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Autenticación requerida");
        problema.setTitle("No autenticado");
        return problema;
    }

    /** Rutas inexistentes (404), método no permitido (405), media type (415): se respeta el estado de Spring. */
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

    private static ProblemDetail validacion(List<ErrorCampo> errores) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Datos de entrada inválidos");
        problema.setTitle("Solicitud inválida");
        problema.setProperty(ERRORES, errores);
        return problema;
    }
}
