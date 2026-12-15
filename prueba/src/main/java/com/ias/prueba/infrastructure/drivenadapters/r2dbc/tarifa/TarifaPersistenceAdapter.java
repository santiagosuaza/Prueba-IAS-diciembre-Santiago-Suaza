package com.ias.prueba.infrastructure.drivenadapters.r2dbc.tarifa;

import com.ias.prueba.domain.model.tarifa.Tarifa;
import com.ias.prueba.domain.model.tarifa.gateways.TarifaRepository;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.tarifa.mapper.TarifaPersistenceMapper;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/** Implementa el puerto del tarifario. */
@Repository
public class TarifaPersistenceAdapter implements TarifaRepository {

    private final TarifaR2dbcRepository repositorio;

    public TarifaPersistenceAdapter(TarifaR2dbcRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Mono<Tarifa> buscarPorCups(String cups) {
        return repositorio.findById(cups).map(TarifaPersistenceMapper::aDominio);
    }
}
