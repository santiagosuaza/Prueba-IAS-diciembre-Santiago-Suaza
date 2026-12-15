package com.ias.prueba.domain.model.comun;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ias.prueba.domain.model.reembolso.EstadoReembolso;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RN-12 (enmascarado) y conversión de enums al código del contrato. */
class EnmascaradorYCodigoEnumTest {

    @ParameterizedTest(name = "\"{0}\" -> \"{1}\"")
    @CsvSource({"1036654128, ******4128", "4128, ******4128", "12, ******12", "'', ******"})
    void dadoUnValor_cuandoSeEnmascara_entoncesSoloQuedanVisiblesLosUltimos4(String valor, String esperado) {
        // Dado: el valor

        // Cuando
        String enmascarado = Enmascarador.ultimos4(valor);

        // Entonces
        assertEquals(esperado, enmascarado);
    }

    @Test
    void dadoUnEstado_cuandoSePideSuCodigo_entoncesEsElNombreEnMinusculas() {
        // Dado
        EstadoReembolso estado = EstadoReembolso.PAGO_EN_PROCESO;

        // Cuando
        String codigo = CodigoEnum.codigo(estado);

        // Entonces
        assertEquals("pago_en_proceso", codigo);
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource({"cerrado_sin_pago, CERRADO_SIN_PAGO", "CERRADO_SIN_PAGO, ", "inexistente, "})
    void dadoUnCodigo_cuandoSeBuscaElEnum_entoncesSoloCoincideElCodigoEnMinusculas(String codigo,
                                                                                   EstadoReembolso esperado) {
        // Dado: el código

        // Cuando
        Optional<EstadoReembolso> estado = CodigoEnum.buscar(EstadoReembolso.class, codigo);

        // Entonces
        assertEquals(Optional.ofNullable(esperado), estado);
    }
}
