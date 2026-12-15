package com.ias.prueba.domain.model.reembolso.reglas;

import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.reembolso.SolicitudRadicacion;
import com.ias.prueba.domain.model.tarifa.Tarifa;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/** Todo lo que necesitan las reglas para decidir: la solicitud, el asegurado, la tarifa del CUPS (si existe). */
public record ContextoRadicacion(SolicitudRadicacion solicitud, String idempotencyKey, Asegurado asegurado,
                                 Optional<Tarifa> tarifa, LocalDate fechaRadicacion) {

    public ContextoRadicacion {
        Objects.requireNonNull(solicitud, "solicitud");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(asegurado, "asegurado");
        Objects.requireNonNull(tarifa, "tarifa");
        Objects.requireNonNull(fechaRadicacion, "fechaRadicacion");
    }
}
