package com.ias.prueba.infrastructure.drivenadapters.r2dbc.solicitud;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

/** Acceso a la tabla solicitud. La agencia va en el WHERE: otra agencia no recibe la fila (RN-11, ADR-007). */
public interface SolicitudR2dbcRepository extends ReactiveCrudRepository<SolicitudEntity, String> {

    Mono<SolicitudEntity> findByIdAndAgencia(String id, String agencia);
}
