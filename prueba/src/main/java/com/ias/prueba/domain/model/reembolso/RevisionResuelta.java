package com.ias.prueba.domain.model.reembolso;

import com.ias.prueba.domain.model.asegurado.Asegurado;
import java.util.Objects;
import java.util.Optional;

/** Resultado de la revisión: el reembolso resuelto y, solo si se aprobó, el asegurado con el deducible sumado. */
public record RevisionResuelta(Reembolso reembolso, Optional<Asegurado> aseguradoActualizado) {

    public RevisionResuelta {
        Objects.requireNonNull(reembolso, "reembolso");
        Objects.requireNonNull(aseguradoActualizado, "aseguradoActualizado");
    }
}
