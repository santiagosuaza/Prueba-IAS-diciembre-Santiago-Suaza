package com.ias.prueba.domain.exception;

/** Estado o clave en conflicto (409). */
public class ConflictoException extends NegocioException {

    public ConflictoException(String codigo, String mensaje) {
        super(codigo, mensaje);
    }
}
