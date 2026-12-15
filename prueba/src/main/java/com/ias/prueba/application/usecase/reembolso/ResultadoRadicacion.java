package com.ias.prueba.application.usecase.reembolso;

import com.ias.prueba.domain.model.reembolso.Reembolso;
import java.util.Objects;

/** Reembolso radicado y si es nuevo (201) o un reenvío idempotente (200, RN-14). */
public record ResultadoRadicacion(Reembolso reembolso, boolean nuevo) {

    public ResultadoRadicacion {
        Objects.requireNonNull(reembolso, "reembolso");
    }
}
