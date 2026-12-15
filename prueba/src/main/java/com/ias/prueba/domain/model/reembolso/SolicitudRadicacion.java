package com.ias.prueba.domain.model.reembolso;

import com.ias.prueba.domain.exception.ReglaNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/** Datos de la factura que radica el asegurado (cuerpo del POST /reembolsos). */
public record SolicitudRadicacion(String codigoAsegurado, Cufe cufe, String nitPrestador, String cups, int cantidad,
                                  Diagnostico diagnostico, LocalDate fechaServicio, LocalDate fechaFactura,
                                  BigDecimal valorPagado) {

    public SolicitudRadicacion {
        Objects.requireNonNull(codigoAsegurado, "codigoAsegurado");
        Objects.requireNonNull(cufe, "cufe");
        Objects.requireNonNull(nitPrestador, "nitPrestador");
        Objects.requireNonNull(cups, "cups");
        Objects.requireNonNull(diagnostico, "diagnostico");
        Objects.requireNonNull(fechaServicio, "fechaServicio");
        Objects.requireNonNull(fechaFactura, "fechaFactura");
        Objects.requireNonNull(valorPagado, "valorPagado");
        if (cantidad <= 0 || valorPagado.signum() <= 0) {
            throw new ReglaNegocioException("SOLICITUD_INVALIDA", "La cantidad y el valor pagado deben ser positivos");
        }
    }
}
