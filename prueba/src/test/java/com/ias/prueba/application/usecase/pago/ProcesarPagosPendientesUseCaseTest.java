package com.ias.prueba.application.usecase.pago;

import static com.ias.prueba.fixtures.AseguradoBuilder.unAsegurado;
import static com.ias.prueba.fixtures.ReembolsoBuilder.unReembolso;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ias.prueba.domain.exception.ConflictoException;
import com.ias.prueba.domain.model.asegurado.gateways.AseguradoRepository;
import com.ias.prueba.domain.model.pago.EstadoTransferencia;
import com.ias.prueba.domain.model.pago.PasarelaNoDisponibleException;
import com.ias.prueba.domain.model.pago.ResultadoEnvio;
import com.ias.prueba.domain.model.pago.TipoResultadoEnvio;
import com.ias.prueba.domain.model.pago.Transferencia;
import com.ias.prueba.domain.model.pago.TransferenciaConsultada;
import com.ias.prueba.domain.model.pago.gateways.BancoPagosGateway;
import com.ias.prueba.domain.model.reembolso.EstadoReembolso;
import com.ias.prueba.domain.model.reembolso.Pago;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.gateways.ReembolsoRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** T-07 / RF-07, RF-08, RN-15, RN-16, RN-17: envío, reintento con la misma referencia y conciliación. */
@ExtendWith(MockitoExtension.class)
class ProcesarPagosPendientesUseCaseTest {

    private static final int LOTE = 20;

    @Mock
    private ReembolsoRepository reembolsos;
    @Mock
    private AseguradoRepository asegurados;
    @Mock
    private BancoPagosGateway banco;

    private ProcesarPagosPendientesUseCase useCase;

    @BeforeEach
    void crearCasoDeUso() {
        useCase = new ProcesarPagosPendientesUseCase(reembolsos, asegurados, banco,
                new ParametrosPagos(LOTE, Duration.ZERO));
    }

    private void pendientes(Reembolso... lista) {
        when(reembolsos.buscarPagosPendientes(LOTE)).thenReturn(Flux.fromArray(lista));
    }

    private void titularR201() {
        when(asegurados.buscar("R-201")).thenReturn(Mono.just(unAsegurado().construir()));
    }

