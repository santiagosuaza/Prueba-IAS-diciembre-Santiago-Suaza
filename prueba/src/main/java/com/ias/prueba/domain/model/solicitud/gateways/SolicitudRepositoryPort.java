package com.ias.prueba.domain.model.solicitud.gateways;

import com.ias.prueba.domain.model.solicitud.Solicitud;
import reactor.core.publisher.Mono;

/** Persistencia de solicitudes. La agencia va dentro de la consulta (RN-11, ADR-007). */
public interface SolicitudRepositoryPort {

    Mono<Solicitud> guardar(Solicitud solicitud);

    /** Vacío si el id no existe o es de otra agencia: el llamador no puede distinguirlos. */
    Mono<Solicitud> buscarPorIdYAgencia(String id, String agencia);
}
