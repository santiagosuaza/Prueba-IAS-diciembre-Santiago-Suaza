package com.ias.prueba.domain.model.asociado;

import java.util.Objects;
import java.util.regex.Pattern;

/** RN-14: identificador ASO-NNNN (mínimo 4 dígitos; crece si se pasa, S-09). */
public record AsociadoId(String valor) {

    private static final Pattern FORMATO = Pattern.compile("ASO-\\d{4,}");

    public AsociadoId {
        Objects.requireNonNull(valor, "valor");
        if (!FORMATO.matcher(valor).matches()) {
            throw new IllegalArgumentException("Id de asociado con formato inválido");
        }
    }

    /** 6 → "ASO-0006". */
    public static AsociadoId de(long numero) {
        return new AsociadoId(String.format("ASO-%04d", numero));
    }
}
