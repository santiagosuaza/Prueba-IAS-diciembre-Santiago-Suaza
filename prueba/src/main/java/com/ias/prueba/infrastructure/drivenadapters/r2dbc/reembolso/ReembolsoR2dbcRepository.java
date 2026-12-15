package com.ias.prueba.infrastructure.drivenadapters.r2dbc.reembolso;

import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Acceso a datos del reembolso. Las búsquedas usan los índices UNIQUE uk_reembolso_cufe y uk_reembolso_idem. */
public interface ReembolsoR2dbcRepository extends ReactiveCrudRepository<ReembolsoEntity, Long> {

    Mono<ReembolsoEntity> findByCufe(String cufe);

    Mono<ReembolsoEntity> findByAseguradoAndIdempotencyKey(String asegurado, String idempotencyKey);

    /** Procesador de pagos: filtra por idx_reembolso_estado; primero el que lleva más tiempo sin cambios. */
    @Query("SELECT * FROM reembolso WHERE estado = 'pago_en_proceso' ORDER BY actualizado_en, id LIMIT :limite")
    Flux<ReembolsoEntity> findPagosPendientes(int limite);
}
