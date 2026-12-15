package com.ias.prueba.domain.model.reembolso.reglas;

import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import java.util.Objects;
import java.util.Optional;

/**
 * Resultado de radicar: el reembolso decidido y, solo si se aprobó, el asegurado con el deducible actualizado
 * (que hay que persistir en la misma transacción).
 */
public record RadicacionResuelta(Reembolso reembolso, Optional<Asegurado> aseguradoActualizado) {

    public RadicacionResuelta {
        Objects.requireNonNull(reembolso, "reembolso");
        Objects.requireNonNull(aseguradoActualizado, "aseguradoActualizado");
    }
}
