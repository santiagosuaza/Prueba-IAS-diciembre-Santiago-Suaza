package com.ias.prueba.application.usecase.solicitud;

import static com.ias.prueba.fixtures.DatosPrueba.BOGOTA;
import static com.ias.prueba.fixtures.DatosPrueba.analistaAg12;
import static com.ias.prueba.fixtures.DatosPrueba.solicitudAnexoC;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.model.analista.Analista;
import com.ias.prueba.domain.model.solicitud.EstadoSolicitud;
import com.ias.prueba.domain.model.solicitud.Solicitud;
import com.ias.prueba.domain.model.solicitud.SolicitudId;
import com.ias.prueba.domain.model.solicitud.gateways.SolicitudRepositoryPort;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** RF-02, RN-10, RN-11 (Gherkin 4): consulta aislada por agencia y estado calculado al leer. */
@ExtendWith(MockitoExtension.class)
class ConsultarSolicitudUseCaseTest {

    private static final String ID = "SOL-26-003989";
    private static final Analista ANALISTA_AG07 = new Analista("p.vargas", "AG-07");

    @Mock
    private SolicitudRepositoryPort solicitudes;

    @Test
    void dadoSolicitudDeAg12VencidaEl11_cuandoAg12LaConsultaEl14_entoncesVencidaConHoraBogota() {
        // Dado
        when(solicitudes.buscarPorIdYAgencia(ID, "AG-12")).thenReturn(Mono.just(solicitudQueVence(2026, 12, 11)));

        // Cuando
        Mono<SolicitudConsultada> resultado = casoDeUsoEl(LocalDate.of(2026, 12, 14)).ejecutar(ID, analistaAg12());

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(consultada -> {
                    assertEquals(EstadoSolicitud.VENCIDA, consultada.estado());
                    assertEquals(ID, consultada.solicitud().id().valor());
                    assertEquals(OffsetDateTime.of(2026, 12, 11, 10, 0, 0, 0, ZoneOffset.ofHours(-5)),
                            consultada.radicadaLocal());
                })
                .verifyComplete();
        verify(solicitudes).buscarPorIdYAgencia(ID, "AG-12");
    }

    @ParameterizedTest(name = "consultada el {0} con vence 2026-12-21 -> {1}")
    @CsvSource({"2026-12-20, VIGENTE", "2026-12-21, VIGENTE", "2026-12-22, VENCIDA"})
    void dadoSolicitudQueVenceEl21_cuandoSeConsultaEnElBorde_entoncesEstadoCalculadoAlLeer(
            LocalDate hoy, EstadoSolicitud esperado) {
        // Dado
        when(solicitudes.buscarPorIdYAgencia(ID, "AG-12")).thenReturn(Mono.just(solicitudQueVence(2026, 12, 21)));

        // Cuando
        Mono<SolicitudConsultada> resultado = casoDeUsoEl(hoy).ejecutar(ID, analistaAg12());

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(consultada -> assertEquals(esperado, consultada.estado()))
                .verifyComplete();
    }

    @Test
    void dadoSolicitudDeAg12_cuandoAg07LaConsulta_entoncesPuertoConAg07YNoEncontrada() {
        // Dado (Gherkin 4): la consulta filtra por agencia, así que el puerto no la encuentra
        when(solicitudes.buscarPorIdYAgencia(ID, "AG-07")).thenReturn(Mono.empty());

        // Cuando
        Mono<SolicitudConsultada> resultado = casoDeUsoEl(LocalDate.of(2026, 12, 14)).ejecutar(ID, ANALISTA_AG07);

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof NoEncontradoException
                        && e.getMessage().equals("Solicitud no encontrada"))
                .verify();
        verify(solicitudes).buscarPorIdYAgencia(ID, "AG-07");
    }

    @Test
    void dadoPuertoDefectuosoQueDevuelveSolicitudDeAg12_cuandoAg07LaConsulta_entoncesDominioLaDescarta() {
        // Dado (Gherkin 4, defensa en profundidad): el adaptador ignora la agencia, como la caché del incidente
        when(solicitudes.buscarPorIdYAgencia(ID, "AG-07")).thenReturn(Mono.just(solicitudQueVence(2026, 12, 21)));

        // Cuando
        Mono<SolicitudConsultada> resultado = casoDeUsoEl(LocalDate.of(2026, 12, 14)).ejecutar(ID, ANALISTA_AG07);

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof NoEncontradoException
                        && e.getMessage().equals("Solicitud no encontrada"))
                .verify();
    }

    @Test
    void dadoIdInexistente_cuandoAg12LoConsulta_entoncesMismoNoEncontrado() {
        // Dado
        when(solicitudes.buscarPorIdYAgencia("abc", "AG-12")).thenReturn(Mono.empty());

        // Cuando
        Mono<SolicitudConsultada> resultado = casoDeUsoEl(LocalDate.of(2026, 12, 14)).ejecutar("abc", analistaAg12());

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof NoEncontradoException
                        && e.getMessage().equals("Solicitud no encontrada"))
                .verify();
    }

    private ConsultarSolicitudUseCase casoDeUsoEl(LocalDate hoy) {
        Clock reloj = Clock.fixed(hoy.atTime(10, 0).atZone(BOGOTA).toInstant(), BOGOTA);
        return new ConsultarSolicitudUseCase(solicitudes, reloj);
    }

    private static Solicitud solicitudQueVence(int anio, int mes, int dia) {
        Solicitud base = solicitudAnexoC(ID);
        return new Solicitud(new SolicitudId(ID), base.asociado(), base.analista(), base.monto(), base.plazoMeses(),
                base.oferta(), base.radicada(), LocalDate.of(anio, mes, dia));
    }
}
