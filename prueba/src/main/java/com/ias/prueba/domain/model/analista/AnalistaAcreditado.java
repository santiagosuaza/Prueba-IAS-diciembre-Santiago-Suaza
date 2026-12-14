package com.ias.prueba.domain.model.analista;

import java.util.Objects;

/** Analista cuyas credenciales ya se verificaron, con el rol que irá en el token (claim rol). */
public record AnalistaAcreditado(Analista analista, String rol) {

    public AnalistaAcreditado {
        Objects.requireNonNull(analista, "analista");
        Objects.requireNonNull(rol, "rol");
        if (rol.isBlank()) {
            throw new IllegalArgumentException("El rol del analista no puede estar vacío");
        }
    }
}
