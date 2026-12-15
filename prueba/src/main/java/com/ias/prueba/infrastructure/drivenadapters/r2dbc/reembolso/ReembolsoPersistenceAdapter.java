package com.ias.prueba.infrastructure.drivenadapters.r2dbc.reembolso;

import com.ias.prueba.domain.exception.FacturaRepetidaException;
import com.ias.prueba.domain.model.reembolso.Cufe;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.gateways.ReembolsoRepository;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.reembolso.mapper.ReembolsoPersistenceMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Implementa el puerto del reembolso; siempre devuelve dominio, nunca la entidad. */
@Repository
public class ReembolsoPersistenceAdapter implements ReembolsoRepository {

    private final ReembolsoR2dbcRepository repositorio;

    public ReembolsoPersistenceAdapter(ReembolsoR2dbcRepository repositorio) {
        this.repositorio = repositorio;
    }

    /**
     * Si otra transacción ganó la carrera con el mismo CUFE (UNIQUE uk_reembolso_cufe), responde como RN-01 con
     * el reembolso existente; cualquier otra violación sigue como DuplicateKeyException (409 genérico).
     */
    @Override
    public Mono<Reembolso> guardar(Reembolso reembolso) {
        return repositorio.save(ReembolsoPersistenceMapper.aEntidad(reembolso))
                .map(ReembolsoPersistenceMapper::aDominio)
                .onErrorResume(DuplicateKeyException.class, error -> buscarPorCufe(reembolso.solicitud().cufe())
                        .flatMap(existente -> Mono.<Reembolso>error(new FacturaRepetidaException(existente.codigo())))
                        .switchIfEmpty(Mono.error(error)));
    }

    @Override
    public Mono<Reembolso> buscarPorId(long id) {
        return repositorio.findById(id).map(ReembolsoPersistenceMapper::aDominio);
    }

    @Override
    public Mono<Reembolso> buscarPorCufe(Cufe cufe) {
        return repositorio.findByCufe(cufe.valor()).map(ReembolsoPersistenceMapper::aDominio);
    }

    @Override
    public Mono<Reembolso> buscarPorIdempotencia(String codigoAsegurado, String idempotencyKey) {
        return repositorio.findByAseguradoAndIdempotencyKey(codigoAsegurado, idempotencyKey)
                .map(ReembolsoPersistenceMapper::aDominio);
    }

    @Override
    public Flux<Reembolso> buscarPagosPendientes(int limite) {
        return repositorio.findPagosPendientes(limite).map(ReembolsoPersistenceMapper::aDominio);
    }
}
