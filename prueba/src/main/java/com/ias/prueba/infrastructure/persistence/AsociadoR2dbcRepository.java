package com.ias.prueba.infrastructure.persistence;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

/** Acceso a la tabla asociado. La búsqueda por documento usa el índice único uk_asociado_documento. */
public interface AsociadoR2dbcRepository extends ReactiveCrudRepository<AsociadoEntity, String> {

    Mono<AsociadoEntity> findByTipoDocumentoAndDocumento(String tipoDocumento, String documento);
}
