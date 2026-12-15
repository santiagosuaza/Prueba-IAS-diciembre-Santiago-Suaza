package com.ias.prueba.domain.model.reembolso.reglas;

import static com.ias.prueba.fixtures.AseguradoBuilder.unAsegurado;
import static com.ias.prueba.fixtures.SolicitudBuilder.unaSolicitud;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.reembolso.Decision;
import com.ias.prueba.domain.model.reembolso.EstadoReembolso;
import com.ias.prueba.domain.model.reembolso.Liquidacion;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.SolicitudRadicacion;
import com.ias.prueba.fixtures.Datos41;
import com.ias.prueba.fixtures.Datos41.Radicacion41;
import com.ias.prueba.infrastructure.config.ReglasRadicacionConfig;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RF-06: reproduce los 8 reembolsos de 4.1 en el orden de la tabla y en su fecha_radicacion (ANALISIS §4.1). */
class EvaluadorRadicacionTest {

    private final EvaluadorRadicacion evaluador = new ReglasRadicacionConfig().evaluadorRadicacion();

    /** Resultado de radicar los 8 en orden: lo decidido por reembolso y el estado final de cada asegurado. */
    private record Secuencia(Map<String, RadicacionResuelta> resueltas, Map<String, Asegurado> asegurados) {
    }

    private Secuencia radicarLos8EnOrden() {
        Map<String, Asegurado> asegurados = new HashMap<>(Datos41.aseguradosIniciales());
        Map<String, RadicacionResuelta> resueltas = new HashMap<>();
        for (Radicacion41 radicacion : Datos41.reembolsos()) {
            SolicitudRadicacion solicitud = radicacion.solicitud();
            Asegurado asegurado = asegurados.get(solicitud.codigoAsegurado());
            RadicacionResuelta resuelta = evaluador.resolver(new ContextoRadicacion(solicitud,
                    "clave-" + radicacion.reembolso(), asegurado, Datos41.tarifa(solicitud.cups()),
                    radicacion.fechaRadicacion()));
            resuelta.aseguradoActualizado().ifPresent(a -> asegurados.put(a.codigo(), a));
            resueltas.put(radicacion.reembolso(), resuelta);
        }
        return new Secuencia(resueltas, asegurados);
    }

    @ParameterizedTest(name = "{0}: {1} / {2} / a pagar {6} / {7}")
    @CsvSource({
            "RE-7101, APROBADO,    cubierto,             140000, 20000,  24000,  96000,  PAGO_EN_PROCESO",
            "RE-7102, APROBADO,    cubierto,             180000, 180000, 0,      0,      CERRADO_SIN_PAGO",
            "RE-7103, APROBADO,    cubierto,             950000, 70000,  176000, 704000, PAGO_EN_PROCESO",
            "RE-7104, APROBADO,    cubierto,             280000, 0,      28000,  252000, PAGO_EN_PROCESO",
            "RE-7105, APROBADO,    cubierto,             220000, 0,      22000,  198000, PAGO_EN_PROCESO",
            "RE-7106, NEGADO,      fuera_de_plazo,       0,      0,      0,      0,      NEGADO",
            "RE-7108, NEGADO,      servicio_no_cubierto, 0,      0,      0,      0,      NEGADO"
    })
    void dadoLos8ReembolsosDe41EnOrden_cuandoSeResuelven_entoncesCadaUnoCoincideConElOraculo(
            String codigo, Decision decision, String motivo, String reconocido, String deducible, String coaseguro,
            String aPagar, EstadoReembolso estado) {
        // Dado
        Secuencia secuencia = radicarLos8EnOrden();

        // Cuando
        Reembolso reembolso = secuencia.resueltas().get(codigo).reembolso();

        // Entonces
        assertEquals(decision, reembolso.decision());
        assertEquals(motivo, reembolso.motivo());
        assertEquals(estado, reembolso.estado());
        Liquidacion liquidacion = reembolso.liquidacion().orElseThrow();
        assertEquals(List.of(reconocido, deducible, coaseguro, aPagar), List.of(
                liquidacion.valorReconocido().toPlainString(), liquidacion.deducibleAplicado().toPlainString(),
                liquidacion.coaseguro().toPlainString(), liquidacion.valorAPagar().toPlainString()));
    }

