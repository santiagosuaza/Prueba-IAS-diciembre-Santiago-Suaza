package com.ias.prueba.application.usecase.reembolso;

import static com.ias.prueba.fixtures.AseguradoBuilder.unAsegurado;
import static com.ias.prueba.fixtures.ReembolsoBuilder.re7107EnRevision;
import static com.ias.prueba.fixtures.ReembolsoBuilder.unReembolso;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ias.prueba.domain.exception.AccesoDenegadoException;
import com.ias.prueba.domain.exception.ConflictoException;
import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.asegurado.Plan;
import com.ias.prueba.domain.model.asegurado.gateways.AseguradoRepository;
import com.ias.prueba.domain.model.reembolso.Decision;
import com.ias.prueba.domain.model.reembolso.DecisionRevision;
import com.ias.prueba.domain.model.reembolso.EstadoReembolso;
import com.ias.prueba.domain.model.reembolso.Liquidacion;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.ResolucionRevision;
import com.ias.prueba.domain.model.reembolso.gateways.ReembolsoRepository;
import com.ias.prueba.domain.model.usuario.Usuario;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** T-06 / RF-03: RN-13 (solo en revisión), solo auditor, deducible consumido al aprobar y @Version. */
@ExtendWith(MockitoExtension.class)
class ResolverRevisionUseCaseTest {

    private static final Usuario AUDITOR = Usuario.desdeEncabezado("auditor:A-01");
    private static final ResolucionRevision APROBAR_150000 =
            new ResolucionRevision(DecisionRevision.APROBAR, Optional.of(new BigDecimal("150000")), "soporte ok");

    @Mock
    private ReembolsoRepository reembolsos;
    @Mock
    private AseguradoRepository asegurados;
    @InjectMocks
    private ResolverRevisionUseCase useCase;

    private static Asegurado r206() {
        return unAsegurado().conCodigo("R-206").conPlan(Plan.PLUS).conVigencia("2026-09-01", "2027-08-31")
                .conConsumido(0).sinVigenciaAnterior().construir();
    }

    private void prepararRe7107() {
        when(reembolsos.buscarPorId(7107L)).thenReturn(Mono.just(re7107EnRevision().construir()));
        when(asegurados.buscarParaActualizar("R-206")).thenReturn(Mono.just(r206()));
    }

    @Test
    void dadoRe7107EnRevision_cuandoAuditorAprueba150000_entoncesCerradoSinPagoYDeducibleActualizado() {
        // Dado
        prepararRe7107();
        when(asegurados.actualizarDeducible(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        when(reembolsos.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // Cuando
        Mono<Reembolso> resultado = useCase.ejecutar(AUDITOR, 7107L, APROBAR_150000);

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(r -> {
                    assertEquals(Decision.APROBADO, r.decision());
                    assertEquals(EstadoReembolso.CERRADO_SIN_PAGO, r.estado());
                    assertEquals("soporte ok", r.motivo());
                    assertEquals(new Liquidacion(new BigDecimal("150000"), new BigDecimal("150000"),
                            new BigDecimal("0"), new BigDecimal("0")), r.liquidacion().orElseThrow());
                })
                .verifyComplete();
        ArgumentCaptor<Asegurado> actualizado = ArgumentCaptor.forClass(Asegurado.class);
        var orden = inOrder(asegurados, reembolsos);
        orden.verify(asegurados).actualizarDeducible(actualizado.capture());
        orden.verify(reembolsos).guardar(any());
        assertEquals(new BigDecimal("150000"), actualizado.getValue().deducibleConsumido());
    }

    @Test
    void dadoRe7107EnRevision_cuandoAuditorNiega_entoncesNegadoEnCeroSinActualizarDeducible() {
        // Dado
        prepararRe7107();
        when(reembolsos.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        var negar = new ResolucionRevision(DecisionRevision.NEGAR, Optional.empty(), "no pertinente");

        // Cuando
        Mono<Reembolso> resultado = useCase.ejecutar(AUDITOR, 7107L, negar);

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(r -> {
                    assertEquals(EstadoReembolso.NEGADO, r.estado());
                    assertEquals("no pertinente", r.motivo());
                    assertEquals(Liquidacion.cero(), r.liquidacion().orElseThrow());
                })
                .verifyComplete();
        verify(asegurados, never()).actualizarDeducible(any());
    }

    @Test
    void dadoValorReconocidoMayorQuePagado_cuandoAprueba_entoncesReglaNegocioSinGuardar() {
        // Dado: RE-7107 pagó 180.000
        prepararRe7107();
        var aprobar = new ResolucionRevision(DecisionRevision.APROBAR, Optional.of(new BigDecimal("200000")), "x");

        // Cuando
        Mono<Reembolso> resultado = useCase.ejecutar(AUDITOR, 7107L, aprobar);

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof ReglaNegocioException r
                        && "VALOR_RECONOCIDO_INVALIDO".equals(r.codigo()))
                .verify();
        verify(reembolsos, never()).guardar(any());
        verify(asegurados, never()).actualizarDeducible(any());
    }

    @Test
    void dadoReembolsoYaAprobado_cuandoAuditorResuelve_entoncesConflictoNoEnRevision() {
        // Dado: RE-7103 está en pago_en_proceso
        when(reembolsos.buscarPorId(7103L)).thenReturn(Mono.just(unReembolso().construir()));
        when(asegurados.buscarParaActualizar("R-201")).thenReturn(Mono.just(unAsegurado().construir()));

        // Cuando
        Mono<Reembolso> resultado = useCase.ejecutar(AUDITOR, 7103L, APROBAR_150000);

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof ConflictoException c
                        && "REEMBOLSO_NO_EN_REVISION".equals(c.codigo()))
                .verify();
        verify(reembolsos, never()).guardar(any());
    }

    @Test
    void dadoRolOperaciones_cuandoResuelve_entoncesAccesoDenegadoSinTocarRepositorios() {
        // Dado
        Usuario operaciones = Usuario.desdeEncabezado("operaciones:OP-01");

        // Cuando
        Mono<Reembolso> resultado = useCase.ejecutar(operaciones, 7107L, APROBAR_150000);

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof AccesoDenegadoException)
                .verify();
        verifyNoInteractions(reembolsos, asegurados);
    }

    @Test
    void dadoReembolsoInexistente_cuandoResuelve_entoncesNoEncontrado() {
        // Dado
        when(reembolsos.buscarPorId(9999L)).thenReturn(Mono.empty());

        // Cuando
        Mono<Reembolso> resultado = useCase.ejecutar(AUDITOR, 9999L, APROBAR_150000);

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof NoEncontradoException n
                        && "REEMBOLSO_NO_ENCONTRADO".equals(n.codigo()))
                .verify();
        verify(asegurados, never()).buscarParaActualizar(any());
    }

    @Test
    void dadoOtroAuditorGanoLaCarrera_cuandoGuarda_entoncesPropagaOptimisticLocking() {
        // Dado
        prepararRe7107();
        when(asegurados.actualizarDeducible(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        when(reembolsos.guardar(any())).thenReturn(Mono.error(new OptimisticLockingFailureException("version")));

        // Cuando
        Mono<Reembolso> resultado = useCase.ejecutar(AUDITOR, 7107L, APROBAR_150000);

        // Entonces
        StepVerifier.create(resultado)
                .expectError(OptimisticLockingFailureException.class)
                .verify();
    }
}
