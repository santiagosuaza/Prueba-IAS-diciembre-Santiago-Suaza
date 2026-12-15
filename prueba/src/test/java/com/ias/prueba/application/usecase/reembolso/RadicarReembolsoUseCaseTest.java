package com.ias.prueba.application.usecase.reembolso;

import static com.ias.prueba.fixtures.AseguradoBuilder.unAsegurado;
import static com.ias.prueba.fixtures.ReembolsoBuilder.conIdAsignado;
import static com.ias.prueba.fixtures.ReembolsoBuilder.unReembolso;
import static com.ias.prueba.fixtures.SolicitudBuilder.unaSolicitud;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ias.prueba.domain.exception.AccesoDenegadoException;
import com.ias.prueba.domain.exception.ConflictoException;
import com.ias.prueba.domain.exception.FacturaRepetidaException;
import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.asegurado.Plan;
import com.ias.prueba.domain.model.asegurado.gateways.AseguradoRepository;
import com.ias.prueba.domain.model.reembolso.Decision;
import com.ias.prueba.domain.model.reembolso.EstadoReembolso;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.SolicitudRadicacion;
import com.ias.prueba.domain.model.reembolso.gateways.ReembolsoRepository;
import com.ias.prueba.domain.model.tarifa.Tarifa;
import com.ias.prueba.domain.model.tarifa.gateways.TarifaRepository;
import com.ias.prueba.domain.model.usuario.Usuario;
import com.ias.prueba.fixtures.Datos41;
import com.ias.prueba.infrastructure.config.ReglasRadicacionConfig;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** T-04 / RF-01: radicación con RN-01 (CUFE único), RN-11 (asegurado propio) y RN-14 (idempotencia). */
@ExtendWith(MockitoExtension.class)
class RadicarReembolsoUseCaseTest {

    private static final String CLAVE = "clave-7102";
    private static final Usuario R201 = Usuario.desdeEncabezado("asegurado:R-201");

    @Mock
    private AseguradoRepository asegurados;
    @Mock
    private TarifaRepository tarifas;
    @Mock
    private ReembolsoRepository reembolsos;

    private RadicarReembolsoUseCase useCase;

    /** Factura de RE-7102 de 4.1: R-201, consulta 890202, 250.000. */
    private final SolicitudRadicacion re7102 = Datos41.reembolsos().get(1).solicitud();

    @BeforeEach
    void configurar() {
        Clock radicadoEl13DeNoviembre = Clock.fixed(Instant.parse("2026-11-13T15:00:00Z"), ZoneOffset.UTC);
        useCase = new RadicarReembolsoUseCase(asegurados, tarifas, reembolsos,
                new ReglasRadicacionConfig().evaluadorRadicacion(), radicadoEl13DeNoviembre);
    }

