package com.ias.prueba.domain.model.reembolso;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.stream.Stream;

/** Valores liquidados de un reembolso, en pesos enteros (ADR-013). Ninguno es negativo. */
public record Liquidacion(BigDecimal valorReconocido, BigDecimal deducibleAplicado, BigDecimal coaseguro,
                          BigDecimal valorAPagar) {

    public Liquidacion {
        Objects.requireNonNull(valorReconocido, "valorReconocido");
        Objects.requireNonNull(deducibleAplicado, "deducibleAplicado");
        Objects.requireNonNull(coaseguro, "coaseguro");
        Objects.requireNonNull(valorAPagar, "valorAPagar");
        if (Stream.of(valorReconocido, deducibleAplicado, coaseguro, valorAPagar).anyMatch(v -> v.signum() < 0)) {
            throw new ReglaNegocioException("LIQUIDACION_INVALIDA", "Los valores liquidados no pueden ser negativos");
        }
    }

    /**
     * RN-07 a RN-09: deducible = min(reconocido, saldo); coaseguro = (reconocido − deducible) × %, al peso HALF_UP;
     * a pagar = reconocido − deducible − coaseguro.
     */
    public static Liquidacion calcular(BigDecimal valorReconocido, BigDecimal saldoDeducible, BigDecimal porcentaje) {
        BigDecimal reconocido = alPeso(valorReconocido);
        BigDecimal deducible = alPeso(reconocido.min(saldoDeducible.max(BigDecimal.ZERO)));
        BigDecimal coaseguro = alPeso(reconocido.subtract(deducible).multiply(porcentaje));
        BigDecimal aPagar = reconocido.subtract(deducible).subtract(coaseguro);
        return new Liquidacion(reconocido, deducible, coaseguro, aPagar);
    }

    /** Liquidación de un reembolso negado: todo en 0 (S-05). */
    public static Liquidacion cero() {
        return new Liquidacion(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    /** RN-09 / RN-10: con valor a pagar 0 el reembolso queda cerrado_sin_pago. */
    public boolean requierePago() {
        return valorAPagar.signum() > 0;
    }

    /** RN-10: un aprobado queda pago_en_proceso si hay valor a pagar; si no, cerrado_sin_pago. */
    public EstadoReembolso estadoAprobado() {
        return requierePago() ? EstadoReembolso.PAGO_EN_PROCESO : EstadoReembolso.CERRADO_SIN_PAGO;
    }

    private static BigDecimal alPeso(BigDecimal valor) {
        return valor.setScale(0, RoundingMode.HALF_UP);
    }
}
