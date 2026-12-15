package com.ias.prueba.domain.model.comun;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** Convierte los enums del dominio al código en minúsculas del contrato ("pago_en_proceso") y de vuelta. */
public final class CodigoEnum {

    private CodigoEnum() {
    }

    public static String codigo(Enum<?> valor) {
        return valor.name().toLowerCase(Locale.ROOT);
    }

    public static <E extends Enum<E>> Optional<E> buscar(Class<E> tipo, String codigo) {
        return Arrays.stream(tipo.getEnumConstants())
                .filter(valor -> codigo(valor).equals(codigo))
                .findFirst();
    }
}
