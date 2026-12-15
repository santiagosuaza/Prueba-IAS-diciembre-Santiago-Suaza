package com.ias.prueba.domain.exception;

import java.util.Objects;

/** Base de las excepciones de negocio: llevan un código estable que viaja al ProblemDetail. */
public abstract class NegocioException extends RuntimeException {

    private final String codigo;

    protected NegocioException(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = Objects.requireNonNull(codigo, "codigo");
    }

    public String codigo() {
        return codigo;
    }
}
