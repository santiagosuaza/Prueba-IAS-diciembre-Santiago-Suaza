package com.ias.prueba.fixtures;

import com.ias.prueba.domain.model.reembolso.Cufe;
import com.ias.prueba.domain.model.reembolso.Diagnostico;
import com.ias.prueba.domain.model.reembolso.SolicitudRadicacion;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Solicitud válida por defecto: la factura de RE-7103 (R-201, resonancia 883512, 1.200.000). */
public final class SolicitudBuilder {

    private String asegurado = "R-201";
    private String cufe = "b7e05c19d4a28f60";
    private String nit = "830097145-2";
    private String cups = "883512";
    private int cantidad = 1;
    private String diagnostico = "M23.2";
    private LocalDate fechaServicio = LocalDate.of(2026, 10, 28);
    private LocalDate fechaFactura = LocalDate.of(2026, 10, 29);
    private BigDecimal valorPagado = new BigDecimal("1200000");

    private SolicitudBuilder() {
    }

    public static SolicitudBuilder unaSolicitud() {
        return new SolicitudBuilder();
    }

    public SolicitudBuilder conAsegurado(String asegurado) {
        this.asegurado = asegurado;
        return this;
    }

    public SolicitudBuilder conCufe(String cufe) {
        this.cufe = cufe;
        return this;
    }

    public SolicitudBuilder conNit(String nit) {
        this.nit = nit;
        return this;
    }

    public SolicitudBuilder conCups(String cups) {
        this.cups = cups;
        return this;
    }

    public SolicitudBuilder conCantidad(int cantidad) {
        this.cantidad = cantidad;
        return this;
    }

    public SolicitudBuilder conDiagnostico(String diagnostico) {
        this.diagnostico = diagnostico;
        return this;
    }

    public SolicitudBuilder conFechaServicio(String fecha) {
        this.fechaServicio = LocalDate.parse(fecha);
        return this;
    }

    public SolicitudBuilder conFechaFactura(String fecha) {
        this.fechaFactura = LocalDate.parse(fecha);
        return this;
    }

    public SolicitudBuilder conValorPagado(long valor) {
        this.valorPagado = BigDecimal.valueOf(valor);
        return this;
    }

    public SolicitudRadicacion construir() {
        return new SolicitudRadicacion(asegurado, Cufe.de(cufe), nit, cups, cantidad, new Diagnostico(diagnostico),
                fechaServicio, fechaFactura, valorPagado);
    }
}
