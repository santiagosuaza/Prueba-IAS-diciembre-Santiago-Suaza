package com.ias.prueba.infrastructure.drivenadapters.r2dbc.solicitud;

import com.ias.prueba.domain.model.solicitud.Solicitud;
import com.ias.prueba.domain.model.solicitud.gateways.SolicitudRepositoryPort;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.asociado.AsociadoR2dbcRepository;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.solicitud.mapper.SolicitudPersistenceMapper;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** Implementa el puerto de solicitudes. Arma el agregado con dos lecturas por PK (sin relaciones JPA). */
@Component
public class SolicitudPersistenceAdapter implements SolicitudRepositoryPort {

    private final SolicitudR2dbcRepository solicitudes;
    private final AsociadoR2dbcRepository asociados;

    public SolicitudPersistenceAdapter(SolicitudR2dbcRepository solicitudes, AsociadoR2dbcRepository asociados) {
        this.solicitudes = solicitudes;
        this.asociados = asociados;
    }

    @Override
    public Mono<Solicitud> guardar(Solicitud solicitud) {
        return solicitudes.save(SolicitudPersistenceMapper.aEntidad(solicitud))
                .thenReturn(solicitud);
    }

    @Override
    public Mono<Solicitud> buscarPorIdYAgencia(String id, String agencia) {
        return solicitudes.findByIdAndAgencia(id, agencia)
                .flatMap(entidad -> asociados.findById(entidad.asociadoId())
                        .map(asociado -> SolicitudPersistenceMapper.aDominio(entidad, asociado)));
    }
}
