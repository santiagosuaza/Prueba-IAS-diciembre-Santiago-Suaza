package com.ias.prueba.domain.model.pagadora;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import com.ias.prueba.domain.model.libranza.CodigoRechazo;

/** Segmento de riesgo de la pagadora. Define la tasa mensual (Anexo A). */
public enum Segmento {
    A, B, C;

    /** RN-03 y RN-04: segmento siguiente cuando falta antigüedad. Un C que deba subir no se financia. */
    public Segmento siguiente() {
        return switch (this) {
            case A -> B;
            case B -> C;
            case C -> throw new ReglaNegocioException(CodigoRechazo.SEGMENTO_NO_FINANCIABLE,
                    "El segmento C sin la antigüedad mínima no se financia");
        };
    }
}
