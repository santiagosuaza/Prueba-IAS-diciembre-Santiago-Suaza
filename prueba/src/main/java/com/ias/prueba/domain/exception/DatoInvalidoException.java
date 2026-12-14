package com.ias.prueba.domain.exception;

import java.util.Objects;

/** Un dato de entrada viola un rango de negocio configurable (RN-02). Se responde 400 con el campo. */
public class DatoInvalidoException extends NegocioException {

    private final String campo;
    private final String motivo;

    public DatoInvalidoException(String campo, String motivo) {
        super(campo + ": " + motivo);
        this.campo = Objects.requireNonNull(campo, "campo");
        this.motivo = Objects.requireNonNull(motivo, "motivo");
    }

    public String getCampo() {
        return campo;
    }

    public String getMotivo() {
        return motivo;
    }
}
