package com.ias.prueba.domain.model.analista.gateways;

import com.ias.prueba.domain.model.analista.AnalistaAcreditado;
import reactor.core.publisher.Mono;

/** Verifica usuario y clave. Vacío si el usuario no existe o la clave no coincide (sin distinguir ambos casos). */
public interface CredencialesPort {

    Mono<AnalistaAcreditado> autenticar(String usuario, String clave);
}
