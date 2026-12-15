package com.ias.prueba.domain.model.reembolso.reglas;

import com.ias.prueba.domain.model.reembolso.Dictamen;
import java.util.Optional;

/** RN-05: CUPS fuera del tarifario → en revisión; el auditor fija el valor reconocido. */
public class ReglaTarifa implements ReglaRadicacion {

    static final String MOTIVO = "cups_sin_tarifa";

    @Override
    public Optional<Dictamen> evaluar(ContextoRadicacion contexto) {
        return contexto.tarifa().isEmpty() ? Optional.of(Dictamen.enRevision(MOTIVO)) : Optional.empty();
    }
}
