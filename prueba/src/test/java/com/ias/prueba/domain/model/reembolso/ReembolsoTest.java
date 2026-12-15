package com.ias.prueba.domain.model.reembolso;

import static com.ias.prueba.fixtures.SolicitudBuilder.unaSolicitud;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RN-09/RN-10 (estados), S-05 (valores de negado y en revisión), ADR-016 (código) y RNF-05 (toString). */
class ReembolsoTest {

    private static final LocalDate RADICACION = LocalDate.of(2026, 11, 5);

    private static Liquidacion liquidacion(long reconocido, long deducible, long coaseguro, long aPagar) {
        return new Liquidacion(BigDecimal.valueOf(reconocido), BigDecimal.valueOf(deducible),
                BigDecimal.valueOf(coaseguro), BigDecimal.valueOf(aPagar));
    }

    private static Reembolso conId(Reembolso reembolso, long id) {
        return new Reembolso(Optional.of(id), reembolso.solicitud(), reembolso.idempotencyKey(),
                reembolso.fechaRadicacion(), reembolso.decision(), reembolso.motivo(), reembolso.liquidacion(),
                reembolso.estado(), reembolso.pago(), reembolso.version());
    }

    @ParameterizedTest(name = "a pagar {0} -> {1}")
    @CsvSource({"704000, PAGO_EN_PROCESO", "1, PAGO_EN_PROCESO", "0, CERRADO_SIN_PAGO"})
    void dadoUnaLiquidacion_cuandoSeAprueba_entoncesElEstadoDependeDelValorAPagar(long aPagar,
                                                                                    EstadoReembolso estado) {
        // Dado
        Liquidacion valores = liquidacion(aPagar, 0, 0, aPagar);

        // Cuando
        Reembolso reembolso = Reembolso.aprobado(unaSolicitud().construir(), "clave", RADICACION, valores);

        // Entonces
        assertEquals(Decision.APROBADO, reembolso.decision());
        assertEquals(Reembolso.MOTIVO_CUBIERTO, reembolso.motivo());
        assertEquals(estado, reembolso.estado());
        assertEquals(Optional.of(valores), reembolso.liquidacion());
        assertEquals(Pago.pendiente(), reembolso.pago());
    }

    @Test
    void dadoUnDictamenNegado_cuandoSeDictamina_entoncesQuedaNegadoConValoresEnCero() {
        // Dado
        Dictamen dictamen = Dictamen.negado("fuera_de_plazo");

        // Cuando
        Reembolso reembolso = Reembolso.dictaminado(unaSolicitud().construir(), "clave", RADICACION, dictamen);

        // Entonces
        assertEquals(EstadoReembolso.NEGADO, reembolso.estado());
        assertEquals("fuera_de_plazo", reembolso.motivo());
        assertEquals(Optional.of(Liquidacion.cero()), reembolso.liquidacion());
    }

    @Test
    void dadoUnDictamenEnRevision_cuandoSeDictamina_entoncesQuedaEnRevisionSinLiquidacion() {
        // Dado
        Dictamen dictamen = Dictamen.enRevision("cups_sin_tarifa");

        // Cuando
        Reembolso reembolso = Reembolso.dictaminado(unaSolicitud().construir(), "clave", RADICACION, dictamen);

        // Entonces
        assertEquals(EstadoReembolso.EN_REVISION, reembolso.estado());
        assertEquals(Decision.EN_REVISION, reembolso.decision());
        assertEquals(Optional.empty(), reembolso.liquidacion());
    }

    @Test
    void dadoUnDictamenAprobado_cuandoSeConstruye_entoncesLanzaIllegalArgumentConMensaje() {
        // Dado / Cuando
        var ex = assertThrows(IllegalArgumentException.class, () -> new Dictamen(Decision.APROBADO, "cubierto"));

        // Entonces
        assertEquals("Un dictamen solo puede negar o enviar a revisión", ex.getMessage());
    }

