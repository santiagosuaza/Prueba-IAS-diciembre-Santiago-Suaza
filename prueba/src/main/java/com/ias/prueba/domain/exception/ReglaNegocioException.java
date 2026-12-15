package com.ias.prueba.domain.exception;

/** Regla de negocio violada (422). */
public class ReglaNegocioException extends NegocioException {

    public ReglaNegocioException(String codigo, String mensaje) {
        super(codigo, mensaje);
    }
}