    @Test
    void dadoRe7107ConCupsFueraDelTarifario_cuandoSeResuelve_entoncesQuedaEnRevisionSinLiquidacionNiDeducible() {
        // Dado
        Secuencia secuencia = radicarLos8EnOrden();

        // Cuando
        RadicacionResuelta resuelta = secuencia.resueltas().get("RE-7107");

        // Entonces
        assertEquals(Decision.EN_REVISION, resuelta.reembolso().decision());
        assertEquals("cups_sin_tarifa", resuelta.reembolso().motivo());
        assertEquals(EstadoReembolso.EN_REVISION, resuelta.reembolso().estado());
        assertEquals(Optional.empty(), resuelta.reembolso().liquidacion());
        assertEquals(Optional.empty(), resuelta.aseguradoActualizado());
    }

    @ParameterizedTest(name = "{0}: consumido {1}, anterior {2}")
    @CsvSource({
            "R-201, 400000, 400000",
            "R-202, 0,      200000",
            "R-203, 380000, ",
            "R-204, 200000, 120000",
            "R-205, 400000, ",
            "R-206, 0,      "
    })
    void dadoLos8ReembolsosDe41_cuandoTerminaLaSecuencia_entoncesElDeducibleConsumidoFinalEsElDelOraculo(
            String asegurado, String consumido, String anterior) {
        // Dado
        Secuencia secuencia = radicarLos8EnOrden();

        // Cuando
        Asegurado finalAsegurado = secuencia.asegurados().get(asegurado);

        // Entonces
        assertEquals(consumido, finalAsegurado.deducibleConsumido().toPlainString());
        assertEquals(Optional.ofNullable(anterior),
                finalAsegurado.deducibleConsumidoAnterior().map(BigDecimal::toPlainString));
    }

    @Test
    void dadoRe7103SinElConsumoDeRe7102_cuandoSeResuelve_entoncesElDeducibleSeriaDistintoAlDelOraculo() {
        // Dado: R-201 con el consumido inicial (150.000), sin haber radicado RE-7102
        Radicacion41 re7103 = Datos41.reembolsos().get(2);
        ContextoRadicacion contexto = new ContextoRadicacion(re7103.solicitud(), "clave", unAsegurado().construir(),
                Datos41.tarifa("883512"), re7103.fechaRadicacion());

        // Cuando
        RadicacionResuelta resuelta = evaluador.resolver(contexto);

        // Entonces: 250.000 de saldo en vez de 70.000, lo que demuestra que la secuencia acumula
        assertEquals("250000", resuelta.reembolso().liquidacion().orElseThrow().deducibleAplicado().toPlainString());
        assertEquals("400000", resuelta.aseguradoActualizado().orElseThrow().deducibleConsumido().toPlainString());
    }

    @Test
    void dadoRe7105EnLaVigenciaAnterior_cuandoSeResuelve_entoncesSoloCambiaElConsumidoAnteriorYNoElActual() {
        // Dado
        Secuencia secuencia = radicarLos8EnOrden();

        // Cuando
        Asegurado r202 = secuencia.resueltas().get("RE-7105").aseguradoActualizado().orElseThrow();

        // Entonces: si se usara la vigencia actual el pago sería 18.000
        assertEquals("0", r202.deducibleConsumido().toPlainString());
        assertEquals("200000", r202.deducibleConsumidoAnterior().orElseThrow().toPlainString());
    }

