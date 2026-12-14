package com.ias.prueba.application.usecase.solicitud;

import static com.ias.prueba.fixtures.DatosPrueba.analistaAg12;
import static com.ias.prueba.fixtures.DatosPrueba.aso0001;
import static com.ias.prueba.fixtures.DatosPrueba.documentoAso0001;
import static com.ias.prueba.fixtures.DatosPrueba.pagadora;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.asociado.Asociado;
import com.ias.prueba.domain.model.asociado.Contacto;
import com.ias.prueba.domain.model.asociado.DatosLaborales;
import com.ias.prueba.domain.model.asociado.gateways.AsociadoRepositoryPort;
import com.ias.prueba.domain.model.libranza.CodigoRechazo;
import com.ias.prueba.domain.model.pagadora.Segmento;
import com.ias.prueba.domain.model.pagadora.gateways.PagadoraCatalogoPort;
import com.ias.prueba.domain.model.solicitud.Solicitud;
import com.ias.prueba.domain.model.solicitud.gateways.ConsecutivoPort;
import com.ias.prueba.domain.model.solicitud.gateways.SolicitudRepositoryPort;
import com.ias.prueba.fixtures.DatosLaboralesBuilder;
import com.ias.prueba.fixtures.DatosPrueba;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * RF-01 con los 4 puertos simulados y el simulador real (Anexo A), Clock fijo 2026-12-11 en Bogotá.
 * El caso de uso se construye a mano (no @InjectMocks) porque mezcla mocks con objetos de dominio reales.
 */
@ExtendWith(MockitoExtension.class)
class RadicarSolicitudUseCaseTest {

    @Mock
    private PagadoraCatalogoPort pagadoras;
    @Mock
    private AsociadoRepositoryPort asociados;
    @Mock
    private SolicitudRepositoryPort solicitudes;
    @Mock
    private ConsecutivoPort consecutivos;

