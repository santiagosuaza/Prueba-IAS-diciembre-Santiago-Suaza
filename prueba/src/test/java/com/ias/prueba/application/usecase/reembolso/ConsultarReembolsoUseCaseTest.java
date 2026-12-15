package com.ias.prueba.application.usecase.reembolso;

import static com.ias.prueba.fixtures.AseguradoBuilder.unAsegurado;
import static com.ias.prueba.fixtures.ReembolsoBuilder.unReembolso;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.model.asegurado.gateways.AseguradoRepository;
import com.ias.prueba.domain.model.reembolso.gateways.ReembolsoRepository;
import com.ias.prueba.domain.model.usuario.Usuario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** T-05 / RF-02: RN-11 (ajeno → 404) y RN-12 (diagnóstico solo para auditor y dueño). */
@ExtendWith(MockitoExtension.class)
class ConsultarReembolsoUseCaseTest {

    @Mock
    private ReembolsoRepository reembolsos;
    @Mock
    private AseguradoRepository asegurados;
    @InjectMocks
    private ConsultarReembolsoUseCase useCase;

    @ParameterizedTest(name = "{0} ve diagnóstico = {1}")
    @CsvSource({"auditor:A-01, true", "asegurado:R-201, true", "operaciones:OP-01, false"})
    void dadoReembolsoDeR201_cuandoLoConsultaUnRol_entoncesVeDiagnosticoSegunRN12(String encabezado, boolean ve) {
        // Dado
        when(reembolsos.buscarPorId(7103L)).thenReturn(Mono.just(unReembolso().construir()));
        when(asegurados.buscar("R-201")).thenReturn(Mono.just(unAsegurado().construir()));

        // Cuando
        Mono<DetalleReembolso> detalle = useCase.ejecutar(Usuario.desdeEncabezado(encabezado), 7103L);

        // Entonces
        StepVerifier.create(detalle)
                .assertNext(d -> {
                    assertEquals("RE-7103", d.reembolso().codigo());
                    assertEquals("R-201", d.asegurado().codigo());
                    assertEquals(ve, d.verDiagnostico());
                })
                .verifyComplete();
    }

    @Test
    void dadoReembolsoDeOtroAsegurado_cuandoLoConsultaR202_entoncesNoEncontradoSinLeerAsegurado() {
        // Dado
        when(reembolsos.buscarPorId(7103L)).thenReturn(Mono.just(unReembolso().construir()));

        // Cuando
        Mono<DetalleReembolso> detalle = useCase.ejecutar(Usuario.desdeEncabezado("asegurado:R-202"), 7103L);

        // Entonces
        StepVerifier.create(detalle)
                .expectErrorMatches(e -> e instanceof NoEncontradoException n
                        && "REEMBOLSO_NO_ENCONTRADO".equals(n.codigo()) && "El reembolso no existe".equals(n.getMessage()))
                .verify();
        verify(asegurados, never()).buscar(any());
    }

    @Test
    void dadoIdInexistente_cuandoSeConsulta_entoncesNoEncontradoReembolso() {
        // Dado
        when(reembolsos.buscarPorId(9999L)).thenReturn(Mono.empty());

        // Cuando
        Mono<DetalleReembolso> detalle = useCase.ejecutar(Usuario.desdeEncabezado("auditor:A-01"), 9999L);

        // Entonces
        StepVerifier.create(detalle)
                .expectErrorMatches(e -> e instanceof NoEncontradoException n
                        && "REEMBOLSO_NO_ENCONTRADO".equals(n.codigo()))
                .verify();
        verify(asegurados, never()).buscar(any());
    }

    @Test
    void dadoAseguradoBorrado_cuandoSeConsulta_entoncesNoEncontradoAsegurado() {
        // Dado
        when(reembolsos.buscarPorId(7103L)).thenReturn(Mono.just(unReembolso().construir()));
        when(asegurados.buscar("R-201")).thenReturn(Mono.empty());

        // Cuando
        Mono<DetalleReembolso> detalle = useCase.ejecutar(Usuario.desdeEncabezado("auditor:A-01"), 7103L);

        // Entonces
        StepVerifier.create(detalle)
                .expectErrorMatches(e -> e instanceof NoEncontradoException n
                        && "ASEGURADO_NO_ENCONTRADO".equals(n.codigo()))
                .verify();
    }
}
