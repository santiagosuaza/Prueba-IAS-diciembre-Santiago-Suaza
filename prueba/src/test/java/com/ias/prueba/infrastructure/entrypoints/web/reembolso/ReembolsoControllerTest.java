package com.ias.prueba.infrastructure.entrypoints.web.reembolso;

import static com.ias.prueba.fixtures.AseguradoBuilder.unAsegurado;
import static com.ias.prueba.fixtures.ReembolsoBuilder.re7107EnRevision;
import static com.ias.prueba.fixtures.ReembolsoBuilder.unReembolso;
import static com.ias.prueba.fixtures.SolicitudBuilder.unaSolicitud;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ias.prueba.application.usecase.reembolso.ConsultarReembolsoUseCase;
import com.ias.prueba.application.usecase.reembolso.DetalleReembolso;
import com.ias.prueba.application.usecase.reembolso.RadicarReembolsoUseCase;
import com.ias.prueba.application.usecase.reembolso.ResolverRevisionUseCase;
import com.ias.prueba.application.usecase.reembolso.ResultadoRadicacion;
import com.ias.prueba.domain.exception.AccesoDenegadoException;
import com.ias.prueba.domain.exception.ConflictoException;
import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.usuario.Usuario;
import com.ias.prueba.infrastructure.entrypoints.web.error.NegocioExceptionHandler;
import com.ias.prueba.infrastructure.entrypoints.web.error.TecnicoExceptionHandler;
import com.ias.prueba.infrastructure.security.UsuarioArgumentResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/** T-04..T-06: contrato HTTP de /reembolsos con los casos de uso simulados y los dos manejadores de error. */
@ExtendWith(MockitoExtension.class)
class ReembolsoControllerTest {

    private static final String BODY_7102 = """
            {"asegurado":"R-201","cufe":"4fa2b9d01c7e6a33","nit_prestador":"830097145-2","cups":"890202",
             "cantidad":1,"diagnostico":"M54.5","fecha_servicio":"2026-10-20","fecha_factura":"2026-10-20",
             "valor_pagado":250000,"campo_desconocido":"se ignora"}""";
    private static final String APROBAR_150000 = """
            {"decision":"aprobar","valor_reconocido":150000,"motivo":"soporte ok"}""";

    @Mock
    private RadicarReembolsoUseCase radicar;
    @Mock
    private ConsultarReembolsoUseCase consultar;
    @Mock
    private ResolverRevisionUseCase revisar;

    private WebTestClient cliente;

    @BeforeEach
    void configurar() {
        cliente = WebTestClient.bindToController(new ReembolsoController(radicar, consultar, revisar))
                .argumentResolvers(c -> c.addCustomResolver(new UsuarioArgumentResolver()))
                .controllerAdvice(new TecnicoExceptionHandler(), new NegocioExceptionHandler())
                .build();
    }

    private static Reembolso re7102() {
        return unReembolso().conId(7102L)
                .conSolicitud(unaSolicitud().conCufe("4fa2b9d01c7e6a33").conCups("890202").conDiagnostico("M54.5")
                        .conFechaServicio("2026-10-20").conFechaFactura("2026-10-20").conValorPagado(250000)
                        .construir())
                .conLiquidacion(180000, 180000, 0, 0).construir();
    }

    private WebTestClient.ResponseSpec radicarCon(String usuario, String clave, String body) {
        var peticion = cliente.post().uri("/reembolsos").contentType(MediaType.APPLICATION_JSON);
        if (usuario != null) {
            peticion = peticion.header("X-Usuario", usuario);
        }
        if (clave != null) {
            peticion = peticion.header("Idempotency-Key", clave);
        }
        return peticion.bodyValue(body).exchange();
    }

    private WebTestClient.ResponseSpec consultarComo(String usuario, String codigo) {
        return cliente.get().uri("/reembolsos/" + codigo).header("X-Usuario", usuario).exchange();
    }

    private WebTestClient.ResponseSpec revisarComo(String usuario, String codigo, String body) {
        return cliente.post().uri("/reembolsos/" + codigo + "/revision").header("X-Usuario", usuario)
                .contentType(MediaType.APPLICATION_JSON).bodyValue(body).exchange();
    }

    private void consultaDevuelve(Reembolso reembolso, boolean verDiagnostico) {
        when(consultar.ejecutar(any(), anyLong()))
                .thenReturn(Mono.just(new DetalleReembolso(reembolso, unAsegurado().construir(), verDiagnostico)));
    }

    // ---------- T-04 POST /reembolsos ----------

