package com.ias.prueba.domain.model.reembolso;

import static com.ias.prueba.fixtures.AseguradoBuilder.unAsegurado;
import static com.ias.prueba.fixtures.ReembolsoBuilder.re7107EnRevision;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.asegurado.Plan;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** T-06 / RN-13: reglas de la resolución del auditor sobre RE-7107 (pagado 180.000). */
class ResolucionRevisionTest {

    private final Reembolso re7107 = re7107EnRevision().construir();

    private static Asegurado r206ConVigencia(String inicio, String fin) {
        return unAsegurado().conCodigo("R-206").conPlan(Plan.PLUS).conVigencia(inicio, fin)
                .conConsumido(0).sinVigenciaAnterior().construir();
    }

    private static ResolucionRevision aprobar(String valor) {
        return new ResolucionRevision(DecisionRevision.APROBAR,
                Optional.ofNullable(valor).map(BigDecimal::new), "motivo");
    }

    @ParameterizedTest(name = "valor reconocido {0} → 422")
    @CsvSource(value = {"180001", "200000", "NULO"}, nullValues = "NULO")
    void dadoValorInvalidoOAusente_cuandoSeAprueba_entoncesValorReconocidoInvalido(String valor) {
        // Dado
        Asegurado r206 = r206ConVigencia("2026-09-01", "2027-08-31");

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class, () -> re7107.resolverRevision(aprobar(valor), r206));

        // Entonces
        assertEquals("VALOR_RECONOCIDO_INVALIDO", ex.codigo());
        assertEquals("Al aprobar, el valor reconocido es obligatorio y no puede superar el valor pagado",
                ex.getMessage());
    }

    @Test
    void dadoValorIgualAlPagado_cuandoSeAprueba_entoncesAceptaElLimiteExacto() {
        // Dado: límite exacto, 180.000 = valor pagado
        Asegurado r206 = r206ConVigencia("2026-09-01", "2027-08-31");

        // Cuando
        RevisionResuelta resuelta = re7107.resolverRevision(aprobar("180000"), r206);

        // Entonces: deducible plus 200.000 → todo va al deducible
        assertEquals(new BigDecimal("180000"), resuelta.reembolso().liquidacion().orElseThrow().deducibleAplicado());
        assertEquals(new BigDecimal("180000"), resuelta.aseguradoActualizado().orElseThrow().deducibleConsumido());
    }

    @Test
    void dadoServicioFueraDeTodaVigencia_cuandoSeAprueba_entoncesFueraDeVigencia() {
        // Dado: la vigencia del asegurado empieza después del servicio (2026-11-08) y no hay anterior
        Asegurado sinVigencia = r206ConVigencia("2027-01-01", "2027-12-31");

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class,
                () -> re7107.resolverRevision(aprobar("150000"), sinVigencia));

        // Entonces
        assertEquals("FUERA_DE_VIGENCIA", ex.codigo());
        assertEquals("El servicio ya no cae en una vigencia del asegurado", ex.getMessage());
    }

    @ParameterizedTest(name = "a pagar {0} → {1}")
    @CsvSource({"0, CERRADO_SIN_PAGO", "1, PAGO_EN_PROCESO", "704000, PAGO_EN_PROCESO"})
    void dadoValorAPagar_cuandoSeAprueba_entoncesEstadoSegunRN10(long aPagar, EstadoReembolso esperado) {
        // Dado
        var liquidacion = new Liquidacion(BigDecimal.valueOf(aPagar), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.valueOf(aPagar));

        // Cuando
        EstadoReembolso estado = liquidacion.estadoAprobado();

        // Entonces
        assertEquals(esperado, estado);
    }
}
