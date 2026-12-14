package com.ias.prueba.domain.model.libranza;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ias.prueba.domain.exception.DatoInvalidoException;
import com.ias.prueba.fixtures.DatosPrueba;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RN-02: monto entre 1.000.000 y 80.000.000; plazo entre 12 y 72 meses (Anexo A). */
class ParametrosLibranzaTest {

    private final ParametrosLibranza parametros = DatosPrueba.parametrosAnexoA();

    @ParameterizedTest(name = "monto {0} es válido")
    @CsvSource({"1000000", "20000000", "80000000"})
    void dadoMontoDentroDelRango_cuandoSeValida_entoncesNoLanza(long monto) {
        // Dado / Cuando / Entonces
        assertDoesNotThrow(() -> parametros.validarMontoYPlazo(monto, 36));
    }

    @ParameterizedTest(name = "monto {0} es inválido")
    @CsvSource({"0", "-1", "900000", "999999", "80000001"})
    void dadoMontoFueraDelRango_cuandoSeValida_entoncesDatoInvalidoEnMonto(long monto) {
        // Dado / Cuando
        var ex = assertThrows(DatoInvalidoException.class, () -> parametros.validarMontoYPlazo(monto, 36));

        // Entonces
        assertEquals("monto", ex.getCampo());
        assertEquals("debe estar entre 1000000 y 80000000", ex.getMotivo());
    }

    @ParameterizedTest(name = "plazo {0} es válido")
    @CsvSource({"12", "72"})
    void dadoPlazoEnLosLimites_cuandoSeValida_entoncesNoLanza(int plazo) {
        // Dado / Cuando / Entonces
        assertDoesNotThrow(() -> parametros.validarMontoYPlazo(20_000_000, plazo));
    }

    @ParameterizedTest(name = "plazo {0} es inválido")
    @CsvSource({"0", "-1", "11", "73"})
    void dadoPlazoFueraDelRango_cuandoSeValida_entoncesDatoInvalidoEnPlazo(int plazo) {
        // Dado / Cuando
        var ex = assertThrows(DatoInvalidoException.class, () -> parametros.validarMontoYPlazo(20_000_000, plazo));

        // Entonces
        assertEquals("plazo_meses", ex.getCampo());
        assertEquals("debe estar entre 12 y 72", ex.getMotivo());
    }
}