    @Test
    void dadoFacturaNuevaConCampoDesconocido_cuandoSeRadica_entonces201ConLocationYLiquidacion() {
        // Dado
        when(radicar.ejecutar(eq(Usuario.desdeEncabezado("asegurado:R-201")), any(),
                eq("k-1"))).thenReturn(Mono.just(new ResultadoRadicacion(re7102(), true)));

        // Cuando / Entonces
        radicarCon("asegurado:R-201", "k-1", BODY_7102)
                .expectStatus().isCreated()
                .expectHeader().location("/reembolsos/RE-7102")
                .expectBody()
                .jsonPath("$.reembolso").isEqualTo("RE-7102")
                .jsonPath("$.decision").isEqualTo("aprobado")
                .jsonPath("$.deducible_aplicado").isEqualTo(180000)
                .jsonPath("$.valor_a_pagar").isEqualTo(0)
                .jsonPath("$.estado").isEqualTo("cerrado_sin_pago");
    }

    @Test
    void dadoReenvioConMismaClave_cuandoSeRadica_entonces200SinLocation() {
        // Dado
        when(radicar.ejecutar(any(), any(), eq("k-1"))).thenReturn(Mono.just(new ResultadoRadicacion(re7102(), false)));

        // Cuando / Entonces
        radicarCon("asegurado:R-201", "k-1", BODY_7102)
                .expectStatus().isOk()
                .expectHeader().doesNotExist("Location")
                .expectBody().jsonPath("$.reembolso").isEqualTo("RE-7102");
    }

    @Test
    void dadoBodyConCantidadCero_cuandoSeRadica_entonces400ConElCampo() {
        // Dado
        String body = BODY_7102.replace("\"cantidad\":1", "\"cantidad\":0");

        // Cuando / Entonces
        radicarCon("asegurado:R-201", "k-1", body)
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errores[0].campo").isEqualTo("cantidad");
        verifyNoInteractions(radicar);
    }

    @Test
    void dadoIdempotencyKeyDeMasDe100Caracteres_cuandoSeRadica_entonces400ConElCampo() {
        // Dado
        String clave = "k".repeat(101);

        // Cuando / Entonces
        radicarCon("asegurado:R-201", clave, BODY_7102)
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errores[0].campo").isEqualTo("idempotency_key");
        verifyNoInteractions(radicar);
    }

    @Test
    void dadoSinIdempotencyKey_cuandoSeRadica_entonces400Peticion() {
        // Dado: sin encabezado Idempotency-Key

        // Cuando / Entonces
        radicarCon("asegurado:R-201", null, BODY_7102)
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errores[0].campo").isEqualTo("peticion");
        verifyNoInteractions(radicar);
    }

    @Test
    void dadoSinXUsuarioNiClaveYBodyInvalido_cuandoSeRadica_entonces401AntesQue400() {
        // Dado: fix f6b2e99, la identidad se valida primero
        String bodyInvalido = "{\"cantidad\":0}";

        // Cuando / Entonces
        radicarCon(null, null, bodyInvalido)
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.codigo").isEqualTo("NO_AUTENTICADO");
        verifyNoInteractions(radicar);
    }

    // ---------- T-05 GET /reembolsos/{reembolso} ----------

    @Test
    void dadoOperacionesConsultaRe7102_cuandoSeConsulta_entoncesSinDiagnosticoYDatosEnmascarados() {
        // Dado
        consultaDevuelve(re7102(), false);

        // Cuando / Entonces
        consultarComo("operaciones:OP-01", "RE-7102")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.reembolso").isEqualTo("RE-7102")
                .jsonPath("$.diagnostico").doesNotExist()
                .jsonPath("$.documento").isEqualTo("******4128")
                .jsonPath("$.pago.cuenta_destino").isEqualTo("******9031")
                .jsonPath("$.pago.referencia_cliente").doesNotExist();
        verify(consultar).ejecutar(any(), eq(7102L));
    }

    @Test
    void dadoAuditorConsultaRe7102_cuandoSeConsulta_entoncesVeElDiagnostico() {
        // Dado
        consultaDevuelve(re7102(), true);

        // Cuando / Entonces
        consultarComo("auditor:A-01", "RE-7102")
                .expectStatus().isOk()
                .expectBody().jsonPath("$.diagnostico").isEqualTo("M54.5");
    }

    @Test
    void dadoRe7103ConValorAPagar_cuandoSeConsulta_entoncesReferenciaClienteRE7103() {
        // Dado
        consultaDevuelve(unReembolso().construir(), true);

        // Cuando / Entonces
        consultarComo("asegurado:R-201", "RE-7103")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.pago.referencia_cliente").isEqualTo("RE7103")
                .jsonPath("$.liquidacion.valor_a_pagar").isEqualTo(704000);
    }

    @Test
    void dadoRe7107EnRevision_cuandoSeConsulta_entoncesSinLiquidacion() {
        // Dado
        consultaDevuelve(re7107EnRevision().construir(), true);

        // Cuando / Entonces
        consultarComo("auditor:A-01", "RE-7107")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.estado").isEqualTo("en_revision")
                .jsonPath("$.liquidacion").doesNotExist();
    }

