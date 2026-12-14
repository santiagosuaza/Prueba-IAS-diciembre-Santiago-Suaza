package com.ias.prueba.domain.model.libranza;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RN-08 (límite legal 50 %) y RN-09 (umbral de alerta 40 %): comparación estricta y exacta. */
class CompromisoTest {

    private static final long SALARIO = 4_200_000;
    private static final BigDecimal LIMITE_LEGAL = new BigDecimal("0.50");

    @ParameterizedTest(name = "comprometido {0} frente a límite {1} -> supera = {2}")
    @CsvSource({
        "0,         0.50, false",
        "2099999,   0.50, false",
        "2100000,   0.50, false",   // 50 % exacto no supera
        "2100001,   0.50, true",    // 50 % + 1 peso
        "1680000,   0.40, false",   // 40 % exacto no alerta
        "1680001,   0.40, true"
    })
    void dadoComprometido_cuandoSeComparaConLimite_entoncesSuperaSoloSiEsEstrictamenteMayor(
            long comprometido, BigDecimal limite, boolean esperado) {
        // Dado
        Compromiso compromiso = new Compromiso(comprometido, SALARIO);

        // Cuando
        boolean supera = compromiso.supera(limite);

        // Entonces
        assertEquals(esperado, supera);
    }

    @Test
    void dadoCompromisoDel50Exacto_cuandoSeExigeNoSuperar_entoncesNoLanza() {
        // Dado
        Compromiso compromiso = new Compromiso(2_100_000, SALARIO);

        // Cuando / Entonces
        assertDoesNotThrow(() -> compromiso.exigirNoSuperar(LIMITE_LEGAL));
        assertEquals(new BigDecimal("0.5000"), compromiso.valor());
    }

    @Test
    void dadoCompromisoDel50MasUnPeso_cuandoSeExigeNoSuperar_entoncesCapacidadInsuficiente() {
        // Dado
        Compromiso compromiso = new Compromiso(2_100_001, SALARIO);

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class, () -> compromiso.exigirNoSuperar(LIMITE_LEGAL));

        // Entonces
        assertEquals(CodigoRechazo.CAPACIDAD_INSUFICIENTE, ex.getCodigo());
        assertEquals("El compromiso 0.5000 supera el límite legal 0.50", ex.getMessage());
    }

    @ParameterizedTest
    @CsvSource({"0", "-1"})
    void dadoSalarioNoPositivo_cuandoSeCreaCompromiso_entoncesLanzaIllegalArgument(long salario) {
        // Dado / Cuando
        var ex = assertThrows(IllegalArgumentException.class, () -> new Compromiso(100, salario));

        // Entonces
        assertEquals("El salario debe ser mayor que 0", ex.getMessage());
    }
}