    private RadicarSolicitudUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new RadicarSolicitudUseCase(pagadoras, asociados, solicitudes, consecutivos,
                DatosPrueba.simulador(), DatosPrueba.parametrosAnexoA(), DatosPrueba.relojFijo());
    }

    @Test
    void dadoAsociadoNuevoDelAnexoC_cuandoRadica_entoncesSolicitudConCuota724042YAso0006() {
        // Dado (Gherkin 1)
        when(pagadoras.buscar("PAG-02")).thenReturn(Mono.just(pagadora("PAG-02")));
        when(asociados.buscarPorDocumento(documentoAso0001())).thenReturn(Mono.empty());
        when(consecutivos.siguienteAsociado()).thenReturn(Mono.just(6L));
        when(asociados.registrar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        stubSolicitudGuardada();

        // Cuando
        Mono<Solicitud> resultado = useCase.ejecutar(comando(DatosLaboralesBuilder.unosDatos().construir()),
                analistaAg12());

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(solicitud -> {
                    assertEquals("SOL-26-003990", solicitud.id().valor());
                    assertEquals("ASO-0006", solicitud.asociado().id().valor());
                    assertEquals(724_042, solicitud.oferta().cuotaTotal());
                    assertEquals(List.of(), solicitud.oferta().advertencias());
                    assertEquals(LocalDate.of(2026, 12, 21), solicitud.vence());
                })
                .verifyComplete();
        ArgumentCaptor<Solicitud> guardada = ArgumentCaptor.forClass(Solicitud.class);
        verify(solicitudes).guardar(guardada.capture());
        assertEquals(analistaAg12(), guardada.getValue().analista());
        assertEquals(20_000_000, guardada.getValue().monto());
        verify(asociados, never()).actualizar(any());
    }

    @Test
    void dadoAsociadoCon8MesesEnPagadoraA_cuandoRadica_entoncesSegmentoBYTasa0145() {
        // Dado (Gherkin 2)
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().enPagadora("PAG-01")
                .conIngreso(LocalDate.of(2026, 4, 11)).construir();
        when(pagadoras.buscar("PAG-01")).thenReturn(Mono.just(pagadora("PAG-01")));
        when(asociados.buscarPorDocumento(documentoAso0001())).thenReturn(Mono.empty());
        when(consecutivos.siguienteAsociado()).thenReturn(Mono.just(6L));
        when(asociados.registrar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        stubSolicitudGuardada();

        // Cuando
        Mono<Solicitud> resultado = useCase.ejecutar(comando(datos), analistaAg12());

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(solicitud -> {
                    assertEquals(Segmento.B, solicitud.oferta().segmento());
                    assertEquals(DatosPrueba.TASA_B, solicitud.oferta().tasaMensual());
                })
                .verifyComplete();
    }

    @Test
    void dadoCompromisoMayorAl50_cuandoRadica_entoncesCapacidadInsuficienteYNoSeGuardaNada() {
        // Dado (Gherkin 3): ASO-0003 en PAG-03
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().enPagadora("PAG-03")
                .conIngreso(LocalDate.of(2021, 8, 2)).conSalario(5_600_000).conDescuentos(2_300_000).construir();
        when(pagadoras.buscar("PAG-03")).thenReturn(Mono.just(pagadora("PAG-03")));

        // Cuando
        Mono<Solicitud> resultado = useCase.ejecutar(comando(datos), analistaAg12());

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof ReglaNegocioException ex
                        && ex.getCodigo() == CodigoRechazo.CAPACIDAD_INSUFICIENTE)
                .verify();
        verificarQueNoSeEscribioNada();
    }

    @Test
    void dadoDocumentoExistente_cuandoRadica_entoncesActualizaYNuncaRegistra() {
        // Dado
        DatosLaborales nuevos = DatosLaboralesBuilder.unosDatos().conSalario(4_500_000).construir();
        when(pagadoras.buscar("PAG-02")).thenReturn(Mono.just(pagadora("PAG-02")));
        when(asociados.buscarPorDocumento(documentoAso0001())).thenReturn(Mono.just(aso0001()));
        when(asociados.actualizar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        stubSolicitudGuardada();

        // Cuando
        Mono<Solicitud> resultado = useCase.ejecutar(comando(nuevos), analistaAg12());

        // Entonces
        StepVerifier.create(resultado)
                .assertNext(solicitud -> assertEquals("ASO-0001", solicitud.asociado().id().valor()))
                .verifyComplete();
        ArgumentCaptor<Asociado> actualizado = ArgumentCaptor.forClass(Asociado.class);
        verify(asociados).actualizar(actualizado.capture());
        assertEquals(4_500_000, actualizado.getValue().datosLaborales().salarioNeto());
        assertEquals("Natalia Ospina Cárdenas", actualizado.getValue().nombres());
        verify(asociados, never()).registrar(any());
        verify(consecutivos, never()).siguienteAsociado();
    }

    @Test
    void dadoPagadoraInexistente_cuandoRadica_entoncesPagadoraSinConvenioYNoSeGuardaNada() {
        // Dado
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().enPagadora("PAG-99").construir();
        when(pagadoras.buscar("PAG-99")).thenReturn(Mono.empty());

        // Cuando
        Mono<Solicitud> resultado = useCase.ejecutar(comando(datos), analistaAg12());

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof ReglaNegocioException ex
                        && ex.getCodigo() == CodigoRechazo.PAGADORA_SIN_CONVENIO
                        && ex.getMessage().equals("La pagadora PAG-99 no tiene convenio vigente"))
                .verify();
        verificarQueNoSeEscribioNada();
    }

    @Test
    void dadoPagadoraSinConvenioPag05_cuandoRadica_entoncesPagadoraSinConvenio() {
        // Dado
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().enPagadora("PAG-05").construir();
        when(pagadoras.buscar("PAG-05")).thenReturn(Mono.just(pagadora("PAG-05")));

        // Cuando
        Mono<Solicitud> resultado = useCase.ejecutar(comando(datos), analistaAg12());

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof ReglaNegocioException ex
                        && ex.getCodigo() == CodigoRechazo.PAGADORA_SIN_CONVENIO
                        && ex.getMessage().equals("La pagadora PAG-05 no tiene convenio vigente"))
                .verify();
        verificarQueNoSeEscribioNada();
    }

    @Test
    void dadoAso0005EnPagadoraCSinAntiguedad_cuandoRadica_entoncesSegmentoNoFinanciable() {
        // Dado
        DatosLaborales datos = DatosLaboralesBuilder.unosDatos().enPagadora("PAG-03")
                .conIngreso(LocalDate.of(2026, 9, 1)).conSalario(2_900_000).conDescuentos(150_000).construir();
        when(pagadoras.buscar("PAG-03")).thenReturn(Mono.just(pagadora("PAG-03")));

        // Cuando
        Mono<Solicitud> resultado = useCase.ejecutar(comando(datos), analistaAg12());

        // Entonces
        StepVerifier.create(resultado)
                .expectErrorMatches(e -> e instanceof ReglaNegocioException ex
                        && ex.getCodigo() == CodigoRechazo.SEGMENTO_NO_FINANCIABLE)
                .verify();
        verificarQueNoSeEscribioNada();
    }

    private void stubSolicitudGuardada() {
        when(consecutivos.siguienteSolicitud()).thenReturn(Mono.just(3990L));
        when(solicitudes.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    }

    private void verificarQueNoSeEscribioNada() {
        verify(asociados, never()).registrar(any());
        verify(asociados, never()).actualizar(any());
        verify(consecutivos, never()).siguienteAsociado();
        verify(consecutivos, never()).siguienteSolicitud();
        verify(solicitudes, never()).guardar(any());
    }

    private static RadicarSolicitudComando comando(DatosLaborales datos) {
        return new RadicarSolicitudComando(documentoAso0001(), "Natalia Ospina Cárdenas",
                new Contacto("3157782210", "natalia@correo.co"), datos, 20_000_000, 36);
    }
}