    @Test
    void dadoReembolsoAjenoOInexistente_cuandoSeConsulta_entonces404ProblemDetail() {
        // Dado
        when(consultar.ejecutar(any(), eq(9999L)))
                .thenReturn(Mono.error(new NoEncontradoException("REEMBOLSO_NO_ENCONTRADO", "El reembolso no existe")));

        // Cuando / Entonces
        consultarComo("asegurado:R-202", "RE-9999")
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.codigo").isEqualTo("REEMBOLSO_NO_ENCONTRADO")
                .jsonPath("$.trace").doesNotExist();
    }

    @Test
    void dadoCodigoMalFormado_cuandoSeConsulta_entonces404SinLlamarAlCasoDeUso() {
        // Dado: "XX-1" no cumple RE-<n>

        // Cuando / Entonces
        consultarComo("auditor:A-01", "XX-1")
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.codigo").isEqualTo("REEMBOLSO_NO_ENCONTRADO");
        verifyNoInteractions(consultar);
    }

    @Test
    void dadoSinXUsuario_cuandoSeConsulta_entonces401() {
        // Dado: sin encabezado X-Usuario

        // Cuando / Entonces
        cliente.get().uri("/reembolsos/RE-7102").exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.codigo").isEqualTo("NO_AUTENTICADO");
        verifyNoInteractions(consultar);
    }

    // ---------- T-06 POST /reembolsos/{reembolso}/revision ----------

    @Test
    void dadoAuditorApruebaRe7107_cuandoSeRevisa_entonces200CerradoSinPago() {
        // Dado
        Reembolso aprobado = re7107EnRevision().conLiquidacion(150000, 150000, 0, 0).construir();
        when(revisar.ejecutar(any(), eq(7107L), any())).thenReturn(Mono.just(aprobado));

        // Cuando / Entonces
        revisarComo("auditor:A-01", "RE-7107", APROBAR_150000)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.valor_reconocido").isEqualTo(150000)
                .jsonPath("$.deducible_aplicado").isEqualTo(150000)
                .jsonPath("$.valor_a_pagar").isEqualTo(0)
                .jsonPath("$.estado").isEqualTo("cerrado_sin_pago");
    }

    @Test
    void dadoValorReconocidoInvalido_cuandoSeRevisa_entonces422() {
        // Dado
        when(revisar.ejecutar(any(), eq(7107L), any())).thenReturn(Mono.error(new ReglaNegocioException(
                "VALOR_RECONOCIDO_INVALIDO", "Al aprobar, el valor reconocido es obligatorio")));

        // Cuando / Entonces
        revisarComo("auditor:A-01", "RE-7107", "{\"decision\":\"aprobar\",\"motivo\":\"sin valor\"}")
                .expectStatus().isEqualTo(422)
                .expectBody().jsonPath("$.codigo").isEqualTo("VALOR_RECONOCIDO_INVALIDO");
    }

    @Test
    void dadoReembolsoNoEnRevision_cuandoSeRevisa_entonces409() {
        // Dado
        when(revisar.ejecutar(any(), eq(7103L), any())).thenReturn(Mono.error(
                new ConflictoException("REEMBOLSO_NO_EN_REVISION", "El reembolso no está en revisión")));

        // Cuando / Entonces
        revisarComo("auditor:A-01", "RE-7103", APROBAR_150000)
                .expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.codigo").isEqualTo("REEMBOLSO_NO_EN_REVISION");
    }

    @Test
    void dadoRolOperaciones_cuandoSeRevisa_entonces403() {
        // Dado
        when(revisar.ejecutar(any(), eq(7107L), any())).thenReturn(Mono.error(new AccesoDenegadoException()));

        // Cuando / Entonces
        revisarComo("operaciones:OP-01", "RE-7107", APROBAR_150000)
                .expectStatus().isForbidden()
                .expectBody().jsonPath("$.codigo").isEqualTo("ACCESO_DENEGADO");
    }

    @Test
    void dadoConflictoDeVersion_cuandoSeRevisa_entonces409GenericoSinDetalleTecnico() {
        // Dado
        when(revisar.ejecutar(any(), eq(7107L), any()))
                .thenReturn(Mono.error(new OptimisticLockingFailureException("Failed to update table [reembolso]")));

        // Cuando / Entonces
        revisarComo("auditor:A-01", "RE-7107", APROBAR_150000)
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.detail").isEqualTo("La solicitud entró en conflicto con otra, reintente");
    }

    @Test
    void dadoBodySinMotivo_cuandoSeRevisa_entonces400ConCampoMotivo() {
        // Dado
        String sinMotivo = "{\"decision\":\"negar\"}";

        // Cuando / Entonces
        revisarComo("auditor:A-01", "RE-7107", sinMotivo)
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.errores[0].campo").isEqualTo("motivo");
        verifyNoInteractions(revisar);
    }
}
