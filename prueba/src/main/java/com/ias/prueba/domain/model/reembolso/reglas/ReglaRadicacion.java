package com.ias.prueba.domain.model.reembolso.reglas;

import com.ias.prueba.domain.model.reembolso.Dictamen;
import java.util.Optional;

/** Strategy (ADR-010): una regla de radicación devuelve un dictamen si impide aprobar, o vacío si pasa. */
public interface ReglaRadicacion {

    Optional<Dictamen> evaluar(ContextoRadicacion contexto);
}