    private void guardarDevuelveLoRecibido() {
        when(reembolsos.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    }

    private Reembolso guardado() {
        ArgumentCaptor<Reembolso> captor = ArgumentCaptor.forClass(Reembolso.class);
        verify(reembolsos).guardar(captor.capture());
        return captor.getValue();
    }

    private void ejecutarYEsperar(long procesados) {
        StepVerifier.create(useCase.ejecutar())
                .assertNext(cantidad -> assertEquals(procesados, cantidad))
                .verifyComplete();
    }

    @Test
    void dadoRe7103NoEnviadoYBancoAcepta_cuandoSeProcesa_entoncesQuedaEnviadoConIdYSigueEnPagoEnProceso() {
        // Dado
        pendientes(unReembolso().construir());
        titularR201();
        when(banco.enviar(any())).thenReturn(Mono.just(ResultadoEnvio.aceptada("T-1")));
        guardarDevuelveLoRecibido();

        // Cuando
        ejecutarYEsperar(1);

        // Entonces
        Reembolso r = guardado();
        assertEquals(new Pago(true, Optional.of("T-1"), Optional.empty()), r.pago());
        assertEquals(EstadoReembolso.PAGO_EN_PROCESO, r.estado());
    }

    @Test
    void dadoRe7103_cuandoSeEnviaDosVeces_entoncesLaReferenciaEsRE7103EnAmbosIntentos() {
        // Dado
        when(reembolsos.buscarPagosPendientes(LOTE)).thenReturn(Flux.just(unReembolso().construir()));
        titularR201();
        when(banco.enviar(any())).thenReturn(Mono.error(new PasarelaNoDisponibleException("HTTP 503")));

        // Cuando
        ejecutarYEsperar(0);
        ejecutarYEsperar(0);

        // Entonces
        ArgumentCaptor<Transferencia> captor = ArgumentCaptor.forClass(Transferencia.class);
        verify(banco, times(2)).enviar(captor.capture());
        List<Transferencia> enviadas = captor.getAllValues();
        assertEquals("RE7103", enviadas.get(0).referenciaCliente());
        assertEquals("RE7103", enviadas.get(1).referenciaCliente());
        assertEquals(new BigDecimal("704000"), enviadas.get(0).valor());
        assertEquals("4521889031", enviadas.get(0).cuentaDestino().numero());
    }

    @Test
    void dadoBancoNoDisponible_cuandoSeProcesa_entoncesNoGuardaYCompletaSinError() {
        // Dado
        pendientes(unReembolso().construir());
        titularR201();
        when(banco.enviar(any())).thenReturn(Mono.error(new PasarelaNoDisponibleException("timeout")));

        // Cuando
        ejecutarYEsperar(0);

        // Entonces
        verify(reembolsos, never()).guardar(any());
    }

    @Test
    void dadoReferenciaRepetida_cuandoSeProcesa_entoncesQuedaEnviadoSinIdYEnPagoEnProceso() {
        // Dado
        pendientes(unReembolso().construir());
        titularR201();
        when(banco.enviar(any())).thenReturn(Mono.just(ResultadoEnvio.de(TipoResultadoEnvio.REFERENCIA_REPETIDA)));
        guardarDevuelveLoRecibido();

        // Cuando
        ejecutarYEsperar(1);

        // Entonces
        Reembolso r = guardado();
        assertEquals(new Pago(true, Optional.empty(), Optional.empty()), r.pago());
        assertEquals(EstadoReembolso.PAGO_EN_PROCESO, r.estado());
    }

    @Test
    void dadoDatosInvalidos_cuandoSeProcesa_entoncesPagoRechazadoConMotivoDatosInvalidos() {
        // Dado
        pendientes(unReembolso().construir());
        titularR201();
        when(banco.enviar(any())).thenReturn(Mono.just(ResultadoEnvio.de(TipoResultadoEnvio.DATOS_INVALIDOS)));
        guardarDevuelveLoRecibido();

        // Cuando
        ejecutarYEsperar(1);

        // Entonces
        Reembolso r = guardado();
        assertEquals(EstadoReembolso.PAGO_RECHAZADO, r.estado());
        assertEquals(Optional.of("datos_invalidos"), r.pago().motivoRechazo());
    }

    @Test
    void dadoAseguradoInexistente_cuandoSeProcesa_entoncesNoLlamaAlBancoNiGuardaYCompleta() {
        // Dado
        pendientes(unReembolso().construir());
        when(asegurados.buscar("R-201")).thenReturn(Mono.empty());

        // Cuando
        ejecutarYEsperar(0);

        // Entonces
        verifyNoInteractions(banco);
        verify(reembolsos, never()).guardar(any());
    }

    @Test
    void dadoEnviadoYBancoReportaExitosa_cuandoSeConcilia_entoncesPagadoSinReenviar() {
        // Dado
        pendientes(unReembolso().enviado(null).construir());
        when(banco.consultar("RE7103")).thenReturn(Flux.just(
                new TransferenciaConsultada("T-9", EstadoTransferencia.EXITOSA, Optional.empty())));
        guardarDevuelveLoRecibido();

        // Cuando
        ejecutarYEsperar(1);

        // Entonces
        Reembolso r = guardado();
        assertEquals(EstadoReembolso.PAGADO, r.estado());
        assertEquals(Optional.of("T-9"), r.pago().idTransferencia());
        verify(banco, never()).enviar(any());
        verifyNoInteractions(asegurados);
    }

    @Test
    void dadoEnviadoYBancoReportaRechazadaPorEmbargo_cuandoSeConcilia_entoncesPagoRechazadoConEseMotivo() {
        // Dado
        pendientes(unReembolso().enviado("T-1").construir());
        when(banco.consultar("RE7103")).thenReturn(Flux.just(new TransferenciaConsultada("T-1",
                EstadoTransferencia.RECHAZADA, Optional.of("cuenta_embargada"))));
        guardarDevuelveLoRecibido();

        // Cuando
        ejecutarYEsperar(1);

        // Entonces
        Reembolso r = guardado();
        assertEquals(EstadoReembolso.PAGO_RECHAZADO, r.estado());
        assertEquals(new Pago(true, Optional.of("T-1"), Optional.of("cuenta_embargada")), r.pago());
    }

    @ParameterizedTest
    @EnumSource(value = EstadoTransferencia.class, names = "EN_PROCESO")
    void dadoEnviadoYBancoReportaEnProceso_cuandoSeConcilia_entoncesNoGuarda(EstadoTransferencia estado) {
        // Dado
        pendientes(unReembolso().enviado("T-1").construir());
        when(banco.consultar("RE7103"))
                .thenReturn(Flux.just(new TransferenciaConsultada("T-1", estado, Optional.empty())));

        // Cuando
        ejecutarYEsperar(0);

        // Entonces
        verify(reembolsos, never()).guardar(any());
    }

    @Test
    void dadoEnviadoYBancoSinTransferencias_cuandoSeConcilia_entoncesNoGuarda() {
        // Dado
        pendientes(unReembolso().enviado("T-1").construir());
        when(banco.consultar("RE7103")).thenReturn(Flux.empty());

        // Cuando
        ejecutarYEsperar(0);

        // Entonces
        verify(reembolsos, never()).guardar(any());
        verify(banco, never()).enviar(any());
    }

    @Test
    void dadoDosPendientesYElPrimeroChocaPorVersion_cuandoSeProcesa_entoncesElSegundoSeProcesaIgual() {
        // Dado
        Reembolso primero = unReembolso().construir();
        Reembolso segundo = unReembolso().conId(7110L).construir();
        pendientes(primero, segundo);
        titularR201();
        when(banco.enviar(any())).thenReturn(Mono.just(ResultadoEnvio.aceptada("T-1")));
        when(reembolsos.guardar(any()))
                .thenReturn(Mono.error(new OptimisticLockingFailureException("version")))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // Cuando
        ejecutarYEsperar(1);

        // Entonces
        ArgumentCaptor<Reembolso> captor = ArgumentCaptor.forClass(Reembolso.class);
        verify(reembolsos, times(2)).guardar(captor.capture());
        assertEquals("RE-7110", captor.getAllValues().get(1).codigo());
        assertTrue(captor.getAllValues().get(1).pago().enviado());
    }

    private void dosPendientesYElPrimeroFallaAlEnviarCon(RuntimeException error) {
        pendientes(unReembolso().construir(), unReembolso().conId(7110L).construir());
        titularR201();
        when(banco.enviar(any()))
                .thenReturn(Mono.error(error))
                .thenReturn(Mono.just(ResultadoEnvio.aceptada("T-2")));
        guardarDevuelveLoRecibido();
    }

    @Test
    void dadoErrorDeNegocioEnElPrimero_cuandoSeProcesa_entoncesNoLoGuardaYProcesaElSiguiente() {
        // Dado
        dosPendientesYElPrimeroFallaAlEnviarCon(new ConflictoException("REEMBOLSO_NO_EN_PAGO", "conflicto"));

        // Cuando
        ejecutarYEsperar(1);

        // Entonces
        Reembolso r = guardado();
        assertEquals("RE-7110", r.codigo());
        assertEquals(Optional.of("T-2"), r.pago().idTransferencia());
    }

    @Test
    void dadoErrorTecnicoInesperadoEnElPrimero_cuandoSeProcesa_entoncesCompletaYProcesaElSiguiente() {
        // Dado
        dosPendientesYElPrimeroFallaAlEnviarCon(new IllegalStateException("fallo inesperado"));

        // Cuando
        ejecutarYEsperar(1);

        // Entonces
        assertEquals("RE-7110", guardado().codigo());
    }

    @Test
    void dadoSinPendientes_cuandoSeProcesa_entoncesCeroSinLlamarAlBanco() {
        // Dado
        pendientes();

        // Cuando
        ejecutarYEsperar(0);

        // Entonces
        verifyNoInteractions(banco, asegurados);
    }
}
