package com.ias.prueba.infrastructure.drivenadapters.bancocordillera;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ias.prueba.domain.model.asegurado.Cuenta;
import com.ias.prueba.domain.model.asegurado.Documento;
import com.ias.prueba.domain.model.pago.EstadoTransferencia;
import com.ias.prueba.domain.model.pago.PasarelaNoDisponibleException;
import com.ias.prueba.domain.model.pago.TipoResultadoEnvio;
import com.ias.prueba.domain.model.pago.Transferencia;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;
import reactor.test.StepVerifier;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * T-07 / RN-15, RN-16: contrato con el Banco Cordillera contra un stub HTTP real (reactor-netty, puerto 0).
 * Verifica lo que el adaptador envía (método, ruta, Idempotency-Key, body snake_case) y cómo traduce cada respuesta.
 */
class BancoCordilleraHttpAdapterContratoTest {

    private static final Duration TIMEOUT = Duration.ofMillis(500);
    private static final ObjectMapper JSON = new ObjectMapper();

    private final AtomicReference<String> metodo = new AtomicReference<>();
    private final AtomicReference<String> uri = new AtomicReference<>();
    private final AtomicReference<String> idempotencyKey = new AtomicReference<>();
    private final AtomicReference<String> cuerpo = new AtomicReference<>();
    private DisposableServer stub;

    @AfterEach
    void detenerStub() {
        if (stub != null) {
            stub.disposeNow();
        }
    }

    /** Levanta el stub que responde siempre con el código, el cuerpo y el retardo dados, y registra la petición. */
    private BancoCordilleraHttpAdapter adaptadorContraStub(int status, String respuesta, Duration retardo) {
        stub = HttpServer.create().port(0).handle((req, res) -> {
            metodo.set(req.method().name());
            uri.set(req.uri());
            idempotencyKey.set(req.requestHeaders().get("Idempotency-Key"));
            return req.receive().aggregate().asString(StandardCharsets.UTF_8).defaultIfEmpty("")
                    .doOnNext(cuerpo::set)
                    .then(Mono.delay(retardo))
                    .then(res.status(status).header("Content-Type", "application/json")
                            .sendString(Mono.just(respuesta)).then());
        }).bindNow();
        WebClient cliente = WebClient.builder().baseUrl("http://localhost:" + stub.port()).build();
        return new BancoCordilleraHttpAdapter(cliente, TIMEOUT);
    }

    private BancoCordilleraHttpAdapter adaptadorContraStub(int status, String respuesta) {
        return adaptadorContraStub(status, respuesta, Duration.ZERO);
    }

    private static Transferencia transferenciaRe7103() {
        return new Transferencia("RE7103", new Cuenta("ahorros", "4521889031"), new Documento("CC", "1036654128"),
                new BigDecimal("704000"));
    }

    @Test
    void dadoUnaTransferencia_cuandoSeEnvia_entoncesHacePostConIdempotencyKeyYCincoCamposSnakeCase() {
        // Dado
        BancoCordilleraHttpAdapter adaptador =
                adaptadorContraStub(202, "{\"id_transferencia\":\"T-1\",\"estado\":\"en_proceso\"}");

        // Cuando
        StepVerifier.create(adaptador.enviar(transferenciaRe7103()))
                .assertNext(resultado -> assertEquals(TipoResultadoEnvio.ACEPTADA, resultado.tipo()))
                .verifyComplete();

        // Entonces
        assertEquals("POST", metodo.get());
        assertEquals("/pagos/v2/transferencias", uri.get());
        assertEquals("RE7103", idempotencyKey.get());
        JsonNode body = JSON.readTree(cuerpo.get());
        Set<String> campos = body.properties().stream().map(Map.Entry::getKey).collect(Collectors.toSet());
        assertEquals(Set.of("referencia_cliente", "cuenta_destino", "tipo_cuenta", "documento_titular", "valor"),
                campos);
        assertEquals("RE7103", body.get("referencia_cliente").asString());
        assertEquals("4521889031", body.get("cuenta_destino").asString());
        assertEquals("ahorros", body.get("tipo_cuenta").asString());
        assertEquals("1036654128", body.get("documento_titular").asString());
        assertEquals(704000L, body.get("valor").asLong());
    }

    @Test
    void dadoUn202_cuandoSeEnvia_entoncesDevuelveAceptadaConElIdDeTransferencia() {
        // Dado
        BancoCordilleraHttpAdapter adaptador =
                adaptadorContraStub(202, "{\"id_transferencia\":\"T-1\",\"estado\":\"en_proceso\"}");

        // Cuando / Entonces
        StepVerifier.create(adaptador.enviar(transferenciaRe7103()))
                .assertNext(resultado -> {
                    assertEquals(TipoResultadoEnvio.ACEPTADA, resultado.tipo());
                    assertEquals(Optional.of("T-1"), resultado.idTransferencia());
                })
                .verifyComplete();
    }

    @ParameterizedTest
    @CsvSource({"referencia_repetida, REFERENCIA_REPETIDA", "datos_invalidos, DATOS_INVALIDOS"})
    void dadoUn422ConMotivo_cuandoSeEnvia_entoncesDevuelveSuTipoSinId(String motivo, TipoResultadoEnvio esperado) {
        // Dado
        BancoCordilleraHttpAdapter adaptador = adaptadorContraStub(422, "{\"motivo\":\"" + motivo + "\"}");

        // Cuando / Entonces
        StepVerifier.create(adaptador.enviar(transferenciaRe7103()))
                .assertNext(resultado -> {
                    assertEquals(esperado, resultado.tipo());
                    assertEquals(Optional.empty(), resultado.idTransferencia());
                })
                .verifyComplete();
    }

