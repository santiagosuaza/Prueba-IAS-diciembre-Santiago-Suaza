package com.ias.prueba.infrastructure.drivenadapters.r2dbc.asegurado;

import java.math.BigDecimal;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

/** Acceso a datos del asegurado; el FOR UPDATE solo bloquea dentro de una transacción (ADR-009). */
public interface AseguradoR2dbcRepository extends ReactiveCrudRepository<AseguradoEntity, String> {

    @Query("SELECT * FROM asegurado WHERE asegurado = :codigo FOR UPDATE")
    Mono<AseguradoEntity> buscarParaActualizar(String codigo);

    @Modifying
    @Query("UPDATE asegurado SET deducible_consumido = :consumido, deducible_consumido_anterior = :anterior"
            + " WHERE asegurado = :codigo")
    Mono<Long> actualizarDeducible(String codigo, BigDecimal consumido, BigDecimal anterior);
}
