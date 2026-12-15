package com.ias.prueba.domain.exception;

import java.util.Objects;

/** RN-01: la factura (CUFE) ya fue radicada; indica el reembolso existente (409 con reembolso_existente). */
public class FacturaRepetidaException extends ConflictoException {

    private final String reembolsoExistente;

    public FacturaRepetidaException(String reembolsoExistente) {
        super("FACTURA_REPETIDA", "La factura ya fue radicada");
        this.reembolsoExistente = Objects.requireNonNull(reembolsoExistente, "reembolsoExistente");
    }

    public String reembolsoExistente() {
        return reembolsoExistente;
    }
}
