package com.ias.prueba.domain.model.asegurado;

import static com.ias.prueba.fixtures.AseguradoBuilder.unAsegurado;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.tarifa.TipoServicio;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RN-03 (período), RN-04 (cobertura), RN-07 (saldo de deducible que nunca supera el anual), RN-12. */
class AseguradoTest {

    @ParameterizedTest(name = "consumido {0} con saldo {1}, reconocido {2} -> deducible {3}, consumido final {4}")
    @CsvSource({
            "400000, 0,      100000, 0,      400000",
            "330000, 70000,  70000,  70000,  400000",
            "330000, 70000,  950000, 70000,  400000",
            "150000, 250000, 180000, 180000, 330000",
            "0,      400000, 1,      1,      1"
    })
    void dadoUnSaldoDeDeducible_cuandoSeLiquida_entoncesElConsumidoNuncaSuperaElAnual(
            long consumido, String saldo, long reconocido, String deducible, String consumidoFinal) {
        // Dado
        Asegurado asegurado = unAsegurado().conConsumido(consumido).construir();
        assertEquals(saldo, asegurado.saldoDeducible(PeriodoVigencia.ACTUAL).toPlainString());

        // Cuando
        LiquidacionAsegurado resultado = asegurado.liquidar(PeriodoVigencia.ACTUAL, BigDecimal.valueOf(reconocido));

        // Entonces
        assertEquals(deducible, resultado.liquidacion().deducibleAplicado().toPlainString());
        assertEquals(consumidoFinal, resultado.asegurado().deducibleConsumido().toPlainString());
        assertEquals(asegurado.deducibleConsumidoAnterior(), resultado.asegurado().deducibleConsumidoAnterior());
    }

    @Test
    void dadoR202ConAnterior200000_cuandoSeLiquidaEnLaVigenciaAnterior_entoncesUsaElSaldoAnteriorYNoElActual() {
        // Dado
        Asegurado r202 = unAsegurado().conCodigo("R-202").conPlan(Plan.PLUS).conVigencia("2026-10-01", "2027-09-30")
                .conConsumido(0).conConsumidoAnterior(200000L).construir();

        // Cuando
        LiquidacionAsegurado resultado = r202.liquidar(PeriodoVigencia.ANTERIOR, new BigDecimal("220000"));

        // Entonces
        assertEquals("0", resultado.liquidacion().deducibleAplicado().toPlainString());
        assertEquals("198000", resultado.liquidacion().valorAPagar().toPlainString());
        assertEquals("0", resultado.asegurado().deducibleConsumido().toPlainString());
        assertEquals("200000", r202.saldoDeducible(PeriodoVigencia.ACTUAL).toPlainString());
    }

    @ParameterizedTest(name = "consumido {0} en esencial -> inválido")
    @CsvSource({"-1", "400001"})
    void dadoUnConsumidoFueraDelRangoDelPlan_cuandoSeConstruye_entoncesLanzaReglaNegocioConCodigoYMensaje(
            long consumido) {
        // Dado
        var builder = unAsegurado().conConsumido(consumido);

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class, builder::construir);

