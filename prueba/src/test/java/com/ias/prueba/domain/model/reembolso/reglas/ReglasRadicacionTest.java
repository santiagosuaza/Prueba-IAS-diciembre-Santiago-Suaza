package com.ias.prueba.domain.model.reembolso.reglas;

import static com.ias.prueba.fixtures.AseguradoBuilder.unAsegurado;
import static com.ias.prueba.fixtures.SolicitudBuilder.unaSolicitud;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.asegurado.Plan;
import com.ias.prueba.domain.model.reembolso.Dictamen;
import com.ias.prueba.domain.model.tarifa.Tarifa;
import com.ias.prueba.fixtures.Datos41;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RN-02 a RN-05: cada regla por separado, con sus bordes. */
class ReglasRadicacionTest {

    private static ContextoRadicacion contexto(Asegurado asegurado, String servicio, String radicado,
                                               Optional<Tarifa> tarifa) {
        return new ContextoRadicacion(unaSolicitud().conAsegurado(asegurado.codigo()).conFechaServicio(servicio)
                .construir(), "clave", asegurado, tarifa, LocalDate.parse(radicado));
    }

    private static Optional<String> motivo(Optional<Dictamen> dictamen) {
        return dictamen.map(Dictamen::motivo);
    }

    @ParameterizedTest(name = "servicio {0}, radicado {1} ({2} días) -> {3}")
    @CsvSource({
            "2026-08-10, 2026-08-10, 0,  ",
            "2026-08-10, 2026-11-07, 89, ",
            "2026-08-10, 2026-11-08, 90, ",
            "2026-08-10, 2026-11-09, 91, fuera_de_plazo",
            "2026-08-10, 2026-11-12, 94, fuera_de_plazo"
    })
    void dadoDiasEntreServicioYRadicacion_cuandoSeEvaluaElPlazo_entoncesElDia90PasaYEl91SeNiega(
            String servicio, String radicado, int dias, String motivoEsperado) {
        // Dado
        ContextoRadicacion contexto = contexto(unAsegurado().construir(), servicio, radicado, Optional.empty());

        // Cuando
        Optional<Dictamen> dictamen = new ReglaPlazo().evaluar(contexto);

        // Entonces
        assertEquals(Optional.ofNullable(motivoEsperado), motivo(dictamen));
    }

    @ParameterizedTest(name = "R-202 servicio {0} -> {1}")
    @CsvSource({
            "2026-10-01, ",
            "2027-09-30, ",
            "2025-10-01, ",
            "2026-09-30, ",
            "2025-09-30, fuera_de_vigencia",
            "2027-10-01, fuera_de_vigencia"
    })
    void dadoR202ConVigenciaAnterior_cuandoSeEvaluaLaVigencia_entoncesLosExtremosSonInclusivos(
            String servicio, String motivoEsperado) {
        // Dado
        ContextoRadicacion contexto = contexto(Datos41.aseguradosIniciales().get("R-202"), servicio, servicio,
                Optional.empty());

        // Cuando
        Optional<Dictamen> dictamen = new ReglaVigencia().evaluar(contexto);

        // Entonces
        assertEquals(Optional.ofNullable(motivoEsperado), motivo(dictamen));
    }

    @ParameterizedTest(name = "R-203 sin anterior, servicio {0} -> {1}")
    @CsvSource({
            "2026-06-15, ",
            "2026-06-14, fuera_de_vigencia",
            "2026-06-10, fuera_de_vigencia"
    })
    void dadoR203SinVigenciaAnterior_cuandoSeEvaluaLaVigencia_entoncesAntesDelInicioSeNiega(
            String servicio, String motivoEsperado) {
        // Dado
        ContextoRadicacion contexto = contexto(Datos41.aseguradosIniciales().get("R-203"), servicio, servicio,
                Optional.empty());

        // Cuando
        Optional<Dictamen> dictamen = new ReglaVigencia().evaluar(contexto);

        // Entonces
        assertEquals(Optional.ofNullable(motivoEsperado), motivo(dictamen));
    }

    @ParameterizedTest(name = "CUPS {0} -> {1}")
    @CsvSource({
            "871121, cups_sin_tarifa",
            "890202, "
    })
    void dadoUnCups_cuandoSeEvaluaLaTarifa_entoncesSinTarifaQuedaEnRevision(String cups, String motivoEsperado) {
        // Dado
        ContextoRadicacion contexto = contexto(unAsegurado().construir(), "2026-10-20", "2026-11-03",
                Datos41.tarifa(cups));

        // Cuando
        Optional<Dictamen> dictamen = new ReglaTarifa().evaluar(contexto);

        // Entonces
        assertEquals(Optional.ofNullable(motivoEsperado), motivo(dictamen));
        dictamen.ifPresent(d -> assertEquals(Optional.empty(), d.liquidacion()));
    }

    @ParameterizedTest(name = "{0} con CUPS {1} -> {2}")
    @CsvSource({
            "ESENCIAL, 931000, servicio_no_cubierto",
            "ESENCIAL, 890202, ",
            "ESENCIAL, 903895, ",
            "ESENCIAL, 883512, ",
            "PLUS,     931000, ",
            "ESENCIAL, 871121, "
    })
    void dadoUnPlanYUnCups_cuandoSeEvaluaLaCobertura_entoncesSoloPlusCubreTerapia(
            Plan plan, String cups, String motivoEsperado) {
        // Dado
        ContextoRadicacion contexto = contexto(unAsegurado().conPlan(plan).conConsumido(0).sinVigenciaAnterior().construir(),
                "2026-10-20", "2026-11-03", Datos41.tarifa(cups));

        // Cuando
        Optional<Dictamen> dictamen = new ReglaCoberturaPlan().evaluar(contexto);

        // Entonces
        assertEquals(Optional.ofNullable(motivoEsperado), motivo(dictamen));
    }
}
