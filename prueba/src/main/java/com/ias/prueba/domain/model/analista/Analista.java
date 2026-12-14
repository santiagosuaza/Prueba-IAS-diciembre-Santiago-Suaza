package com.ias.prueba.domain.model.analista;

import java.util.Objects;

/** Analista autenticado: usuario (claim sub) y agencia (claim agencia) del token (RN-11). */
public record Analista(String usuario, String agencia) {

    public Analista {
        exigirTexto(usuario, "usuario");
        exigirTexto(agencia, "agencia");
    }

    private static void exigirTexto(String valor, String nombre) {
        Objects.requireNonNull(valor, nombre);
        if (valor.isBlank()) {
            throw new IllegalArgumentException("El " + nombre + " del analista no puede estar vacío");
        }
    }
}