        // Entonces
        assertEquals("DEDUCIBLE_EXCEDIDO", ex.codigo());
        assertEquals("El deducible consumido está fuera del rango del plan", ex.getMessage());
    }

    @Test
    void dadoUnConsumidoAnteriorQueSuperaElAnualPlus_cuandoSeConstruye_entoncesLanzaReglaNegocio() {
        // Dado
        var builder = unAsegurado().conPlan(Plan.PLUS).conConsumido(0).conConsumidoAnterior(200001L);

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class, builder::construir);

        // Entonces
        assertEquals("DEDUCIBLE_EXCEDIDO", ex.codigo());
    }

    @ParameterizedTest(name = "servicio {0} -> {1}")
    @CsvSource({
            "2026-03-01, ACTUAL",
            "2027-02-28, ACTUAL",
            "2026-02-28, ANTERIOR",
            "2025-03-01, ANTERIOR",
            "2025-02-28, ",
            "2027-03-01, "
    })
    void dadoR201ConVigenciaAnterior_cuandoSeBuscaElPeriodo_entoncesRespetaLosExtremos(
            String servicio, PeriodoVigencia esperado) {
        // Dado
        Asegurado r201 = unAsegurado().construir();

        // Cuando
        Optional<PeriodoVigencia> periodo = r201.periodoDe(LocalDate.parse(servicio));

        // Entonces
        assertEquals(Optional.ofNullable(esperado), periodo);
    }

    @Test
    void dadoUnAseguradoSinVigenciaAnterior_cuandoElServicioCaeEnElAnioAnterior_entoncesNoHayPeriodo() {
        // Dado
        Asegurado asegurado = unAsegurado().sinVigenciaAnterior().construir();

        // Cuando
        Optional<PeriodoVigencia> periodo = asegurado.periodoDe(LocalDate.of(2026, 2, 28));

        // Entonces
        assertEquals(Optional.empty(), periodo);
    }

    @ParameterizedTest(name = "{0} cubre {1}: {2}")
    @CsvSource({
            "ESENCIAL, TERAPIA,               false",
            "ESENCIAL, CONSULTA_ESPECIALISTA, true",
            "ESENCIAL, LABORATORIO,           true",
            "ESENCIAL, IMAGENOLOGIA,          true",
            "PLUS,     TERAPIA,               true"
    })
    void dadoUnPlan_cuandoSePreguntaLaCobertura_entoncesSoloPlusCubreTerapia(Plan plan, TipoServicio tipo,
                                                                             boolean esperado) {
        // Dado
        Asegurado asegurado = unAsegurado().conPlan(plan).conConsumido(0).sinVigenciaAnterior().construir();

        // Cuando
        boolean cubre = asegurado.cubre(tipo);

        // Entonces
        assertEquals(esperado, cubre);
    }

    @Test
    void dadoUnaVigenciaConInicioPosteriorAlFin_cuandoSeConstruye_entoncesLanzaIllegalArgumentConMensaje() {
        // Dado
        LocalDate inicio = LocalDate.of(2026, 3, 1);

        // Cuando
        var ex = assertThrows(IllegalArgumentException.class, () -> new Vigencia(inicio, inicio.minusDays(1)));

        // Entonces
        assertEquals("El inicio de la vigencia no puede ser posterior al fin", ex.getMessage());
    }

    @Test
    void dadoLaVigenciaDeR202_cuandoSePideLaAnterior_entoncesVaDeInicioMenosUnAnioAInicioMenosUnDia() {
        // Dado
        Vigencia vigencia = new Vigencia(LocalDate.of(2026, 10, 1), LocalDate.of(2027, 9, 30));

        // Cuando
        Vigencia anterior = vigencia.anterior();

        // Entonces
        assertEquals(new Vigencia(LocalDate.of(2025, 10, 1), LocalDate.of(2026, 9, 30)), anterior);
    }

    @Test
    void dadoUnAseguradoConDocumentoYCuenta_cuandoSeConvierteATexto_entoncesNoIncluyeDatosSensibles() {
        // Dado
        Asegurado asegurado = unAsegurado().construir();

        // Cuando
        String texto = asegurado.toString();

        // Entonces
        assertEquals("Asegurado[R-201]", texto);
        assertFalse(texto.contains("1036654128"));
        assertFalse(texto.contains("4521889031"));
    }

    @Test
    void dadoElDocumentoDeR201_cuandoSeEnmascara_entoncesSoloQuedanLosUltimos4() {
        // Dado
        Documento documento = new Documento("CC", "1036654128");

        // Cuando
        String enmascarado = documento.enmascarado();

        // Entonces
        assertEquals("******4128", enmascarado);
        assertEquals("CC ******4128", documento.toString());
        assertFalse(documento.toString().contains("1036654128"));
    }

    @Test
    void dadoLaCuentaDeR201_cuandoSeEnmascara_entoncesSoloQuedanLosUltimos4() {
        // Dado
        Cuenta cuenta = new Cuenta("ahorros", "4521889031");

        // Cuando
        String enmascarado = cuenta.enmascarado();

        // Entonces
        assertEquals("******9031", enmascarado);
        assertEquals("ahorros ******9031", cuenta.toString());
    }
}
