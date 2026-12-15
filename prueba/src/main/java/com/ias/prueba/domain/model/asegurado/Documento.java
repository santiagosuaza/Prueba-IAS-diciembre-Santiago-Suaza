package com.ias.prueba.domain.model.asegurado;

import com.ias.prueba.domain.model.comun.Enmascarador;
import java.util.Objects;

/** Documento de identidad (RNF-05): nunca se muestra ni se loguea completo. */
public record Documento(String tipo, String numero) {

    public Documento {
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(numero, "numero");
    }

    /** RN-12: "******" + últimos 4. */
    public String enmascarado() {
        return Enmascarador.ultimos4(numero);
    }

    @Override
    public String toString() {
        return tipo + " " + enmascarado();
    }
}
