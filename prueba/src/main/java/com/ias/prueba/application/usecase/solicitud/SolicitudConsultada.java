package com.ias.prueba.application.usecase.solicitud;

import com.ias.prueba.domain.model.solicitud.EstadoSolicitud;
import com.ias.prueba.domain.model.solicitud.Solicitud;
import java.time.OffsetDateTime;
import java.util.Objects;

/** Resultado de la consulta: la solicitud, su estado calculado hoy (RN-10) y la radicación en hora de negocio. */
public record SolicitudConsultada(Solicitud solicitud, EstadoSolicitud estado, OffsetDateTime radicadaLocal) {

    public SolicitudConsultada {
        Objects.requireNonNull(solicitud, "solicitud");
        Objects.requireNonNull(estado, "estado");
        Objects.requireNonNull(radicadaLocal, "radicadaLocal");
    }
}
