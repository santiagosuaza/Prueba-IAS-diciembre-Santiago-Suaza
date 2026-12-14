package com.ias.prueba.domain.model.solicitud;

import java.time.LocalDate;
import java.util.Objects;
import java.util.regex.Pattern;

/** RN-14: identificador SOL-AA-NNNNNN (AA = año de radicación en Bogotá; consecutivo global, S-08). */
public record SolicitudId(String valor) {

    private static final Pattern FORMATO = Pattern.compile("SOL-\\d{2}-\\d{6,}");
    private static final int SIGLO = 100;

    public SolicitudId {
        Objects.requireNonNull(valor, "valor");
        if (!FORMATO.matcher(valor).matches()) {
            throw new IllegalArgumentException("Id de solicitud con formato inválido");
        }
    }

    /** (2026-12-11, 3990) → "SOL-26-003990". */
    public static SolicitudId de(LocalDate fechaRadicacion, long numero) {
        Objects.requireNonNull(fechaRadicacion, "fechaRadicacion");
        return new SolicitudId(String.format("SOL-%02d-%06d", fechaRadicacion.getYear() % SIGLO, numero));
    }
}
