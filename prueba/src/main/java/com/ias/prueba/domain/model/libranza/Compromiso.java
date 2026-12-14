package com.ias.prueba.domain.model.libranza;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** RN-08 y RN-09: compromiso = comprometido ÷ salario. Se compara exacto y se muestra a 4 decimales HALF_UP. */
public record Compromiso(long comprometido, long salario) {

    public Compromiso {
        if (salario <= 0) {
            throw new IllegalArgumentException("El salario debe ser mayor que 0");
        }
    }

    public BigDecimal valor() {
        return BigDecimal.valueOf(comprometido).divide(BigDecimal.valueOf(salario), 4, RoundingMode.HALF_UP);
    }

    /** Comparación estricta y exacta, sin redondear: comprometido > salario × límite. */
    public boolean supera(BigDecimal limite) {
        Objects.requireNonNull(limite, "limite");
        return BigDecimal.valueOf(comprometido).compareTo(BigDecimal.valueOf(salario).multiply(limite)) > 0;
    }

    /** RN-08: por encima del límite legal no se radica. */
    public void exigirNoSuperar(BigDecimal limiteLegal) {
        if (supera(limiteLegal)) {
            throw new ReglaNegocioException(CodigoRechazo.CAPACIDAD_INSUFICIENTE,
                    "El compromiso " + valor() + " supera el límite legal " + limiteLegal);
        }
    }
}
