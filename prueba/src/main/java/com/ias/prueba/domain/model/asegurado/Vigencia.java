package com.ias.prueba.domain.model.asegurado;

import java.time.LocalDate;
import java.util.Objects;

/** Rango [inicio, fin] de una vigencia anual, con ambos extremos incluidos (RN-03). */
public record Vigencia(LocalDate inicio, LocalDate fin) {

    public Vigencia {
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(fin, "fin");
        if (inicio.isAfter(fin)) {
            throw new IllegalArgumentException("El inicio de la vigencia no puede ser posterior al fin");
        }
    }

    public boolean contiene(LocalDate fecha) {
        return !fecha.isBefore(inicio) && !fecha.isAfter(fin);
    }

    /** Vigencia inmediatamente anterior: [inicio − 1 año, inicio − 1 día] (S-04). */
    public Vigencia anterior() {
        return new Vigencia(inicio.minusYears(1), inicio.minusDays(1));
    }
}
