package com.ias.prueba.domain.exception;

/** Recurso inexistente o ajeno (404). */
public class NoEncontradoException extends NegocioException {

    public NoEncontradoException(String codigo, String mensaje) {
        super(codigo, mensaje);
    }
}
