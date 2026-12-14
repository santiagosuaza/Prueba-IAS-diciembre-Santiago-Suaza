package com.ias.prueba.infrastructure.entrypoints.web.solicitud;

import static com.ias.prueba.fixtures.DatosPrueba.analistaAg12;
import static com.ias.prueba.fixtures.DatosPrueba.solicitudAnexoC;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ias.prueba.application.usecase.solicitud.ConsultarSolicitudUseCase;
import com.ias.prueba.application.usecase.solicitud.RadicarSolicitudComando;
import com.ias.prueba.application.usecase.solicitud.RadicarSolicitudUseCase;
import com.ias.prueba.application.usecase.solicitud.SolicitudConsultada;
import com.ias.prueba.domain.exception.DatoInvalidoException;
import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.analista.Analista;
import com.ias.prueba.domain.model.libranza.Advertencia;
import com.ias.prueba.domain.model.libranza.CodigoRechazo;
import com.ias.prueba.domain.model.libranza.Oferta;
import com.ias.prueba.domain.model.pagadora.Segmento;
import com.ias.prueba.domain.model.seguro.Seguro;
import com.ias.prueba.domain.model.seguro.TipoSeguro;
import com.ias.prueba.domain.model.solicitud.EstadoSolicitud;
import com.ias.prueba.domain.model.solicitud.Solicitud;
import com.ias.prueba.domain.model.solicitud.SolicitudId;
import com.ias.prueba.fixtures.DatosPrueba;
import com.ias.prueba.infrastructure.entrypoints.web.error.GlobalExceptionHandler;
import com.ias.prueba.infrastructure.security.AnalistaAutenticado;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/** POST /solicitudes con WebTestClient.bindToController (sin contexto de Spring) y el caso de uso simulado. */
@ExtendWith(MockitoExtension.class)
class SolicitudControllerTest {

    @Mock
    private RadicarSolicitudUseCase radicarSolicitud;
    @Mock
    private ConsultarSolicitudUseCase consultarSolicitud;
    @Mock
    private AnalistaAutenticado analistaAutenticado;

    private WebTestClient cliente;

