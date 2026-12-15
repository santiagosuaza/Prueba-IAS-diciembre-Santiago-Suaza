package com.ias.prueba.infrastructure.entrypoints.web.error;

import com.ias.prueba.domain.exception.AccesoDenegadoException;
import com.ias.prueba.domain.exception.ConflictoException;
import com.ias.prueba.domain.exception.FacturaRepetidaException;
import com.ias.prueba.domain.exception.NegocioException;
import com.ias.prueba.domain.exception.NoAutenticadoException;
import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.exception.ReglaNegocioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Excepciones de negocio → ProblemDetail (RFC 9457) con la propiedad "codigo". Log WARN solo con el código,
 * nunca con el cuerpo. Va primero (HIGHEST_PRECEDENCE) para que el Exception.class del técnico no lo tape.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class NegocioExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(NegocioExceptionHandler.class);

    @ExceptionHandler(NoEncontradoException.class)
    public ProblemDetail noEncontrado(NoEncontradoException ex) {
        return problema(HttpStatus.NOT_FOUND, "No encontrado", ex);
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ProblemDetail reglaNegocio(ReglaNegocioException ex) {
        return problema(HttpStatus.UNPROCESSABLE_CONTENT, "Regla de negocio", ex);
    }

    @ExceptionHandler(ConflictoException.class)
    public ProblemDetail conflicto(ConflictoException ex) {
        return problema(HttpStatus.CONFLICT, "Conflicto", ex);
    }

    /** RN-01: 409 que indica el reembolso existente. */
    @ExceptionHandler(FacturaRepetidaException.class)
    public ProblemDetail facturaRepetida(FacturaRepetidaException ex) {
        ProblemDetail problema = problema(HttpStatus.CONFLICT, "Factura repetida", ex);
        problema.setProperty("reembolso_existente", ex.reembolsoExistente());
        return problema;
    }

    @ExceptionHandler(NoAutenticadoException.class)
    public ProblemDetail noAutenticado(NoAutenticadoException ex) {
        return problema(HttpStatus.UNAUTHORIZED, "No autenticado", ex);
    }

    @ExceptionHandler(AccesoDenegadoException.class)
    public ProblemDetail accesoDenegado(AccesoDenegadoException ex) {
        return problema(HttpStatus.FORBIDDEN, "Acceso denegado", ex);
    }

    private static ProblemDetail problema(HttpStatus estado, String titulo, NegocioException ex) {
        log.warn("Rechazo de negocio status={} codigo={}", estado.value(), ex.codigo());
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, ex.getMessage());
        problema.setTitle(titulo);
        problema.setProperty("codigo", ex.codigo());
        return problema;
    }
}