    @Test
    void dadoUnReembolsoGuardadoConId7103_cuandoSePideElCodigo_entoncesEsRe7103() {
        // Dado
        Reembolso reembolso = conId(Reembolso.aprobado(unaSolicitud().construir(), "clave", RADICACION,
                liquidacion(950000, 70000, 176000, 704000)), 7103L);

        // Cuando
        String codigo = reembolso.codigo();

        // Entonces
        assertEquals("RE-7103", codigo);
    }

    @Test
    void dadoUnReembolsoSinId_cuandoSePideElCodigo_entoncesLanzaIllegalState() {
        // Dado
        Reembolso nuevo = Reembolso.dictaminado(unaSolicitud().construir(), "clave", RADICACION,
                Dictamen.negado("fuera_de_plazo"));

        // Cuando
        var ex = assertThrows(IllegalStateException.class, nuevo::codigo);

        // Entonces
        assertEquals("Reembolso sin id", ex.getMessage());
    }

    @Test
    void dadoElReembolsoDeRe7103_cuandoSeComparaConElCufeEnMayusculas_entoncesEsLaMismaFactura() {
        // Dado
        Reembolso reembolso = Reembolso.dictaminado(unaSolicitud().construir(), "clave", RADICACION,
                Dictamen.enRevision("cups_sin_tarifa"));

        // Cuando / Entonces
        assertTrue(reembolso.esMismaFactura(Cufe.de("B7E05C19D4A28F60")));
        assertFalse(reembolso.esMismaFactura(Cufe.de("4fa2b9d01c7e6a33")));
        assertTrue(reembolso.perteneceA("R-201"));
        assertFalse(reembolso.perteneceA("R-202"));
    }

    @Test
    void dadoUnReembolsoConDatosSensibles_cuandoSeConvierteATexto_entoncesNoIncluyeDiagnosticoNiCufe() {
        // Dado
        Reembolso reembolso = Reembolso.aprobado(unaSolicitud().conDiagnostico("M23.2").construir(), "clave",
                RADICACION, liquidacion(950000, 70000, 176000, 704000));

        // Cuando
        String texto = reembolso.toString() + reembolso.solicitud().toString();

        // Entonces
        assertEquals("Reembolso[nuevo, APROBADO, PAGO_EN_PROCESO]", reembolso.toString());
        assertFalse(texto.contains("M23.2"));
        assertFalse(texto.contains("b7e05c19d4a28f60"));
    }

    @ParameterizedTest(name = "cantidad {0}, valor pagado {1} -> inválida")
    @CsvSource({"0, 1200000", "-1, 1200000", "1, 0", "1, -1"})
    void dadoCantidadOValorNoPositivo_cuandoSeCreaLaSolicitud_entoncesLanzaReglaNegocio(int cantidad, long pagado) {
        // Dado
        var builder = unaSolicitud().conCantidad(cantidad).conValorPagado(pagado);

        // Cuando
        var ex = assertThrows(ReglaNegocioException.class, builder::construir);

        // Entonces
        assertEquals("SOLICITUD_INVALIDA", ex.codigo());
        assertEquals("La cantidad y el valor pagado deben ser positivos", ex.getMessage());
    }

    @Test
    void dadoCantidadYValorMinimos_cuandoSeCreaLaSolicitud_entoncesSeAcepta() {
        // Dado / Cuando
        SolicitudRadicacion solicitud = unaSolicitud().conCantidad(1).conValorPagado(1).construir();

        // Entonces
        assertEquals(1, solicitud.cantidad());
        assertEquals(BigDecimal.ONE, solicitud.valorPagado());
    }

    @Test
    void dadoUnDiagnostico_cuandoSeConvierteATexto_entoncesNoRevelaElCodigo() {
        // Dado
        Diagnostico diagnostico = new Diagnostico("M54.5");

        // Cuando
        String texto = diagnostico.toString();

        // Entonces
        assertEquals("***", texto);
        assertEquals("M54.5", diagnostico.codigo());
    }
}