    @BeforeEach
    void setUp() {
        cliente = WebTestClient.bindToController(new SolicitudController(radicarSolicitud,
                        consultarSolicitud, analistaAutenticado))
                .controllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void dadoAsociadoDelAnexoC_cuandoRadica_entonces201ConLocationYCuerpoSnakeCase() {
        // Dado (Gherkin 1); el cuerpo trae además un campo desconocido, que debe aceptarse
        when(analistaAutenticado.obtener()).thenReturn(Mono.just(analistaAg12()));
        when(radicarSolicitud.ejecutar(any(), eq(analistaAg12())))
                .thenReturn(Mono.just(solicitudAnexoC("SOL-26-003990")));

        // Cuando / Entonces
        radicar(cuerpo("CC", "\"1020456789\"", "3157782210", 20_000_000))
                .expectStatus().isCreated()
                .expectHeader().location("/solicitudes/SOL-26-003990")
                .expectBody()
                .jsonPath("$.id").isEqualTo("SOL-26-003990")
                .jsonPath("$.asociado_id").isEqualTo("ASO-0001")
                .jsonPath("$.segmento_aplicado").isEqualTo("B")
                .jsonPath("$.cuota_capital_interes").isEqualTo(717042)
                .jsonPath("$.seguros.VIDA_DEUDOR").isEqualTo(7000)
                .jsonPath("$.cuota_total").isEqualTo(724042)
                .jsonPath("$.total_a_pagar").isEqualTo(26065512)
                .jsonPath("$.advertencias.length()").isEqualTo(0)
                .jsonPath("$.vence").isEqualTo("2026-12-21");
        ArgumentCaptor<RadicarSolicitudComando> comando = ArgumentCaptor.forClass(RadicarSolicitudComando.class);
        verify(radicarSolicitud).ejecutar(comando.capture(), eq(analistaAg12()));
        assertEquals("1020456789", comando.getValue().documento().numero());
        assertEquals(20_000_000, comando.getValue().monto());
        assertEquals(36, comando.getValue().plazoMeses());
    }

    @Test
    void dadoAsociadoCon8MesesEnPagadoraA_cuandoRadica_entoncesSegmentoBYTasa0145() {
        // Dado (Gherkin 2)
        when(analistaAutenticado.obtener()).thenReturn(Mono.just(analistaAg12()));
        when(radicarSolicitud.ejecutar(any(), eq(analistaAg12()))).thenReturn(Mono.just(solicitudSegmentoB()));

        // Cuando / Entonces
        radicar(cuerpo("CC", "\"1020456789\"", "3157782210", 20_000_000))
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.segmento_aplicado").isEqualTo("B")
                .jsonPath("$.tasa_mensual").isEqualTo(0.0145)
                .jsonPath("$.advertencias[0]").isEqualTo("COMPROMISO_ALTO");
    }

    @Test
    void dadoCompromisoMayorAl50_cuandoRadica_entonces422CapacidadInsuficiente() {
        // Dado (Gherkin 3)
        when(analistaAutenticado.obtener()).thenReturn(Mono.just(analistaAg12()));
        when(radicarSolicitud.ejecutar(any(), eq(analistaAg12()))).thenReturn(Mono.error(
                new ReglaNegocioException(CodigoRechazo.CAPACIDAD_INSUFICIENTE,
                        "El compromiso 0.5512 supera el límite legal 0.50")));

        // Cuando / Entonces
        radicar(cuerpo("CC", "\"1020456789\"", "3157782210", 20_000_000))
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.status").isEqualTo(422)
                .jsonPath("$.codigo").isEqualTo("CAPACIDAD_INSUFICIENTE")
                .jsonPath("$.detalle").isEqualTo("El compromiso 0.5512 supera el límite legal 0.50");
    }

    @ParameterizedTest(name = "tipo={0} documento={1} celular={2} -> 400 en {3}")
    @CsvSource(delimiter = '|', value = {
        "CC | null         | 3157782210 | asociado.documento",
        "CC | \"1020456789\" | 123        | asociado.celular",
        "TI | \"1020456789\" | 3157782210 | asociado.tipo_documento"
    })
    void dadoCampoInvalido_cuandoRadica_entonces400ConCampoEnSnakeCase(
            String tipo, String documento, String celular, String campoEsperado) {
        // Dado: cuerpo con un campo inválido

        // Cuando / Entonces
        radicar(cuerpo(tipo, documento, celular, 20_000_000))
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errores[0].campo").isEqualTo(campoEsperado);
        verifyNoInteractions(radicarSolicitud);
    }

    @Test
    void dadoJsonMalFormado_cuandoRadica_entonces400SinMensajeTecnico() {
        // Dado
        String malFormado = "{\"asociado\": {";

        // Cuando / Entonces
        radicar(malFormado)
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errores[0].campo").isEqualTo("cuerpo")
                .jsonPath("$.trace").doesNotExist();
        verify(radicarSolicitud, never()).ejecutar(any(), any());
    }

    @Test
    void dadoMontoMenorAlMinimo_cuandoRadica_entonces400ConCampoMonto() {
        // Dado: el rango lo valida el dominio, que el caso de uso propaga
        when(analistaAutenticado.obtener()).thenReturn(Mono.just(analistaAg12()));
        when(radicarSolicitud.ejecutar(any(), eq(analistaAg12()))).thenReturn(
                Mono.error(new DatoInvalidoException("monto", "debe estar entre 1000000 y 80000000")));

        // Cuando / Entonces
        radicar(cuerpo("CC", "\"1020456789\"", "3157782210", 900_000))
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errores[0].campo").isEqualTo("monto")
                .jsonPath("$.errores[0].motivo").isEqualTo("debe estar entre 1000000 y 80000000");
    }

    @Test
    void dadoSolicitudDeSuAgencia_cuandoConsulta_entonces200ConJsonSnakeCaseYDatosEnmascarados() {
        // Dado
        when(analistaAutenticado.obtener()).thenReturn(Mono.just(analistaAg12()));
        when(consultarSolicitud.ejecutar("SOL-26-003989", analistaAg12())).thenReturn(Mono.just(
                new SolicitudConsultada(solicitudAnexoC("SOL-26-003989"), EstadoSolicitud.VENCIDA,
                        OffsetDateTime.of(2026, 12, 11, 10, 0, 0, 0, ZoneOffset.ofHours(-5)))));

        // Cuando / Entonces
        consultar("SOL-26-003989")
                .expectStatus().isOk()
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.id").isEqualTo("SOL-26-003989")
                .jsonPath("$.estado").isEqualTo("VENCIDA")
                .jsonPath("$.total_a_pagar").isEqualTo(26065512)
                .jsonPath("$.plazo_meses").isEqualTo(36)
                .jsonPath("$.seguros.VIDA_DEUDOR").isEqualTo(7000)
                .jsonPath("$.asociado.tipo_documento").isEqualTo("CC")
                .jsonPath("$.asociado.documento").isEqualTo("XXXXXX6789")
                .jsonPath("$.asociado.celular").isEqualTo("XXXXXX2210");
    }

    @ParameterizedTest(name = "id={0} -> 404 idéntico")
    @CsvSource({"SOL-26-003989", "SOL-26-999999", "abc"})
    void dadoSolicitudDeOtraAgenciaOInexistente_cuandoAg07Consulta_entonces404ConElMismoCuerpo(String id) {
        // Dado (Gherkin 4): otra agencia, inexistente o mal formado dan el mismo NoEncontradoException
        Analista ag07 = new Analista("p.vargas", "AG-07");
        when(analistaAutenticado.obtener()).thenReturn(Mono.just(ag07));
        when(consultarSolicitud.ejecutar(id, ag07))
                .thenReturn(Mono.error(new NoEncontradoException("Solicitud no encontrada")));

        // Cuando / Entonces
        consultar(id)
                .expectStatus().isNotFound()
                .expectBody()
                .json("{\"title\":\"No encontrado\",\"detail\":\"Solicitud no encontrada\",\"status\":404}")
                .jsonPath("$.asociado").doesNotExist()
                .jsonPath("$.trace").doesNotExist();
        verify(consultarSolicitud).ejecutar(id, ag07);
    }

    @Test
    void dadoSinAutenticacion_cuandoConsulta_entonces401SinLlamarAlCasoDeUso() {
        // Dado
        when(analistaAutenticado.obtener())
                .thenReturn(Mono.error(new AuthenticationCredentialsNotFoundException("sin JWT")));

        // Cuando / Entonces
        consultar("SOL-26-003989")
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.title").isEqualTo("No autenticado")
                .jsonPath("$.detail").isEqualTo("Autenticación requerida");
        verify(consultarSolicitud, never()).ejecutar(any(), any());
    }

    @Test
    void dadoSinAutenticacion_cuandoRadica_entonces401SinLlamarAlCasoDeUso() {
        // Dado
        when(analistaAutenticado.obtener())
                .thenReturn(Mono.error(new AuthenticationCredentialsNotFoundException("sin JWT")));

        // Cuando / Entonces
        radicar(cuerpo("CC", "\"1020456789\"", "3157782210", 20_000_000))
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.title").isEqualTo("No autenticado");
        verify(radicarSolicitud, never()).ejecutar(any(), any());
    }

    private WebTestClient.ResponseSpec consultar(String id) {
        return cliente.get().uri("/solicitudes/{id}", id).exchange();
    }

    private WebTestClient.ResponseSpec radicar(String cuerpo) {
        return cliente.post().uri("/solicitudes")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo)
                .exchange();
    }

