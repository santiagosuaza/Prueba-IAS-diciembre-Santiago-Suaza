package com.ias.prueba.domain.exception;

import com.ias.prueba.domain.model.libranza.CodigoRechazo;
import java.util.Objects;

/** La solicitud es válida en forma pero una regla del producto la rechaza (RN-01, RN-04, RN-08). Se responde 422. */
public class ReglaNegocioException extends NegocioException {

    private final CodigoRechazo codigo;

    public ReglaNegocioException(CodigoRechazo codigo, String detalle) {
        super(Objects.requireNonNull(detalle, "detalle"));
        this.codigo = Objects.requireNonNull(codigo, "codigo");
    }

    public CodigoRechazo getCodigo() {
        return codigo;
    }
}
