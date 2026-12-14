package com.ias.prueba.domain.model.asociado;

/** RN-13: X en todos los caracteres menos los 4 últimos. Compartido por documento y celular. */
final class Enmascarador {

    private static final int VISIBLES = 4;

    private Enmascarador() {
    }

    static String enmascarar(String valor) {
        if (valor.length() <= VISIBLES) {
            return valor;
        }
        int ocultos = valor.length() - VISIBLES;
        return "X".repeat(ocultos) + valor.substring(ocultos);
    }
}