    @Test
    void dadoR203SinVigenciaAnteriorYServicioAntesDelInicio_cuandoSeResuelve_entoncesNegadoFueraDeVigencia() {
        // Dado
        Asegurado r203 = Datos41.aseguradosIniciales().get("R-203");
        SolicitudRadicacion solicitud = unaSolicitud().conAsegurado("R-203").conCups("890202")
                .conFechaServicio("2026-06-10").conValorPagado(180000).construir();
        ContextoRadicacion contexto = new ContextoRadicacion(solicitud, "clave", r203, Datos41.tarifa("890202"),
                LocalDate.of(2026, 6, 20));

        // Cuando
        RadicacionResuelta resuelta = evaluador.resolver(contexto);

        // Entonces
        assertEquals(Decision.NEGADO, resuelta.reembolso().decision());
        assertEquals("fuera_de_vigencia", resuelta.reembolso().motivo());
        assertEquals(Liquidacion.cero(), resuelta.reembolso().liquidacion().orElseThrow());
        assertEquals(Optional.empty(), resuelta.aseguradoActualizado());
    }

    @Test
    void dadoFueraDePlazoYCupsSinTarifa_cuandoSeEvalua_entoncesGanaElPlazoPorElOrdenDeLasReglas() {
        // Dado
        SolicitudRadicacion solicitud = unaSolicitud().conCups("871121").conFechaServicio("2026-08-10").construir();
        ContextoRadicacion contexto = new ContextoRadicacion(solicitud, "clave", unAsegurado().construir(),
                Optional.empty(), LocalDate.of(2026, 11, 12));

        // Cuando
        var dictamen = evaluador.evaluar(contexto).orElseThrow();

        // Entonces
        assertEquals(Decision.NEGADO, dictamen.decision());
        assertEquals("fuera_de_plazo", dictamen.motivo());
    }

    @Test
    void dadoFueraDeVigenciaYCupsSinTarifa_cuandoSeEvalua_entoncesGanaLaVigenciaSobreLaTarifa() {
        // Dado
        SolicitudRadicacion solicitud = unaSolicitud().conAsegurado("R-203").conCups("871121")
                .conFechaServicio("2026-06-10").construir();
        ContextoRadicacion contexto = new ContextoRadicacion(solicitud, "clave",
                Datos41.aseguradosIniciales().get("R-203"), Optional.empty(), LocalDate.of(2026, 6, 20));

        // Cuando
        var dictamen = evaluador.evaluar(contexto).orElseThrow();

        // Entonces
        assertEquals("fuera_de_vigencia", dictamen.motivo());
    }

    @Test
    void dadoUnEvaluadorSinReglasYSinTarifa_cuandoSeResuelve_entoncesLanzaIllegalStateConMensaje() {
        // Dado
        EvaluadorRadicacion sinReglas = new EvaluadorRadicacion(List.of());
        ContextoRadicacion contexto = new ContextoRadicacion(unaSolicitud().construir(), "clave",
                unAsegurado().construir(), Optional.empty(), LocalDate.of(2026, 11, 5));

        // Cuando
        var ex = assertThrows(IllegalStateException.class, () -> sinReglas.resolver(contexto));

        // Entonces
        assertEquals("La regla de tarifa debió enviar a revisión", ex.getMessage());
    }

    @Test
    void dadoUnaSolicitudAprobable_cuandoSeResuelve_entoncesElReembolsoConservaClaveFechaYPagoPendiente() {
        // Dado
        LocalDate radicacion = LocalDate.of(2026, 11, 5);
        ContextoRadicacion contexto = new ContextoRadicacion(unaSolicitud().construir(), "clave-7103",
                unAsegurado().conConsumido(330000).construir(), Datos41.tarifa("883512"), radicacion);

        // Cuando
        Reembolso reembolso = evaluador.resolver(contexto).reembolso();

        // Entonces
        assertEquals("clave-7103", reembolso.idempotencyKey());
        assertEquals(radicacion, reembolso.fechaRadicacion());
        assertEquals(Optional.empty(), reembolso.id());
        assertTrue(!reembolso.pago().enviado() && reembolso.pago().idTransferencia().isEmpty());
    }
}
