package com.ias.prueba.domain.model.tarifa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RN-06: valor reconocido = min(valor pagado, tarifa × cantidad). */
class TarifaTest {

    @ParameterizedTest(name = "tarifa {0} × {1}, pagado {2} -> {3}")
    @CsvSource({
            "140000, 1, 160000,   140000",
            "180000, 1, 250000,   180000",
            "950000, 1, 1200000,  950000",
            "70000,  4, 280000,   280000",
            "220000, 1, 300000,   220000",
            "85000,  1, 85000,    85000",
            "85000,  1, 84999.5,  85000",
            "85000,  2, 100000,   100000"
    })
    void dadoTarifaCantidadYPagado_cuandoSeCalculaElReconocido_entoncesEsElMenorAlPeso(
            BigDecimal tarifaUnidad, int cantidad, BigDecimal pagado, String esperado) {
        // Dado
        Tarifa tarifa = new Tarifa("890302", "Consulta", TipoServicio.CONSULTA_ESPECIALISTA, tarifaUnidad);

        // Cuando
        BigDecimal reconocido = tarifa.valorReconocido(pagado, cantidad);

        // Entonces
        assertEquals(esperado, reconocido.toPlainString());
    }

    @ParameterizedTest(name = "tarifa {0} -> inválida")
    @CsvSource({"0", "-1"})
    void dadoUnaTarifaNoPositiva_cuandoSeConstruye_entoncesLanzaReglaNegocioConCodigoYMensaje(BigDecimal valor) {
        // Dado: el valor

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class,
                () -> new Tarifa("931000", "Terapia", TipoServicio.TERAPIA, valor));

        // Entonces
        assertEquals("TARIFA_INVALIDA", ex.codigo());
        assertEquals("La tarifa por unidad debe ser mayor que cero", ex.getMessage());
    }
}