    @Test
    void dadoAseguradoQueRadicaParaOtro_cuandoSeRadica_entoncesAccesoDenegadoSinTocarRepositorios() {
        // Dado
        Usuario r202 = Usuario.desdeEncabezado("asegurado:R-202");

        // Cuando
        Mono<ResultadoRadicacion> resultado = useCase.ejecutar(r202, re7102, CLAVE);

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof AccesoDenegadoException a && "ACCESO_DENEGADO".equals(a.codigo()))
                .verify();
        verifyNoInteractions(asegurados, tarifas, reembolsos);
    }

    @Test
    void dadoAseguradoInexistente_cuandoSeRadica_entoncesNoEncontradoAseguradoSinGuardar() {
        // Dado
        when(asegurados.buscarParaActualizar("R-201")).thenReturn(Mono.empty());

        // Cuando
        Mono<ResultadoRadicacion> resultado = useCase.ejecutar(R201, re7102, CLAVE);

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof NoEncontradoException n
                        && "ASEGURADO_NO_ENCONTRADO".equals(n.codigo()))
                .verify();
        verify(reembolsos, never()).guardar(any());
    }

    @Test
    void dadoMismaClaveYMismoCufe_cuandoSeReenvia_entoncesDevuelveElExistenteNoNuevoSinGuardar() {
        // Dado
        Reembolso existente = unReembolso().conId(7102L).conSolicitud(re7102).conLiquidacion(180000, 180000, 0, 0)
                .construir();
        when(asegurados.buscarParaActualizar("R-201")).thenReturn(Mono.just(unAsegurado().construir()));
        when(reembolsos.buscarPorIdempotencia("R-201", CLAVE)).thenReturn(Mono.just(existente));

        // Cuando
        Mono<ResultadoRadicacion> resultado = useCase.ejecutar(R201, re7102, CLAVE);

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(r -> {
                    assertFalse(r.nuevo());
                    assertEquals("RE-7102", r.reembolso().codigo());
                })
                .verifyComplete();
        verify(reembolsos, never()).guardar(any());
        verify(asegurados, never()).actualizarDeducible(any());
    }

    @Test
    void dadoMismaClaveConOtroCufe_cuandoSeReenvia_entoncesConflictoIdempotencyKeyReutilizada() {
        // Dado
        Reembolso otraFactura = unReembolso().construir();
        when(asegurados.buscarParaActualizar("R-201")).thenReturn(Mono.just(unAsegurado().construir()));
        when(reembolsos.buscarPorIdempotencia("R-201", CLAVE)).thenReturn(Mono.just(otraFactura));

        // Cuando
        Mono<ResultadoRadicacion> resultado = useCase.ejecutar(R201, re7102, CLAVE);

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof ConflictoException c
                        && "IDEMPOTENCY_KEY_REUTILIZADA".equals(c.codigo())
                        && "La Idempotency-Key ya se usó con otra factura".equals(c.getMessage()))
                .verify();
        verify(reembolsos, never()).guardar(any());
    }

    @Test
    void dadoCufeYaRadicado_cuandoSeRadica_entoncesFacturaRepetidaConElReembolsoExistente() {
        // Dado
        SolicitudRadicacion re7103 = unaSolicitud().construir();
        when(asegurados.buscarParaActualizar("R-201")).thenReturn(Mono.just(unAsegurado().construir()));
        when(reembolsos.buscarPorIdempotencia("R-201", CLAVE)).thenReturn(Mono.empty());
        when(reembolsos.buscarPorCufe(re7103.cufe())).thenReturn(Mono.just(unReembolso().construir()));

        // Cuando
        Mono<ResultadoRadicacion> resultado = useCase.ejecutar(R201, re7103, CLAVE);

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof FacturaRepetidaException f
                        && "RE-7103".equals(f.reembolsoExistente()) && "FACTURA_REPETIDA".equals(f.codigo()))
                .verify();
        verify(reembolsos, never()).guardar(any());
        verify(asegurados, never()).actualizarDeducible(any());
    }

    @Test
    void dadoFacturaAprobable_cuandoSeRadica_entoncesActualizaDeducibleAntesDeGuardarYEsNuevo() {
        // Dado: R-201 con 150.000 consumidos; RE-7102 reconoce 180.000, todo al deducible
        prepararFacturaNueva(unAsegurado().construir(), Datos41.tarifa("890202"));
        when(asegurados.actualizarDeducible(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // Cuando
        Mono<ResultadoRadicacion> resultado = useCase.ejecutar(R201, re7102, CLAVE);

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(r -> {
                    assertTrue(r.nuevo());
                    assertEquals(Decision.APROBADO, r.reembolso().decision());
                    assertEquals(EstadoReembolso.CERRADO_SIN_PAGO, r.reembolso().estado());
                    assertEquals(new BigDecimal("180000"), r.reembolso().liquidacion().orElseThrow().deducibleAplicado());
                })
                .verifyComplete();
        ArgumentCaptor<Asegurado> actualizado = ArgumentCaptor.forClass(Asegurado.class);
        var orden = inOrder(asegurados, reembolsos);
        orden.verify(asegurados).actualizarDeducible(actualizado.capture());
        orden.verify(reembolsos).guardar(any());
        assertEquals(new BigDecimal("330000"), actualizado.getValue().deducibleConsumido());
    }

    @Test
    void dadoCupsSinTarifa_cuandoSeRadica_entoncesEnRevisionCupsSinTarifaSinActualizarDeducible() {
        // Dado: R-206 plus radica RE-7107 (CUPS 871121 fuera del tarifario)
        SolicitudRadicacion re7107 = Datos41.reembolsos().get(6).solicitud();
        Asegurado r206 = unAsegurado().conCodigo("R-206").conPlan(Plan.PLUS).conVigencia("2026-09-01", "2027-08-31")
                .conConsumido(0).sinVigenciaAnterior().construir();
        when(asegurados.buscarParaActualizar("R-206")).thenReturn(Mono.just(r206));
        when(reembolsos.buscarPorIdempotencia("R-206", CLAVE)).thenReturn(Mono.empty());
        when(reembolsos.buscarPorCufe(re7107.cufe())).thenReturn(Mono.empty());
        when(tarifas.buscarPorCups("871121")).thenReturn(Mono.empty());
        when(reembolsos.guardar(any())).thenAnswer(inv -> Mono.just(conIdAsignado(inv.getArgument(0), 7107L)));

        // Cuando
        Mono<ResultadoRadicacion> resultado = useCase.ejecutar(Usuario.desdeEncabezado("asegurado:R-206"), re7107, CLAVE);

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(r -> {
                    assertEquals(EstadoReembolso.EN_REVISION, r.reembolso().estado());
                    assertEquals("cups_sin_tarifa", r.reembolso().motivo());
                    assertEquals(Optional.empty(), r.reembolso().liquidacion());
                })
                .verifyComplete();
        verify(asegurados, never()).actualizarDeducible(any());
    }

    @Test
    void dadoFacturaFueraDePlazo_cuandoSeRadica_entoncesNegadoSinActualizarDeducible() {
        // Dado: servicio de hace más de 90 días respecto al 2026-11-13
        SolicitudRadicacion vieja = unaSolicitud().conCufe("aaaabbbbccccdddd").conCups("890202")
                .conFechaServicio("2026-08-01").conFechaFactura("2026-08-01").conValorPagado(100000).construir();
        prepararFacturaNueva(unAsegurado().construir(), Datos41.tarifa("890202"));

        // Cuando
        Mono<ResultadoRadicacion> resultado = useCase.ejecutar(R201, vieja, CLAVE);

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(r -> {
                    assertEquals(EstadoReembolso.NEGADO, r.reembolso().estado());
                    assertEquals("fuera_de_plazo", r.reembolso().motivo());
                })
                .verifyComplete();
        verify(asegurados, never()).actualizarDeducible(any());
    }

    private void prepararFacturaNueva(Asegurado asegurado, Optional<Tarifa> tarifa) {
        when(asegurados.buscarParaActualizar(asegurado.codigo())).thenReturn(Mono.just(asegurado));
        when(reembolsos.buscarPorIdempotencia(asegurado.codigo(), CLAVE)).thenReturn(Mono.empty());
        when(reembolsos.buscarPorCufe(any())).thenReturn(Mono.empty());
        when(tarifas.buscarPorCups(any())).thenReturn(Mono.justOrEmpty(tarifa));
        when(reembolsos.guardar(any())).thenAnswer(inv -> Mono.just(conIdAsignado(inv.getArgument(0), 7102L)));
    }
}
