package com.ias.prueba.infrastructure.drivenadapters.r2dbc.asegurado;

import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.asegurado.gateways.AseguradoRepository;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.asegurado.mapper.AseguradoPersistenceMapper;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/** Implementa el puerto del asegurado; siempre devuelve dominio, nunca la entidad. */
@Repository
public class AseguradoPersistenceAdapter implements AseguradoRepository {

    private final AseguradoR2dbcRepository repositorio;

    public AseguradoPersistenceAdapter(AseguradoR2dbcRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Mono<Asegurado> buscar(String codigo) {
        return repositorio.findById(codigo).map(AseguradoPersistenceMapper::aDominio);
    }

    @Override
    public Mono<Asegurado> buscarParaActualizar(String codigo) {
        return repositorio.buscarParaActualizar(codigo).map(AseguradoPersistenceMapper::aDominio);
    }

    @Override
    public Mono<Asegurado> actualizarDeducible(Asegurado asegurado) {
        return repositorio.actualizarDeducible(asegurado.codigo(), asegurado.deducibleConsumido(),
                        asegurado.deducibleConsumidoAnterior().orElse(null))
                .thenReturn(asegurado);
    }
}
