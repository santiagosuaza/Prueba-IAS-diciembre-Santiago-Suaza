package com.ias.prueba.domain.model.reembolso;

import java.util.Objects;
import java.util.Optional;

/** Resultado de una regla de radicación que impide aprobar: negado o en revisión, con su motivo (S-06). */
public record Dictamen(Decision decision, String motivo) {

    public Dictamen {
        Objects.requireNonNull(decision, "decision");
        Objects.requireNonNull(motivo, "motivo");
        if (decision == Decision.APROBADO) {
            throw new IllegalArgumentException("Un dictamen solo puede negar o enviar a revisión");
        }
    }

    public static Dictamen negado(String motivo) {
        return new Dictamen(Decision.NEGADO, motivo);
    }

    public static Dictamen enRevision(String motivo) {
        return new Dictamen(Decision.EN_REVISION, motivo);
    }

    /** RN-10: negado → negado; en revisión → en_revision. */
    public EstadoReembolso estado() {
        return decision == Decision.NEGADO ? EstadoReembolso.NEGADO : EstadoReembolso.EN_REVISION;
    }

    /** S-05: negado → valores en 0; en revisión → sin liquidación (el auditor fija el valor). */
    public Optional<Liquidacion> liquidacion() {
        return decision == Decision.NEGADO ? Optional.of(Liquidacion.cero()) : Optional.empty();
    }
}
