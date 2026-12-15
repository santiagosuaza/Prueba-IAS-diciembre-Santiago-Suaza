package com.ias.prueba.infrastructure.drivenadapters.bancocordillera;

import com.ias.prueba.domain.model.pago.PasarelaNoDisponibleException;
import com.ias.prueba.domain.model.pago.ResultadoEnvio;
import com.ias.prueba.domain.model.pago.Transferencia;
import com.ias.prueba.domain.model.pago.TransferenciaConsultada;
import com.ias.prueba.domain.model.pago.gateways.BancoPagosGateway;
import com.ias.prueba.infrastructure.drivenadapters.bancocordillera.dto.RechazoResponse;
import com.ias.prueba.infrastructure.drivenadapters.bancocordillera.dto.TransferenciaAceptadaResponse;
import com.ias.prueba.infrastructure.drivenadapters.bancocordillera.dto.TransferenciaConsultadaResponse;
import com.ias.prueba.infrastructure.drivenadapters.bancocordillera.dto.TransferenciaRequest;
import java.time.Duration;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Cliente del Banco Cordillera (ADR-014). Idempotency-Key = referencia_cliente (RN-15). 202 y 422 se traducen al
 * dominio; cualquier otra respuesta (5xx, 429…), el timeout o un error de conexión → PasarelaNoDisponibleException.
 */
public class BancoCordilleraHttpAdapter implements BancoPagosGateway {

    static final String RUTA = "/pagos/v2/transferencias";
    private static final int HTTP_ACEPTADA = 202;
    private static final int HTTP_RECHAZADA = 422;

    private final WebClient webClient;
    private final Duration timeout;

    public BancoCordilleraHttpAdapter(WebClient webClient, Duration timeout) {
        this.webClient = webClient;
        this.timeout = timeout;
    }

    @Override
    public Mono<ResultadoEnvio> enviar(Transferencia transferencia) {
        return webClient.post().uri(RUTA)
                .header("Idempotency-Key", transferencia.referenciaCliente())
                .bodyValue(TransferenciaRequest.de(transferencia))
                .exchangeToMono(this::leerEnvio)
                .timeout(timeout)
                .onErrorMap(BancoCordilleraHttpAdapter::noEsPasarela, BancoCordilleraHttpAdapter::pasarela);
    }

    @Override
    public Flux<TransferenciaConsultada> consultar(String referenciaCliente) {
        return webClient.get().uri(uri -> uri.path(RUTA).queryParam("referencia_cliente", referenciaCliente).build())
                .exchangeToFlux(this::leerConsulta)
                .timeout(timeout)
                .onErrorMap(BancoCordilleraHttpAdapter::noEsPasarela, BancoCordilleraHttpAdapter::pasarela);
    }

    private Mono<ResultadoEnvio> leerEnvio(ClientResponse respuesta) {
        if (respuesta.statusCode().value() == HTTP_ACEPTADA) {
            return respuesta.bodyToMono(TransferenciaAceptadaResponse.class).map(BancoCordilleraMapper::aceptada);
        }
        if (respuesta.statusCode().value() == HTTP_RECHAZADA) {
            return respuesta.bodyToMono(RechazoResponse.class).map(BancoCordilleraMapper::rechazo);
        }
        return respuesta.releaseBody().then(Mono.error(noDisponible(respuesta)));
    }

    private Flux<TransferenciaConsultada> leerConsulta(ClientResponse respuesta) {
        if (respuesta.statusCode().is2xxSuccessful()) {
            return respuesta.bodyToFlux(TransferenciaConsultadaResponse.class).map(BancoCordilleraMapper::consultada);
        }
        return respuesta.releaseBody().thenMany(Flux.error(noDisponible(respuesta)));
    }

    private static PasarelaNoDisponibleException noDisponible(ClientResponse respuesta) {
        return new PasarelaNoDisponibleException("El banco respondió HTTP " + respuesta.statusCode().value());
    }

    private static boolean noEsPasarela(Throwable error) {
        return !(error instanceof PasarelaNoDisponibleException);
    }

    private static Throwable pasarela(Throwable error) {
        return new PasarelaNoDisponibleException("Sin respuesta válida del banco: " + error.getClass().getSimpleName(),
                error);
    }
}
