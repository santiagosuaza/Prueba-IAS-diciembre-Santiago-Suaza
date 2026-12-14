package com.ias.prueba.infrastructure.config;

import com.ias.prueba.domain.model.Pagadora;
import com.ias.prueba.domain.model.Segmento;
import com.ias.prueba.domain.port.PagadoraCatalogoPort;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** Catálogo de pagadoras leído de libranza.pagadoras (Anexo B como configuración, ADR-005). En memoria e inmutable. */
@Component
public class PagadoraConfiguracionAdapter implements PagadoraCatalogoPort {

    private final Map<String, Pagadora> pagadoras;

    public PagadoraConfiguracionAdapter(LibranzaProperties propiedades) {
        this.pagadoras = propiedades.pagadoras().stream()
                .map(PagadoraConfiguracionAdapter::aDominio)
                .collect(Collectors.toUnmodifiableMap(Pagadora::id, Function.identity()));
    }

    @Override
    public Mono<Pagadora> buscar(String id) {
        return Mono.justOrEmpty(pagadoras.get(id));
    }

    private static Pagadora aDominio(LibranzaProperties.PagadoraConfig config) {
        return new Pagadora(config.id(), config.nombre(), Segmento.valueOf(config.segmento()),
                config.convenioVigente());
    }
}
