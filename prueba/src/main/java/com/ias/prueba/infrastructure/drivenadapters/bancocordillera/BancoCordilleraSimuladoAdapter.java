package com.ias.prueba.infrastructure.drivenadapters.bancocordillera;

import com.ias.prueba.domain.model.pago.EstadoTransferencia;
import com.ias.prueba.domain.model.pago.ResultadoEnvio;
import com.ias.prueba.domain.model.pago.TipoResultadoEnvio;
import com.ias.prueba.domain.model.pago.Transferencia;
import com.ias.prueba.domain.model.pago.TransferenciaConsultada;
import com.ias.prueba.domain.model.pago.gateways.BancoPagosGateway;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Banco en memoria para desarrollo (banco.modo=simulado). Igual que el real, rechaza una referencia repetida;
 * toda transferencia queda exitosa. Sin fallas al azar (ADR-021). Se pierde al reiniciar la app.
 */
public class BancoCordilleraSimuladoAdapter implements BancoPagosGateway {

    private final Map<String, TransferenciaConsultada> transferencias = new ConcurrentHashMap<>();
    private final AtomicLong consecutivo = new AtomicLong();

    @Override
    public Mono<ResultadoEnvio> enviar(Transferencia transferencia) {
        return Mono.fromSupplier(() -> registrar(transferencia.referenciaCliente()));
    }

    @Override
    public Flux<TransferenciaConsultada> consultar(String referenciaCliente) {
        return Mono.justOrEmpty(transferencias.get(referenciaCliente)).flux();
    }

    private ResultadoEnvio registrar(String referencia) {
        String id = "SIM-" + consecutivo.incrementAndGet();
        TransferenciaConsultada nueva = new TransferenciaConsultada(id, EstadoTransferencia.EXITOSA, Optional.empty());
        TransferenciaConsultada previa = transferencias.putIfAbsent(referencia, nueva);
        return previa == null ? ResultadoEnvio.aceptada(id) : ResultadoEnvio.de(TipoResultadoEnvio.REFERENCIA_REPETIDA);
    }
}
