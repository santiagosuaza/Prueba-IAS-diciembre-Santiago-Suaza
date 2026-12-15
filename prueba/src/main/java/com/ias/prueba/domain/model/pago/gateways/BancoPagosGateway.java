package com.ias.prueba.domain.model.pago.gateways;

import com.ias.prueba.domain.model.pago.ResultadoEnvio;
import com.ias.prueba.domain.model.pago.Transferencia;
import com.ias.prueba.domain.model.pago.TransferenciaConsultada;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Puerto hacia el banco (Banco Cordillera). Si el banco no está disponible, ambos métodos terminan con
 * PasarelaNoDisponibleException.
 */
public interface BancoPagosGateway {

    /** POST con Idempotency-Key = referencia_cliente (RN-15). */
    Mono<ResultadoEnvio> enviar(Transferencia transferencia);

    /** GET por referencia: transferencias de cualquier fecha; vacío si no hay ninguna. */
    Flux<TransferenciaConsultada> consultar(String referenciaCliente);
}
