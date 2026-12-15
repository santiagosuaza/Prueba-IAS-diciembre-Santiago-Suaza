package com.ias.prueba.domain.model.reembolso;

import java.util.Objects;

/** Código CIE-10: dato sensible (RNF-05). Su toString nunca lo revela, para que no llegue a los logs. */
public record Diagnostico(String codigo) {

    public Diagnostico {
        Objects.requireNonNull(codigo, "codigo");
    }

    @Override
    public String toString() {
        return "***";
    }
}
