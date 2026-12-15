package com.ias.prueba.domain.model.comun;

/** RN-12: deja visibles solo los últimos 4 caracteres ("******4128"). */
public final class Enmascarador {

    private static final int VISIBLES = 4;
    private static final String MASCARA = "******";

    private Enmascarador() {
    }

    public static String ultimos4(String valor) {
        return MASCARA + valor.substring(Math.max(0, valor.length() - VISIBLES));
    }
}
