package com.ias.prueba.domain.exception;

/** Base de las excepciones de negocio. El GlobalExceptionHandler traduce cada subtipo a su código HTTP. */
public abstract class NegocioException extends RuntimeException {

    protected NegocioException(String mensaje) {
        super(mensaje);
    }
}
