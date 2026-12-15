package com.ias.prueba.domain.model.tarifa;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Valor máximo por unidad de un CUPS (tarifario de 4.1). */
public record Tarifa(String cups, String descripcion, TipoServicio tipoServicio, BigDecimal tarifaUnidad) {

    public Tarifa {
        Objects.requireNonNull(cups, "cups");
        Objects.requireNonNull(descripcion, "descripcion");
        Objects.requireNonNull(tipoServicio, "tipoServicio");
        Objects.requireNonNull(tarifaUnidad, "tarifaUnidad");
        if (tarifaUnidad.signum() <= 0) {
            throw new ReglaNegocioException("TARIFA_INVALIDA", "La tarifa por unidad debe ser mayor que cero");
        }
    }

    public BigDecimal valorMaximo(int cantidad) {
        return tarifaUnidad.multiply(BigDecimal.valueOf(cantidad));
    }

    /** RN-06: el menor entre lo pagado y la tarifa por la cantidad, al peso (HALF_UP). */
    public BigDecimal valorReconocido(BigDecimal valorPagado, int cantidad) {
        return valorPagado.min(valorMaximo(cantidad)).setScale(0, RoundingMode.HALF_UP);
    }
}
