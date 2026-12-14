package com.ias.prueba.domain.model.asociado.gateways;

import com.ias.prueba.domain.model.asociado.Asociado;
import com.ias.prueba.domain.model.asociado.DocumentoIdentidad;
import reactor.core.publisher.Mono;

/** Persistencia de asociados. */
public interface AsociadoRepositoryPort {

    /** Vacío si no existe un asociado con ese documento. */
    Mono<Asociado> buscarPorDocumento(DocumentoIdentidad documento);

    /** Inserta un asociado nuevo (id ya asignado con el consecutivo). */
    Mono<Asociado> registrar(Asociado asociado);

    /** Actualiza un asociado existente (RN-12). */
    Mono<Asociado> actualizar(Asociado asociado);
}