    private static Solicitud solicitudSegmentoB() {
        Oferta oferta = new Oferta(Segmento.B, DatosPrueba.TASA_B, 717_042,
                List.of(new Seguro(TipoSeguro.VIDA_DEUDOR, 7_000)), 724_042, 26_065_512,
                new BigDecimal("0.4200"), List.of(Advertencia.COMPROMISO_ALTO));
        Solicitud base = solicitudAnexoC("SOL-26-003991");
        return new Solicitud(new SolicitudId("SOL-26-003991"), base.asociado(), base.analista(), base.monto(),
                base.plazoMeses(), oferta, base.radicada(), LocalDate.of(2026, 12, 21));
    }

    /** documento va ya con comillas (o null) para poder probar el campo ausente. */
    private static String cuerpo(String tipoDocumento, String documento, String celular, long monto) {
        return """
                {"asociado": {"tipo_documento": "%s", "documento": %s, "nombres": "Natalia Ospina Cárdenas",
                  "celular": "%s", "correo": "natalia@correo.co", "pagadora_id": "PAG-02",
                  "fecha_ingreso": "2024-06-01", "tipo_contrato": "INDEFINIDO",
                  "salario_neto": 4200000, "descuentos_vigentes": 950000},
                 "monto": %d, "plazo_meses": 36, "campo_desconocido": "se ignora"}
                """.formatted(tipoDocumento, documento, celular, monto);
    }
}
