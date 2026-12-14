package com.ias.prueba.domain.model.solicitud.gateways;

import reactor.core.publisher.Mono;

/** Consecutivos atómicos entre instancias para los ids SOL y ASO (RN-14, ADR-010). */
public interface ConsecutivoPort {

    Mono<Long> siguienteSolicitud();

    Mono<Long> siguienteAsociado();
}
