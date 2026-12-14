package com.ias.prueba.domain.model.libranza;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

/** RN-05: cuota fija francesa = monto × i × (1+i)^n ÷ ((1+i)^n − 1), redondeada a peso entero HALF_UP (ADR-009). */
public final class CuotaFrancesa {

    private CuotaFrancesa() {
    }

    public static long calcular(long monto, BigDecimal tasaMensual, int plazoMeses) {
        Objects.requireNonNull(tasaMensual, "tasaMensual");
        if (tasaMensual.signum() <= 0 || plazoMeses <= 0) {
            throw new IllegalArgumentException("La tasa y el plazo deben ser positivos");
        }
        BigDecimal factor = BigDecimal.ONE.add(tasaMensual).pow(plazoMeses);
        BigDecimal numerador = BigDecimal.valueOf(monto).multiply(tasaMensual).multiply(factor);
        BigDecimal denominador = factor.subtract(BigDecimal.ONE);
        return numerador.divide(denominador, MathContext.DECIMAL128)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }
}
