package com.ias.prueba.infrastructure.drivenadapters.r2dbc.solicitud;

import static com.ias.prueba.fixtures.DatosPrueba.solicitudAnexoC;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ias.prueba.infrastructure.drivenadapters.r2dbc.asociado.AsociadoEntityPrueba;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.asociado.AsociadoR2dbcRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class SolicitudPersistenceAdapterTest {

    @Mock
    private SolicitudR2dbcRepository solicitudes;
    @Mock
    private AsociadoR2dbcRepository asociados;

    private SolicitudPersistenceAdapter adaptador;

    @BeforeEach
    void setUp() {
        adaptador = new SolicitudPersistenceAdapter(solicitudes, asociados);
    }

    @Test
    void dadoSol26003989DeAg12_cuandoSeBuscaConAg12_entoncesSolicitudConAsociadoYCuota724042() {
        // Dado
        when(solicitudes.findByIdAndAgencia("SOL-26-003989", "AG-12")).thenReturn(Mono.just(entidadSol003989()));
        when(asociados.findById("ASO-0001")).thenReturn(Mono.just(AsociadoEntityPrueba.entidadAso0001()));

        // Cuando / Entonces
        StepVerifier.create(adaptador.buscarPorIdYAgencia("SOL-26-003989", "AG-12"))
                .assertNext(solicitud -> {
                    assertEquals("SOL-26-003989", solicitud.id().valor());
                    assertEquals("ASO-0001", solicitud.asociado().id().valor());
                    assertEquals(724_042, solicitud.oferta().cuotaTotal());
                    assertEquals(7_000, solicitud.oferta().seguros().get(0).valor());
                    assertEquals("AG-12", solicitud.analista().agencia());
                    assertEquals(LocalDate.of(2026, 12, 11), solicitud.vence());
                })
                .verifyComplete();
    }

    @Test
    void dadoSolicitudDeOtraAgencia_cuandoSeBuscaConAg07_entoncesMonoVacioYConsultaConLaAgencia() {
        // Dado
        when(solicitudes.findByIdAndAgencia("SOL-26-003989", "AG-07")).thenReturn(Mono.empty());

        // Cuando / Entonces
        StepVerifier.create(adaptador.buscarPorIdYAgencia("SOL-26-003989", "AG-07")).verifyComplete();
        verify(solicitudes).findByIdAndAgencia("SOL-26-003989", "AG-07");
        verify(asociados, never()).findById(anyString());
    }

    @Test
    void dadoSolicitudRadicada_cuandoSeGuarda_entoncesEntidadConAgenciaSeguroYRadicadaEnUtc() {
        // Dado
        when(solicitudes.save(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // Cuando / Entonces
        StepVerifier.create(adaptador.guardar(solicitudAnexoC("SOL-26-003990")))
                .assertNext(solicitud -> assertEquals("SOL-26-003990", solicitud.id().valor()))
                .verifyComplete();
        ArgumentCaptor<SolicitudEntity> entidad = ArgumentCaptor.forClass(SolicitudEntity.class);
        verify(solicitudes).save(entidad.capture());
        assertEquals("AG-12", entidad.getValue().agencia());
        assertEquals("l.rendon", entidad.getValue().analista());
        assertEquals("PAG-02", entidad.getValue().pagadoraId());
        assertEquals(7_000, entidad.getValue().seguroVidaDeudor());
        assertEquals("", entidad.getValue().advertencias());
        assertEquals(LocalDateTime.of(2026, 12, 11, 15, 0), entidad.getValue().radicada());
    }

    private static SolicitudEntity entidadSol003989() {
        return new SolicitudEntity("SOL-26-003989", "ASO-0001", "AG-12", "l.rendon", "PAG-02", 20_000_000, 36, "B",
                new BigDecimal("0.0145"), 717_042, 7_000, 724_042, 26_065_512, new BigDecimal("0.3986"), "",
                LocalDateTime.of(2026, 12, 1, 13, 47), LocalDate.of(2026, 12, 11));
    }
}
