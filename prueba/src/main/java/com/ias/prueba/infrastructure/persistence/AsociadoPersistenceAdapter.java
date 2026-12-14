package com.ias.prueba.infrastructure.persistence;

import com.ias.prueba.domain.model.Asociado;
import com.ias.prueba.domain.model.DocumentoIdentidad;
import com.ias.prueba.domain.port.AsociadoRepositoryPort;
import com.ias.prueba.infrastructure.persistence.mapper.AsociadoPersistenceMapper;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** Implementa el puerto de asociados con R2DBC. Devuelve dominio, nunca la entidad. */
@Component
public class AsociadoPersistenceAdapter implements AsociadoRepositoryPort {

    private final AsociadoR2dbcRepository repositorio;

    public AsociadoPersistenceAdapter(AsociadoR2dbcRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Mono<Asociado> buscarPorDocumento(DocumentoIdentidad documento) {
        return repositorio.findByTipoDocumentoAndDocumento(documento.tipo().name(), documento.numero())
                .map(AsociadoPersistenceMapper::aDominio);
    }

    @Override
    public Mono<Asociado> registrar(Asociado asociado) {
        return guardar(asociado, true);
    }

    @Override
    public Mono<Asociado> actualizar(Asociado asociado) {
        return guardar(asociado, false);
    }

    private Mono<Asociado> guardar(Asociado asociado, boolean nuevo) {
        return repositorio.save(AsociadoPersistenceMapper.aEntidad(asociado, nuevo))
                .map(AsociadoPersistenceMapper::aDominio);
    }
}
