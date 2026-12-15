package com.ias.prueba.infrastructure.drivenadapters.r2dbc.reembolso;

import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Acceso a datos del reembolso. Las búsquedas usan los índices UNIQUE uk_reembolso_cufe y uk_reembolso_idem. */
public interface ReembolsoR2dbcRepository extends ReactiveCrudRepository<ReembolsoEntity, Long> {

    Mono<ReembolsoEntity> findByCufe(String cufe);

    Mono<ReembolsoEntity> findByAseguradoAndIdempotencyKey(String asegurado, String idempotencyKey);

    /**
     * Procesador de pagos: ORDER BY id coincide con idx_reembolso_estado (estado, id), así MySQL lee solo las
     * primeras :limite filas del índice sin ordenar todo el backlog. Primero el más antiguo radicado.
     */
    @Query("SELECT * FROM reembolso WHERE estado = 'pago_en_proceso' ORDER BY id LIMIT :limite")
    Flux<ReembolsoEntity> findPagosPendientes(int limite);
}
