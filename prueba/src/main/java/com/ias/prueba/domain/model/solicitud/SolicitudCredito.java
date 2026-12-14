package com.ias.prueba.domain.model.solicitud;

import com.ias.prueba.domain.model.asociado.DatosLaborales;
import java.time.LocalDate;
import java.util.Objects;

/** Entrada del cálculo de la oferta: datos laborales, monto, plazo y fecha de la solicitud (Bogotá). */
public record SolicitudCredito(DatosLaborales datos, long monto, int plazo, LocalDate fecha) {

    public SolicitudCredito {
        Objects.requireNonNull(datos, "datos");
        Objects.requireNonNull(fecha, "fecha");
    }
}
