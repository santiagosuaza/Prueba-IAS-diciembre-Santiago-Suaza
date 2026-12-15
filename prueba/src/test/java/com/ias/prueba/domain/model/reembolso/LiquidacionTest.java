package com.ias.prueba.domain.model.reembolso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RN-07 a RN-09: deducible limitado al saldo, coaseguro al peso HALF_UP y valor a pagar. */
class LiquidacionTest {

    private static List<String> valores(Liquidacion liquidacion) {
        return List.of(liquidacion.valorReconocido().toPlainString(), liquidacion.deducibleAplicado().toPlainString(),
                liquidacion.coaseguro().toPlainString(), liquidacion.valorAPagar().toPlainString());
    }

    @ParameterizedTest(name = "reconocido {0}, saldo {1}, {2} -> {3}/{4}/{5}")
    @CsvSource({
            "950000, 70000,  0.20, 70000,  176000, 704000",
            "180000, 250000, 0.20, 180000, 0,      0",
            "180000, 180000, 0.20, 180000, 0,      0",
            "280000, 0,      0.10, 0,      28000,  252000",
            "280000, -5000,  0.10, 0,      28000,  252000",
            "123457, 0,      0.10, 0,      12346,  111111",
            "25,     0,      0.10, 0,      3,      22",
            "24,     0,      0.10, 0,      2,      22",
            "1000.5, 0,      0.10, 0,      100,    901"
    })
    void dadoReconocidoSaldoYPorcentaje_cuandoSeCalcula_entoncesAplicaDeducibleCoaseguroHalfUpYValorAPagar(
            BigDecimal reconocido, BigDecimal saldo, BigDecimal porcentaje, String deducible, String coaseguro,
            String aPagar) {
        // Dado: los argumentos

        // Cuando
        Liquidacion liquidacion = Liquidacion.calcular(reconocido, saldo, porcentaje);

        // Entonces
        assertEquals(deducible, liquidacion.deducibleAplicado().toPlainString());
        assertEquals(coaseguro, liquidacion.coaseguro().toPlainString());
        assertEquals(aPagar, liquidacion.valorAPagar().toPlainString());
    }

    @ParameterizedTest(name = "a pagar {0} -> requiere pago {1}")
    @CsvSource({"0, false", "1, true"})
    void dadoUnValorAPagar_cuandoSePreguntaSiRequierePago_entoncesSoloSiEsMayorQueCero(long aPagar, boolean esperado) {
        // Dado
        BigDecimal valor = BigDecimal.valueOf(aPagar);
        Liquidacion liquidacion = new Liquidacion(valor, BigDecimal.ZERO, BigDecimal.ZERO, valor);

        // Cuando
        boolean requiere = liquidacion.requierePago();

        // Entonces
        assertEquals(esperado, requiere);
    }

    @Test
    void dadoUnValorNegativo_cuandoSeConstruye_entoncesLanzaReglaNegocioConCodigoYMensaje() {
        // Dado
        BigDecimal negativo = new BigDecimal("-1");

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class,
                () -> new Liquidacion(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, negativo));

        // Entonces
        assertEquals("LIQUIDACION_INVALIDA", ex.codigo());
        assertEquals("Los valores liquidados no pueden ser negativos", ex.getMessage());
    }

    @Test
    void dadoUnReembolsoNegado_cuandoSePideLaLiquidacionCero_entoncesLosCuatroValoresSonCero() {
        // Dado / Cuando
        Liquidacion cero = Liquidacion.cero();

        // Entonces
        assertEquals(List.of("0", "0", "0", "0"), valores(cero));
    }
}
