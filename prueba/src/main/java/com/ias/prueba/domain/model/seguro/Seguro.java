package com.ias.prueba.domain.model.seguro;

import java.util.Objects;

/** Seguro mensual sumado a la cuota, en pesos enteros (RN-06). */
public record Seguro(TipoSeguro tipo, long valor) {

    public Seguro {
        Objects.requireNonNull(tipo, "tipo");
        if (valor < 0) {
            throw new IllegalArgumentException("El valor del seguro no puede ser negativo");
        }
    }
}
