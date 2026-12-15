package com.ias.prueba.application.usecase.reembolso;

import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import java.util.Objects;

/** Lectura del GET: el reembolso, su asegurado (documento y cuenta) y si quien consulta ve el diagnóstico (RN-12). */
public record DetalleReembolso(Reembolso reembolso, Asegurado asegurado, boolean verDiagnostico) {

    public DetalleReembolso {
        Objects.requireNonNull(reembolso, "reembolso");
        Objects.requireNonNull(asegurado, "asegurado");
    }
}
