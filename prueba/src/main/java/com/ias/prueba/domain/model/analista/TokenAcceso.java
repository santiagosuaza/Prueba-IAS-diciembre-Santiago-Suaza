package com.ias.prueba.domain.model.analista;

import java.util.Objects;

/** Token de acceso emitido tras un inicio de sesión exitoso y su vigencia en segundos. */
public record TokenAcceso(String valor, long expiraEnSegundos) {

    public TokenAcceso {
        Objects.requireNonNull(valor, "valor");
        if (valor.isBlank()) {
            throw new IllegalArgumentException("El token no puede estar vacío");
        }
        if (expiraEnSegundos <= 0) {
            throw new IllegalArgumentException("La vigencia del token debe ser positiva");
        }
    }
}
