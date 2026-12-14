package com.ias.prueba.domain.exception;

/** El recurso no existe o no es visible para quien consulta (RN-11). Se responde 404 con el mismo cuerpo. */
public class NoEncontradoException extends NegocioException {

    public NoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
