package com.ias.prueba.domain.port;

import com.ias.prueba.domain.model.Pagadora;
import reactor.core.publisher.Mono;

/** Catálogo de pagadoras (Anexo B, en configuración: ADR-005). Vacío si el id no existe. */
public interface PagadoraCatalogoPort {

    Mono<Pagadora> buscar(String id);
}
