package com.ias.prueba.infrastructure.drivenadapters.r2dbc.tarifa;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;

/** Acceso a datos del tarifario (por PK = CUPS). */
public interface TarifaR2dbcRepository extends ReactiveCrudRepository<TarifaEntity, String> {
}