    @ParameterizedTest
    @ValueSource(ints = {503, 429, 500})
    void dadoUnBancoQueRespondeErrorTransitorio_cuandoSeEnvia_entoncesPasarelaNoDisponible(int status) {
        // Dado
        BancoCordilleraHttpAdapter adaptador = adaptadorContraStub(status, "{}");

        // Cuando / Entonces
        StepVerifier.create(adaptador.enviar(transferenciaRe7103()))
                .expectErrorMatches(e -> e instanceof PasarelaNoDisponibleException
                        && e.getMessage().equals("El banco respondió HTTP " + status))
                .verify();
    }

    @Test
    void dadoUnBancoQueTardaMasQueElTimeout_cuandoSeEnvia_entoncesPasarelaNoDisponible() {
        // Dado
        BancoCordilleraHttpAdapter adaptador = adaptadorContraStub(202,
                "{\"id_transferencia\":\"T-1\",\"estado\":\"en_proceso\"}", Duration.ofMillis(1500));

        // Cuando / Entonces
        StepVerifier.create(adaptador.enviar(transferenciaRe7103()))
                .expectErrorMatches(e -> e instanceof PasarelaNoDisponibleException
                        && e.getMessage().equals("Sin respuesta válida del banco: TimeoutException"))
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void dadoUnBancoApagado_cuandoSeEnvia_entoncesPasarelaNoDisponible() {
        // Dado
        BancoCordilleraHttpAdapter adaptador = adaptadorContraStub(202, "{}");
        stub.disposeNow();

        // Cuando / Entonces
        StepVerifier.create(adaptador.enviar(transferenciaRe7103()))
                .expectError(PasarelaNoDisponibleException.class)
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void dadoUnaListaDelGet_cuandoSeConsulta_entoncesGetConReferenciaYParseaEstadoYMotivo() {
        // Dado
        BancoCordilleraHttpAdapter adaptador = adaptadorContraStub(200, """
                [{"id_transferencia":"T-1","referencia_cliente":"RE7103","estado":"rechazada",
                  "motivo":"cuenta_embargada","fecha":"2026-11-20"},
                 {"id_transferencia":"T-2","referencia_cliente":"RE7103","estado":"exitosa"}]""");

        // Cuando / Entonces
        StepVerifier.create(adaptador.consultar("RE7103"))
                .assertNext(t -> {
                    assertEquals("T-1", t.idTransferencia());
                    assertEquals(EstadoTransferencia.RECHAZADA, t.estado());
                    assertEquals(Optional.of("cuenta_embargada"), t.motivo());
                })
                .assertNext(t -> {
                    assertEquals(EstadoTransferencia.EXITOSA, t.estado());
                    assertEquals(Optional.empty(), t.motivo());
                })
                .verifyComplete();
        assertEquals("GET", metodo.get());
        assertEquals("/pagos/v2/transferencias?referencia_cliente=RE7103", uri.get());
    }

    @Test
    void dadoUnaListaVacia_cuandoSeConsulta_entoncesFlujoVacio() {
        // Dado
        BancoCordilleraHttpAdapter adaptador = adaptadorContraStub(200, "[]");

        // Cuando / Entonces
        StepVerifier.create(adaptador.consultar("RE7103")).verifyComplete();
        assertEquals("/pagos/v2/transferencias?referencia_cliente=RE7103", uri.get());
    }

    @ParameterizedTest
    @ValueSource(ints = {503, 429})
    void dadoUnGetConErrorTransitorio_cuandoSeConsulta_entoncesPasarelaNoDisponible(int status) {
        // Dado
        BancoCordilleraHttpAdapter adaptador = adaptadorContraStub(status, "{}");

        // Cuando / Entonces
        StepVerifier.create(adaptador.consultar("RE7103"))
                .expectErrorMatches(e -> e instanceof PasarelaNoDisponibleException
                        && e.getMessage().equals("El banco respondió HTTP " + status))
                .verify();
    }

    @Test
    void dadoUnGetQueTardaMasQueElTimeout_cuandoSeConsulta_entoncesPasarelaNoDisponible() {
        // Dado
        BancoCordilleraHttpAdapter adaptador = adaptadorContraStub(200, "[]", Duration.ofMillis(1500));

        // Cuando / Entonces
        StepVerifier.create(adaptador.consultar("RE7103"))
                .expectError(PasarelaNoDisponibleException.class)
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void dadoUnEstadoDesconocidoEnElGet_cuandoSeConsulta_entoncesPasarelaNoDisponible() {
        // Dado
        BancoCordilleraHttpAdapter adaptador =
                adaptadorContraStub(200, "[{\"id_transferencia\":\"T-1\",\"estado\":\"congelada\"}]");

        // Cuando / Entonces
        StepVerifier.create(adaptador.consultar("RE7103"))
                .expectErrorMatches(e -> e instanceof PasarelaNoDisponibleException
                        && e.getMessage().equals("Estado de transferencia desconocido"))
                .verify();
    }
}
